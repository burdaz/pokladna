package cz.ok3nko.pokladna.core.uctenka

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kritické testy kodeku textu účtenky (docs/51 kap. 4.2, 8.1, 12): totalita, kanoničnost a shoda s [ValidaceVzhledu].
 * Hodnota pochází z DB nebo z cizí zálohy, takže kodek musí odmítnout cokoli mimo přesný formát a nikdy nehodit.
 */
class KodekVzhleduKritickyTest {
    private fun o(
        text: String,
        v: VelikostTextu = VelikostTextu.M,
        t: Boolean = false,
        z: Zarovnani = Zarovnani.STRED,
    ) = OdstavecTextu(text, v, t, z)

    /** Text přesně [n] znaků ze slov po 8 písmenech (nikdy nekončí mezerou). */
    private fun slova(n: Int) = CharArray(n) { if (it % 9 == 8 && it != n - 1) ' ' else 'a' }.concatToString()

    /** Jeden odstavec M0C s textem [text] a délkou [n] (výchozí = skutečná délka v UTF-16). */
    private fun jeden(text: String, n: Int = text.length) = "T1;M0C$n:$text"

    private fun zobraz(s: String) = s.take(60).map { c ->
        if (c.code in 0x21..0x7E) c.toString() else "\\u" + c.code.toString(16).padStart(4, '0')
    }.joinToString("")

    // ---- délka

    @Test
    fun delkaNadLimitOdmitnutaIProPlatnyZacatek() {
        val platny = jeden("Ahoj")
        assertNotNull(KodekVzhledu.dekodujText(platny))
        // přesně na hranici a těsně za ní: obsah za platným začátkem je mezera, ta je neplatná vždy
        val naHranici = platny + ";" + "x".repeat(KodekVzhledu.MAX_DELKA_TEXTU - platny.length - 1)
        assertEquals(KodekVzhledu.MAX_DELKA_TEXTU, naHranici.length)
        assertNull(KodekVzhledu.dekodujText(naHranici))
        assertNull(KodekVzhledu.dekodujText(naHranici + "x"))
        // obří hodnota (upravená záloha): žádná výjimka ani zaseknutí
        assertNull(KodekVzhledu.dekodujText(platny.repeat(500_000)))
        assertNull(KodekVzhledu.dekodujText("T1;M0C1:" + "\uD83D".repeat(1_000_000)))
    }

    @Test
    fun nejdelsiPlatnaHodnotaSeVejdeDoLimitu() {
        // 8 odstavců × 62–63 znaků na S = 2 řádky každý: 8 odstavců, 500 znaků, 16 řádků – všechny limity naráz
        val max = List(8) { o(slova(if (it < 4) 62 else 63), VelikostTextu.S, it % 2 == 0, Zarovnani.VLEVO) }
        val v = ValidaceVzhledu.odstavce(max)
        assertEquals(emptyList(), v.chyby)
        assertEquals(16, ValidaceVzhledu.radku(max))
        assertEquals(500, max.sumOf { it.text.length })
        val s = KodekVzhledu.zakodujText(max)
        assertTrue(s.length <= KodekVzhledu.MAX_DELKA_TEXTU, "délka ${s.length}")
        assertEquals(max, KodekVzhledu.dekodujText(s))
        // L: dva odstavce po 8 slovech o 22 znacích = 16 řádků
        val l = List(2) { o(("a".repeat(22) + " ").repeat(8).trim(), VelikostTextu.L, true) }
        assertEquals(l, KodekVzhledu.dekodujText(KodekVzhledu.zakodujText(l)))
    }

    // ---- číslo n

    @Test
    fun cisloNJenKanonicke() {
        val a200 = slova(200)
        assertNotNull(KodekVzhledu.dekodujText(jeden(a200)), "n = 200")
        assertNotNull(KodekVzhledu.dekodujText(jeden("a", 1)), "n = 1")
        assertNotNull(KodekVzhledu.dekodujText(jeden(slova(99))), "n = 99")
        val neplatne = listOf(
            "T1;M0C+1:a", "T1;M0C-1:a", "T1;M0C+01:a", "T1;M0C01:a", "T1;M0C001:a", "T1;M0C010:${slova(10)}",
            "T1;M0C0:", "T1;M0C0:a", "T1;M0C00:a", "T1;M0C1000:a", "T1;M0C0200:$a200", "T1;M0C1234:a",
            "T1;M0C201:${slova(201)}", "T1;M0C999:${"a".repeat(999)}", "T1;M0C 1:a", "T1;M0C1 :a", "T1;M0C:a",
            "T1;M0C1e1:${"a".repeat(10)}", "T1;M0C0x1:a", "T1;M0C\u0661:a", "T1;M0C\uFF11:a", "T1;M0C\u00B9:a",
            "T1;M0C2147483648:a", "T1;M0C-0:a", "T1;M0C1.0:a",
        )
        for (s in neplatne) assertNull(KodekVzhledu.dekodujText(s), zobraz(s))
    }

