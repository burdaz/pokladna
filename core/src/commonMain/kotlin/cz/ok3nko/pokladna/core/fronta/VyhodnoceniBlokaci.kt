package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu

/** Relevantní pokus (N6) po řezu zásahu. */
internal class RelevantniPokus(
    val id: Long,
    val stav: StavPokusu,
    val duvod: DuvodPokusu?,
    val kod: Int?,
    val certifikatId: Long,
    val trzbaId: Long,
    val ukonceno: Long?,
)

/** Ukončený pokus po řezu (D-f, smyčka `ZASTARALA`). */
internal class PosledniPokus(
    val id: Long,
    val stav: StavPokusu,
    val duvod: DuvodPokusu?,
    val spoustec: Spoustec,
    val ukonceno: Long?,
)

/** Audit `BLOKACE` po zásahu (parsovaný detail). */
internal class AuditBlokace(val blokace: Blokace?, val zdroj: String?, val pokus: Long?, val verze: Int?)

/** Aktivní certifikát a řezy certifikátu (docs/31 kap. 5.7). */
internal class RezCertifikatu(val aktivniId: Long?, val rezAktivace: Long, val rezKlice: Long)

/** Certifikát pro vyhodnocení (bez DER). */
internal class CertifikatStav(val id: Long, val platnyOd: Long, val platnyDo: Long)

/**
 * Podklady blokací čtené v jedné operaci (docs/28 kap. 5.1). [relevantni] nejnovější první (nejvýš 2), [posledni]
 * nejnovější první (nejvýš 6), [audity] nejnovější první.
 */
internal class SnimekBlokaci(
    val rez: Long,
    val relevantni: List<RelevantniPokus>,
    val posledni: List<PosledniPokus>,
    val audity: List<AuditBlokace>,
    val maxPrijato: Long,
    val certifikat: CertifikatStav?,
    val eicPokladny: String?,
    /** EIČ tržby posledního relevantního pokusu. */
    val eicR1: String?,
    /** Blokace z politiky prostředí (B-2) – mimo DB. */
    val politika: Blokace?,
    /** Řez certifikátu (docs/31 kap. 5.7): pokusy s `id ≤` vznikly před aktivací aktivního certifikátu. */
    val rezAktivace: Long = 0,
    /** Řez klíče = max(řez aktivace, opakovaný import / obnova klíče aktivního certifikátu). */
    val rezKlice: Long = 0,
)

/**
 * [blokace] platné blokace; [podpisOd] = `ukonceno` pokusu, který založil `PODPIS` (N14); [automatickyPokusPovolen]
 * = N14: jeden automatický pokus při `ted ≥ podpisOd + 15 min` (hodiny zpět = uplynulo, bz 9). [cekaNaPlatnostOd] =
 * `platny_od` aktivního certifikátu, vznikla-li `CERT_NEPOUZITELNY` jen kvůli `platny_od > ted` (ne kvůli konci
 * platnosti) – bez ohledu na souběžné jiné blokace (Q-4b-2 A: fronta podle něj plánuje pokus).
 * Porovnává se hodnotou (roční mazání nesmí výsledek změnit, docs/48 kap. 2 bod 11).
 */
internal data class StavBlokaci(
    val blokace: Set<Blokace>,
    val podpisOd: Long?,
    val automatickyPokusPovolen: Boolean,
    val cekaNaPlatnostOd: Long? = null,
) {
    val hlavni: Blokace? get() = blokace.minByOrNull { it.priorita }

    /** Automatický pokus N14 (jediná blokace `PODPIS`). */
    val automat: Boolean get() = blokace == setOf(Blokace.PODPIS) && automatickyPokusPovolen
}

/** Vyhodnocení blokací (docs/28 kap. 5.1) – čistá funkce nad snímkem; porovnává se jen podle `id`, nikdy podle času. */
internal object VyhodnoceniBlokaci {
    /** N14: 15 min. */
    const val N14_S = 900L

    /** D-f: 2 po sobě `KLIC_DOCASNE_NEDOSTUPNY` se spouštěčem z popředí. */
    const val DF_POCET = 2

    /** Smyčka `ZASTARALA`: 6 po sobě → `PODPIS`. */
    const val ZASTARALA_POCET = 6

    private val DF_SPOUSTECE = setOf(Spoustec.PRODEJ, Spoustec.RUCNE, Spoustec.POPREDI)
    private val KODY_SYSTEMOVA = setOf(2, 3, 7)

