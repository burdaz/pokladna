package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.math.abs

// Čisté a totální funkce hlídání času (docs/29 kap. 1–3): měření odchylky, kotva, pásma. Žádné I/O, žádné
// hodiny, žádné výjimky – i pro libovolné hodnoty polí (property test `VypocetTotalniTest`).

/** Důvod zahození měření (docs/29 kap. 1.2). */
internal enum class DuvodZahozeni { OPAKOVANI, PODPIS, ROZSAH, MONO_ZPET, TRVANI, SKOK_BEHEM_POZADAVKU, PROSTREDI }

/**
 * Kotva = poslední platné měření: čas FS ([casFsMs], střed sekundy `dat_prij`) v okamžiku monotónních hodin
 * [monoMs]; [nejistotaMs] měření. [pokusId] a [trzbaId] nesou původ (O-C8: kotva z tržby tohoto běhu).
 */
internal class Kotva(val casFsMs: Long, val monoMs: Long, val nejistotaMs: Long, val pokusId: Long, val trzbaId: Long)

/** Výsledek měření jednoho přijetí (docs/29 kap. 1). */
internal sealed interface Mereni {
    /** [odchylkaMs] = čas zařízení − čas FS (> 0 = hodiny napřed), [nejistotaMs] ≥ 1 000. */
    class Platne(val odchylkaMs: Long, val nejistotaMs: Long, val kotva: Kotva) : Mereni

    class Zahozene(val duvod: DuvodZahozeni) : Mereni
}

/** Odhad rozdílu hodin zařízení a FS z kotvy v daný okamžik (docs/29 kap. 2.2); [zivy] je vždy `true`. */
internal data class OdhadFs(
    val odchylkaMs: Long,
    val nejistotaMs: Long,
    val zivy: Boolean,
    val kotvaPokusId: Long,
    /** O-C8: `kotva.trzbaId > maxTrzbaIdPriStartu` (ne obnovená kopie, H9). */
    val kotvaZTohotoBehu: Boolean,
    /** Pásmo s hysterezí (doplní `HlidaniCasuZaklad`); `NEOVERENO` = dopočte `KontrolaHodin` bez hystereze. */
    val pasmo: PasmoCasu = PasmoCasu.NEOVERENO,
)

/** Potvrzení odchylky obsluhou (2a, docs/29 kap. 4.2): [id] = `udalost.id` auditu, [tS] = `ted` potvrzení. */
internal data class PotvrzeniOdchylky(val id: Long, val tS: Long, val odchylkaMs: Long, val spotrebovano: Boolean)

@Suppress("TooManyFunctions") // čisté pomocné funkce výpočtu času na jednom místě (kap. 9.1)
internal object VypocetCasu {
    /** Pásmo `VAROVANI` od dolní meze (`06` kap. 11). */
    const val MEZ_VAROVANI_MS = 120_000L

    /** Návrat z `VAROVANI`/`KRITICKE` do `OK` (hystereze). */
    const val NAVRAT_VAROVANI_MS = 90_000L

    /** O-C2: mez blokace (2a) a pásma `KRITICKE`. */
    const val MEZ_BLOKACE_MS = 600_000L

    /** Mez ověřeného času FS (`casFs`, pravidlo 4; dohoda s PR 6). */
    const val MEZ_OVERENI_MS = 300_000L

    /** Mezní doba prvního pokusu ≤ 20 s + rezerva 2 s. */
    const val MAX_TRVANI_MS = 22_000L

    /** Skok reálných hodin nebo spánek během požadavku. */
    const val MAX_SKOK_BEHEM_POZADAVKU_MS = 2_000L

    const val MAX_STARI_KOTVY_MS = 86_400_000L

    /** Nejvyšší nejistota měření: `MAX_TRVANI_MS/2 + 1 s`. */
    const val MAX_NEJISTOTA_MS = MAX_TRVANI_MS / 2 + 1_000L

    /** Mez `odchylka_casu_s` pro ověřený čas FS v labelu `datPrijOvereny` (kap. 1.4; −500 ms za zaokrouhlení). */
    const val MEZ_DB_S = (MEZ_OVERENI_MS - MAX_NEJISTOTA_MS - 500L) / 1_000L