    @Test
    fun cisloNNesouhlasiSDelkou() {
        assertNull(KodekVzhledu.dekodujText(jeden("abc", 2)), "kratší n: zbytek textu je data za koncem")
        assertNull(KodekVzhledu.dekodujText(jeden("abc", 4)), "delší n: hodnota končí dřív")
        // kratší n, kde zbytek náhodou vypadá jako další odstavec: text se tak rozdělí jinak, než byl zapsán
        val podvrh = "T1;M0C1:a;M0C1:b"
        assertEquals(listOf(o("a"), o("b")), KodekVzhledu.dekodujText(podvrh))
        assertEquals(podvrh, KodekVzhledu.zakodujText(KodekVzhledu.dekodujText(podvrh)!!))
    }

    // ---- surogáty

    @Test
    fun osamoceneSurogatyARozdelenyParOdmitnute() {
        val neplatne = listOf(
            jeden("\uD83D"), jeden("\uDE00"), jeden("a\uD83D"), jeden("\uDE00a"), jeden("\uDE00\uD83D"),
            // pár rozdělený hranicí n: vysoká polovina na konci prvního, nízká na začátku druhého odstavce
            "T1;M0C2:a\uD83D;M0C2:\uDE00b",
            // n uřízne pár uprostřed a zbytek je „data za koncem“
            "T1;M0C2:a\uD83D\uDE00",
            // celý pár (emoji) je mimo sadu, ať je n jakékoli
            jeden("\uD83D\uDE00"), jeden("a\uD83D\uDE00b"), jeden("\uD83D\uDE00", 1),
        )
        for (s in neplatne) assertNull(KodekVzhledu.dekodujText(s), zobraz(s))
    }

    // ---- nepovolené znaky (vektory z kap. 12)

    @Test
    fun nepovoleneZnakyVTextuOdmitnute() {
        val vektory = mapOf(
            "U+202E RLO" to "\u202E",
            "U+2066 LRI" to "\u2066",
            "U+200B ZWSP" to "\u200B",
            "U+FEFF BOM" to "\uFEFF",
            "U+00AD SHY" to "\u00AD",
            "U+0085 NEL" to "\u0085",
            "U+00A0 NBSP" to "\u00A0",
            "U+2028" to "\u2028",
            "U+2029" to "\u2029",
            "VT" to "\u000B",
            "FF" to "\u000C",
            "CR" to "\r",
            "TAB" to "\t",
            "NUL" to "\u0000",
            "ESC" to "\u001B",
            "DEL" to "\u007F",
            "cyrilské А" to "\u0410",
            "hebrejské א" to "\u05D0",
            "U+0301" to "\u0301",
            "emoji" to "\uD83D\uDE00",
            "×" to "\u00D7",
            "÷" to "\u00F7",
        )
        for ((nazev, z) in vektory) {
            for (text in listOf(z, "a$z", "${z}a", "a${z}b", "a\n${z}b")) {
                val s = jeden(text)
                assertNull(KodekVzhledu.dekodujText(s), "$nazev v '${zobraz(text)}'")
                // i ve druhém odstavci za platným prvním
                assertNull(KodekVzhledu.dekodujText("T1;S1L2:ok;" + s.removePrefix("T1;")), "$nazev ve 2. odstavci")
            }
        }
    }

    @Test
    fun nenormalizovanyTextOdmitnut() {
        // ořez okrajů a mezer na koncích řádků: uložená hodnota musí být už normalizovaná
        for (text in listOf(" a", "a ", "\na", "a\n", "a \nb", " ", "\n", "\n\n", "a\n ", "  ")) {
            assertNull(KodekVzhledu.dekodujText(jeden(text)), "'${zobraz(text)}'")
        }
        // mezera na začátku vnitřního řádku a prázdný vnitřní řádek normalizace nemění
        assertEquals(listOf(o("a\n b")), KodekVzhledu.dekodujText(jeden("a\n b")))
        assertEquals(listOf(o("a\n\n\nb")), KodekVzhledu.dekodujText(jeden("a\n\n\nb")))
    }

    // ---- atributy, verze, data za koncem

