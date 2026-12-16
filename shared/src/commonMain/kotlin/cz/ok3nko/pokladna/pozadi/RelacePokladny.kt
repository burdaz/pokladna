package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.Zalozeni
import kotlinx.coroutines.flow.StateFlow

/**
 * Jediný vstup UI k evidenci (docs/32 kap. 8a.1). Implementace: dočasná v `di/ModulyProstredi.kt`
 * (UI fáze 4, docs/33), později `RelaceDb` (PR 7d1). V Koinu jen v grafu Povoleno (docs/27).
 */
interface RelacePokladny {
    /** Stav DB aktivního prostředí buildu (jediná PovolenaDb s režimem PLNY). */
    val stav: StateFlow<StavRelace>

    /**
     * Prostředí jediné PLNY DB (PLAYGROUND/PRODUKCE), ne typ buildu; `null` = žádná PLNY DB (fail-closed: UI se
     * nechová jako PRODUKCE ani jako PG).
     */
    val prostredi: EetEnvironment? get() = null

    /** Onboarding PRODUKCE (fáze 4): jediné místo, kde UI smí zadat ZALOZIT. */
    suspend fun otevri(zalozeni: Zalozeni): OtevreniVysledek

    /**
     * Onboarding PRODUKCE po potvrzení odpovědnosti: založí a otevře DB (`ZALOZIT`). `true` = evidence běží; cokoli
     * jiného (včetně výjimky) je „Evidence neběží“, nikdy pokračování onboardingu. Testovací náhrady přepisují
     * (`OtevreniVysledek.Ok` nejde bez `PokladnaCore` vyrobit).
     */
    suspend fun zalozEvidenci(): Boolean = otevri(Zalozeni.ZALOZIT) is OtevreniVysledek.Ok

    /**
     * Tlačítko „Znovu otevřít“ na kartě „Evidence neběží“ (REQ 11) – bez restartu aplikace. Znovu otevře DB jako při
     * startu: PLAYGROUND zakládá (`ZALOZIT`), PRODUKCE ne (`NEZAKLADAT`); otevřená DB → existující `Ok`.
     * Výchozí implementace jen pro testovací náhrady.
     */
    suspend fun znovuOtevrit(): OtevreniVysledek = otevri(Zalozeni.NEZAKLADAT)
}

/** Stav relace s DB aktivního prostředí (docs/32 kap. 8a.1). */
sealed interface StavRelace {
    /** Před prvním ON_START (otevření se ještě nezkusilo). */
    data object Neotevreno : StavRelace

    /**
     * PRODUKCE: otevření s `NEZAKLADAT` vrátilo `Chybi` (DB ještě neexistuje) → Start vede do onboardingu, který DB
     * založí až po potvrzení odpovědnosti (`otevri(ZALOZIT)`, docs/36 kap. 2.5).
     */
    data class ZadnaDb(val odlozene: Boolean = false) : StavRelace

    data object Otevira : StavRelace

    /**
     * Vše další čte UI přímo z [core]. [novaVyvojovaDb] = PLAYGROUND: předchozí DB byla odložena (vývojová verze
     * schématu, neshoda otisku 7b) a založena nová – UI ukáže „vývojová verze schématu – založena nová DB“.
     */
    class Otevreno(val core: PokladnaCore, val novaVyvojovaDb: Boolean = false) : StavRelace

    /** Evidence neběží: SchemaNeodpovida, ChybaIo, Poskozena, NesouladProstredi, NeocekavanaChyba… */
    class Chyba(val vysledek: OtevreniVysledek) : StavRelace
}