    /** Platnost potvrzení 2a (`ted − t_P`). */
    const val PLATNOST_POTVRZENI_S = 86_400L

    /** Tolerance potvrzené odchylky (±120 s + nejistota). */
    const val TOLERANCE_POTVRZENI_MS = 120_000L

    /** Rozsah časů [1. 1. 2020, 1. 1. 2100) v s od epochy. */
    const val ROZSAH_OD_S = 1_577_836_800L
    const val ROZSAH_DO_S = 4_102_444_800L

    /** Horní mez monotónních ms (chrání před přetečením při sčítání). */
    const val MAX_MONO_MS = 1_000_000_000_000_000L

    private const val MS = 1_000L
    private const val POL_SEKUNDY_MS = 500L
    private const val DRIFT_DELITEL = 10_000L
    private const val REZERVA_FS_UZLU_MS = 5_000L

    /** Dělení dvěma polovinou od nuly (`b > 0`). */
    fun divZ(a: Long, b: Long): Long {
        val pul = b / 2
        return if (a >= 0) (a + pul) / b else -((-a + pul) / b)
    }

    private fun vRozsahuS(s: Long) = s >= ROZSAH_OD_S && s < ROZSAH_DO_S

    private fun monoOk(m: Long) = m in 0..MAX_MONO_MS

    /** Měření z přijetí (kap. 1.1, 1.2); totální: nikdy výjimka ani přetečení. */
    @Suppress("ReturnCount") // tabulka důvodů zahození kap. 1.2 v pořadí
    fun zmer(p: PrijetiFs, prostrediInstance: EetEnvironment): Mereni {
        if (p.prostredi != prostrediInstance) return Mereni.Zahozene(DuvodZahozeni.PROSTREDI)
        if (!p.fsNemohlVidet) return Mereni.Zahozene(DuvodZahozeni.OPAKOVANI)
        if (p.prostredi == EetEnvironment.PRODUKCE && p.podpisOveren != true) {
            return Mereni.Zahozene(DuvodZahozeni.PODPIS)
        }
        val rozsahOk = vRozsahuS(p.tedOdeslaniS) && vRozsahuS(p.tedOdpovediS) && vRozsahuS(p.datPrijS) &&
            monoOk(p.odeslaniMonoMs) && monoOk(p.odpovedMonoMs)
        if (!rozsahOk) return Mereni.Zahozene(DuvodZahozeni.ROZSAH)
        val trvaniMs = p.odpovedMonoMs - p.odeslaniMonoMs
        if (trvaniMs < 0) return Mereni.Zahozene(DuvodZahozeni.MONO_ZPET)
        if (trvaniMs > MAX_TRVANI_MS) return Mereni.Zahozene(DuvodZahozeni.TRVANI)
        val realne = (p.tedOdpovediS - p.tedOdeslaniS) * MS
        if (abs(realne - trvaniMs) > MAX_SKOK_BEHEM_POZADAVKU_MS) {
            return Mereni.Zahozene(DuvodZahozeni.SKOK_BEHEM_POZADAVKU)
        }
        val polovina = divZ(trvaniMs, 2)
        val odchylkaMs = (p.tedOdeslaniS - p.datPrijS) * MS + polovina
        val nejistotaMs = polovina + MS
        val casFsMs = p.datPrijS * MS + POL_SEKUNDY_MS
        val kotva = Kotva(casFsMs, p.odeslaniMonoMs + polovina, nejistotaMs, p.pokusId, p.trzbaId)
        return Mereni.Platne(odchylkaMs, nejistotaMs, kotva)
    }

    /** Kotva je v rozsahu, ve kterém jsou výpočty bez přetečení. */
    private fun kotvaOk(k: Kotva) = monoOk(k.monoMs) && k.nejistotaMs in 0..MAX_NEJISTOTA_MS &&
        k.casFsMs >= ROZSAH_OD_S * MS && k.casFsMs < ROZSAH_DO_S * MS

