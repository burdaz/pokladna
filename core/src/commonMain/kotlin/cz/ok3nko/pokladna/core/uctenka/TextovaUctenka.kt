package cz.ok3nko.pokladna.core.uctenka

/** Textový výstup účtenky pro tiskárnu s pevnou šířkou (32 nebo 48 znaků) a pro snímkové testy (docs/34 kap. 7). */
object TextovaUctenka {
    /** Šířka = počet kódových bodů. */
    private val meridlo = MeridloTextu { text, _ -> kodoveBody(text).size.toFloat() }

    fun vykresli(u: Uctenka, znaku: Int): String {
        require(znaku > 0) { "Šířka musí být kladná" }
        return Rozvrzeni.rozvrhni(u, znaku.toFloat(), meridlo).mapNotNull { radek(it, znaku) }.joinToString("\n")
    }

    /**
     * Totéž jen v ASCII 0x20–0x7E a `\n` (rychlý tisk bez diakritiky, docs/47 Q10): texty se převedou před rozvržením
     * (`…` se tak počítá jako tři znaky), pevné mezery se nahradí až po něm.
     */
    fun vykresliAscii(u: Uctenka, znaku: Int): String =
        BezDiakritiky.pevneMezery(vykresli(BezDiakritiky.preved(u), znaku))

    /** Logo se v textu nevypisuje (docs/51 Q5 A: rychlý tisk je bez loga); řádek `null` se vynechá. */
    private fun radek(r: RadekVystupu, znaku: Int): String? = when (r) {
        is RadekVystupu.Obrazek -> null

        is RadekVystupu.Cara -> (if (r.dvojita) "=" else "-").repeat(znaku)

        is RadekVystupu.Dvojice -> {
            val mezera = (znaku - delka(r.vlevo) - delka(r.vpravo)).coerceAtLeast(1)
            r.vlevo + " ".repeat(mezera) + r.vpravo
        }

        is RadekVystupu.Text -> {
            val volno = (znaku - delka(r.text)).coerceAtLeast(0)
            val odsazeni = when (r.zarovnani) {
                Zarovnani.VLEVO -> 0
                Zarovnani.STRED -> volno / 2
                Zarovnani.VPRAVO -> volno
            }
            " ".repeat(odsazeni) + r.text
        }
    }

    private fun delka(s: String) = kodoveBody(s).size
}
