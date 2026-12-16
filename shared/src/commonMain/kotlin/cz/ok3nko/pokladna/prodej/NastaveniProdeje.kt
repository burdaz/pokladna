package cz.ok3nko.pokladna.prodej

/**
 * TODO-F: nastavení prodeje do doby, než vznikne skutečné úložiště nastavení (další UI PR). Mění se jen vazba v Koinu.
 * Výchozí popis zboží už tu není: jediným zdrojem je `prodejce.vychozi_popis` (docs/36 REQ 15, [ProdejViewModel]).
 */
interface NastaveniProdeje {
    /**
     * Pomůcka „Přijato → Vrátit“ před potvrzením hotovosti (docs/33 kap. 10, rozhodnutí autora 15. 12. 2026).
     * Výchozí vypnutá: Hotově = jedno ťuknutí, tržba vznikne hned (EET potřebuje jen celkovou částku).
     */
    val pomuckaVraceni: Boolean get() = false
}

/** TODO-F: dočasná implementace (pomůcka vrácení vypnutá); přepínač přibude do Nastavení v dalším UI PR. */
class NastaveniProdejeDocasne : NastaveniProdeje
