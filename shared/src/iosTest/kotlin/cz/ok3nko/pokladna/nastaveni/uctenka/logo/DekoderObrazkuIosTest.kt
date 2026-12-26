@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.ObrazkyProTestIos.JPEG
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.ObrazkyProTestIos.PNG
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.runBlocking
import platform.CoreGraphics.CGContextFillRect
import platform.CoreGraphics.CGContextRef
import platform.CoreGraphics.CGContextSetRGBFillColor
import platform.CoreGraphics.CGRectMake
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Dekodér loga na ImageIO (docs/51 kap. 7.2, docs/53 kap. 6.7) přes obal [BezpecnyDekoder]. Obrázky vznikají
 * programově ([ObrazkyProTestIos]). Fuzz a časové testy jsou v `DekoderObrazkuIosKritickyTest`.
 */
class DekoderObrazkuIosTest {
    private val dekoder = BezpecnyDekoder(DekoderObrazkuIos())

    private fun jas(ok: VysledekDekodovani.Ok, x: Int, y: Int) = ok.jas[y * ok.sirka + x].toInt() and 0xFF

    /** Vyplní obdélník (počátek vlevo dole) barvou [r] [g] [b] 0.0–1.0. */
    private fun vypln(k: CGContextRef, r: Double, g: Double, b: Double, x: Int, y: Int, w: Int, h: Int) {
        CGContextSetRGBFillColor(k, r, g, b, 1.0)
        CGContextFillRect(k, CGRectMake(x.toDouble(), y.toDouble(), w.toDouble(), h.toDouble()))
    }

    private fun cerna(k: CGContextRef, x: Int, y: Int, w: Int, h: Int) = vypln(k, 0.0, 0.0, 0.0, x, y, w, h)

    private fun bila(k: CGContextRef, x: Int, y: Int, w: Int, h: Int) = vypln(k, 1.0, 1.0, 1.0, x, y, w, h)

    private class Barva(val nazev: String, val r: Int, val g: Int, val b: Int)

    private val barvy = listOf(
        Barva("bila", 255, 255, 255),
        Barva("cerna", 0, 0, 0),
        Barva("seda128", 128, 128, 128),
        Barva("cervena", 255, 0, 0),
        Barva("zelena", 0, 255, 0),
        Barva("modra", 0, 0, 255),
    )

