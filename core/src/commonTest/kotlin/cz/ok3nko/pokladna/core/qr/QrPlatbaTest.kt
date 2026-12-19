package cz.ok3nko.pokladna.core.qr

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.RezervaceQr
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Fasáda QR platby (docs/34 kap. 4.4). */
class QrPlatbaTest {
    private val ucet = "19-2000145399/0800"

    private fun rezervace(castka: Long = 4_500, porad: String = "2700000001") =
        RezervaceQr(porad, Halere(castka), Halere(castka + 1_000), 1_800_000_000)

    private fun ok(v: VysledekQrPlatby) = assertIs<VysledekQrPlatby.Ok>(v)

    /** Text pod QR musí odpovídat tomu, co je ve SPAYD (částka, VS, účet). */
    @Test
    fun textPodQrOdpovidaSpayd() {
        for (castka in listOf(1L, 4_500L, 48_050L, 123_456_789L, Spayd.MAX_CASTKA_HAL)) {
            val r = rezervace(castka)
            val v = ok(QrPlatba.sestav(ucet, r, "Dík za nákup", EetEnvironment.PRODUKCE))
            val pole = v.spayd.split("*").drop(2).associate { it.substringBefore(':') to it.substringAfter(':') }
            val am = pole.getValue("AM")
            assertEquals(castka, am.substringBefore('.').toLong() * 100 + am.substringAfter('.').toLong())
            assertEquals(v.castka.hodnota, castka)
            assertEquals(pole.getValue("X-VS"), v.vs)
            assertEquals("2700000001", v.vs)
            assertEquals("CZK", pole.getValue("CC"))
            assertEquals("DIK ZA NAKUP", pole.getValue("MSG"))
            // účet pod QR = účet ze SPAYD (IBAN → české číslo)
            assertEquals("CZ6508000000192000145399", pole.getValue("ACC"))
            assertEquals(ucet, v.ucet)
            assertEquals(v.matice.velikost, 17 + 4 * v.matice.verze)
        }
    }

    @Test
    fun okamzitaPlatbaVychoziZapnutaAVypnuta() {
        val vychozi = ok(QrPlatba.sestav(ucet, rezervace(), "Med", EetEnvironment.PRODUKCE))
        assertTrue(vychozi.spayd.contains("*CC:CZK*PT:IP*MSG:MED*X-VS:"))
        val vypnuta = ok(QrPlatba.sestav(ucet, rezervace(), "Med", EetEnvironment.PRODUKCE, okamzitaPlatba = false))
        assertFalse(vypnuta.spayd.contains("PT:"))
        // text pod QR se nemění
        assertEquals(vychozi.ucet, vypnuta.ucet)
        assertEquals(vychozi.castka, vypnuta.castka)
        assertEquals(vychozi.vs, vypnuta.vs)
    }

    @Test
    fun matriceOdpovidaKodru() {
        val v = ok(QrPlatba.sestav("CZ6508000000192000145399", rezervace(), null, EetEnvironment.PRODUKCE))
        val primo = assertIs<VysledekQr.Ok>(QrKoder.koduj(v.spayd)).matice
        assertEquals(primo.verze, v.matice.verze)
        for (y in 0 until primo.velikost) for (x in 0 until primo.velikost) assertEquals(primo[x, y], v.matice[x, y])
    }

    @Test
    fun playgroundMaPredponuTest() {
        val p = ok(QrPlatba.sestav(ucet, rezervace(), "Med", EetEnvironment.PLAYGROUND))
        assertTrue(p.spayd.contains("*MSG:TEST MED*"))
        val prod = ok(QrPlatba.sestav(ucet, rezervace(), "Med", EetEnvironment.PRODUKCE))
        assertTrue(prod.spayd.contains("*MSG:MED*"))
    }

