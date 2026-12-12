package cz.ok3nko.pokladna

/**
 * Údaje o sestavení zjištěné za běhu z platformy (Android FLAG_DEBUGGABLE, iOS Platform.isDebugBinary).
 * Fail-closed: při nejistotě platí [jeLadici] = false (release).
 * Ladicí nástroje (diagnostika, playground mimo R22) se v release do aplikace vůbec nezaregistrují.
 */
data class SestaveniInfo(val jeLadici: Boolean)
