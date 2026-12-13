package cz.ok3nko.pokladna.core

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb

/** Otevřená DB jednoho prostředí (docs/22 kap. 2.1); kostra, orchestraci otevření doplní další krok. */
class PokladnaCore internal constructor(
    val prostredi: EetEnvironment,
    val rezim: RezimDb,
)
