package cz.ok3nko.pokladna.prodej

/**
 * TODO-F: nastavení prodeje do doby, než vznikne skutečné úložiště nastavení (další UI PR). Mění se jen vazba v Koinu.
 */
interface NastaveniProdeje {
    /** Výchozí popis položky pro prodej zadaný jen částkou (docs/06 kap. 5.3). */
    val vychoziPopis: String

    /**
     * Pomůcka „Přijato → Vrátit“ před potvrzením hotovosti (docs/33 kap. 10, rozhodnutí autora 15. 12. 2026).
     * Výchozí vypnutá: Hotově = jedno ťuknutí, tržba vznikne hned (EET potřebuje jen celkovou částku).
     */
    val pomuckaVraceni: Boolean get() = false
}

/** TODO-F: dočasná implementace (zboží, pomůcka vrácení vypnutá); přepínač přibude do Nastavení v dalším UI PR. */
class NastaveniProdejeDocasne : NastaveniProdeje {
    override val vychoziPopis: String = "Zboží"
}
