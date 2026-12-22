package cz.ok3nko.pokladna.core.uctenka

/**
 * Převod textu na ASCII pro rychlý tisk bez diakritiky (docs/47 kap. 1, Q10): čeština a slovenština,
 * `×`, `·`, pomlčky, `…` a typografické uvozovky. Spojovací diakritika (U+0300–036F) se zahodí, takže projde
 * i rozložený (NFD) vstup. Ostatní kódové body mimo 0x20–0x7E dávají jedno `?`.
 * Tiskárna tak nepotřebuje žádnou kódovou stránku.
 */
object BezDiakritiky {
    private const val PRVNI_ASCII = 0x20
    private const val POSLEDNI_ASCII = 0x7E
    private const val PRVNI_SPOJOVACI = 0x300
    private const val POSLEDNI_SPOJOVACI = 0x36F

    /** Pevné mezery: v rozvržení se nelámou, na ASCII mezeru se mění až po něm ([pevneMezery]). */
    private val PEVNE_MEZERY = setOf('\u00A0', '\u202F', '\u2009')

    private val NAHRADY: Map<Char, String> = buildMap {
        val z = "áäčďéěíĺľňóôŕřšťúůýžÁÄČĎÉĚÍĹĽŇÓÔŔŘŠŤÚŮÝŽ"
        val na = "aacdeeillnoorrstuuyzAACDEEILLNOORRSTUUYZ"
        for (i in z.indices) put(z[i], na[i].toString())
        // sousední jazyky (jména a názvy zboží)
        val cizi = "àâãåæçèêëìîïñòõöøùûüőűąćęłńśźżÀÂÃÅÆÇÈÊËÌÎÏÑÒÕÖØÙÛÜŐŰĄĆĘŁŃŚŹŻ"
        val naCizi = "aaaaaceeeiiinoooouuuouacelnszzAAAAACEEEIIINOOOOUUUOUACELNSZZ"
        for (i in cizi.indices) put(cizi[i], naCizi[i].toString())
        put('ß', "ss")
        put('×', "x")
        for (c in "·‐‑–—−") put(c, "-")
        put('…', "...")
        for (c in "„“”‟«»") put(c, "\"")
        for (c in "‚‘’‛‹›") put(c, "'")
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
                else -> append(NAHRADY[c] ?: "?")
            }
        }
    }

    /** Pevné mezery → obyčejná mezera (po rozvržení). */
    fun pevneMezery(text: String): String = text.map { if (it in PEVNE_MEZERY) ' ' else it }.joinToString("")

    /** Kopie účtenky se všemi texty převedenými přes [preved]. */
    internal fun preved(u: Uctenka): Uctenka = Uctenka(u.radky.map(::radek))

    private fun radek(r: Radek): Radek = when (r) {
        is Radek.Nadpis -> Radek.Nadpis(preved(r.text))
        is Radek.Text -> Radek.Text(preved(r.text), r.zarovnani, r.tucne)
        is Radek.Hodnota -> Radek.Hodnota(preved(r.popis), preved(r.hodnota), r.tucne)
        is Radek.Polozka -> Radek.Polozka(preved(r.nazev), r.detail?.let(::preved), preved(r.castka))
        is Radek.Kod -> Radek.Kod(preved(r.popis), preved(r.kod))
        is Radek.Upozorneni -> Radek.Upozorneni(preved(r.text))
        Radek.Oddelovac -> r
    }
}
