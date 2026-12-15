package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.pokladna.core.model.TypUdalosti

/**
 * Tvary detailu `ODCHYLKA_CASU` a rozhodnutí o zápisu (docs/29 kap. 5). **Jediné místo tvorby** detailu
 * `zdroj=FS` a `zdroj=TRZBA` (Z17); detail `zdroj=POTVRZENI` (PR 6) tvoří dál `HlidaniCasuZaklad` (jeho literál
 * hlídá Z17). Nic nezapisuje – zápis dělá fronta v T5 (`AuditFronty`) nebo v prodejní transakci `AuditProdeje`.
 * Detail tvoří jen enumy a čísla (ASCII, ≤ 200 znaků).
 */
internal object AuditCasu {
    /** Prefix všech auditů pásma (čtení posledního auditovaného pásma, kap. 5.2). */
    const val PREFIX_FS_PASMO = "zdroj=FS;pasmo="

    /** Prefixy auditů, které po potvrzení 2a potvrzení spotřebují (kap. 4.2). */
    const val PREFIX_FS_OK = "zdroj=FS;pasmo=OK;"
    const val PREFIX_FS_VAROVANI = "zdroj=FS;pasmo=VAROVANI;"
    const val PREFIX_FS_MONO = "zdroj=FS;mono=NESPOLEHLIVE"

    private const val HODINA_MS = 3_600_000L
    private const val DEN_MS = 86_400_000L
    private const val MIN_ZAHOZENI = 3
    private const val MEZ_TRZBA_NAPRED_S = 120L

    fun fsDetail(p: PasmoCasu, odchylkaMs: Long, nejistotaMs: Long, pokusId: Long): String =
        "${PREFIX_FS_PASMO}$p;odchylka=$odchylkaMs;nejistota=$nejistotaMs;pokus=$pokusId"

    fun zahozeniDetail(d: DuvodZahozeni, pocet: Int): String = "zdroj=FS;zahozeno=$d;pocet=$pocet"

    fun monoDetail(rozdilMs: Long): String = "${PREFIX_FS_MONO};rozdil=$rozdilMs"

    fun trzbaDetail(pokusId: Long, napredS: Long): String = "zdroj=TRZBA;pokus=$pokusId;napred=$napredS"

    /** Pásmo z detailu `zdroj=FS;pasmo=<P>;…`, jinak `null`. */
    fun pasmoZDetailu(detail: String?): PasmoCasu? = detail?.takeIf { it.startsWith(PREFIX_FS_PASMO) }
        ?.removePrefix(PREFIX_FS_PASMO)?.substringBefore(';')
        ?.let { h -> PasmoCasu.entries.firstOrNull { it.name == h } }

    /** Hodnota klíče z detailu `klic=hodnota;…`, jinak `null`. */
    fun hodnota(detail: String?, klic: String): String? = detail?.split(';')?.firstNotNullOfOrNull { c ->
        c.takeIf { it.startsWith("$klic=") }?.substring(klic.length + 1)
    }

    /**
     * Zda zapsat audit pásma `zdroj=FS` (kap. 5.2). [posledniDb] = pásmo posledního auditu v DB, [nespotrebovane] =
     * existuje nespotřebované potvrzení 2a. Limity podle monotónních hodin v paměti [pam].
     */
    @Suppress("ReturnCount") // rozhodovací tabulka kap. 5.2
    fun zapsatPasmo(
        p: PasmoCasu,
        posledniDb: PasmoCasu?,
        nespotrebovane: Boolean,
        pam: SnimekPameti,
        mono: Long,
    ): Boolean {
        if (nespotrebovane && p.jeDobre()) return true
        if (posledniDb == null) return p != PasmoCasu.OK
        if (p != posledniDb) {
            if (p == PasmoCasu.KRITICKE) return true
            val posl = pam.posledniAuditPasmoMono[p]
            return posl == null || mono < posl || mono - posl >= HODINA_MS
        }
        if (p == PasmoCasu.OK) return false
        val posl = pam.posledniAuditFsMono ?: return false // první měření po startu se připomínkou nezapisuje
        return mono < posl || mono - posl >= DEN_MS
    }

    /** Audit zahození: ≥ 3 po sobě se stejným důvodem (mimo `OPAKOVANI`), nejvýš 1× za 24 h (kap. 1.2). */
    fun zahozeni(m: Mereni.Zahozene, pam: SnimekPameti, mono: Long): UdalostCasu? {
        val pocet = if (pam.zahozeniDuvod == m.duvod) pam.zahozeniPocet + 1 else 1
        val posl = pam.zahozeniAuditMono
        val vLimitu = posl != null && mono >= posl && mono - posl < DEN_MS
        return if (m.duvod == DuvodZahozeni.OPAKOVANI || pocet < MIN_ZAHOZENI || vLimitu) {
            null
        } else {
            UdalostCasu(TypUdalosti.ODCHYLKA_CASU, zahozeniDetail(m.duvod, pocet), DruhAuditu.ZAHOZENI)
        }
    }

    /** Signál `dat_trzby − dat_prij` > 120 s (kap. 7.1), nejvýš 1× za hodinu; `null` = žádný signál. */
    fun napred(p: PrijetiFs): Long? {
        val r = p.datTrzbyS - p.datPrijS
        val ok = p.datTrzbyS in VypocetCasu.ROZSAH_OD_S until VypocetCasu.ROZSAH_DO_S &&
            p.datPrijS in VypocetCasu.ROZSAH_OD_S until VypocetCasu.ROZSAH_DO_S
        return r.takeIf { ok && it > MEZ_TRZBA_NAPRED_S }
    }

    fun trzba(p: PrijetiFs, napredS: Long, pam: SnimekPameti, mono: Long): UdalostCasu? {
        val posl = pam.trzbaAuditMono
        if (posl != null && mono >= posl && mono - posl < HODINA_MS) return null
        return UdalostCasu(TypUdalosti.ODCHYLKA_CASU, trzbaDetail(p.pokusId, napredS), DruhAuditu.TRZBA)
    }

    /** Rate-limit auditu blokace 2a: 1× za 10 min v monotónních hodinách (kap. 4.2). */
    fun smiBlokaci(pam: SnimekPameti, mono: Long): Boolean {
        val posl = pam.blokaceAuditMono
        return posl == null || mono < posl || mono - posl >= DESET_MIN_MS
    }

    private const val DESET_MIN_MS = 600_000L
}
