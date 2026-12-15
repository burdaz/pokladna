package cz.ok3nko.pokladna.core.cas

/** Poslední platné měření pro zobrazení, když kotva nežije (`zivy = false`). */
internal data class PosledniMereni(val odchylkaMs: Long, val nejistotaMs: Long)

/**
 * Stav hlídání času v paměti (docs/29 kap. 3.2). Neměnný snímek: čte a mění ho jen zápisový dispečer
 * (`HlidaniCasuZaklad`), takže výpočet i emise vidí vždy jeden snímek. Limity auditů jsou v monotónních ms
 * (posun `ted` je neobejde, bz 6).
 */
internal data class SnimekPameti(
    val kotva: Kotva? = null,
    val posledniMereni: PosledniMereni? = null,
    /**
     * O-C8: tržby s id ≤ této hodnoty vznikly před startem běhu (obnovená kopie nesmí potvrzovat). Fail-closed:
     * dokud se nenačte z DB (`nactiPriOtevreni`), je to `MAX_VALUE` = žádná kotva není „z tohoto běhu“.
     */
    val maxTrzbaIdPriStartu: Long = Long.MAX_VALUE,
    val pasmo: PasmoCasu = PasmoCasu.NEOVERENO,
    val monoNespolehlive: Boolean = false,
    val potvrzeni: PotvrzeniOdchylky? = null,
    /** Spotřeba potvrzení čeká na zápis auditu pásma do nejbližší transakce (kap. 4.2). */
    val spotrebaAudit: String? = null,
    val posledniAuditPasmoMono: Map<PasmoCasu, Long> = emptyMap(),
    val posledniAuditFsMono: Long? = null,
    val zahozeniDuvod: DuvodZahozeni? = null,
    val zahozeniPocet: Int = 0,
    val zahozeniAuditMono: Long? = null,
    val trzbaAuditMono: Long? = null,
    val blokaceAuditMono: Long? = null,
    val trzbaNapredS: Long? = null,
    val varovaniFs: Set<Int> = emptySet(),
) {
    /** Snímek po zapsaném výsledku T5 ([z] z `vyhodnot`, [p] přijetí, [mono] = okamžik zápisu). */
    fun po(z: ZaverCasu, p: PrijetiFs, mono: Long): SnimekPameti {
        // varování z odpovědi bez ověřeného podpisu (PRODUKCE) nebo jiného prostředí se do stavu nebere
        val varovani = if (z.varovaniPlatna) p.varovaniKody.filter { it in KODY_VAROVANI } else emptyList()
        return poMereni(z).poAuditech(z, mono).poSpotrebe(z).copy(
            monoNespolehlive = monoNespolehlive || z.monoNespolehlive,
            trzbaNapredS = z.trzbaNapredS ?: trzbaNapredS,
            varovaniFs = varovaniFs + varovani,
        )
    }

    /** Kotva (novější podle `monoMs` vyhrává), poslední měření, pásmo a řada zahození. */
    private fun poMereni(z: ZaverCasu): SnimekPameti = when (val m = z.mereni) {
        is Mereni.Platne -> copy(
            kotva = if (kotva == null || m.kotva.monoMs >= kotva.monoMs) m.kotva else kotva,
            posledniMereni = PosledniMereni(m.odchylkaMs, m.nejistotaMs),
            pasmo = z.pasmo ?: pasmo,
            zahozeniDuvod = null,
            zahozeniPocet = 0,
        )

        is Mereni.Zahozene -> if (m.duvod == DuvodZahozeni.OPAKOVANI) {
            this
        } else {
            copy(zahozeniDuvod = m.duvod, zahozeniPocet = if (zahozeniDuvod == m.duvod) zahozeniPocet + 1 else 1)
        }

        null -> this
    }

    /** Limity auditů v monotónních hodinách podle událostí zapsaných v T5. */
    private fun poAuditech(z: ZaverCasu, mono: Long): SnimekPameti = z.udalosti.fold(this) { s, u ->
        when (u.druh) {
            DruhAuditu.FS_PASMO -> s.copy(
                posledniAuditFsMono = mono,
                posledniAuditPasmoMono = s.posledniAuditPasmoMono + ((z.pasmo ?: s.pasmo) to mono),
                // čekající audit spotřeby potvrzení smaže jen audit pásma OK/VAROVANI (ne KRITICKE)
                spotrebaAudit = if ((z.pasmo ?: s.pasmo).jeDobre()) null else s.spotrebaAudit,
            )

            DruhAuditu.ZAHOZENI -> s.copy(zahozeniAuditMono = mono)

            DruhAuditu.TRZBA -> s.copy(trzbaAuditMono = mono)

            DruhAuditu.MONO, DruhAuditu.JINY -> s
        }
    }

    /** Potvrzení 2a se spotřebuje prvním pásmem `OK`/`VAROVANI` z platného měření nebo `NESPOLEHLIVE`. */
    private fun poSpotrebe(z: ZaverCasu): SnimekPameti {
        val pot = potvrzeni?.takeIf { !it.spotrebovano }
        val dobre = z.mereni is Mereni.Platne && z.pasmo.jeDobre()
        val spotreba = pot != null && (z.monoNespolehlive || dobre)
        return if (spotreba) copy(potvrzeni = pot?.copy(spotrebovano = true)) else this
    }

    companion object {
        /** Varování FS 4 (tržba > 2 h v budoucnosti) a 5 (> 2 roky nebo před minimálním datem). */
        val KODY_VAROVANI = setOf(4, 5)
    }
}

/** `OK` nebo `VAROVANI` (tedy „hodiny jdou zase správně“, kap. 4.2: spotřeba potvrzení). */
internal fun PasmoCasu?.jeDobre(): Boolean = this == PasmoCasu.OK || this == PasmoCasu.VAROVANI
