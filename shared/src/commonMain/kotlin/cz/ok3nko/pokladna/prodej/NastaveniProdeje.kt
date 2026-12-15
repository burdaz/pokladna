package cz.ok3nko.pokladna.prodej

/**
 * TODO-F: výchozí popis položky pro prodej zadaný jen částkou (docs/06 kap. 5.3); nahradí nastavení pokladny.
 * Mění se jen vazba v Koinu.
 */
interface NastaveniProdeje {
    val vychoziPopis: String
}

/** TODO-F: dočasná implementace (zboží). */
class NastaveniProdejeDocasne : NastaveniProdeje {
    override val vychoziPopis: String = "Zboží"
}
