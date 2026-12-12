package cz.ok3nko.pokladna.core.db

/**
 * Platformní část testů DB (JVM, iOS simulátor, Android zařízení – S7). Cesty jsou řetězce
 * se separátorem `/`. Každý test pracuje ve vlastním čerstvém adresáři se souborovou DB (WAL).
 */
internal interface TestPlatforma {
    val nazev: String
    fun novyAdresar(): String
    fun tovarna(adresar: String): DriverFactory
    fun existuje(cesta: String): Boolean
    fun cti(cesta: String): ByteArray
    fun zapis(cesta: String, data: ByteArray)
    fun vypis(adresar: String): Set<String>
    fun smaz(adresar: String)
}

internal expect fun testovaciPlatforma(): TestPlatforma
