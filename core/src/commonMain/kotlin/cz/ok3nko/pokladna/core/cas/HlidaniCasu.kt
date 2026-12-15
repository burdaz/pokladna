package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.TypUdalosti

// Rozhraní fronty s hlídáním času (docs/28 kap. 13, DOHODNUTÉ s PR 8 – docs/29 kap. 10.2, 2. kolo).
// Fronta volá hlídání času, nikdy naopak; core.cas neimportuje core.fronta ani eet.transport.

/**
 * Ověřený `Prijato` (POK, UUID, prostředí, `test`/`-ff`) z PRODUKCE i PLAYGROUNDU (`JEN_OVERENI` hlídání nevolá).
 * Časy v s od epochy, monotónní v ms (`Hodiny.monotonicMs` včetně hlubokého spánku).
 */
internal class PrijetiFs(
    val prostredi: EetEnvironment,
    val pokusId: Long,
    val trzbaId: Long,
    /** `dat_odesl` (reálné hodiny). */
    val datOdeslS: Long,
    val datPrijS: Long,
    /** PR 8: `dat_trzby > dat_prij + 120 s`. */
    val datTrzbyS: Long,
    /** `hodiny.ted()` až po `priprav` a `jeCerstva`, těsně před `odesli` (do odchylky se počítá toto). */
    val tedOdeslaniS: Long,
    val odeslaniMonoMs: Long,
    val tedOdpovediS: Long,
    val odpovedMonoMs: Long,
    /** Varování 4 zobrazí `StavCasu` (PR 8). */
    val varovaniKody: Set<Int>,
    /** = `prvni_zaslani` pokusu (R24/D7); `false` = duplicita, FS mohl vrátit původní `dat_prij`. */
    val fsNemohlVidet: Boolean,
    /** PR 6 vždy `null` (fáze 5 dodá ověření podpisu odpovědi). */
    val podpisOveren: Boolean?,
)

/** Hlídání času po přijetí (docs/28 kap. 13.2). */
internal interface HlidaniCasu {
    /** V transakci T5, jen čtení. */
    fun kontext(db: PokladnaDb): KontextCasu

    /** Čistá. */
    fun vyhodnot(p: PrijetiFs, k: KontextCasu): ZaverCasu

    /** Po commitu T5 v téže korutině (bez `launch`), `NonCancellable`; nikdy nehází. */
    suspend fun poZapisu(p: PrijetiFs, z: ZaverCasu)
}

/** Poslední potvrzení času obsluhou z allowlistu důvodů ([DOH-8]). */
internal class PotvrzeniCasu(val id: Long, val cas: Long)

/**
 * Vstup `vyhodnot` čtený v T5 (jen čtení). PR 8 (docs/29 kap. 9): [posledniAuditFsPasmo] = pásmo posledního auditu
 * `zdroj=FS` v DB, [pamet] = snímek paměti (kotva, pásmo, limity podle mono), [monoMs] = monotónní čas čtení,
 * [monoSpankuPocita] = příznak `Hodiny.monotonicVcetneSpanku` (bez něj se spánek nekontroluje, jinak by každé
 * uspání dalo falešné `mono=NESPOLEHLIVE`), [potvrzeniOdchylky] = poslední potvrzení 2a z DB (včetně spotřeby;
 * DB je autorita).
 */
internal class KontextCasu(
    val potvrzeni: PotvrzeniCasu?,
    val uzVyhodnoceno: Boolean,
    val posledniAuditFsPasmo: PasmoCasu? = null,
    val pamet: SnimekPameti = SnimekPameti(),
    val monoMs: Long = 0,
    val monoSpankuPocita: Boolean = false,
    val potvrzeniOdchylky: PotvrzeniOdchylky? = null,
)

/**
 * [odchylkaPokusuS] → `odchylka_casu_s` v T5 (jen platné měření prvního zaslání, jinak `null`).
 * [ulozitCasFs] → `ZapisCasuFs.poPrijeti` v [HlidaniCasu.poZapisu]. PR 8: [mereni], [pasmo], [monoNespolehlive],
 * [trzbaNapredS] jsou vnitřní výsledek pro aktualizaci paměti v `poZapisu`.
 */
internal class ZaverCasu(
    val udalosti: List<UdalostCasu>,
    val ulozitCasFs: Boolean,
    val odchylkaPokusuS: Long?,
    val mereni: Mereni? = null,
    val pasmo: PasmoCasu? = null,
    val monoNespolehlive: Boolean = false,
    val trzbaNapredS: Long? = null,
    /** Varování FS 4 a 5 z odpovědi se do `StavCasu` berou jen z ověřené odpovědi (PRODUKCE: podpis). */
    val varovaniPlatna: Boolean = true,
) {
    companion object {
        val PRAZDNY = ZaverCasu(emptyList(), ulozitCasFs = false, odchylkaPokusuS = null)
    }
}

/** Druh události času pro limity v paměti (docs/29 kap. 5.1); nemá vliv na zápis do DB. */
internal enum class DruhAuditu { FS_PASMO, ZAHOZENI, MONO, TRZBA, JINY }

/** Událost času (`ODCHYLKA_CASU`); [detail] jen čísla a výčty. Zapisuje ji v T5 `fronta/AuditFronty.kt` (Z17). */
internal class UdalostCasu(val typ: TypUdalosti, val detail: String, val druh: DruhAuditu = DruhAuditu.JINY)

/**
 * Zápis času FS po přijetí (docs/28 kap. 13.2, 13.4). Implementuje `rada/StavRadyTrezor.kt` (sestaví `PokladnaCore`;
 * `core.cas` typ `StavRadyTrezor` nezná – Z14c). Rychlé: paměť `max` + asynchronní zápis do trezoru.
 */
internal fun interface ZapisCasuFs {
    fun poPrijeti(datPrijS: Long, podpisOveren: Boolean?)
}
