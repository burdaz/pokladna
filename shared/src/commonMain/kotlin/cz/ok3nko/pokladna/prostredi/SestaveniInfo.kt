package cz.ok3nko.pokladna.prostredi

/**
 * Příznak pro UI (diagnostika, ladicí nástroje); vzniká jen z ověřeného prostředí (docs/27),
 * v grafu Koinu je jen při [StavStartu.Povoleno]. Ladicí nástroje (diagnostika, playground mimo R22)
 * se v release do aplikace vůbec nezaregistrují.
 */
class SestaveniInfo(overene: OvereneProstredi) {
    val jeLadici: Boolean = overene.jeLadici
}
