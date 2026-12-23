package cz.ok3nko.pokladna.core.uctenka

/**
 * Převod textu na ASCII pro rychlý tisk bez diakritiky (docs/47 kap. 1, Q10): mapování povolených znaků je v
 * [ZnakyUctenky.ascii] (čeština, slovenština, sousední jazyky, pomlčky, `…`, `€`, typografické uvozovky), k tomu `×`
 * a několik dalších znaků pevných textů. Spojovací diakritika (U+0300–036F) se zahodí, takže projde i rozložený (NFD)
 * vstup. Ostatní kódové body mimo 0x20–0x7E dávají jedno `?`. Výstup jsou jen znaky 0x20–0x7E a LF (po
 * [pevneMezery]), tiskárna tak nepotřebuje žádnou kódovou stránku.
 */
object BezDiakritiky {
    private const val PRVNI_ASCII = 0x20
    private const val POSLEDNI_ASCII = 0x7E
    private const val PRVNI_SPOJOVACI = 0x300
    private const val POSLEDNI_SPOJOVACI = 0x36F

    /** Pevné mezery: v rozvržení se nelámou, na ASCII mezeru se mění až po něm ([pevneMezery]). */
    private val PEVNE_MEZERY = setOf('\u00A0', '\u202F', '\u2009')

    /**
     * Znaky mimo [ZnakyUctenky] (do vlastního textu je uživatel nezadá), které ale obsahují pevné texty účtenky nebo
     * názvy zboží. Vše ostatní mapuje [ZnakyUctenky.ascii] (docs/51 kap. 6.3).
     */
    private val DOPLNKY: Map<Char, String> = buildMap {
        put('×', "x")
        for (c in "‐‑−") put(c, "-")
        for (c in "‟«»") put(c, "\"")
        for (c in "‛‹›") put(c, "'")
    }

    /** Text na ASCII; pevné mezery a konce řádků (`\n`, `\r\n`, `\r`) zůstanou pro rozvržení, tabulátor = mezera. */
    fun preved(text: String): String = buildString(text.length) {
        val t = text.replace("\r\n", "\n").replace('\r', '\n')
        for (bod in kodoveBody(t)) {
            val c = bod.first()
            when {
                bod.length > 1 -> append('?')
                c == '\n' || c in PEVNE_MEZERY -> append(c)
                c == '\t' -> append(' ')
                c.code in PRVNI_ASCII..POSLEDNI_ASCII -> append(c)
                c.code in PRVNI_SPOJOVACI..POSLEDNI_SPOJOVACI -> Unit
                else -> append(DOPLNKY[c] ?: ZnakyUctenky.ascii(c.code))
            }
        }
    }

    /** Pevné mezery → obyčejná mezera (po rozvržení). */
    fun pevneMezery(text: String): String = text.map { if (it in PEVNE_MEZERY) ' ' else it }.joinToString("")

    /** Kopie účtenky se všemi texty převedenými přes [preved]. */
    internal fun preved(u: Uctenka): Uctenka = Uctenka(u.radky.map(::radek))

    private fun radek(r: Radek): Radek = when (r) {
        is Radek.Nadpis -> Radek.Nadpis(preved(r.text))
        is Radek.Text -> Radek.Text(preved(r.text), r.zarovnani, r.tucne, r.velikost)
        is Radek.Hodnota -> Radek.Hodnota(preved(r.popis), preved(r.hodnota), r.tucne)
        is Radek.Polozka -> Radek.Polozka(preved(r.nazev), r.detail?.let(::preved), preved(r.castka))
        is Radek.Kod -> Radek.Kod(preved(r.popis), preved(r.kod))
        is Radek.Upozorneni -> Radek.Upozorneni(preved(r.text))
        Radek.Oddelovac -> r
        is Radek.Obrazek -> r
    }
}
