package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Kombinovaná platba v relaci (docs/50 kap. 2.4, 5). */
class ProdejRelaceKombinovanaTest {
    private val ucet = ParametryQr("19-2000145399/0800", null, true)
    private val celkem = Halere(25_000)
    private val hotove = Halere(10_000)
    private val rezervace = QrRezervace("2710000002", Halere(15_000), celkem, 1_800_000_000L)
    private val operace = HotovostZaQr("2710000002", VlastnikVysledku.QR)

    private fun TestScope.nastav(j: FakeJadro = FakeJadro()): Pair<ProdejRelace, FakeJadro> =
        ProdejRelace(FakeZdroj(j), backgroundScope) to j

    private fun <T> Odpoved<T>.hodnota(): T = (this as Odpoved.Hotova<T>).hodnota

    @Test
    fun rezervaceDostaneHotovostniCast() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervuj = ProdejVysledek.Ok(rezervace)
        assertIs<VysledekRezervace.Ok>(r.rezervujQr(listOf(polozka(250)), celkem, ucet, hotove).hodnota())
        assertEquals(listOf(hotove), j.prodej.rezervujCastHotove)
    }

    @Test
    fun dohledanaRezervaceMusiSouhlasitSRozpadem() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervuj = ProdejVysledek.Chyba("x")
        j.prodej.rezervaceVznikla = rezervace
        val v = r.rezervujQr(listOf(polozka(250)), celkem, ucet, hotove).hodnota()
        assertTrue(assertIs<VysledekRezervace.Ok>(v).dohledana)

        // jiný rozpad téhož celku se nepřivlastní (ani čistá QR)
        val jiny = r.rezervujQr(listOf(polozka(250)), celkem, ucet).hodnota()
        assertIs<ProdejVysledek.RezervaceExistuje>(assertIs<VysledekRezervace.Selhala>(jiny).vysledek)
    }

    @Test
    fun zruseniSProdejemHotovostiNeseCisloAVlastnika() = runTest {
        val (r, j) = nastav()
        assertTrue(r.zrusQrProdejHotove("2710000002", hotove, VlastnikVysledku.QR))
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.QR_PRODEJ_HOTOVE, s.typ)
        assertEquals(operace, s.hotovost)
        assertEquals(hotove, s.celkem)
        assertEquals(listOf("2710000002"), j.prodej.zrusenaSHotovosti)
    }

    @Test
    fun propadlaJdeDoOdmitnuti() = runTest {
        val (r, j) = nastav()
        assertTrue(r.odmitniPropadlouQrProdejHotove("2710000002", hotove, VlastnikVysledku.PRODEJ))
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(VlastnikVysledku.PRODEJ, s.hotovost?.vlastnik)
        assertEquals(listOf("2710000002"), j.prodej.odmitnutaSHotovosti)
        assertTrue(j.prodej.zrusenaSHotovosti.isEmpty())
    }

    @Test
    fun selhaniNeseVlastnika() = runTest {
        val (r, j) = nastav()
        j.prodej.hotovostZaQr = ProdejVysledek.RezervaceNeplatna
        r.zrusQrProdejHotove("2710000002", hotove, VlastnikVysledku.QR)
        runCurrent()
        val s = assertIs<StavProdeje.Selhal>(r.stav.value)
        assertEquals(operace, s.hotovost)
    }

    /** Dokud operace běží, nic dalšího s penězi nezačne; core se zavolá jednou. */
    @Test
    fun behemProdejeHotovostiJeVseOstatniObsazeno() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = rezervace
        j.prodej.branaQr = CompletableDeferred()
        assertTrue(r.zrusQrProdejHotove("2710000002", hotove, VlastnikVysledku.QR))
        runCurrent()
        assertEquals(StavProdeje.Probiha(TypOperace.QR_PRODEJ_HOTOVE, operace), r.stav.value)
        assertFalse(r.zrusQrProdejHotove("2710000002", hotove, VlastnikVysledku.PRODEJ))
        assertFalse(r.zaplacenoQr("2710000002", celkem, hotove))
        assertIs<Odpoved.Obsazeno>(r.zrusQr("2710000002"))
        r.prodejHotove(listOf(polozka(250)), celkem)
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertEquals(operace, assertIs<StavProdeje.Hotovo>(r.stav.value).hotovost, "vlastník prvního stisku")
        assertEquals(listOf("2710000002"), j.prodej.zrusenaSHotovosti)
        assertEquals(listOf(0, 0, 0), listOf(j.prodej.pocetZaplaceno, j.prodej.zrusena.size, j.prodej.pocetProdeju))
    }

    /** Výjimka není „neuloženo“, ale nejasný výsledek; starší tržba téže částky se při ověření nepřivlastní. */
    @Test
    fun vyjimkaJeNejasnaAStaraTrzbaSeNeprivlastni() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(7, "2710000007", hotove))
        j.prodej.vyjimkaPriHotovostiZaQr = IllegalStateException("x")
        r.zrusQrProdejHotove("2710000002", hotove, VlastnikVysledku.QR)
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.QR_PRODEJ_HOTOVE, operace), r.stav.value)
        r.overZnovu()
        runCurrent()
        assertEquals(operace, assertIs<StavProdeje.Selhal>(r.stav.value).hotovost)
    }

    /** Po chybě se za výsledek vydá jen nový prodej přesně na hotovostní část, ne jiná tržba. */
    @Test
    fun dohledaniPrijmeJenProdejNaHotovostniCast() = runTest {
        for (cizi in listOf(hotova(8, "2710000008", celkem), hotovoStorno(8, 10_000), hotova(8, "2710000008"))) {
            val (r, j) = nastav()
            j.prodej.hotovostZaQr = ProdejVysledek.Chyba("x")
            j.prodej.posledniPoHotovostiZaQr = ProdejVysledek.Ok(cizi)
            r.zrusQrProdejHotove("2710000002", hotove, VlastnikVysledku.QR)
            runCurrent()
            assertIs<StavProdeje.Selhal>(r.stav.value, "${cizi.typ} ${cizi.celkem}")
        }
        val (r, j) = nastav()
        j.prodej.hotovostZaQr = ProdejVysledek.Chyba("x")
        j.prodej.posledniPoHotovostiZaQr = ProdejVysledek.Ok(hotova(8, "2710000008", hotove))
        r.odmitniPropadlouQrProdejHotove("2710000002", hotove, VlastnikVysledku.PRODEJ)
        runCurrent()
        assertTrue(assertIs<StavProdeje.Hotovo>(r.stav.value).dohledana)
    }

    /** Bez přečtené poslední tržby by se nejasný výsledek nedal dohledat: core se vůbec nezavolá. */
    @Test
    fun bezPosledniTrzbySeProdejNezacne() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Chyba("cteni")
        r.zrusQrProdejHotove("2710000002", hotove, VlastnikVysledku.QR)
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
        assertTrue(j.prodej.zrusenaSHotovosti.isEmpty())
    }

    @Test
    fun nejasnyVysledekSeOveriPodleCastkyHotovosti() = runTest {
        val (r, j) = nastav()
        j.prodej.hotovostZaQr = ProdejVysledek.Chyba("x")
        j.prodej.posledniPoHotovostiZaQr = ProdejVysledek.Chyba("cteni")
        r.zrusQrProdejHotove("2710000002", hotove, VlastnikVysledku.QR)
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.QR_PRODEJ_HOTOVE, operace), r.stav.value)

        // commit přece proběhl: nová tržba na hotovostní část
        j.prodej.posledni = ProdejVysledek.Ok(hotova(8, "2710000008", hotove))
        r.overZnovu()
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertTrue(s.dohledana)
        assertEquals(operace, s.hotovost)
    }
}
