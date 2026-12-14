package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu

/**
 * Vstupy kontroly hodin (docs/25 kap. 4.1), čtené v transakci přidělení. Časy v s od epochy.
 *
 * @param posledniCasDb max(`dat_trzby`, `pridelen`); při potvrzení času jen záznamy po snímku a do meze (kap. 4.5)
 * @param rokyVlastni max(`rok`) čísel v DB (při potvrzení obdobně)
 * @param datPrijOvereny ověřený čas FS z pokusů (|`dat_prij` − `dat_odesl`| ≤ 600 s)
 * @param casFs čas FS z trezoru (P1 A, jen PRODUKCE)
 * @param rokOdlozenych nejvyšší rok řady v odložených DB (poslední volba Z a audit volby)
 * @param stavyTrezoru stavy řady z trezoru (jen PRODUKCE)
 * @param datumOvereno PRODUKCE: čas FS v trezoru, přijatý pokus, nebo potvrzení `OVERIT_DATUM`
 */
internal class VstupyHodin(
    val prostredi: EetEnvironment,
    val posledniCasDb: Long?,
    val rokyVlastni: Int?,
    val datPrijOvereny: Long?,
    val casFs: Long?,
    val rokOdlozenych: Int?,
    val stavyTrezoru: List<StavRady>,
    val datumOvereno: Boolean,
    val evidencePrazdna: Boolean,
    val minCasKodu: Long = KontrolaHodin.MIN_CAS_KODU_S,
)

/** Verdikt kontroly hodin. */
internal sealed interface VerdiktHodin {
    /** [odlehleRoky] = roky v trezoru za aktuálním rokem (`ODCHYLKA_CASU`); varování, prodej pokračuje. */
    class Ok(val odlehleRoky: Set<Int>, val predMinimalnimDatem: Boolean) : VerdiktHodin

    /** [mez] = hranice, kterou čas nesplnil (do auditu); [potvrditLze] = obsluha smí čas potvrdit (P2 A, P1 A). */
    class Neverohodne(val duvod: DuvodNeverohodnehoCasu, val mez: Long, val potvrditLze: Boolean) : VerdiktHodin
}

/**
 * Kontrola hodin (D-d, docs/25 kap. 4.2) – čistá funkce, pořadí pravidel; první zásah rozhoduje.
 * Pravidlo `ROK_ZA_CASEM_FS` z docs/16 6.2 je vypuštěné [ODCHYLKA] (trvale blokovalo po sezónní pauze).
 * PLAYGROUND: pravidla 1–5 bez trezoru, bez pravidla 6.
 */
internal object KontrolaHodin {
    fun vyhodnot(ted: Long, v: VstupyHodin): VerdiktHodin {
        val rok = PragueTime.rok(ted)
        val stavy = if (v.prostredi == EetEnvironment.PRODUKCE) v.stavyTrezoru else emptyList()
        return pravidla(ted, rok, v, stavy) ?: VerdiktHodin.Ok(
            odlehleRoky = stavy.map { it.rok }.filter { it > rok }.toSet(),
            predMinimalnimDatem = ted < minimalniDatumTrzby(v.prostredi),
        )
    }

    @Suppress("CyclomaticComplexMethod") // tabulka pravidel kap. 4.2 v jednom `when` (pořadí je kontrakt)
    private fun pravidla(ted: Long, rok: Int, v: VstupyHodin, stavy: List<StavRady>): VerdiktHodin.Neverohodne? {
        fun ne(d: DuvodNeverohodnehoCasu, mez: Long, potvrdit: Boolean) = VerdiktHodin.Neverohodne(d, mez, potvrdit)
        val fs = maxOrNull(v.datPrijOvereny, if (v.prostredi == EetEnvironment.PRODUKCE) v.casFs else null)
        val r = potvrzenyRok(v, stavy, rok)
        return when {
            rok !in ROK_MIN..ROK_MAX -> ne(DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH, rok.toLong(), false)

            ted < v.minCasKodu -> ne(DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE, v.minCasKodu, false)

            v.posledniCasDb != null && ted < v.posledniCasDb - TOLERANCE_S ->
                ne(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, v.posledniCasDb - TOLERANCE_S, true)

            fs != null && ted < fs - TOLERANCE_S -> ne(DuvodNeverohodnehoCasu.PRED_CASEM_FS, fs - TOLERANCE_S, false)

            r != null && rok < r.rok -> ne(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, r.rok.toLong(), r.jenVlastni)

            v.prostredi == EetEnvironment.PRODUKCE && v.evidencePrazdna && !v.datumOvereno ->
                ne(DuvodNeverohodnehoCasu.OVERIT_DATUM, 0, true)

            else -> null
        }
    }

    /** Potvrzený rok R (kap. 4.3) a zda plyne jen z vlastních čísel (pak ho lze potvrdit). */
    private class PotvrzenyRok(val rok: Int, val jenVlastni: Boolean)

    private fun potvrzenyRok(v: VstupyHodin, stavy: List<StavRady>, rok: Int): PotvrzenyRok? {
        // rok odložených DB nad rok(teď) + 1 nepotvrzuje nic (oponent S1: vadná odložená DB nesmí blokovat natrvalo)
        val odlozene = v.rokOdlozenych?.takeIf { it <= rok + 1 }
        val zTrezoru = stavy.groupBy { it.rok }.filterValues { l -> l.map { it.z }.toSet().size >= 2 }.keys.maxOrNull()
        val ostatni = maxOrNull(odlozene?.toLong(), zTrezoru?.toLong())?.toInt()
        val r = maxOrNull(v.rokyVlastni?.toLong(), ostatni?.toLong())?.toInt() ?: return null
        return PotvrzenyRok(r, jenVlastni = v.rokyVlastni == r && (ostatni == null || ostatni < r))
    }

    private fun maxOrNull(a: Long?, b: Long?): Long? = if (a == null) {
        b
    } else if (b == null) {
        a
    } else {
        maxOf(a, b)
    }

    /** Minimální datum tržby prostředí (docs/02 1.1): PRODUKCE 1. 1. 2027, PG 1. 7. 2026 (0:00 Praha). */
    fun minimalniDatumTrzby(p: EetEnvironment): Long =
        if (p == EetEnvironment.PRODUKCE) MIN_DATUM_PRODUKCE_S else MIN_DATUM_PLAYGROUND_S

    /** Tolerance „před posledním záznamem“ a „před časem FS“ (5 min). */
    const val TOLERANCE_S = 300L
    const val ROK_MIN = 2026
    const val ROK_MAX = 2099

    /** [D] 1. 12. 2026 0:00 Praha; aktualizuje se při vydání (checklist docs/21), ne z času buildu. */
    const val MIN_CAS_KODU_S = 1_796_079_600L

    /** 1. 1. 2027 0:00 Praha (CET). */
    const val MIN_DATUM_PRODUKCE_S = 1_798_758_000L

    /** 1. 7. 2026 0:00 Praha (CEST). */
    const val MIN_DATUM_PLAYGROUND_S = 1_782_856_800L
}
