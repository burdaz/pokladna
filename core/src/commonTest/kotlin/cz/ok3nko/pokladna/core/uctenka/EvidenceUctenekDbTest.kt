package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.vydani.EvidenceUctenekDb
import cz.ok3nko.pokladna.core.vydani.KlasifikaceVydani
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kontrakt portu [EvidenceUctenek] nad DB (docs/35 kap. 5, 10, P10) a testy jen pro DB: zápis v transakci,
 * `Soubeh`, `LimitVydani`, EIČ ani s klíčem `uctenka.eic`, VS z auditu `QR_PO_RESTARTU`, kanál přes adaptér.
 */
class EvidenceUctenekDbTest : EvidenceUctenekKontrakt() {
    private val uklid = mutableListOf<() -> Unit>()

    /** U+200E (kategorie Cf) bez neviditelného znaku ve zdroji. */
    private val lrm = 0x200E.toChar()

    @AfterTest
    fun zavri() {
        uklid.asReversed().forEach { it() }
        uklid.clear()
    }

    override suspend fun priprava(): PripravaUctenek = DbPripravaUctenek.otevri(EetEnvironment.PLAYGROUND, uklid)

    private fun db(prostredi: EetEnvironment = EetEnvironment.PLAYGROUND) = DbPripravaUctenek.otevri(prostredi, uklid)

    private suspend fun DbPripravaUctenek.vydej(t: TrzbaId, kanal: KanalUctenky, popis: String? = null) =
        evidence.zaznamenejVydani(t, kanal, CAS, popis)

    private suspend fun DbPripravaUctenek.vydano(t: TrzbaId, kanal: KanalUctenky = KanalUctenky.PDF): Vydani =
        assertIs<VysledekUctenky.Ok<Vydani>>(vydej(t, kanal)).hodnota

    @Test
    fun prostrediSeBereZTrzbyVObouDb() = runTest {
        for (prostredi in EetEnvironment.entries) {
            val p = db(prostredi)
            assertEquals(prostredi, p.vydano(p.trzba(prostredi = prostredi)).doklad.prostredi)
        }
    }

    @Test
    fun zapisUlozKanalPopisAPoradiJenUPrvnihoVydani() = runTest {
        val p = db()
        val t = p.trzba(polozky = emptyList(), celkem = 5_000)
        p.vydej(t, KanalUctenky.TISK, "  Med  ")
        p.vydej(t, KanalUctenky.EMAIL, "Jiný popis")
        val sql = "SELECT poradi, kanal, cas, coalesce(popis_sortimentu, '-') FROM vydana_uctenka ORDER BY poradi"
        assertEquals(listOf("1|TISK|$CAS|Med", "2|EMAIL|$CAS|-"), p.t.d.radky(sql, 4))
    }

    @Test
    fun neplatnyPopisNicNezapise() = runTest {
        val p = db()
        val t = p.trzba(polozky = emptyList(), celkem = 5_000)
        val neplatne = listOf("", "   ", "a".repeat(101), "a\u0000b", "řádek\nřádek", "x" + lrm + "y")
        for (popis in neplatne) {
            assertEquals(VysledekUctenky.NeplatnyPopis, p.vydej(t, KanalUctenky.PDF, popis), "popis ${popis.length}")
        }
        assertEquals(0L, p.t.pocet("vydana_uctenka"))
    }

    /** Vyhrazený popis uložený starší verzí nebo ze zálohy se na účtence nenavrhne; běžný ano. */
    @Test
    fun vyhrazenyVychoziPopisSeNenavrhne() = runTest {
        val p = db()
        val sluzba = UctenkyService.vytvor(p.evidence, cas = { CAS })
        val t = p.trzba(polozky = emptyList(), celkem = 5_000)
        val pripady = listOf("Spropitné" to null, "Zaokrouhlení" to null, "Med" to "Med")
        for ((ulozeny, navrh) in pripady) {
            p.t.db.konfiguraceQueries.ulozitProdejce(
                "Jan Novák", "12345679", "Medová 1", null, null, ulozeny, null, null, CAS,
            )
            val n = assertIs<VysledekUctenky.Ok<NahledVydani>>(sluzba.pripravit(t, TEXTY)).hodnota
            assertEquals(navrh, n.navrhPopisu, ulozeny)
        }
    }