    /**
     * Odhad rozdílu hodin z kotvy (kap. 2.2); `null` = nelze (mimo příznak spánku, mono zpět, kotva starší 24 h,
     * hodnoty mimo rozsah). Kotvu nikdy nemaže.
     */
    fun odhad(k: Kotva, tedS: Long, monoMs: Long, zivy: Boolean, maxTrzbaIdPriStartu: Long): OdhadFs? {
        val vRozsahu = kotvaOk(k) && monoOk(monoMs) && vRozsahuS(tedS)
        val stariMs = monoMs - k.monoMs
        if (!zivy || !vRozsahu || stariMs !in 0..MAX_STARI_KOTVY_MS) return null
        val odchylkaMs = tedS * MS + POL_SEKUNDY_MS - (k.casFsMs + stariMs)
        val nejistotaMs = k.nejistotaMs + POL_SEKUNDY_MS + divZ(stariMs, DRIFT_DELITEL)
        return OdhadFs(odchylkaMs, nejistotaMs, true, k.pokusId, k.trzbaId > maxTrzbaIdPriStartu)
    }

    /** Dolní mez odchylky `max(0, |o| − n)` v ms. */
    fun dolniMez(odchylkaMs: Long, nejistotaMs: Long): Long = maxOf(0L, abs(odchylkaMs) - nejistotaMs)

    /** Pásmo podle tabulky přechodů kap. 3.1 (jeden stav hystereze). */
    fun pasmo(odchylkaMs: Long, nejistotaMs: Long, predchozi: PasmoCasu): PasmoCasu {
        val m = dolniMez(odchylkaMs, nejistotaMs)
        val navrat = predchozi == PasmoCasu.VAROVANI || predchozi == PasmoCasu.KRITICKE
        val mezOk = if (navrat) NAVRAT_VAROVANI_MS else MEZ_VAROVANI_MS
        return when {
            m > MEZ_BLOKACE_MS -> PasmoCasu.KRITICKE
            m > mezOk -> PasmoCasu.VAROVANI
            else -> PasmoCasu.OK
        }
    }

    /** Ověřený čas FS: `|o| + n ≤ 300 s` (jedna definice pro `casFs` i pravidlo 4, kap. 1.4). */
    fun jisteDo300(odchylkaMs: Long, nejistotaMs: Long): Boolean = abs(odchylkaMs) + nejistotaMs <= MEZ_OVERENI_MS

    /** Jistá odchylka nad mezí blokace: `|o| − n > 600 s` (2a, `KRITICKE`). */
    fun jisteNad600(odchylkaMs: Long, nejistotaMs: Long): Boolean = abs(odchylkaMs) - nejistotaMs > MEZ_BLOKACE_MS

    /**
     * Kontrola spánku za běhu (kap. 2.3): `null` = soulad (nebo nelze posoudit), jinak rozdíl predikce kotvy a nového
     * měření v ms. `ted` v rozdílu není, takže změna hodin obsluhou kontrolu neovlivní.
     */
    fun nesouladSpanku(stara: Kotva, nova: Kotva): Long? {
        val dMono = nova.monoMs - stara.monoMs
        if (!(kotvaOk(stara) && kotvaOk(nova) && dMono in 0..MAX_STARI_KOTVY_MS)) return null
        val rozdil = abs(nova.casFsMs - (stara.casFsMs + dMono))
        val limit = stara.nejistotaMs + nova.nejistotaMs + divZ(dMono, DRIFT_DELITEL) + REZERVA_FS_UZLU_MS
        return rozdil.takeIf { it > limit }
    }

    /**
     * Potvrzená odchylka 2a (kap. 4.2, body 1–3): `t_P ≤ ted ≤ t_P + 24 h`, `|o_teď − o_P| ≤ 120 s + n`
     * a není spotřebovaná.
     */
    fun potvrzena(p: PotvrzeniOdchylky?, tedS: Long, odhad: OdhadFs?): Boolean {
        if (p == null || odhad == null || p.spotrebovano) return false
        val vCase = vRozsahuS(p.tS) && vRozsahuS(tedS) && tedS - p.tS in 0..PLATNOST_POTVRZENI_S
        val mez = -MAX_MONO_MS..MAX_MONO_MS
        val vMezich = p.odchylkaMs in mez && odhad.odchylkaMs in mez
        return vCase && vMezich && abs(odhad.odchylkaMs - p.odchylkaMs) <= TOLERANCE_POTVRZENI_MS + odhad.nejistotaMs
    }
}