    @Suppress("CyclomaticComplexMethod") // tabulka blokací kap. 5.1
    fun vyhodnot(s: SnimekBlokaci, ted: Long, tedRef: Long, verze: Int): StavBlokaci {
        val b = mutableSetOf<Blokace>()
        s.politika?.let { b += it }
        val c = s.certifikat
        // op 10: platny_od proti hodinám telefonu (ted) jako T4 a trigger pokus_vznik (dat_odesl = hodiny telefonu);
        // tedRef by T4 oslabil (pokus by prošel kontrolou a trigger ho odmítl) – sjednoceno podle T4
        val konci = c == null || c.platnyDo <= tedRef + Lhuty.REZERVA_PLATNOSTI_S
        val jesteNeplati = c != null && c.platnyOd > ted
        if (konci || jesteNeplati) b += Blokace.CERT_NEPOUZITELNY
        // Q-4b-2 A (autor 15. 12. 2026): jen platny_od > ted (konec platnosti blokaci nezakládá) → plán na platny_od
        val cekaNaPlatnostOd = c?.platnyOd?.takeIf { jesteNeplati && !konci }
        val r1 = s.relevantni.getOrNull(0)
        val r2 = s.relevantni.getOrNull(1)
        val rez = RezCertifikatu(c?.id, s.rezAktivace, s.rezKlice)
        val zPokusu = r1?.let { zPokusu(it, r2, rez, s.eicR1, s.eicPokladny) }
        val podpisR1 = zPokusu == Blokace.PODPIS
        zPokusu?.let { z ->
            // SYSTEMOVA a ODPOVED_PROSTREDI platí jen s auditem aktuální verze (aktualizace je uvolní)
            val plati = z !in VERZOVANE || s.audity.any { it.pokus == r1.id && it.blokace == z && it.verze == verze }
            if (plati) b += z
        }
        // SYSTEMOVA ze zápisu nebo z odesli: aktuální verze a bez pozdějšího PRIJATO (op 9, R27)
        if (s.audity.any { systemovaZBehu(it, verze, s.maxPrijato) }) b += Blokace.SYSTEMOVA
        // PODPIS: r1, D-f, smyčka ZASTARALA (vše od řezu zásahu a jen pokusy po řezu klíče – docs/31 5.7 bod 4)
        val posledni = s.posledni.filter { platiPoRezu(it.id, rez.rezKlice) }
        val podpisOd = when {
            podpisR1 -> r1.ukonceno
            df(posledni) -> posledni.first().ukonceno
            zastarala(posledni) -> posledni.first().ukonceno
            else -> null
        }
        val podpis = podpisR1 || df(posledni) || zastarala(posledni)
        if (podpis) b += Blokace.PODPIS
        val t = podpisOd ?: 0
        val automat = podpis && (ted >= t + N14_S || ted < t)
        return StavBlokaci(b, if (podpis) podpisOd else null, automat, cekaNaPlatnostOd)
    }

    /**
     * Blokace, kterou založil relevantní pokus [r1] (bez ohledu na verzi); [r2] = předchozí relevantní. Také pro
     * audit `BLOKACE` v transakci výsledku.
     */
    fun zPokusu(
        r1: RelevantniPokus,
        r2: RelevantniPokus?,
        rez: RezCertifikatu,
        eicTrzby: String?,
        eicPokladny: String?,
    ): Blokace? = when (r1.stav) {
        StavPokusu.ODMITNUTO -> when {
            r1.kod == Klasifikace.KOD_CERTIFIKAT ->
                Blokace.CERTIFIKAT_ODMITNUT.takeIf {
                    platiProAktivniCertifikat(r1.id, r1.certifikatId, rez.aktivniId, rez.rezAktivace)
                }

            r1.kod == Klasifikace.KOD_EIC -> Blokace.EIC.takeIf { eicTrzby != null && eicTrzby == eicPokladny }

            stejneOdmitnuti(r1, r2) -> Blokace.SYSTEMOVA

            else -> null
        }

        StavPokusu.NEPLATNA_ODPOVED -> Blokace.ODPOVED_PROSTREDI

        StavPokusu.LOKALNI_CHYBA -> when (r1.duvod) {
            DuvodPokusu.KLIC_CHYBI, DuvodPokusu.PODPIS ->
                Blokace.PODPIS.takeIf { platiProAktivniCertifikat(r1.id, r1.certifikatId, rez.aktivniId, rez.rezKlice) }

            DuvodPokusu.VELIKOST, DuvodPokusu.SESTAVENI -> Blokace.SYSTEMOVA

            else -> null
        }

        else -> null
    }

