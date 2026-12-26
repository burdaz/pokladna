package cz.ok3nko.pokladna

/** Název a verze platformy pro diagnostiku. */
expect fun platformName(): String

/**
 * Stav ochrany souborů DB pro ladicí Diagnostiku (docs/52 kap. 5.2): `null` = řádek se nezobrazí (Android ochranu
 * souborů nepoužívá, iOS v tomto běhu ještě neověřil); `""` = v pořádku; jinak technické tokeny druhů a počtů.
 */
internal expect fun stavOchranySouboru(): String?

/** `true` na iPhonu: jen pro výběr znění textů, které se liší podle systému (např. Soubory × Stažené). */
internal expect fun jeIos(): Boolean

/**
 * Surové hodnoty, ze kterých iOS určuje stav práce na pozadí (`backgroundRefreshStatus`, `lowPowerModeEnabled`),
 * pro ladicí Diagnostiku (docs/52 kap. 4.3); `null` na Androidu (řádek se nezobrazí).
 */
internal expect fun stavPozadiProDiagnostiku(): String?
