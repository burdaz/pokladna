package cz.ok3nko.pokladna.core.uctenka

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Převod jasu na 1bitové logo: Otsu, posun tmavosti, poměr stran, prázdné a černé logo, výplň (docs/51 7.3). */
class PrevodLogaTest {
    private fun jas(sirka: Int, vyska: Int, f: (Int, Int) -> Int) =
        ByteArray(sirka * vyska) { f(it % sirka, it / sirka).toByte() }

    private fun LogoUctenky.cerne() = (0 until vyska).sumOf { y -> (0 until sirka).count { x -> cerny(x, y) } }

    @Test
    fun otsuOddeliTmaveOdSvetleho() {
        // levá polovina tmavá (40), pravá světlá (220)
        val l = PrevodLoga.preved(jas(16, 8) { x, _ -> if (x < 8) 40 else 220 }, 16, 8, 0)
        for (y in 0 until 8) {
            for (x in 0 until 16) assertEquals(x < 8, l.cerny(x, y), "($x,$y)")
        }
    }

    @Test
    fun otsuDvouurovnovyObrazekSCernouABilouJeStredniPrah() {
        val l = PrevodLoga.preved(jas(8, 8) { x, _ -> if (x % 2 == 0) 0 else 255 }, 8, 8, 0)
        assertEquals(32, l.cerne())
        assertTrue(l.cerny(0, 0))
        assertFalse(l.cerny(1, 0))
        // záporný posun středního prahu (127) bílé a černé nezmění
        val tmavsi = PrevodLoga.preved(jas(8, 8) { x, _ -> if (x % 2 == 0) 0 else 255 }, 8, 8, 50)
        val svetlejsi = PrevodLoga.preved(jas(8, 8) { x, _ -> if (x % 2 == 0) 0 else 255 }, 8, 8, -50)
        assertEquals(l, tmavsi)
        assertEquals(l, svetlejsi)
    }

    @Test
    fun posunTmavostiMeniPocetCernychMonotonne() {
        // plynulý přechod 0..255 zleva doprava přes 256 sloupců
        val obraz = jas(256, 8) { x, _ -> x }
        var predchozi = -1
        for (t in listOf(-50, -25, 0, 25, 50)) {
            val c = PrevodLoga.preved(obraz, 256, 8, t).cerne()
            assertTrue(c > predchozi, "tmavost $t: $c ≤ $predchozi")
            predchozi = c
        }
        // posun o 50 = o 50 sloupců víc černých (8 řádků)
        val nula = PrevodLoga.preved(obraz, 256, 8, 0).cerne()
        assertEquals(nula + 50 * 8, PrevodLoga.preved(obraz, 256, 8, 50).cerne())
        assertEquals(nula - 50 * 8, PrevodLoga.preved(obraz, 256, 8, -50).cerne())
    }

    @Test
    fun tmavostMimoRozsahSeOriznePodleMeze() {
        val obraz = jas(256, 8) { x, _ -> x }
        assertEquals(PrevodLoga.preved(obraz, 256, 8, 50), PrevodLoga.preved(obraz, 256, 8, 500))
        assertEquals(PrevodLoga.preved(obraz, 256, 8, -50), PrevodLoga.preved(obraz, 256, 8, -500))
    }

    @Test
    fun hranicePrahuBodSJasemRovnymPrahuJeCerny() {
        // dvě úrovně 100 a 200: Otsu práh je střed plochy mezi nimi, tedy (100 + 199) / 2 = 149
        val obraz = jas(8, 8) { x, _ -> if (x < 4) 100 else 200 }
        assertEquals(32, PrevodLoga.preved(obraz, 8, 8, 0).cerne())
        // práh 149 + 50 = 199 pořád nechává 200 světlé, + 51 by ho ztmavilo (mimo rozsah posuvníku)
        assertEquals(32, PrevodLoga.preved(obraz, 8, 8, 50).cerne())
        // práh 149 - 50 = 99 < 100: tmavé body zesvětlí
        assertEquals(0, PrevodLoga.preved(obraz, 8, 8, -50).cerne())
    }

