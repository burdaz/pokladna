package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** `VzhledUctenkyService` nad DB: čtení, uložení v jedné transakci a vynulování staré patičky (docs/51 kap. 3, 8.4). */
class VzhledUctenkyServiceTest {
    private val uklid = mutableListOf<() -> Unit>()

    @AfterTest
    fun zavri() {
        uklid.asReversed().forEach { it() }
        uklid.clear()
    }

    private fun db() = DbPripravaUctenek.otevri(EetEnvironment.PLAYGROUND, uklid)

    private fun sluzba(p: DbPripravaUctenek, rezim: RezimDb = RezimDb.PLNY) =
        VzhledUctenkyDb(p.zapis, p.t.db, p.brana, rezim, { CAS })

    private fun klic(p: DbPripravaUctenek) = p.t.d.radky(
        "SELECT hodnota FROM nastaveni WHERE klic = 'uctenka.text.konec'",
        1,
    )

    private fun paticka(p: DbPripravaUctenek) = p.t.d.radky("SELECT coalesce(text_paticka, '-') FROM prodejce", 1)

    private val ahoj = OdstavecTextu("Dobrou chut", VelikostTextu.L, tucne = true, zarovnani = Zarovnani.STRED)

    private suspend fun VzhledUctenkyService.nactiOk() = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(nacti()).hodnota

    @Test
    fun nactiBezUlozeniNicNeniAleStaraPateckaJeZaloznimOdstavcem() = runTest {
        val p = db()
        val s = sluzba(p)
        assertEquals(VzhledUctenky.ZADNY, s.nactiOk())
        p.nastavPaticku("Děkujeme")
        assertEquals(VzhledUctenky(listOf(OdstavecTextu("Děkujeme"))), s.nactiOk())
    }

    @Test
    fun zaloznePateckaSNepovolenymiZnakyNeniNaUctence() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Smajlík 😀")
        assertEquals(VzhledUctenky.ZADNY, s.nactiOk())
        p.nastavPaticku("Děkujeme § °")
        assertEquals(VzhledUctenky(listOf(OdstavecTextu("Děkujeme § °"))), s.nactiOk())
    }

    @Test
    fun ulozTextyZapisKlicANulujePatickuVJedneTransakci() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(listOf(ahoj)))
        assertEquals(listOf("T1;L1C11:Dobrou chut"), klic(p))
        assertEquals(listOf("-"), paticka(p))
        assertEquals(VzhledUctenky(listOf(ahoj)), s.nactiOk())
        // zbytek prodejce je beze změny
        assertEquals(
            listOf("Včelařství Novák|12345678|Medová 1|$CAS"),
            p.t.d.radky("SELECT jmeno, ico, adresa, zmeneno FROM prodejce", 4),
        )
    }

    @Test
    fun zapisKlicePrijmeNormalizovanyText() = runTest {
        val p = db()
        val s = sluzba(p)
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(listOf(OdstavecTextu("  a  \r\n b  "), OdstavecTextu(" "))))
        assertEquals(listOf("T1;M0C4:a\n b"), klic(p))
        assertEquals(listOf(OdstavecTextu("a\n b")), s.nactiOk().konec)
    }

    @Test
    fun prazdnySeznamJeVyslovnePrazdnyKonecBezZaloznihoHodnoty() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(emptyList()))
        assertEquals(listOf("T1"), klic(p))
        assertEquals(listOf("-"), paticka(p))
        assertEquals(VzhledUctenky.ZADNY, s.nactiOk())
    }

    @Test
    fun uzNulovanaPateckaSeNeprepisujeAZmenenoSeNemeni() = runTest {
        val p = db()
        val s = sluzba(p)
        p.t.sql("UPDATE prodejce SET zmeneno = 5")
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(listOf(ahoj)))
        assertEquals(listOf("5"), p.t.d.radky("SELECT zmeneno FROM prodejce", 1))
    }

    @Test
    fun ulozeniBezProdejceJenZapisKlic() = runTest {
        val p = db()
        val s = sluzba(p)
        p.bezProdejce()
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(listOf(ahoj)))
        assertEquals(1, klic(p).size)
        assertEquals(0L, p.t.pocet("prodejce"))
    }

    @Test
    fun neplatneUdajeNicNezapisou() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        val v = s.ulozTexty(listOf(OdstavecTextu("ok"), OdstavecTextu("a😀")))
        assertEquals(VysledekVzhledu.NeplatneUdaje(listOf(ChybaVzhledu.ZnakMimoSadu(1, 1))), v)
        assertEquals(emptyList(), klic(p))
        assertEquals(listOf("Stará patička"), paticka(p))
    }

    @Test
    fun jenOvereniNicNezapise() = runTest {
        val p = db()
        val s = sluzba(p, RezimDb.JEN_OVERENI)
        p.nastavPaticku("Stará patička")
        assertEquals(VysledekVzhledu.JenOvereni, s.ulozTexty(listOf(ahoj)))
        assertEquals(emptyList(), klic(p))
        assertEquals(listOf("Stará patička"), paticka(p))
    }

    @Test
    fun selhaniVynulovaniPatickyVratiCelouTransakci() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        p.t.sql("CREATE TRIGGER test_blok_prodejce BEFORE UPDATE ON prodejce BEGIN SELECT RAISE(ABORT, 'test'); END")
        assertIs<VysledekVzhledu.Chyba>(s.ulozTexty(listOf(ahoj)))
        assertEquals(emptyList(), klic(p), "klíč se vrátil s transakcí")
        assertEquals(listOf("Stará patička"), paticka(p))
    }

    @Test
    fun poskozenaHodnotaVNacteni() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        p.poskodKonec()
        val v = s.nactiOk()
        assertTrue(v.poskozeno)
        assertEquals(emptyList(), v.konec)
    }

    @Test
    fun vysledkyBezTextu() {
        assertEquals("VysledekVzhledu.Ok", VysledekVzhledu.Ok(VzhledUctenky(listOf(ahoj))).toString())
        assertTrue(!VzhledUctenky(listOf(ahoj)).toString().contains("Dobrou"))
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
