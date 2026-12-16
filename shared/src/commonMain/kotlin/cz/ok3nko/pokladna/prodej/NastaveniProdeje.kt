package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere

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

    /**
     * Měkký limit vratky bez dokladu (docs/36 kap. 4.2 bod 7, rozhodnutí autora 16. 12. 2026): nad ním dialog „Opravdu
     * vrátit X Kč bez dokladu?“. Limit je jen v UI (`core` ho nemá). TODO-F: nastavitelný řádek v Nastavení (celé Kč)
     * vyžaduje úložiště nastavení mimo `core` (`shared` žádné nemá, `core` nesmí) – do té doby konstanta 1 000 Kč.
     */
    val limitVratkyBezDokladu: Halere get() = Halere(100_000L)
}

/** TODO-F: dočasná implementace (pomůcka vrácení vypnutá); přepínač přibude do Nastavení v dalším UI PR. */
class NastaveniProdejeDocasne : NastaveniProdeje
