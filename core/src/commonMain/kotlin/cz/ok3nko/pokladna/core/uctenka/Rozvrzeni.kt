package cz.ok3nko.pokladna.core.uctenka

/**
 * Styl řádku (písmo se vybírá v rendereru). `MALY*` = velikost S, `NORMAL`/`TUCNY` = M, `VELKY` a `NADPIS` = L
 * (`NADPIS` = velký tučný, i nadpis účtenky).
 */
enum class StylRadku { MALY, MALY_TUCNY, NORMAL, TUCNY, VELKY, NADPIS }

/** Měřidlo šířky textu: PDF měří písmem platformy, text 32/48 znaků počtem kódových bodů. */
fun interface MeridloTextu {
    fun sirka(text: String, styl: StylRadku): Float
}

/** Řádek rozvržení: hotový k vykreslení, nezalamuje se dál. */
sealed interface RadekVystupu {
    class Text(val text: String, val styl: StylRadku, val zarovnani: Zarovnani) : RadekVystupu {
        override fun toString() = "RadekVystupu.Text"
    }

    /** [vlevo] zarovnané vlevo, [vpravo] vpravo na témže řádku. */
    class Dvojice(val vlevo: String, val vpravo: String, val styl: StylRadku) : RadekVystupu {
        override fun toString() = "RadekVystupu.Dvojice"
    }

    /** Vodorovná čára; [dvojita] = rámeček upozornění. */
    class Cara(val dvojita: Boolean) : RadekVystupu {
        override fun toString() = "RadekVystupu.Cara"
    }

    /** Logo na střed; výšku v jednotkách výstupu určí kreslič (`meritkoObrazku`), rozvržení ji nezná. */
    class Obrazek(val logo: LogoUctenky) : RadekVystupu {
        override fun toString() = "RadekVystupu.Obrazek"
    }
}

/**
 * Rozvržení účtenky do šířky (docs/34 kap. 7): zalamování po slovech, slovo delší než řádek se zalomí na hranici
 * kódových bodů (nikdy uprostřed náhradního páru), kódy jen za `-`. Společné pro PDF, text a budoucí rastr.
 */
object Rozvrzeni {
    private const val GAP = "   "

    fun rozvrhni(u: Uctenka, sirka: Float, meridlo: MeridloTextu): List<RadekVystupu> {
        val v = Vystup(sirka, meridlo)
        for (radek in u.radky) v.pridej(radek)
        return v.radky
    }

    @Suppress("TooManyFunctions") // jedno místo zalamování a skládání řádků; dělení by rozhodilo sdílený stav
    private class Vystup(val sirka: Float, val m: MeridloTextu) {
        val radky = mutableListOf<RadekVystupu>()

        fun pridej(r: Radek) {
            when (r) {
                is Radek.Nadpis -> text(zalam(r.text, StylRadku.NADPIS), StylRadku.NADPIS, Zarovnani.STRED)

                is Radek.Text -> {
                    val s = styl(r.velikost, r.tucne)
                    text(zalamSPrazdnymi(r.text, s), s, r.zarovnani)
                }

                is Radek.Hodnota -> dvojice(zalam(r.popis, styl(r.tucne)), r.hodnota, styl(r.tucne))

                is Radek.Polozka -> polozka(r)

                is Radek.Kod -> {
                    text(zalam(r.popis, StylRadku.NORMAL), StylRadku.NORMAL, Zarovnani.STRED)
                    text(zalamKod(r.kod), StylRadku.TUCNY, Zarovnani.STRED)
                }

                is Radek.Upozorneni -> {
                    radky += RadekVystupu.Cara(dvojita = true)
                    text(zalam(r.text, StylRadku.TUCNY), StylRadku.TUCNY, Zarovnani.STRED)
                    radky += RadekVystupu.Cara(dvojita = true)
                }

                Radek.Oddelovac -> radky += RadekVystupu.Cara(dvojita = false)

                is Radek.Obrazek -> radky += RadekVystupu.Obrazek(r.logo)
            }
        }

        fun styl(tucne: Boolean) = if (tucne) StylRadku.TUCNY else StylRadku.NORMAL

        fun styl(velikost: VelikostTextu, tucne: Boolean) = when (velikost) {
            VelikostTextu.S -> if (tucne) StylRadku.MALY_TUCNY else StylRadku.MALY
            VelikostTextu.M -> if (tucne) StylRadku.TUCNY else StylRadku.NORMAL
            VelikostTextu.L -> if (tucne) StylRadku.NADPIS else StylRadku.VELKY
        }

        /**
         * Pravá část = `detail   částka`. Nevejde-li se do šířky, jdou detail a částka na samostatné řádky zarovnané
         * vpravo; co se nevejde ani samo, se zalomí natvrdo.
         */
        fun polozka(p: Radek.Polozka) {
            val levy = zalam(p.nazev, StylRadku.NORMAL)
            val pravy = if (p.detail == null) p.castka else "${p.detail}$GAP${p.castka}"
            if (p.detail == null || sirka(pravy, StylRadku.NORMAL) <= sirka) {
                dvojice(levy, pravy, StylRadku.NORMAL)
            } else {
                text(levy, StylRadku.NORMAL, Zarovnani.VLEVO)
                vpravo(p.detail, StylRadku.NORMAL)
                vpravo(p.castka, StylRadku.NORMAL)
            }
        }

        fun text(radkyTextu: List<String>, styl: StylRadku, z: Zarovnani) {
            radkyTextu.forEach { radky += RadekVystupu.Text(it, styl, z) }
        }

