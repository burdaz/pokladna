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

/** PR 8 rozšíří (poslední `ODCHYLKA_CASU` `zdroj=FS`). */
internal class KontextCasu(val potvrzeni: PotvrzeniCasu?, val uzVyhodnoceno: Boolean)

/**
 * [odchylkaPokusuS] → `odchylka_casu_s` v T5 (PR 6 vždy `null`); PR 8 rozšíří (interní měření).
 * [ulozitCasFs] → `ZapisCasuFs.poPrijeti` v [HlidaniCasu.poZapisu].
 */
internal class ZaverCasu(val udalosti: List<UdalostCasu>, val ulozitCasFs: Boolean, val odchylkaPokusuS: Long?) {
    companion object {
        val PRAZDNY = ZaverCasu(emptyList(), ulozitCasFs = false, odchylkaPokusuS = null)
    }
}

/** Událost času (`ODCHYLKA_CASU`); [detail] jen čísla a výčty. Zapisuje ji v T5 `fronta/AuditFronty.kt` (Z17). */
internal class UdalostCasu(val typ: TypUdalosti, val detail: String)

/**
 * Zápis času FS po přijetí (docs/28 kap. 13.2, 13.4). Implementuje `rada/StavRadyTrezor.kt` (sestaví `PokladnaCore`;
 * `core.cas` typ `StavRadyTrezor` nezná – Z14c). Rychlé: paměť `max` + asynchronní zápis do trezoru.
 */
internal fun interface ZapisCasuFs {
    fun poPrijeti(datPrijS: Long, podpisOveren: Boolean?)
}
