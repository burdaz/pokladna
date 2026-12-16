package cz.ok3nko.pokladna.core

/**
 * Výsledek [PokladnaCore.opravTrezor] (docs/32 kap. 3.4): oprava vadného souboru stavu řady v trezoru.
 * Stav se z DB nedoplňuje (vrácená kopie DB by se legitimizovala); další prodej načte prázdný stav.
 */
sealed interface OpravaTrezoru {
    /** Vadný soubor byl odložen stranou (nesmazán); trezor je prázdný. */
    data object Ok : OpravaTrezoru

    /** Není co opravovat: jiné prostředí než PRODUKCE, soubor není vadný (znovu přečteno). */
    data object NeniCo : OpravaTrezoru

    /** Soubor je vadný, ale odložení selhalo; [kod] = kód nedostupnosti trezoru. */
    data class Selhalo(val kod: Int) : OpravaTrezoru
}