        /** Řádky zarovnané vpravo; text delší než řádek se zalomí natvrdo. */
        fun vpravo(s: String, styl: StylRadku) {
            val kusy = if (sirka(s, styl) <= sirka) listOf(s) else lam(s, styl)
            text(kusy, styl, Zarovnani.VPRAVO)
        }

        /** Levý text (zalomený) a pravá hodnota: na posledním řádku, vejdou-li se, jinak na dalším vpravo. */
        fun dvojice(levy: List<String>, pravy: String, styl: StylRadku) {
            if (sirka(pravy, styl) > sirka) {
                text(levy, styl, Zarovnani.VLEVO)
                vpravo(pravy, styl)
                return
            }
            val posledni = levy.lastOrNull().orEmpty()
            val vejdou = m.sirka(posledni, styl) + m.sirka(" ", styl) + m.sirka(pravy, styl) <= sirka
            if (levy.isEmpty() || !vejdou) {
                text(levy, styl, Zarovnani.VLEVO)
                radky += RadekVystupu.Text(pravy, styl, Zarovnani.VPRAVO)
            } else {
                text(levy.dropLast(1), styl, Zarovnani.VLEVO)
                radky += RadekVystupu.Dvojice(posledni, pravy, styl)
            }
        }

        fun sirka(s: String, styl: StylRadku) = m.sirka(s, styl)

        /** Zalomení po slovech; `\n` (i `\r\n`, `\r`) je konec odstavce, další odstavec začíná na novém řádku. */
        fun zalam(text: String, styl: StylRadku): List<String> =
            text.replace("\r\n", "\n").replace('\r', '\n').split('\n').flatMap { zalamOdstavec(it, styl) }

        /**
         * Jako [zalam], ale prázdný řádek uvnitř textu zůstane jedním prázdným výstupním řádkem (víc prázdných za
         * sebou se sloučí, prázdné řádky na začátku a na konci se zahodí). Pro vlastní text účtenky (docs/51 kap. 6.1).
         */
        fun zalamSPrazdnymi(text: String, styl: StylRadku): List<String> {
            val vysledek = mutableListOf<String>()
            val casti = text.replace("\r\n", "\n").replace('\r', '\n').split('\n')
            for (cast in casti) {
                val radky = zalamOdstavec(cast, styl)
                if (radky.isEmpty()) {
                    if (vysledek.isNotEmpty() && vysledek.last().isNotEmpty()) vysledek += ""
                } else {
                    vysledek += radky
                }
            }
            while (vysledek.isNotEmpty() && vysledek.last().isEmpty()) vysledek.removeAt(vysledek.lastIndex)
            return vysledek
        }

        fun zalamOdstavec(text: String, styl: StylRadku): List<String> {
            val radky = mutableListOf<String>()
            var radek = ""
            for (slovo in text.split(' ', '\t').filter { it.isNotEmpty() }) {
                val kandidat = if (radek.isEmpty()) slovo else "$radek $slovo"
                if (sirka(kandidat, styl) <= sirka) {
                    radek = kandidat
                    continue
                }
                if (radek.isNotEmpty()) radky += radek
                if (sirka(slovo, styl) <= sirka) {
                    radek = slovo
                } else {
                    val kusy = lam(slovo, styl)
                    radky += kusy.dropLast(1)
                    radek = kusy.last()
                }
            }
            if (radek.isNotEmpty()) radky += radek
            return radky
        }

        /** Kód se láme jen za `-` (a natvrdo, je-li úsek delší než řádek). */
        fun zalamKod(kod: String): List<String> {
            val casti = mutableListOf<String>()
            var cast = StringBuilder()
            for (c in kod) {
                cast.append(c)
                if (c == '-') {
                    casti += cast.toString()
                    cast = StringBuilder()
                }
            }
            if (cast.isNotEmpty()) casti += cast.toString()
            val radky = mutableListOf<String>()
            var radek = ""
            for (cast2 in casti) {
                if (sirka(radek + cast2, StylRadku.TUCNY) <= sirka) {
                    radek += cast2
                    continue
                }
                if (radek.isNotEmpty()) radky += radek
                if (sirka(cast2, StylRadku.TUCNY) <= sirka) {
                    radek = cast2
                } else {
                    val kusy = lam(cast2, StylRadku.TUCNY)
                    radky += kusy.dropLast(1)
                    radek = kusy.last()
                }
            }
            if (radek.isNotEmpty()) radky += radek
            return radky
        }

        /** Tvrdé zalomení na hranici kódových bodů; každý řádek má aspoň jeden kódový bod. */
        fun lam(slovo: String, styl: StylRadku): List<String> {
            val kusy = mutableListOf<String>()
            var kus = ""
            for (cp in kodoveBody(slovo)) {
                if (kus.isNotEmpty() && sirka(kus + cp, styl) > sirka) {
                    kusy += kus
                    kus = cp
                } else {
                    kus += cp
                }
            }
            if (kus.isNotEmpty()) kusy += kus
            return kusy
        }
    }
}

/** Text rozdělený na kódové body (náhradní pár zůstane pohromadě). */
internal fun kodoveBody(text: String): List<String> {
    val vysledek = mutableListOf<String>()
    var i = 0
    while (i < text.length) {
        val spojit = text[i].isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate()
        val delka = if (spojit) 2 else 1
        vysledek += text.substring(i, i + delka)
        i += delka
    }
    return vysledek
}
