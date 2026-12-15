package cz.ok3nko.pokladna.pozadi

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

    /** Onboarding PRODUKCE (fáze 4): jediné místo, kde UI smí zadat ZALOZIT. */
    suspend fun otevri(zalozeni: Zalozeni): OtevreniVysledek
}

/** Stav relace s DB aktivního prostředí (docs/32 kap. 8a.1). */
sealed interface StavRelace {
    /** Před prvním ON_START, PRODUKCE před onboardingem (Chybi). */
    data object Neotevreno : StavRelace

    data object Otevira : StavRelace

    /** Vše další čte UI přímo z [core]. */
    class Otevreno(val core: PokladnaCore) : StavRelace

    /** Evidence neběží: SchemaNeodpovida, ChybaIo, Poskozena, NesouladProstredi, NeocekavanaChyba… */
    class Chyba(val vysledek: OtevreniVysledek) : StavRelace
}
