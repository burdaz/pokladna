package cz.ok3nko.pokladna.core.uctenka

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UctenkyServiceTest {
    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += "$severity $tag $message ${throwable?.let { "THROWABLE" } ?: ""}"
        }
    }

    private val fake = FakeEvidenceUctenek()
    private val zachyt = Zachyt()
    private val sluzba = UctenkyService.vytvor(
        fake,
        cas = { 1_800_000_000L },
        logger = Logger(StaticConfig(Severity.Verbose, listOf(zachyt)), "x"),
    )

    private fun text(v: VydanaUctenka) = TextovaUctenka.vykresli(v.uctenka, 32)

    private suspend fun vydej(t: TrzbaId, k: KanalUctenky = KanalUctenky.PDF, popis: String? = null) =
        assertIs<VysledekUctenky.Ok<VydanaUctenka>>(sluzba.vydej(t, k, popis, TEXTY)).hodnota

    @Test
    fun vydaniZaznamenaAUctenkuSestavi() = runTest {
        val t = fake.trzba()
        val v = vydej(t)
        assertEquals(1, v.poradi)
        assertTrue(v.zaznamenano)
        val s = text(v)
        assertTrue(s.contains("Včelařství Novák"))
        assertTrue(s.contains("Med květový 500 g"))
        assertFalse(s.contains("KOPIE"))
        assertFalse(v.jeKopie)
        assertEquals(1, fake.pocetZapisu)
    }

    /** Kopie podle evidence (U3): druhé vydání kanálem tisku i nouzové vydání nesou `jeKopie`. */
    @Test
    fun jeKopieVeVydaneUctence() = runTest {
        val t = fake.trzba()
        assertFalse(vydej(t, KanalUctenky.TISK).jeKopie)
        assertTrue(vydej(t, KanalUctenky.TISK).jeKopie)
        fake.zapis = VysledekUctenky.Chyba("X")
        assertTrue(vydej(fake.trzba(), KanalUctenky.TISK).jeKopie)
    }

    @Test
    fun kopieUkazujeAktualniProdejceAOpravenyRozpadPlatby() = runTest {
        val t = fake.trzba(celkem = 36_000, hotove = 36_000)
        assertTrue(text(vydej(t)).contains("Zaplaceno hotově\n"))
        fake.zmenProdejce("Nový prodejce")
        fake.opravPlatbu(t, hotove = 6_000)
        val kopie = text(vydej(t))
        assertTrue(kopie.contains("KOPIE"))
        assertTrue(kopie.contains("Nový prodejce"))
        assertFalse(kopie.contains("Včelařství"))
        assertTrue(kopie.contains("Zaplaceno hotově" + " ".repeat(8) + "60,00 Kč"), kopie)
        assertTrue(kopie.contains("Zaplaceno převodem (QR)\n"), kopie)
    }

    @Test
    fun nouzoveVydaniPriChybeZapisu() = runTest {
        val t = fake.trzba()
        fake.zapis = VysledekUctenky.DbNedostupna(ZdraviDb.ZAVRENA)
        val v = vydej(t)
        assertFalse(v.zaznamenano)
        assertNull(v.poradi)
        assertTrue(text(v).startsWith("=".repeat(32) + "\n             KOPIE"), "nouzové vydání nese KOPIE")
        fake.zapis = VysledekUctenky.Chyba("SQLiteException")
        assertFalse(vydej(t).zaznamenano)
    }

    @Test
    fun nouzoveVydaniLogujeJenTypAIdTrzby() = runTest {
        val t = fake.trzba()
        fake.zapis = VysledekUctenky.Chyba("SQLiteException")
        vydej(t)
        val log = zachyt.zaznamy.joinToString("\n")
        assertTrue(log.contains("trzba=${t.hodnota}"), log)
        assertFalse(log.contains("Včelařství") || log.contains("2710000"), log)
    }

    @Test
    fun nouzoveVydaniPouzijeZadanyPopisKdyzNebyl() = runTest {
        val t = fake.trzba(polozky = emptyList(), celkem = 5_000)
        fake.zapis = VysledekUctenky.Chyba("X")
        val s = text(vydej(t, popis = "  Med  "))
        assertTrue(s.contains("Med "), s)
    }

    @Test
    fun selheleZapisiICteniVratiPuvodniChybu() = runTest {
        val t = fake.trzba()
        fake.zapis = VysledekUctenky.DbNedostupna(ZdraviDb.POSKOZENA)
        fake.cteni = VysledekUctenky.Chyba("X")
        assertEquals(VysledekUctenky.DbNedostupna(ZdraviDb.POSKOZENA), sluzba.vydej(t, KanalUctenky.PDF, null, TEXTY))
    }

    @Test
    fun vyjimkaPriNouzovemCteniSeNeposouva() = runTest {
        val t = fake.trzba()
        fake.zapis = VysledekUctenky.Chyba("X")
        fake.cteniVyhodi = IllegalStateException("tajné údaje 2710000123")
        assertEquals(VysledekUctenky.Chyba("X"), sluzba.vydej(t, KanalUctenky.PDF, null, TEXTY))
        assertFalse(zachyt.zaznamy.joinToString().contains("tajné"), "zpráva výjimky se nelogují")
    }

    @Test
    fun jinaChybaNeniNouzoveVydani() = runTest {
        val t = fake.trzba()
        fake.zapis = VysledekUctenky.Soubeh
        assertEquals(VysledekUctenky.Soubeh, sluzba.vydej(t, KanalUctenky.PDF, null, TEXTY))
        assertEquals(1, fake.pocetNacteni, "jen předběžné čtení, nouzové vydání jen při DbNedostupna a Chyba")
        fake.zapis = null
        assertEquals(VysledekUctenky.TrzbaNeexistuje, sluzba.vydej(TrzbaId(77), KanalUctenky.PDF, null, TEXTY))
        fake.bezProdejce()
        fake.zapis = null
        assertEquals(VysledekUctenky.ProdejceNenastaven, sluzba.vydej(t, KanalUctenky.PDF, null, TEXTY))
    }

    @Test
    fun limitVydaniSeVratiUIABezNouzovehoVydani() = runTest {
        val t = fake.trzba()
        fake.zapis = VysledekUctenky.LimitVydani
        assertEquals(VysledekUctenky.LimitVydani, sluzba.vydej(t, KanalUctenky.PDF, null, TEXTY))
        assertEquals(1, fake.pocetNacteni, "jen předběžné čtení, nouzové vydání se nepoužije")
    }

    @Test
    fun neplatnyPopisSeNezapise() = runTest {
        val t = fake.trzba(polozky = emptyList(), celkem = 5_000)
        for (popis in listOf("", "   ", "x".repeat(101), "Med" + Char(0x200B) + "ový", "Med\nový")) {
            assertEquals(VysledekUctenky.NeplatnyPopis, sluzba.vydej(t, KanalUctenky.PDF, popis, TEXTY), popis)
        }
        assertEquals(0, fake.pocetZapisu)
    }

    @Test
    fun chybejiciPopisPrijdeZPortu() = runTest {
        val t = fake.trzba(polozky = emptyList(), celkem = 5_000)
        assertEquals(VysledekUctenky.ChybiPopis, sluzba.vydej(t, KanalUctenky.PDF, null, TEXTY))
    }

    @Test
    fun pripravitBezPolozekChtePopisAPouzijeVychozi() = runTest {
        val t = fake.trzba(polozky = emptyList(), celkem = 5_000)
        val n = assertIs<VysledekUctenky.Ok<NahledVydani>>(sluzba.pripravit(t, TEXTY)).hodnota
        assertEquals(NahledVydani(jeKopie = false, potrebaPopisu = true, navrhPopisu = null), n)
        vydej(t, popis = "Med")
        val po = assertIs<VysledekUctenky.Ok<NahledVydani>>(sluzba.pripravit(t, TEXTY)).hodnota
        assertTrue(po.jeKopie)
        assertFalse(po.potrebaPopisu)
    }

    @Test
    fun stornoBezPolozekBezPopisuSeVydaSVychozimPopisem() = runTest {
        val t = fake.trzbaStorno(emptyList(), -5_000, "2710000100")
        val popis = "Vrácení k dokladu č. 2710000100"
        assertEquals(NahledVydani(jeKopie = false, potrebaPopisu = false, navrhPopisu = popis), nahled(t))
        val s = text(vydej(t))
        assertTrue(s.contains("Vrácení k dokladu č."), s)
        val kopie = text(vydej(t))
        assertTrue(kopie.contains("KOPIE") && kopie.contains("Vrácení k dokladu č."), kopie)
        val bezVazby = fake.trzbaStorno(emptyList(), -5_000, null)
        assertEquals("Vrácení", nahled(bezVazby).navrhPopisu)
        assertTrue(text(vydej(bezVazby)).contains("Vrácení"))
    }

    @Test
    fun stornoNepouzijeVychoziPopisProdejce() = runTest {
        fake.nastavVychoziPopis("Med a svíčky")
        val t = fake.trzbaStorno(emptyList(), -5_000, null)
        assertEquals("Vrácení", nahled(t).navrhPopisu)
        val p = fake.trzba(polozky = emptyList(), celkem = 5_000)
        assertEquals("Med a svíčky", nahled(p).navrhPopisu)
    }

    private suspend fun nahled(t: TrzbaId) =
        assertIs<VysledekUctenky.Ok<NahledVydani>>(sluzba.pripravit(t, TEXTY)).hodnota

    @Test
    fun pripravitNicNezapisuje() = runTest {
        val t = fake.trzba()
        sluzba.pripravit(t, TEXTY)
        assertEquals(0, fake.pocetZapisu)
        assertEquals(VysledekUctenky.TrzbaNeexistuje, sluzba.pripravit(TrzbaId(5), TEXTY))
    }

    @Test
    fun toStringBezCitlivychUdaju() {
        val v = VydanaUctenka(SestaveniUctenky.sestav(vydani(), TEXTY), 2, true, false)
        assertFalse(v.toString().contains("Novák"))
        assertFalse(NahledVydani(true, false, "Med").toString().contains("Med"))
    }
}