    /**
     * Řez certifikátu (docs/31 kap. 5.7 body 1–4, rozhodnutí autora 15. 12. 2026, C5 A): blokace
     * `CERTIFIKAT_ODMITNUT` (řez [RezCertifikatu.rezAktivace]) a `PODPIS` (řez [RezCertifikatu.rezKlice]) z pokusu
     * platí, jen když pokus použil dnes aktivní certifikát **a** vznikl po řezu (`id > rez`). Nová aktivace (i A→B→A)
     * nebo obnova klíče je tak uvolní; první nový kód 4 / chyba podpisu je obnoví – nejvýš jeden pokus. `EIC`,
     * `SYSTEMOVA` a `ODPOVED_PROSTREDI` řez nemění.
     */
    fun platiProAktivniCertifikat(pokusId: Long, certifikatPokusu: Long, aktivni: Long?, rez: Long): Boolean =
        aktivni != null && certifikatPokusu == aktivni && platiPoRezu(pokusId, rez)

    private fun platiPoRezu(pokusId: Long, rez: Long): Boolean = pokusId > rez

    /**
     * `pokus=<n>` z detailu auditu certifikátu (`CERTIFIKAT_AKTIVACE`, `CERTIFIKAT_IMPORT`), fail-closed: chybějící
     * nebo neplatná hodnota (nejen číslice, víc než 18 číslic) = řez 0 (blokace se neuvolní).
     */
    fun rezZAuditu(detail: String?): Long =
        AuditFronty.pole(detail)["pokus"]?.takeIf { CISLO.matches(it) }?.toLongOrNull() ?: 0L

    private val CISLO = Regex("^[0-9]{1,18}$")

    /** `SYSTEMOVA(zdroj=ZAPIS|ODESLI)`: aktuální verze a bez pozdějšího `PRIJATO` (op 9, R27). */
    private fun systemovaZBehu(a: AuditBlokace, verze: Int, maxPrijato: Long): Boolean {
        val zBehu = a.zdroj == ZDROJ_ZAPIS || a.zdroj == ZDROJ_ODESLI
        return a.blokace == Blokace.SYSTEMOVA && zBehu && a.verze == verze && (a.pokus ?: 0) >= maxPrijato
    }

    /** R29: dvakrát po sobě stejný kód 2/3/7, nebo dvakrát `FAULT_CLIENT`. */
    private fun stejneOdmitnuti(r1: RelevantniPokus, r2: RelevantniPokus?): Boolean {
        if (r2 == null || r2.stav != StavPokusu.ODMITNUTO) return false
        val fc1 = r1.kod == null && r1.duvod == DuvodPokusu.FAULT_CLIENT
        val fc2 = r2.kod == null && r2.duvod == DuvodPokusu.FAULT_CLIENT
        return (fc1 && fc2) || (r1.kod != null && r1.kod in KODY_SYSTEMOVA && r1.kod == r2.kod)
    }

    private fun df(p: List<PosledniPokus>): Boolean = p.size >= DF_POCET && p.take(DF_POCET).all {
        it.stav == StavPokusu.LOKALNI_CHYBA && it.duvod == DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY &&
            it.spoustec in DF_SPOUSTECE
    }

    private fun zastarala(p: List<PosledniPokus>): Boolean = p.size >= ZASTARALA_POCET && p.take(ZASTARALA_POCET).all {
        it.stav == StavPokusu.LOKALNI_CHYBA && it.duvod == DuvodPokusu.ZASTARALA
    }

    /** Parsování auditu `BLOKACE`. */
    fun audit(detail: String?): AuditBlokace {
        val m = AuditFronty.pole(detail)
        return AuditBlokace(
            m["blokace"]?.let { b -> Blokace.entries.firstOrNull { it.name == b } },
            m["zdroj"],
            m["pokus"]?.toLongOrNull(),
            m["verze"]?.toIntOrNull(),
        )
    }

    private val VERZOVANE = setOf(Blokace.SYSTEMOVA, Blokace.ODPOVED_PROSTREDI)
    private val ZDROJ_ZAPIS = AuditFronty.Zdroj.ZAPIS.name
    private val ZDROJ_ODESLI = AuditFronty.Zdroj.ODESLI.name
}
