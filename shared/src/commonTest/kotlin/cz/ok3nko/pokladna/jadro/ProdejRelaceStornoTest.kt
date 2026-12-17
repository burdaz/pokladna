package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Storno v automatu operací s tržbou (docs/36 kap. 2.7, 4.2 bod 5). */
class ProdejRelaceStornoTest {
    private val puvodni = TrzbaId(5)
    private val castka = Halere(10_000)

    private fun TestScope.nastav(j: FakeJadro = FakeJadro()): Pair<ProdejRelace, FakeJadro> =
        ProdejRelace(FakeZdroj(j), backgroundScope) to j

    @Test
    fun stornoJeHotovoSTypemAZapornouCastkou() = runTest {
        val (r, j) = nastav()
        assertTrue(r.storno(puvodni, castka, ZpusobVraceni.HOTOVE))
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.STORNO, s.typ)
        assertEquals(Halere(-10_000), s.celkem)
        assertEquals(TypTrzby.STORNO, s.trzba.typ)
        assertEquals(listOf(Triple(puvodni, castka, ZpusobVraceni.HOTOVE)), j.prodej.stornoVolani)
    }

    @Test
    fun zpusobVraceniSePredaJadru() = runTest {
        val (r, j) = nastav()
        r.storno(puvodni, Halere(2_450), ZpusobVraceni.PREVOD)
        runCurrent()
        assertEquals(ZpusobVraceni.PREVOD, j.prodej.stornoVolani.single().third)
        assertEquals(Halere(2_450), j.prodej.stornoVolani.single().second)
    }

    @Test
    fun vsechnyStornoNelzeJsouSelhal() = runTest {
        for (duvod in DuvodStorna.entries) {
            val (r, j) = nastav()
            j.prodej.stornoVysledek = ProdejVysledek.StornoNelze(duvod)
            r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
            runCurrent()
            val s = assertIs<StavProdeje.Selhal>(r.stav.value)
            assertEquals(TypOperace.STORNO, s.typ)
            assertEquals(ProdejVysledek.StornoNelze(duvod), s.vysledek)
        }
    }

    @Test
    fun neplatnaDataAProstrediNepovolenoJsouSelhalBezDohledani() = runTest {
        for (v in listOf(ProdejVysledek.NeplatnaData, ProdejVysledek.ProstrediNepovoleno)) {
            val (r, j) = nastav()
            j.prodej.stornoVysledek = v
            r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
            runCurrent()
            assertEquals(StavProdeje.Selhal(v, TypOperace.STORNO), r.stav.value)
        }
    }

    @Test
    fun dvojityStiskJeJednoVolani() = runTest {
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        assertTrue(r.storno(puvodni, castka, ZpusobVraceni.HOTOVE))
        assertFalse(r.storno(puvodni, castka, ZpusobVraceni.HOTOVE))
        runCurrent()
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertEquals(1, j.prodej.stornoVolani.size)
        assertEquals(1, j.prodej.maxSoucasne)
    }

    @Test
    fun poChybeSeStornoDohledaPresPosledniTrzbu() = runTest {
        val (r, j) = nastav()
        j.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
        j.prodej.posledniPoStornu = ProdejVysledek.Ok(hotovoStorno(11, 10_000))
        r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertTrue(s.dohledana)
        assertEquals(11L, s.trzba.id.hodnota)
        assertEquals(TypOperace.STORNO, s.typ)
    }

    @Test
    fun poDbNedostupnaSeStornoDohledaStejne() = runTest {
        val (r, j) = nastav()
        j.prodej.stornoVysledek = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        j.prodej.posledniPoStornu = ProdejVysledek.Ok(hotovoStorno(11, 10_000))
        r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        assertTrue(assertIs<StavProdeje.Hotovo>(r.stav.value).dohledana)
    }

    @Test
    fun dohledanaTrzbaJinehoTypuNeboCastkyNeniStorno() = runTest {
        // nová tržba, která se nehodí (prodej, jiná částka) = storno nevzniklo
        for (jina in listOf(hotova(11, "2710000011", Halere(-10_000)), hotovoStorno(11, 5_000))) {
            val (r, j) = nastav()
            j.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
            j.prodej.posledniPoStornu = ProdejVysledek.Ok(jina)
            r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
            runCurrent()
            assertIs<StavProdeje.Selhal>(r.stav.value)
        }
    }

    @Test
    fun beztrzbyPoChybeJeSelhalNeNejasny() = runTest {
        val (r, j) = nastav()
        j.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
        r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
    }

    @Test
    fun vyjimkaPoZakladuJeNejasnyAOverZnovuStornoNajde() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), r.stav.value)
        // storno se mezitím uložilo: Ověřit znovu ho najde
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(12, 10_000))
        r.overZnovu()
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertTrue(s.dohledana)
        assertEquals(TypOperace.STORNO, s.typ)
    }

    @Test
    fun nejasneStornoBlokujeDalsiStorno() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        j.prodej.vyjimkaPriStornu = null
        assertFalse(r.storno(puvodni, castka, ZpusobVraceni.HOTOVE))
        runCurrent()
        assertEquals(1, j.prodej.stornoVolani.size)
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), r.stav.value)
    }

    @Test
    fun stornoBehemOperaceQrJeObsazeno() = runTest {
        // rezervace QR právě běží pod Mutex: storno se nezahodí tiše, ale odmítne (UI: „Dokončete předchozí operaci“)
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        val ucet = ParametryQr("19-2000145399/0800", null, true)
        val rez = async { r.rezervujQr(listOf(polozka()), Halere(10_000), ucet) }
        runCurrent()
        assertEquals(StavProdeje.Probiha(TypOperace.QR_REZERVACE), r.stav.value)
        assertFalse(r.storno(puvodni, castka, ZpusobVraceni.HOTOVE))
        j.prodej.branaQr!!.complete(Unit)
        rez.await()
        assertTrue(j.prodej.stornoVolani.isEmpty())
    }

    @Test
    fun stornoSOtevrenouRezervaciQrJdeProtozeNicNebezi() = runTest {
        // otevřená (nezpracovávaná) rezervace není běžící operace: storno projde, rezervaci nechává core
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        assertTrue(r.storno(puvodni, castka, ZpusobVraceni.HOTOVE))
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(qrRezervace().poradCis, j.prodej.rezervace?.poradCis)
    }

    @Test
    fun nepreveztyHotovoProdejeOdmitneStorno() = runTest {
        val (r, j) = nastav()
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertFalse(r.storno(puvodni, castka, ZpusobVraceni.HOTOVE))
        assertTrue(j.prodej.stornoVolani.isEmpty())
    }

    @Test
    fun behStornaNepustiProdej() = runTest {
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertEquals(0, j.prodej.pocetProdeju)
        assertEquals(StavProdeje.Probiha(TypOperace.STORNO), r.stav.value)
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r.stav.value)
    }

    @Test
    fun poSelhaniJeStornoZnovuMozne() = runTest {
        val (r, j) = nastav()
        j.prodej.stornoVysledek = ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK)
        r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        j.prodej.stornoVysledek = ProdejVysledek.Ok(hotovoStorno(13, 5_000))
        assertTrue(r.storno(puvodni, Halere(5_000), ZpusobVraceni.HOTOVE))
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r.stav.value)
    }

    @Test
    fun hotovoStornoNeniZmenaRezervace() = runTest {
        val (r, _) = nastav()
        val pred = r.zmenaRezervace.value
        r.storno(puvodni, castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        assertEquals(pred, r.zmenaRezervace.value)
    }
}
