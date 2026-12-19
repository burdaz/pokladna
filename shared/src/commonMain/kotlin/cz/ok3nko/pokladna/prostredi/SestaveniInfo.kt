package cz.ok3nko.pokladna.prostredi

/**
 * Příznaky pro UI (diagnostika, ladicí nástroje, testovací texty); vzniká jen z ověřeného prostředí (docs/27),
 * v grafu Koinu je jen při [StavStartu.Povoleno]. Ladicí nástroje (diagnostika, playground mimo R22)
 * se v release do aplikace vůbec nezaregistrují.
 */
class SestaveniInfo(overene: OvereneProstredi) {
    /** Vývoj (ladicí binárka): diagnostika, kontrola `.p12`, ladicí logy. Zkouška ve vydané aplikaci ne. */
    val jeLadici: Boolean = overene.jeLadici

    /** Zkušební proces vydané aplikace (docs/45). */
    val jeZkusebni: Boolean = overene.jeZkusebni

    /** Testovací chování UI (pruh, popisky tržeb): vývoj i zkouška, nikdy ostrý provoz. */
    val jeTest: Boolean = overene.jeTest
}
