package cz.ok3nko.pokladna.core.prodej

/**
 * Názvy syntetické poslední položky (doplněk prodeje, docs/34 U10). Jedna konstanta pro validaci prodeje
 * (název zadaný obsluhou je vyhrazený) i pro účtenku (řádek bez množství a ceny za kus).
 */
object NazvyDoplnku {
    const val ZAOKROUHLENI = "Zaokrouhlení"
    const val SPROPITNE = "Spropitné"

    /** `true` pro vyhrazený název (po ořezu okrajů). */
    fun jeDoplnek(nazev: String): Boolean = nazev.trim().let { it == ZAOKROUHLENI || it == SPROPITNE }

    /**
     * Uložený výchozí popis zboží pro čtení z DB: vyhrazený název (starší verze, obnovená záloha) = `null`, jako by
     * nebyl vyplněný.
     */
    internal fun bezVyhrazeneho(popis: String?): String? = popis?.takeUnless(::jeDoplnek)
}