    @Test
    fun soubehVraciSoubehANicNezapise() = runTest {
        val p = db()
        val t = p.trzba()
        assertTrue(p.pripravSoubeh(t))
        assertEquals(VysledekUctenky.Soubeh, p.vydej(t, KanalUctenky.PDF))
        assertEquals(0L, p.t.pocet("vydana_uctenka"), "transakce se vrátila včetně souběžného zápisu")
        assertEquals(1, p.vydano(t).poradi, "hák se spotřeboval: další vydání projde")
    }

    @Test
    fun jineOmezeniNezamaskujeSeJakoSoubeh() = runTest {
        val p = db()
        val t = p.trzba()
        // jiné porušení než souběh: CHECK délky popisu (275), ne UNIQUE ani trigger pořadí
        p.hak = {
            vydanaUctenkaQueries.vlozit(
                t.hodnota,
                vydanaUctenkaQueries.dalsiPoradi(t.hodnota).executeAsOne(),
                KanalUctenky.DISPLEJ,
                CAS,
                "a".repeat(101),
            )
            p.hak = null
        }
        val v = p.vydej(t, KanalUctenky.PDF)
        assertIs<VysledekUctenky.Chyba>(v, "$v")
        assertEquals(0L, p.t.pocet("vydana_uctenka"))
    }

    @Test
    fun jenOvereniNezapisuje() = runTest {
        val p = db()
        val t = p.trzba()
        val jenOvereni = EvidenceUctenekDb(p.zapis, p.t.db, p.brana, RezimDb.JEN_OVERENI)
        assertEquals(VysledekUctenky.Chyba("JenOvereni"), jenOvereni.zaznamenejVydani(t, KanalUctenky.PDF, CAS, null))
        assertEquals(0L, p.t.pocet("vydana_uctenka"))
        assertEquals(1, assertIs<VysledekUctenky.Ok<Vydani>>(jenOvereni.nacti(t)).hodnota.poradi, "čtení smí")
    }

    @Test
    fun zkouskaBezVlastnihoVzhleduIKdyzJeVDb() = runTest {
        val p = db()
        val t = p.trzba()
        p.nastavPaticku("Stará patička")
        p.nastavKonec(listOf(OdstavecTextu("Vlastní text")))
        val zkouska = EvidenceUctenekDb(p.zapis, p.t.db, p.brana, cistVzhled = false)
        val zapis = assertIs<VysledekUctenky.Ok<Vydani>>(zkouska.zaznamenejVydani(t, KanalUctenky.PDF, CAS, null))
        assertEquals(VzhledUctenky.ZADNY, zapis.hodnota.vzhled)
        assertEquals(VzhledUctenky.ZADNY, assertIs<VysledekUctenky.Ok<Vydani>>(zkouska.nacti(t)).hodnota.vzhled)
        // běžná evidence tytéž údaje čte
        assertEquals(listOf(OdstavecTextu("Vlastní text")), p.vydano(t).vzhled.konec)
    }

    @Test
    fun vzhledJeVNactenemVydaniAVZaznamenanem() = runTest {
        val p = db()
        val t = p.trzba()
        p.nastavKonec(listOf(OdstavecTextu("Dobrou chuť", VelikostTextu.S, true, Zarovnani.VPRAVO)))
        val nacteno = assertIs<VysledekUctenky.Ok<Vydani>>(p.evidence.nacti(t)).hodnota
        val zapsano = p.vydano(t)
        assertEquals(nacteno.vzhled, zapsano.vzhled)
        assertEquals(1, zapsano.vzhled.konec.size)
    }

    @Test
    fun vzhledSeNezapisujeDoVydaniAZmenaSeProjevi() = runTest {
        val p = db()
        val t = p.trzba()
        p.nastavKonec(listOf(OdstavecTextu("První")))
        assertEquals("První", p.vydano(t).vzhled.konec.single().text)
        p.nastavKonec(listOf(OdstavecTextu("Druhý")))
        assertEquals("Druhý", p.vydano(t).vzhled.konec.single().text, "kopie ukáže aktuální vzhled (docs/51 kap. 8.2)")
    }

