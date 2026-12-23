package cz.ok3nko.pokladna.printing

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ProfilTiskarnyTest {
    private val ble = testProfil(DruhPripojeni.BLE).copy(
        adresa = "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0",
        typAdresyLe = 1,
        nazev = "PT=II",
        ble = BleCil("e7810a71-73ae-499d-8c15-faa9aef0c3f2", "bef8d6c9-9c21-4c9e-b632-bd58c1009f9f", true),
        dotiskNavicMs = 5_000,
        zmerenoBps = 900,
    )

    private fun dekoduj(text: String) = FormatProfilu.dekoduj(text.encodeToByteArray())

    private fun upraveny(p: ProfilTiskarny, klic: String, hodnota: String?): ProfilTiskarny? {
        val radky = FormatProfilu.zakoduj(p).decodeToString().trimEnd('\n').split('\n')
            .filterNot { it.startsWith("$klic=") }
        val nove = if (hodnota == null) radky else radky + "$klic=$hodnota"
        return dekoduj(nove.joinToString("\n"))
    }

    @Test
    fun tamAZpet() {
        assertEquals(ble, FormatProfilu.dekoduj(FormatProfilu.zakoduj(ble)))
        assertEquals(testProfil(), FormatProfilu.dekoduj(FormatProfilu.zakoduj(testProfil())))
    }

    @Test
    fun zmenaCileSrovnaJenVychoziProdlevu() {
        val sOdezvou = ble.ble!!
        val bez = sOdezvou.copy(sOdezvou = false)
        val novy = ble.copy(ble = null, prodlevaMs = ProfilTiskarny.PRODLEVA_BLE, overeno = true)
        val prvni = novy.sCilem(sOdezvou)
        assertEquals(0, prvni.prodlevaMs)
        assertFalse(prvni.overeno)
        // průvodce přepne na zápis bez odezvy a zpět
        assertEquals(ProfilTiskarny.PRODLEVA_BLE, prvni.sCilem(bez).prodlevaMs)
        assertEquals(0, prvni.sCilem(bez).sCilem(sOdezvou).prodlevaMs)
        // volba obsluhy zůstane
        assertEquals(50, novy.copy(prodlevaMs = 50).sCilem(sOdezvou).prodlevaMs)
        assertEquals(50, prvni.copy(prodlevaMs = 50).sCilem(bez).prodlevaMs)
    }

    @Test
    fun neplatnyProfilSePoznaPredZapisem() {
        assertTrue(FormatProfilu.jePlatny(ble))
        assertFalse(FormatProfilu.jePlatny(testProfil().copy(adresa = "aa:bb:cc:dd:ee:ff")))
        assertFalse(FormatProfilu.jePlatny(testProfil().copy(sirkaBodu = 840)))
        assertFalse(FormatProfilu.jePlatny(testProfil().copy(dotiskNavicMs = -1)))
    }

    @Test
    fun neznamyKlicSeIgnoruje() {
        assertNotNull(upraveny(ble, "novy", "1"))
    }

    @Test
    fun chybyDavajiNull() {
        val pripady = listOf(
            "verze" to "2", "druh" to "USB", "adresa" to "ahoj", "sirkaBodu" to "385", "sirkaBodu" to "248",
            "sirkaBodu" to "840", "paketB" to "19", "paketB" to "513", "prodlevaMs" to "301", "prodlevaMs" to "+1",
            "rezim" to "X", "overeno" to "1", "ble.sluzba" to "x", "ble.sOdezvou" to null, "nazev" to null,
        )
        for ((k, h) in pripady) assertNull(upraveny(ble, k, h), "$k=$h")
        val text = FormatProfilu.zakoduj(ble).decodeToString()
        assertNull(dekoduj(text + "overeno=true\n"), "duplicitní klíč")
        assertNull(dekoduj(text + "bez rovnítka\n"))
        assertNull(dekoduj("druh=BLE\n$text"), "verze není první")
        assertNull(dekoduj(text + "x=" + "a".repeat(FormatProfilu.MAX_BAJTU)), "limit")
        assertNull(FormatProfilu.dekoduj(byteArrayOf(0xC3.toByte())), "neplatné UTF-8")
        // SPP: jen MAC a nikdy ble
        assertNull(upraveny(testProfil(), "adresa", ble.adresa))
        assertNull(upraveny(ble, "druh", "SPP"))
    }

    @Test
    fun novaPoleTamAZpet() {
        for (potvrzuje in listOf(false, true)) {
            for (posun in PosunEscJ.entries) {
                val p = testProfil().copy(potvrzujeKonec = potvrzuje, posunEscJ = posun)
                assertEquals(p, FormatProfilu.dekoduj(FormatProfilu.zakoduj(p)), "$potvrzuje $posun")
            }
        }
    }

    @Test
    fun staryProfilBezNovychKlicuMaVychoziHodnoty() {
        val bez = FormatProfilu.zakoduj(testProfil().copy(potvrzujeKonec = true, posunEscJ = PosunEscJ.SEDI))
            .decodeToString().lines().filterNot { it.startsWith("potvrzujeKonec=") || it.startsWith("posunEscJ=") }
        val p = assertNotNull(dekoduj(bez.joinToString("\n")))
        assertFalse(p.potvrzujeKonec)
        assertEquals(PosunEscJ.NEOVERENO, p.posunEscJ)
    }

    /** Budoucí hodnoty nesmí ve starší verzi smazat tiskárnu: výjimka z pravidla „chyba = null“. */
    @Test
    fun neznamaHodnotaNovychKlicuDaVychozi() {
        for (h in listOf("jednotka360", "sedi", "SEDI ", "", "1")) {
            val p = assertNotNull(upraveny(testProfil(), "posunEscJ", h), "posunEscJ=$h")
            assertEquals(PosunEscJ.NEOVERENO, p.posunEscJ, "posunEscJ=$h")
        }
        for (h in listOf("1", "ano", "TRUE", "True", "", "true ")) {
            val p = assertNotNull(upraveny(testProfil(), "potvrzujeKonec", h), "potvrzujeKonec=$h")
            assertFalse(p.potvrzujeKonec, "potvrzujeKonec=$h")
        }
        assertEquals(true, upraveny(testProfil(), "potvrzujeKonec", "true")?.potvrzujeKonec)
        assertEquals(PosunEscJ.NESEDI, upraveny(testProfil(), "posunEscJ", "NESEDI")?.posunEscJ)
        // ostatní klíče zůstávají přísné
        assertNull(upraveny(testProfil(), "overeno", "1"))
    }

    @Test
    fun duplicitniNovyKlicDaNull() {
        val text = FormatProfilu.zakoduj(testProfil()).decodeToString()
        assertNull(dekoduj(text + "potvrzujeKonec=true\n"))
        assertNull(dekoduj(text + "posunEscJ=SEDI\n"))
    }

    @Test
    fun prikazHvezdickaUSppNastaviPomalyPrenos() {
        val rychly = testProfil().copy(paketB = 256, prodlevaMs = 10)
        for (hvezdicka in listOf(PrikazRastru.ESC_HVEZDICKA_24, PrikazRastru.ESC_HVEZDICKA_8)) {
            val p = rychly.sPrikazem(hvezdicka)
            assertEquals(hvezdicka, p.prikazRastru)
            assertEquals(20, p.paketB)
            assertEquals(25, p.prodlevaMs)
        }
    }

    @Test
    fun prikazHvezdickaPomalejsiPrenosNezhorsi() {
        val pomaly = testProfil().copy(paketB = 20, prodlevaMs = 100)
        val p = pomaly.sPrikazem(PrikazRastru.ESC_HVEZDICKA_24)
        assertEquals(20, p.paketB)
        assertEquals(100, p.prodlevaMs, "pomalejší prodleva zůstane")
        val mensiBlok = testProfil().copy(paketB = 20, prodlevaMs = 0).sPrikazem(PrikazRastru.ESC_HVEZDICKA_8)
        assertEquals(20 to 25, mensiBlok.paketB to mensiBlok.prodlevaMs)
    }

    @Test
    fun navratNaGsPrenosNemeniAPrechodMeziHvezdickamiTake() {
        val pomaly = testProfil().copy(paketB = 20, prodlevaMs = 25, prikazRastru = PrikazRastru.ESC_HVEZDICKA_24)
        val zpet = pomaly.sPrikazem(PrikazRastru.GS_V_0)
        assertEquals(PrikazRastru.GS_V_0, zpet.prikazRastru)
        assertEquals(20 to 25, zpet.paketB to zpet.prodlevaMs)
        // jiná hodnota přenosu (třeba z průvodce) při přechodu mezi dvěma ESC * zůstává
        val jina = testProfil().copy(paketB = 100, prodlevaMs = 5, prikazRastru = PrikazRastru.ESC_HVEZDICKA_24)
        val p = jina.sPrikazem(PrikazRastru.ESC_HVEZDICKA_8)
        assertEquals(100 to 5, p.paketB to p.prodlevaMs)
    }

    @Test
    fun prikazUBleSePrenosNemeni() {
        val p = ble.sPrikazem(PrikazRastru.ESC_HVEZDICKA_24)
        assertEquals(PrikazRastru.ESC_HVEZDICKA_24, p.prikazRastru)
        assertEquals(ble.paketB to ble.prodlevaMs, p.paketB to p.prodlevaMs)
    }

    @Test
    fun ocisteniNazvu() {
        assertEquals("ab c", ocistiNazev("a\u0000b\u202E\u2066 \u200Bc\n"))
        assertEquals("x", ocistiNazev("x\uD800"))
        assertEquals("x", ocistiNazev("x\uDB40\uDC41")) // tag znak (Cf) nad BMP
        assertEquals("😀".repeat(40), ocistiNazev("😀".repeat(50)))
    }

    @Test
    fun toStringBezAdresyANazvu() {
        val s = ble.toString() + ble.ble.toString()
        assertFalse("0f1e" in s)
        assertFalse("PT=II" in s)
        assertFalse("e7810a71" in s)
    }
}