    @Test
    fun neznameAtributyOdmitnute() {
        val neplatne = listOf(
            // V
            "T1;s0C1:a", "T1;X0C1:a", "T1;\uFF2D0C1:a", "T1;00C1:a", "T1; 0C1:a", "T1;;0C1:a", "T1;:0C1:a",
            // B
            "T1;M2C1:a", "T1;MOC1:a", "T1;MtC1:a", "T1;M C1:a", "T1;M\u0661C1:a", "T1;M-C1:a",
            // Z
            "T1;M0l1:a", "T1;M0J1:a", "T1;M0S1:a", "T1;M0M1:a", "T1;M0\uFF231:a", "T1;M0 1:a",
            // pořadí atributů
            "T1;0MC1:a", "T1;MC01:a", "T1;C0M1:a",
            // chybí atribut
            "T1;M01:a", "T1;MC1:a", "T1;01:a",
        )
        for (s in neplatne) assertNull(KodekVzhledu.dekodujText(s), zobraz(s))
    }

    @Test
    fun neznamaVerzeAZacatek() {
        val neplatne = listOf(
            "T2", "T2;M0C1:a", "T0", "T3;M0C1:a", "T10", "T11;M0C1:a", "T1T1", "t1", "\uFEFFT1", "T1\u0000",
            "L1", "L1;8;8;AAAAAAAAAAA=", "T", "", ";M0C1:a", "M0C1:a", "T1\n", "T1;M0C1:a\u0000",
        )
        for (s in neplatne) assertNull(KodekVzhledu.dekodujText(s), zobraz(s))
    }

    @Test
    fun dataZaKoncemOdmitnuta() {
        val neplatne = listOf(
            "T1;M0C1:ab", "T1;M0C1:a;", "T1;M0C1:a;;", "T1;M0C1:a ", "T1;M0C1:a\n", "T1;M0C1:a:", "T1;M0C1:aT1",
            "T1;M0C1:a;M", "T1;M0C1:a;M0", "T1;M0C1:a;M0C", "T1;M0C1:a;M0C1", "T1;M0C1:a;M0C1:", "T1;M0C1:a;M0C2:b",
        )
        for (s in neplatne) assertNull(KodekVzhledu.dekodujText(s), zobraz(s))
    }

    // ---- limity ValidaceVzhledu

    @Test
    fun limityValidacePlatiIVKodeku() {
        fun dekoduj(odstavce: List<OdstavecTextu>) = KodekVzhledu.dekodujText(KodekVzhledu.zakodujText(odstavce))
        // počet odstavců
        assertNotNull(dekoduj(List(8) { o("a") }))
        assertNull(dekoduj(List(9) { o("a") }))
        assertNull(dekoduj(List(50) { o("a") }))
        // 500 znaků celkem (S, 3 odstavce po 5 řádcích)
        val z500 = listOf(166, 167, 167).map { o(slova(it), VelikostTextu.S) }
        assertEquals(z500, dekoduj(z500))
        assertNull(dekoduj(z500.dropLast(1) + o(slova(168), VelikostTextu.S)), "501 znaků")
        // 16 výstupních řádků po zalomení (L 22 znaků)
        val osm = ("a".repeat(22) + " ").repeat(8).trim()
        val r16 = listOf(o(osm, VelikostTextu.L), o(osm, VelikostTextu.L))
        assertEquals(r16, dekoduj(r16))
        assertNull(dekoduj(r16 + o("x")), "17 řádků")
        // řádky přes LF: 17 krátkých řádků v jednom odstavci
        assertNotNull(dekoduj(listOf(o(List(16) { "a" }.joinToString("\n")))))
        assertNull(dekoduj(listOf(o(List(17) { "a" }.joinToString("\n")))))
        // stejný text je platný na S a neplatný na L (řádky se počítají podle velikosti)
        val dlouhy = slova(200)
        assertNotNull(dekoduj(List(3) { o(dlouhy.take(150), VelikostTextu.S) }))
        assertNull(dekoduj(List(3) { o(dlouhy.take(150), VelikostTextu.L) }))
    }

    // ---- fuzz (pevné seedy)

    /** Všechny povolené kódové body (jen BMP, žádné surogáty). */
    private val povolene: List<Char> = (0..0xFFFF).filter { ZnakyUctenky.povolen(it) }.map { it.toChar() }

    private val nepovolene: List<String> = listOf(
        "\u202E", "\u2066", "\u200B", "\uFEFF", "\u00AD", "\u0085", "\u00A0", "\u2028", "\u2029", "\u000B", "\u000C",
        "\r", "\t", "\u0000", "\u001B", "\u0410", "\u05D0", "\u0301", "\uD83D\uDE00", "\uD83D", "\uDE00", "\u00D7",
        "\u0080", "\u009B", "\uFFFF", "\uFFFD",
    )