    @Test
    fun klasifikacePoruseni() {
        val kk = KlasifikaceVydani
        val trigger = 1811
        assertEquals(VysledekUctenky.Soubeh, kk.klasifikuj(kk.KOD_UNIQUE, ""))
        assertEquals(VysledekUctenky.Soubeh, kk.klasifikuj(trigger, "RAISE ${kk.RAISE_PORADI}"))
        assertEquals(VysledekUctenky.Soubeh, kk.klasifikuj(19, "UNIQUE constraint failed: vydana_uctenka.trzba_id"))
        assertEquals(VysledekUctenky.ChybiPopis, kk.klasifikuj(trigger, kk.RAISE_POPIS_POVINNY))
        assertEquals(VysledekUctenky.ChybiPopis, kk.klasifikuj(trigger, kk.RAISE_POPIS_PRVNI))
        assertNull(kk.klasifikuj(275, "CHECK constraint failed"), "CHECK")
        assertNull(kk.klasifikuj(787, "FOREIGN KEY constraint failed"), "FK")
        assertNull(kk.klasifikuj(null, kk.RAISE_PORADI), "bez kódu")
        assertNull(kk.klasifikuj(1, kk.RAISE_PORADI), "jiný než CONSTRAINT")
        assertNull(kk.klasifikuj(trigger, "jiný trigger"))
    }

    @Test
    fun limitNezapisePoradiNad9999() = runTest {
        val p = db()
        val t = p.trzba()
        assertTrue(p.pripravLimit(t))
        assertEquals(VysledekUctenky.LimitVydani, p.vydej(t, KanalUctenky.PDF))
        assertEquals(9_999L, p.t.pocet("vydana_uctenka"))
        assertEquals(10_000, assertIs<VysledekUctenky.Ok<Vydani>>(p.evidence.nacti(t)).hodnota.poradi)
        assertEquals(9_999L, p.t.pocet("vydana_uctenka"), "nouzové čtení nic nezapíše")
    }

    @Test
    fun eicSeNevytiskneAniSeStarymKlicem() = runTest {
        for (prostredi in EetEnvironment.entries) {
            val p = db(prostredi)
            val t = p.trzba(prostredi = prostredi)
            val bezKlice = SestaveniUctenky.sestav(p.vydano(t, KanalUctenky.DISPLEJ), TEXTY)
            // volba zrušená v UV0 (docs/34 kap. 9.3): klíč mohl zůstat v DB nebo ve staré záloze
            p.t.db.konfiguraceQueries.ulozitNastaveni("uctenka.eic", "1")
            val v = p.vydano(t, KanalUctenky.DISPLEJ)
            val text = TextovaUctenka.vykresli(SestaveniUctenky.sestav(v, TEXTY), 48)
            assertTrue(v.doklad.eicPopl.startsWith("CZ"), "tržba EIČ má")
            assertFalse(v.doklad.eicPopl in text, "$prostredi")
            assertFalse("EIČ" in text, "$prostredi")
            assertEquals(TextovaUctenka.vykresli(bezKlice, 48), text, "klíč účtenku nemění")
        }
    }

    @Test
    fun vsPlatbyZAudituQrPoRestartu() = runTest {
        val p = db()
        val kava = listOf(polozka("Káva", 1000, 5_000, 5_000))
        val t = p.trzba(kava, celkem = 5_000, hotove = 0)
        val porad = checkNotNull(p.t.poradTrzby(t.hodnota))
        // vazbu zapisuje prodej (trigger qr_po_restartu hlídá celý řetěz RESTART_RADY, ten kryje test prodeje)
        p.t.sql("DROP TRIGGER qr_po_restartu")
        val vlozeni = "INSERT INTO udalost (cas, typ, detail) VALUES (0, 'QR_PO_RESTARTU', "
        p.t.sql(vlozeni + "'porad=$porad;puvodni=2710000124')")
        p.t.sql(vlozeni + "'odmitnuto;puvodni=2710000125')")
        assertEquals("2710000124", p.vydano(t).doklad.vsPlatby)
        assertNull(p.vydano(p.trzba(kava, celkem = 5_000)).doklad.vsPlatby)
    }

    @Test
    fun zavrenaDbVraciDbNedostupna() = runTest {
        val p = db()
        val t = p.trzba()
        p.brana.zavri()
        assertEquals(VysledekUctenky.DbNedostupna(ZdraviDb.ZAVRENA), p.vydej(t, KanalUctenky.PDF))
        assertEquals(VysledekUctenky.DbNedostupna(ZdraviDb.ZAVRENA), p.evidence.nacti(t))
    }

    @Test
    fun jenDisplejNezakladaKopii() = runTest {
        val p = db()
        val t = p.trzba()
        assertFalse(p.vydano(t, KanalUctenky.DISPLEJ).jeKopie)
        assertFalse(p.vydano(t, KanalUctenky.DISPLEJ).jeKopie)
        assertFalse(p.vydano(t, KanalUctenky.TISK).jeKopie)
        assertTrue(p.vydano(t, KanalUctenky.DISPLEJ).jeKopie)
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