    @Test
    fun jednobarevnyObrazekPosunNeovlivni() {
        for (t in listOf(-50, 0, 50)) {
            assertTrue(PrevodLoga.jePrazdne(PrevodLoga.preved(jas(16, 16) { _, _ -> 255 }, 16, 16, t)), "bílá $t")
            assertTrue(PrevodLoga.jePrazdne(PrevodLoga.preved(jas(16, 16) { _, _ -> 200 }, 16, 16, t)), "světlá $t")
            val cerne = PrevodLoga.preved(jas(16, 16) { _, _ -> 0 }, 16, 16, t)
            assertEquals(16 * 16, cerne.cerne(), "černá $t")
            assertEquals(1.0, PrevodLoga.podilCerne(cerne))
            assertTrue(PrevodLoga.jePrilisCerne(cerne))
            assertEquals(256, PrevodLoga.preved(jas(16, 16) { _, _ -> 127 }, 16, 16, t).cerne(), "tmavě šedá $t")
        }
    }

    @Test
    fun malyRozptylJasuSeBereJakoJednobarevny() {
        for (t in listOf(-50, 0, 50)) {
            // bílý šum 250–255: žádné tečky
            val sum = jas(16, 16) { x, y -> 250 + (x + y) % 6 }
            assertTrue(PrevodLoga.jePrazdne(PrevodLoga.preved(sum, 16, 16, t)), "bílý šum $t")
            // tmavý šum 0–10: celé černé
            val tmavy = jas(16, 16) { x, y -> (x + y) % 11 }
            assertEquals(256, PrevodLoga.preved(tmavy, 16, 16, t).cerne(), "tmavý šum $t")
        }
        // rozpětí 32 už je obraz: Otsu ho rozdělí
        val dvojice = jas(16, 16) { x, _ -> if (x < 8) 100 else 132 }
        assertEquals(8 * 16, PrevodLoga.preved(dvojice, 16, 16, 0).cerne())
    }

    @Test
    fun podilCerneAVarovani() {
        val polovina = PrevodLoga.preved(jas(16, 8) { x, _ -> if (x < 8) 0 else 255 }, 16, 8, 0)
        assertEquals(0.5, PrevodLoga.podilCerne(polovina))
        assertFalse(PrevodLoga.jePrazdne(polovina))
        assertFalse(PrevodLoga.jePrilisCerne(polovina))
        // 91 % černé: 10 z 11 sloupců šířky... použijeme 100 sloupců, z toho 91 černých
        val skoroCerne = PrevodLoga.preved(jas(100, 8) { x, _ -> if (x < 91) 0 else 255 }, 100, 8, 0)
        assertEquals(0.91, PrevodLoga.podilCerne(skoroCerne))
        assertTrue(PrevodLoga.jePrilisCerne(skoroCerne))
        // přesně 90 % varování nespouští (varuje se nad 90 %)
        val devadesat = PrevodLoga.preved(jas(100, 8) { x, _ -> if (x < 90) 0 else 255 }, 100, 8, 0)
        assertEquals(0.9, PrevodLoga.podilCerne(devadesat))
        assertFalse(PrevodLoga.jePrilisCerne(devadesat))
    }

    @Test
    fun vyplnoveBityJsouNulove() {
        // šířka 13 = 2 bajty na řádek, tmavý obraz; nesmí zůstat jedničky ve výplni (z() by logo odmítlo)
        val l = PrevodLoga.preved(jas(13, 8) { _, _ -> 0 }, 13, 8, 0)
        assertEquals(13 * 8, l.cerne())
        val d = l.data()
        for (y in 0 until 8) assertEquals(0xF8.toByte(), d[y * 2 + 1], "řádek $y")
        assertEquals(l, LogoUctenky.z(13, 8, d))
    }

    @Test
    fun bityMsbVlevoPoRadcich() {
        val l = PrevodLoga.preved(jas(8, 8) { x, y -> if (x == y) 0 else 255 }, 8, 8, 0)
        val d = l.data()
        for (y in 0 until 8) assertEquals((0x80 shr y).toByte(), d[y], "řádek $y")
    }