    @Test
    fun jednobarevnePngAJpegMajiOcekavanyJas(): Unit = runBlocking {
        for (typ in listOf(PNG, JPEG)) {
            val tolerance = if (typ == PNG) 1 else 4
            for (c in barvy) {
                val obr = ObrazkyProTestIos.jednobarevny(
                    60,
                    40,
                    c.r / 255.0,
                    c.g / 255.0,
                    c.b / 255.0,
                    bezAlfy = typ == JPEG,
                )
                val bajty = try {
                    ObrazkyProTestIos.zakoduj(obr, typ = typ)
                } finally {
                    ObrazkyProTestIos.uvolni(obr)
                }
                val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(bajty), "$typ ${c.nazev}")
                val (cs, cv) = PrevodLoga.cilovaVelikost(60, 40)
                assertEquals(cs to cv, ok.sirka to ok.vyska, "$typ ${c.nazev}: rozměry")
                val ocekavany = jasNadBilou(c.r, c.g, c.b)
                val nejhorsi = ok.jas.maxOf { abs((it.toInt() and 0xFF) - ocekavany) }
                assertTrue(nejhorsi <= tolerance, "$typ ${c.nazev}: odchylka $nejhorsi od $ocekavany")
            }
        }
    }

    @Test
    fun pruhlednostSeKresliNaBilou(): Unit = runBlocking {
        val prazdny = ObrazkyProTestIos.jednobarevny(50, 50, 0.0, 0.0, 0.0, a = 0.0)
        val polopruhledny = ObrazkyProTestIos.jednobarevny(50, 50, 0.0, 0.0, 0.0, a = 128 / 255.0)
        try {
            val a = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(ObrazkyProTestIos.zakoduj(prazdny, typ = PNG)))
            assertTrue(a.jas.all { (it.toInt() and 0xFF) == 255 }, "plně průhledné body mají být bílé")
            val polo = ObrazkyProTestIos.zakoduj(polopruhledny, typ = PNG)
            val b = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(polo))
            val nejhorsi = b.jas.maxOf { abs((it.toInt() and 0xFF) - 127) }
            assertTrue(nejhorsi <= 2, "černá s alfou 128 ≈ 127, odchylka $nejhorsi")
        } finally {
            ObrazkyProTestIos.uvolni(prazdny)
            ObrazkyProTestIos.uvolni(polopruhledny)
        }
    }

    @Test
    fun sedotonovePngMaJasShoduSeVstupem(): Unit = runBlocking {
        for (sedost in listOf(0, 54, 128, 200, 255)) {
            val obr = ObrazkyProTestIos.sedyObrazek(40, 40, sedost / 255.0)
            val bajty = try {
                ObrazkyProTestIos.zakoduj(obr, typ = PNG)
            } finally {
                ObrazkyProTestIos.uvolni(obr)
            }
            val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(bajty), "šedá $sedost")
            val nejhorsi = ok.jas.maxOf { abs((it.toInt() and 0xFF) - sedost) }
            assertTrue(nejhorsi <= 2, "šedá $sedost: odchylka $nejhorsi")
        }
    }

    @Test
    fun paletovePngSTrnsMaPrusvitneBodyBile(): Unit = runBlocking {
        val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(ObrazkyProTestIos.pngPaletaSPruhlednosti()))
        assertEquals(ok.sirka, ok.vyska)
        val vlevo = jas(ok, ok.sirka / 4, ok.vyska / 2)
        val vpravo = jas(ok, ok.sirka * 3 / 4, ok.vyska / 2)
        assertTrue(abs(vlevo - jasNadBilou(255, 0, 0)) <= 2, "červená z palety: $vlevo")
        assertTrue(abs(vpravo - 255) <= 2, "bod s tRNS alfa 0 je bílý: $vpravo")
    }

    @Test
    fun exifOrientaceSestOtociNaVyskuACernaJeNahore(): Unit = runBlocking {
        // 200 × 100, vlevo černá polovina; orientace 6 (otočit o 90° po směru) → na výšku, černá nahoře
        val obr = ObrazkyProTestIos.obrazek(200, 100, bezAlfy = true) { k ->
            bila(k, 0, 0, 200, 100)
            cerna(k, 0, 0, 100, 100)
        }
        val bajty = try {
            ObrazkyProTestIos.zakoduj(obr, typ = JPEG, orientace = 6, kvalita = 0.95)
        } finally {
            ObrazkyProTestIos.uvolni(obr)
        }
        val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(bajty))
        assertTrue(ok.vyska > ok.sirka, "na výšku (${ok.sirka}x${ok.vyska})")
        assertTrue(jas(ok, ok.sirka / 2, ok.vyska / 4) < 30, "nahoře černá")
        assertTrue(jas(ok, ok.sirka / 2, ok.vyska * 3 / 4) > 225, "dole bílá")
    }

    @Test
    fun beziOrientaceSeObrazNepreklapi(): Unit = runBlocking {
        // značka nahoře (CG kreslí zdola: y vyšší = nahoře)
        val obr = ObrazkyProTestIos.obrazek(100, 100) { k ->
            bila(k, 0, 0, 100, 100)
            cerna(k, 0, 50, 100, 50)
        }
        val bajty = try {
            ObrazkyProTestIos.zakoduj(obr, typ = PNG)
        } finally {
            ObrazkyProTestIos.uvolni(obr)
        }
        val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(bajty))
        assertTrue(jas(ok, ok.sirka / 2, ok.vyska / 4) < 30, "nahoře černá")
        assertTrue(jas(ok, ok.sirka / 2, ok.vyska * 3 / 4) > 225, "dole bílá")
    }

    @Test
    fun stranaNad2000PrilisVelkeRozmery(): Unit = runBlocking {
        // platné 1bitové PNG s plnými (malými) daty: ImageIO vlastnosti vrátí a mez se vyhodnotí před dekódováním
        for ((sirka, vyska) in listOf(2_001 to 1, 1 to 2_001, 2_001 to 10, 30_000 to 8)) {
            val png = ObrazkyProTestIos.pngCernyJedenBit(sirka, vyska)
            assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(png), "$sirka x $vyska")
        }
        // jen hlavička 30 000 × 30 000: ImageIO vlastnosti nevrátí (Poskozeny) nebo je vrátí (PrilisVelke), Ok nikdy
        val jenHlavicka = dekoder.dekoduj(ObrazkyProTestIos.pngJenHlavicka(30_000, 30_000))
        assertTrue(
            jenHlavicka == VysledekDekodovani.Poskozeny || jenHlavicka == VysledekDekodovani.PrilisVelkeRozmery,
            "30 000 × 30 000 jen s hlavičkou: $jenHlavicka",
        )
    }

    /**
     * ImageIO u PNG jen s hlavičkou (a neúplnými daty) vlastnosti často nevrátí vůbec (výsledek `Poskozeny`), proto se
     * hranice strany zkouší na platných 1bitových PNG s plnými daty: 2001 × 1 a 1 × 2001 se odmítne před dekódováním,
     * 2000 × 2000 projde kontrolou meze (a dekóduje se do rámečku 384 × 240).
     */
    @Test
    fun hraniceStrany2000NaPlatnemPng(): Unit = runBlocking {
        for ((sirka, vyska) in listOf(2_001 to 1, 1 to 2_001)) {
            val nad = ObrazkyProTestIos.pngCernyJedenBit(sirka, vyska)
            assertEquals(VysledekDekodovani.PrilisVelkeRozmery, dekoder.dekoduj(nad), "$sirka x $vyska")
        }
        val hranice = ObrazkyProTestIos.pngCernyJedenBit(2_000, 2_000)
        val naHranici = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(hranice))
        val ramecek = naHranici.sirka <= LogoUctenky.MAX_SIRKA && naHranici.vyska <= LogoUctenky.MAX_VYSKA
        assertTrue(ramecek, "v rámečku: ${naHranici.sirka} x ${naHranici.vyska}")
        assertTrue(naHranici.jas.all { (it.toInt() and 0xFF) < 10 }, "černý obrázek zůstane černý")
    }

    @Test
    fun pngJenSHlavickouVPlatnychMezichJePoskozeny(): Unit = runBlocking {
        assertEquals(VysledekDekodovani.Poskozeny, dekoder.dekoduj(ObrazkyProTestIos.pngJenHlavicka(2_000, 2_000)))
    }

    @Test
    fun useknutyJpegAPngNespadnou(): Unit = runBlocking {
        // šum: soubor je velký a nekomprimovatelný, takže useknutí nezasáhne jen hlavičku
        val obr = ObrazkyProTestIos.obrazek(300, 300, bezAlfy = true) { k ->
            var n = 12345
            for (y in 0 until 300 step 3) {
                for (x in 0 until 300 step 3) {
                    n = n * 1_103_515_245 + 12_345
                    val r = ((n ushr 8) and 0xFF) / 255.0
                    val g = ((n ushr 16) and 0xFF) / 255.0
                    val b = ((n ushr 4) and 0xFF) / 255.0
                    vypln(k, r, g, b, x, y, 3, 3)
                }
            }
        }
        try {
            for (typ in listOf(JPEG, PNG)) {
                val cely = ObrazkyProTestIos.zakoduj(obr, typ = typ)
                assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(cely), "$typ celý")
                for (cast in 1..3) {
                    val vysledek = dekoder.dekoduj(cely.copyOf(cely.size * cast / 4))
                    println("DekoderObrazkuIosTest: $typ useknutý na $cast/4 → $vysledek")
                    // ImageIO useknutí nehlásí (viz KDoc DekoderObrazkuIos): přijatelné je Poskozeny, nebo Ok bez pádu
                    assertTrue(
                        vysledek == VysledekDekodovani.Poskozeny || vysledek is VysledekDekodovani.Ok,
                        "$typ useknutý na $cast/4: $vysledek",
                    )
                }
            }
        } finally {
            ObrazkyProTestIos.uvolni(obr)
        }
    }

    @Test
    fun nesouladTypuImageIoAFormatuJeNepodporovanyFormat(): Unit = runBlocking {
        val obr = ObrazkyProTestIos.jednobarevny(50, 50, 0.0, 0.0, 0.0, bezAlfy = true)
        try {
            val jpeg = ObrazkyProTestIos.zakoduj(obr, typ = JPEG)
            val png = ObrazkyProTestIos.zakoduj(obr, typ = PNG)
            val platforma = DekoderObrazkuIos()
            assertEquals(VysledekDekodovani.NepodporovanyFormat, platforma.dekoduj(jpeg, FormatObrazku.PNG))
            assertEquals(VysledekDekodovani.NepodporovanyFormat, platforma.dekoduj(png, FormatObrazku.JPEG))
            assertIs<VysledekDekodovani.Ok>(platforma.dekoduj(png, FormatObrazku.PNG))
            assertIs<VysledekDekodovani.Ok>(platforma.dekoduj(jpeg, FormatObrazku.JPEG))
        } finally {
            ObrazkyProTestIos.uvolni(obr)
        }
    }

    @Test
    fun platnaMagieSNesmyslemJePoskozena(): Unit = runBlocking {
        val png = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 1, 2, 3, 4, 5)
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 1, 2, 3, 4)
        assertEquals(VysledekDekodovani.Poskozeny, dekoder.dekoduj(png))
        assertEquals(VysledekDekodovani.Poskozeny, dekoder.dekoduj(jpeg))
    }

    @Test
    fun vicesnimkovePngSeDekodujeZeSnimkuNula(): Unit = runBlocking {
        val cerna = ObrazkyProTestIos.jednobarevny(50, 50, 0.0, 0.0, 0.0)
        val bila = ObrazkyProTestIos.jednobarevny(50, 50, 1.0, 1.0, 1.0)
        try {
            val bajty = ObrazkyProTestIos.zakoduj(cerna, bila, typ = PNG)
            // soubor je opravdu animované PNG (chunk acTL), jinak by test nic neověřil
            assertTrue("acTL" in bajty.decodeToString(), "PNG nemá víc snímků")
            val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(bajty))
            assertTrue(ok.jas.all { (it.toInt() and 0xFF) < 10 }, "snímek 0 je černý")
        } finally {
            ObrazkyProTestIos.uvolni(cerna)
            ObrazkyProTestIos.uvolni(bila)
        }
    }

    @Test
    fun uzkyAMalyObrazekSeDekodujeBezDeleniNulou(): Unit = runBlocking {
        val uzky = ObrazkyProTestIos.jednobarevny(1, 2_000, 0.0, 0.0, 0.0)
        val maly = ObrazkyProTestIos.jednobarevny(10, 10, 0.0, 0.0, 0.0)
        try {
            val a = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(ObrazkyProTestIos.zakoduj(uzky, typ = PNG)))
            assertEquals(PrevodLoga.cilovaVelikost(1, 2_000), a.sirka to a.vyska)
            val b = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(ObrazkyProTestIos.zakoduj(maly, typ = PNG)))
            assertEquals(PrevodLoga.cilovaVelikost(10, 10), b.sirka to b.vyska)
            assertTrue(b.jas.all { (it.toInt() and 0xFF) < 10 })
        } finally {
            ObrazkyProTestIos.uvolni(uzky)
            ObrazkyProTestIos.uvolni(maly)
        }
    }

    @Test
    fun tenkaCaraPoZmenseniZustaneViditelna(): Unit = runBlocking {
        // 2 000 × 1 250 → ~5× zmenšení: svislá čára 8 bodů ≈ 1,5 bodu loga musí zůstat tmavá (< 128);
        // čára široká 1 bod zdroje se průměrováním nutně zesvětlí, ale nesmí zmizet (< 250)
        for ((sirkaCary, prah) in listOf(8 to 128, 1 to 250)) {
            val obr = ObrazkyProTestIos.obrazek(2_000, 1_250, bezAlfy = true) { k ->
                bila(k, 0, 0, 2_000, 1_250)
                // lichá souřadnice: čára nesmí přežít jen díky vybírání každého druhého bodu (SubsampleFactor 2)
                cerna(k, 1_001, 0, sirkaCary, 1_250)
            }
            val bajty = try {
                ObrazkyProTestIos.zakoduj(obr, typ = PNG)
            } finally {
                ObrazkyProTestIos.uvolni(obr)
            }
            val ok = assertIs<VysledekDekodovani.Ok>(dekoder.dekoduj(bajty))
            val vRadku = ok.jas.take(ok.sirka).minOf { it.toInt() and 0xFF }
            assertTrue(vRadku < prah, "čára $sirkaCary b: nejtmavší bod řádku $vRadku, má být < $prah")
        }
    }
}