    @Test
    fun fuzzNahodneRetezce() {
        val r = Random(0x5EED_0001)
        val abeceda = ("T1;:SML01CR LX\n0123456789" + povolene.shuffled(r).take(40).joinToString("")).toList()
        repeat(30_000) {
            val s = buildString {
                if (r.nextInt(4) > 0) append("T1")
                repeat(r.nextInt(0, 120)) {
                    if (r.nextInt(10) == 0) append(nepovolene.random(r)) else append(abeceda.random(r))
                }
            }
            overTotalitu(s)
        }
    }

    @Test
    fun fuzzMutacePlatnychKodovani() {
        val r = Random(0x5EED_0002)
        val abeceda = "T1;:SMLCR019 \nxé".toList()
        repeat(20_000) {
            val zaklad = KodekVzhledu.zakodujText(nahodneOdstavce(r, jenPovolene = true))
            val s = StringBuilder(zaklad)
            repeat(r.nextInt(1, 5)) {
                when (r.nextInt(7)) {
                    0 -> if (s.isNotEmpty()) s[r.nextInt(s.length)] = abeceda.random(r)

                    1 -> s.insert(r.nextInt(s.length + 1), abeceda.random(r))

                    2 -> if (s.isNotEmpty()) s.deleteAt(r.nextInt(s.length))

                    3 -> if (s.isNotEmpty()) s.setLength(r.nextInt(s.length))

                    4 -> s.insert(r.nextInt(s.length + 1), nepovolene.random(r))

                    5 -> if (s.length > 2) {
                        // přehození dvou znaků
                        val i = r.nextInt(s.length - 1)
                        val c = s[i]
                        s[i] = s[i + 1]
                        s[i + 1] = c
                    }

                    else -> s.append(zaklad.substring(2)) // zdvojení odstavců
                }
            }
            overTotalitu(s.toString())
        }
    }

    /**
     * Náhodné posloupnosti povolených i nepovolených znaků zakódované bez validace: dekódování musí dát přesně
     * vstup, právě když ho [ValidaceVzhledu] přijme beze změny, jinak `null` (kodek a validace se nerozcházejí).
     */
    @Test
    fun fuzzKodekSeShodujeSValidaci() {
        val r = Random(0x5EED_0003)
        var prijato = 0
        var odmitnuto = 0
        repeat(30_000) {
            val vstup = nahodneOdstavce(r, jenPovolene = r.nextInt(3) > 0)
            val s = KodekVzhledu.zakodujText(vstup)
            val v = ValidaceVzhledu.odstavce(vstup)
            val ocekavano = vstup.takeIf { v.chyby.isEmpty() && v.odstavce == vstup }
            val d = overTotalitu(s)
            assertEquals(ocekavano, d, "vstup ${vstup.map { zobraz(it.text) }}, chyby ${v.chyby}")
            if (d == null) odmitnuto++ else prijato++
        }
        // fuzz musí pokrýt obě větve, jinak nic neověřuje
        assertTrue(prijato > 3_000, "přijato $prijato")
        assertTrue(odmitnuto > 3_000, "odmítnuto $odmitnuto")
    }

    /** 0–10 odstavců, 0–220 jednotek, s okraji, LF a podle [jenPovolene] i nepovolenými znaky. */
    private fun nahodneOdstavce(r: Random, jenPovolene: Boolean): List<OdstavecTextu> =
        List(if (r.nextInt(6) == 0) r.nextInt(0, 11) else r.nextInt(0, 4)) {
            val delka = if (r.nextInt(8) == 0) r.nextInt(0, 221) else r.nextInt(1, 40)
            val text = buildString {
                while (length < delka) {
                    when (r.nextInt(20)) {
                        0 -> append('\n')
                        1, 2, 3 -> append(' ')
                        4 -> if (!jenPovolene) append(nepovolene.random(r)) else append('a')
                        else -> append(povolene.random(r))
                    }
                }
            }
            OdstavecTextu(
                text,
                VelikostTextu.entries.random(r),
                r.nextBoolean(),
                Zarovnani.entries.random(r),
            )
        }

    /** Nikdy výjimka; je-li výsledek platný, je kanonický, projde validací beze změny a jeho znaky jsou povolené. */
    private fun overTotalitu(s: String): List<OdstavecTextu>? {
        val r = KodekVzhledu.dekodujText(s) ?: return null
        assertEquals(s, KodekVzhledu.zakodujText(r), "kanonický tvar '${zobraz(s)}'")
        val v = ValidaceVzhledu.odstavce(r)
        assertEquals(emptyList(), v.chyby, "platná hodnota projde validací '${zobraz(s)}'")
        assertEquals(r, v.odstavce, "validace hodnotu nemění '${zobraz(s)}'")
        assertTrue(r.all { o -> o.text.all { ZnakyUctenky.povolen(it.code) } })
        return r
    }
}