    @Test
    fun ucetNenastavenANeplatny() {
        val r = rezervace()
        for (t in listOf(null, "", "   ")) {
            assertEquals(VysledekQrPlatby.UcetNenastaven, QrPlatba.sestav(t, r, null, EetEnvironment.PRODUKCE))
            assertEquals(VysledekQrPlatby.UcetNenastaven, QrPlatba.overPredRezervaci(t, Halere(100)))
        }
        for (t in listOf("neplatny", "CZ6608000000192000145399", "DE89370400440532013000", "20-2000145399/0800")) {
            assertEquals(VysledekQrPlatby.UcetNeplatny, QrPlatba.sestav(t, r, null, EetEnvironment.PRODUKCE), t)
            assertEquals(VysledekQrPlatby.UcetNeplatny, QrPlatba.overPredRezervaci(t, Halere(100)), t)
        }
    }

    @Test
    fun overPredRezervaci() {
        assertNull(QrPlatba.overPredRezervaci(ucet, Halere(1)))
        assertNull(QrPlatba.overPredRezervaci(ucet, Halere(Spayd.MAX_CASTKA_HAL)))
        assertEquals(
            VysledekQrPlatby.Spayd(ChybaSpayd.CASTKA_NEKLADNA),
            QrPlatba.overPredRezervaci(ucet, Halere(0)),
        )
        assertEquals(
            VysledekQrPlatby.Spayd(ChybaSpayd.CASTKA_NAD_LIMIT),
            QrPlatba.overPredRezervaci(ucet, Halere(Spayd.MAX_CASTKA_HAL + 1)),
        )
    }

    @Test
    fun sestavPredaChybuSpaydu() {
        assertEquals(
            VysledekQrPlatby.Spayd(ChybaSpayd.VS_FORMAT),
            QrPlatba.sestav(ucet, rezervace(porad = "123"), null, EetEnvironment.PRODUKCE),
        )
        assertEquals(
            VysledekQrPlatby.Spayd(ChybaSpayd.CASTKA_NAD_LIMIT),
            QrPlatba.sestav(ucet, rezervace(Spayd.MAX_CASTKA_HAL + 1), null, EetEnvironment.PRODUKCE),
        )
    }

    @Test
    fun toStringBezSpaydu() {
        val v = ok(QrPlatba.sestav(ucet, rezervace(), "Med", EetEnvironment.PRODUKCE))
        for (s in listOf(v.toString(), v.matice.toString())) {
            assertFalse(s.contains("SPD"), s)
            assertFalse(s.contains("CZ65"), s)
            assertFalse(s.contains("2000145399"), s)
        }
    }

    /** docs/45 kap. 3.6: ukázka nenese SPAYD, účet, částku ani VS – ani s platným IBAN a jakýmkoli prostředím. */
    @Test
    fun ukazkaNenesePlatebniUdaje() {
        for (prostredi in EetEnvironment.entries) {
            val v = ok(QrPlatba.ukazka(ucet, rezervace(4_500, "2700000001"), "Dík za nákup", prostredi))
            assertEquals("ZKUSEBNI REZIM - NELZE ZAPLATIT", v.spayd)
            assertEquals(QrPlatba.TEXT_UKAZKY, v.spayd)
            assertFalse(v.spayd.contains("SPD"))
            assertFalse(v.spayd.contains("CZ65"))
            assertFalse(v.spayd.contains("2000145399"))
            assertFalse(v.spayd.contains("2700000001"))
            assertFalse(v.spayd.contains("45"))
            assertEquals("ukázka", v.ucet)
            assertFalse(v.toString().contains("CZ65"))
        }
    }

    @Test
    fun ukazkaFungujeBezUctuAStejnaProVsechnyVstupy() {
        val a = ok(QrPlatba.ukazka(null, rezervace(1), null, EetEnvironment.PLAYGROUND))
        val b = ok(QrPlatba.ukazka(ucet, rezervace(99_900), "x", EetEnvironment.PRODUKCE, okamzitaPlatba = false))
        assertEquals(a.spayd, b.spayd)
        assertEquals(a.matice.velikost, b.matice.velikost)
    }
}