    @Test
    fun jasSeCtouJakoBezeznamenkovyBajt() {
        // 255 jako signed bajt je -1: musí být světlé, ne černé
        val l = PrevodLoga.preved(jas(16, 8) { x, _ -> if (x < 8) 10 else 255 }, 16, 8, 0)
        assertEquals(64, l.cerne())
        assertTrue(l.cerny(0, 0))
        assertFalse(l.cerny(15, 7))
    }

    @Test
    fun spatneVstupyJsouChybaVolajiciho() {
        assertFailsWith<IllegalArgumentException> { PrevodLoga.preved(ByteArray(63), 8, 8, 0) }
        assertFailsWith<IllegalArgumentException> { PrevodLoga.preved(ByteArray(7 * 8), 7, 8, 0) }
        assertFailsWith<IllegalArgumentException> { PrevodLoga.preved(ByteArray(385 * 8), 385, 8, 0) }
        assertFailsWith<IllegalArgumentException> { PrevodLoga.preved(ByteArray(8 * 241), 8, 241, 0) }
        assertFailsWith<IllegalArgumentException> { PrevodLoga.cilovaVelikost(0, 10) }
        assertFailsWith<IllegalArgumentException> { PrevodLoga.cilovaVelikost(10, -1) }
    }

    @Test
    fun nejvetsiLogoSeDaPrevest() {
        val l = PrevodLoga.preved(jas(384, 240) { x, y -> (x + y) % 256 }, 384, 240, 0)
        assertEquals(384, l.sirka)
        assertEquals(240, l.vyska)
    }

    // ---- cílové rozměry

    @Test
    fun cilovaVelikostZachovavaPomerStran() {
        assertEquals(384 to 240, PrevodLoga.cilovaVelikost(384, 240))
        assertEquals(384 to 240, PrevodLoga.cilovaVelikost(1920, 1200))
        assertEquals(384 to 192, PrevodLoga.cilovaVelikost(2000, 1000), "omezuje šířka")
        assertEquals(240 to 240, PrevodLoga.cilovaVelikost(500, 500), "čtverec omezuje výška")
        assertEquals(120 to 240, PrevodLoga.cilovaVelikost(1000, 2000), "omezuje výška")
        assertEquals(384 to 240, PrevodLoga.cilovaVelikost(1600, 1000))
        assertEquals(384 to 96, PrevodLoga.cilovaVelikost(1536, 384))
    }

    @Test
    fun cilovaVelikostMalyObrazekSeZvetsiDoRamecku() {
        assertEquals(240 to 240, PrevodLoga.cilovaVelikost(50, 50))
        assertEquals(384 to 96, PrevodLoga.cilovaVelikost(96, 24))
    }

    @Test
    fun cilovaVelikostMinimum8() {
        assertEquals(384 to 8, PrevodLoga.cilovaVelikost(2000, 5), "velmi široký: výška aspoň 8")
        assertEquals(8 to 240, PrevodLoga.cilovaVelikost(5, 2000), "velmi úzký: šířka aspoň 8")
        assertEquals(384 to 8, PrevodLoga.cilovaVelikost(12_000, 1))
        assertEquals(8 to 240, PrevodLoga.cilovaVelikost(1, 12_000))
        assertEquals(240 to 240, PrevodLoga.cilovaVelikost(1, 1))
    }

    @Test
    fun cilovaVelikostVzdyVMezichLogaProLibovolnyVstup() {
        val rozmery = listOf(1, 2, 7, 8, 9, 63, 100, 383, 384, 385, 1000, 2048, 12_000)
        for (s in rozmery) {
            for (v in rozmery) {
                val (cs, cv) = PrevodLoga.cilovaVelikost(s, v)
                assertTrue(cs in LogoUctenky.MIN..LogoUctenky.MAX_SIRKA, "${s}x$v → ${cs}x$cv")
                assertTrue(cv in LogoUctenky.MIN..LogoUctenky.MAX_VYSKA, "${s}x$v → ${cs}x$cv")
            }
        }
    }
}
