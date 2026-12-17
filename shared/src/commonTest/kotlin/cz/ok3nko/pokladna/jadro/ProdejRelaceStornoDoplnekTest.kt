@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Storno v automatu operací – doplněk k [ProdejRelaceStornoTest] (docs/36 kap. 2.7, 4.2 bod 5 a 8): `Obsazeno` u všech
 * blokujících stavů, nepřevzatý `Hotovo`, oddělení výsledků storna a prodeje, dohledání a `overZnovu`.
 */
class ProdejRelaceStornoDoplnekTest {
    private val puvodni = TrzbaId(5)
    private val castka = Halere(10_000)
    private val ucet = ParametryQr(null, null, true)

    private fun TestScope.nastav(j: FakeJadro = FakeJadro()): Pair<ProdejRelace, FakeJadro> =
        ProdejRelace(FakeZdroj(j), backgroundScope) to j

    private fun ProdejRelace.stornuj(c: Halere = castka) = storno(puvodni, c, ZpusobVraceni.HOTOVE)

    // --- Obsazeno: storno se nespustí a jádro se nevolá ---

    @Test
    fun stornoBehemBeziciProdejeJeObsazenoAProdejDobehne() = runTest {
        val (r, j) = nastav()
        j.prodej.brana = CompletableDeferred()
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertEquals(StavProdeje.Probiha(TypOperace.PRODEJ_HOTOVE), r.stav.value)
        assertFalse(r.stornuj())
        // stav běžícího prodeje se nepřepsal
        assertEquals(StavProdeje.Probiha(TypOperace.PRODEJ_HOTOVE), r.stav.value)
        j.prodej.brana!!.complete(Unit)
        runCurrent()
        assertEquals(TypOperace.PRODEJ_HOTOVE, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
        assertTrue(j.prodej.stornoVolani.isEmpty())
        assertEquals(1, j.prodej.pocetProdeju)
    }

    @Test
    fun stornoBehemZaplacenoQrJeObsazeno() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        j.prodej.branaQr = CompletableDeferred()
        assertTrue(r.zaplacenoQr("2710000002", Halere(10_000), Halere(0)))
        runCurrent()
        assertEquals(StavProdeje.Probiha(TypOperace.QR_ZAPLACENO), r.stav.value)
        assertFalse(r.stornuj())
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertEquals(TypOperace.QR_ZAPLACENO, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
        assertTrue(j.prodej.stornoVolani.isEmpty())
    }

    @Test
    fun stornoBehemPotvrzeniCasuJeObsazenoAPakProjde() = runTest {
        val (r, j) = nastav()
        j.prodej.branaPotvrdCas = CompletableDeferred()
        val potvrzeni = async { r.potvrdCas(TestovaciTovarny.tokenPotvrzeni()) }
        runCurrent()
        assertEquals(StavProdeje.Probiha(TypOperace.POTVRZENI_CASU), r.stav.value)
        assertFalse(r.stornuj())
        j.prodej.branaPotvrdCas!!.complete(Unit)
        assertIs<Odpoved.Hotova<*>>(potvrzeni.await())
        assertEquals(StavProdeje.Volny, r.stav.value)
        assertTrue(j.prodej.stornoVolani.isEmpty())
        // po potvrzení času je automat volný: storno projde
        assertTrue(r.stornuj())
        runCurrent()
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun nejasnyProdejBlokujeStornoAzDoOvereni() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriProdeji = IllegalStateException("x")
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.PRODEJ_HOTOVE), r.stav.value)
        assertFalse(r.stornuj())
        runCurrent()
        assertTrue(j.prodej.stornoVolani.isEmpty())
        // nejasný typ zůstává PRODEJ_HOTOVE (storno ho nepřepsalo)
        assertEquals(StavProdeje.Nejasny(TypOperace.PRODEJ_HOTOVE), r.stav.value)
        // ověření: prodej nevznikl → Selhal; ze Selhal storno smí
        r.overZnovu()
        runCurrent()
        assertEquals(TypOperace.PRODEJ_HOTOVE, assertIs<StavProdeje.Selhal>(r.stav.value).typ)
        assertTrue(r.stornuj())
        runCurrent()
        assertEquals(TypOperace.STORNO, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
    }

    @Test
    fun nejasnaRezervaceQrBlokujeStorno() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervuj = ProdejVysledek.Chyba("X")
        j.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
        val o = r.rezervujQr(listOf(polozka()), Halere(10_000), ucet)
        assertEquals(VysledekRezervace.Nejasna, assertIs<Odpoved.Hotova<*>>(o).hodnota)
        assertEquals(StavProdeje.Nejasny(TypOperace.QR_REZERVACE), r.stav.value)
        assertFalse(r.stornuj())
        runCurrent()
        assertTrue(j.prodej.stornoVolani.isEmpty())
        // rezervace jde přečíst → Volny → storno projde
        j.prodej.otevrenaVynucena = null
        r.overZnovu()
        runCurrent()
        assertEquals(StavProdeje.Volny, r.stav.value)
        assertTrue(r.stornuj())
    }

    @Test
    fun nejasneStornoBlokujeProdejIQrAOdpovedObsazenoNeseStav() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.stornuj()
        runCurrent()
        val nejasny = StavProdeje.Nejasny(TypOperace.STORNO)
        assertEquals(nejasny, r.stav.value)
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        assertFalse(r.zaplacenoQr("2710000002", Halere(10_000), Halere(0)))
        assertEquals(Odpoved.Obsazeno(nejasny), r.rezervujQr(listOf(polozka()), Halere(10_000), ucet))
        assertEquals(Odpoved.Obsazeno(nejasny), r.potvrdCas(TestovaciTovarny.tokenPotvrzeni()))
        runCurrent()
        assertEquals(0, j.prodej.pocetProdeju)
        assertEquals(0, j.prodej.pocetZaplaceno)
        assertEquals(0, j.prodej.pocetRezervaci)
        assertEquals(0, j.prodej.pocetPotvrdCas)
        // `novy()` z Nejasny nic nezahodí (smí jen ověření)
        r.novy()
        assertEquals(nejasny, r.stav.value)
    }

    // --- nepřevzatý Hotovo jiné operace se nepřepíše ---

    @Test
    fun nepreveztyHotovoQrANepropadleNeprepiseStorno() = runTest {
        // Zaplaceno QR a zaevidovaná propadlá QR: výsledek patří jejich obrazovce, storno ho nesmí přepsat
        for (typ in listOf(TypOperace.QR_ZAPLACENO, TypOperace.PROPADLA_ZAEVIDOVANA)) {
            val (r, j) = nastav()
            j.prodej.rezervace = qrRezervace()
            if (typ == TypOperace.QR_ZAPLACENO) {
                r.zaplacenoQr("2710000002", Halere(10_000), Halere(0))
            } else {
                r.zaevidujPropadlouQr("2710000002", Halere(10_000), Halere(0))
            }
            runCurrent()
            val hotovo = assertIs<StavProdeje.Hotovo>(r.stav.value)
            assertEquals(typ, hotovo.typ)
            assertFalse(r.stornuj(), typ.name)
            runCurrent()
            assertSame(hotovo, r.stav.value, typ.name)
            assertTrue(j.prodej.stornoVolani.isEmpty(), typ.name)
        }
    }

    // --- výsledek storna nepřevezme prodej (a naopak) ---

    @Test
    fun nepreveztyHotovoStornaNeniPrepsanProdejemAniQr() = runTest {
        // docs/36 kap. 4.2 bod 8: automat beze změny – nepřevzatý Hotovo blokuje i prodej, dokud ho vlastník
        // (Potvrzení storna) nepřevezme `novy()`; výsledek storna se nezahodí ani nepřepíše
        val (r, j) = nastav()
        j.prodej.stornoVysledek = ProdejVysledek.Ok(hotovoStorno(21, 10_000))
        r.stornuj()
        runCurrent()
        val hotovo = assertIs<StavProdeje.Hotovo>(r.stav.value)
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        assertFalse(r.zaplacenoQr("2710000002", Halere(10_000), Halere(0)))
        assertFalse(r.zaevidujPropadlouQr("2710000002", Halere(10_000), Halere(0)))
        assertEquals(Odpoved.Obsazeno(hotovo), r.rezervujQr(listOf(polozka()), Halere(10_000), ucet))
        runCurrent()
        assertSame(hotovo, r.stav.value)
        assertEquals(TypOperace.STORNO, hotovo.typ)
        assertEquals(21L, hotovo.trzba.id.hodnota)
        assertEquals(0, j.prodej.pocetProdeju)
        assertEquals(0, j.prodej.pocetZaplaceno)
        assertTrue(j.prodej.propadlaZaevidovana.isEmpty())
    }

    @Test
    fun stornoAPakProdej() = runTest {
        val (r, j) = nastav()
        j.prodej.prodej = ProdejVysledek.Ok(hotova(22, "2710000022", Halere(10_000)))
        r.stornuj()
        runCurrent()
        assertEquals(TypOperace.STORNO, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
        // Potvrzení storna převzalo výsledek
        r.novy()
        assertEquals(StavProdeje.Volny, r.stav.value)
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.PRODEJ_HOTOVE, s.typ)
        assertEquals(22L, s.trzba.id.hodnota)
        assertEquals(Halere(10_000), s.celkem)
        assertEquals(1, j.prodej.pocetProdeju)
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun selhaneStornoNeblokujeProdejAProdejNeseVlastniTyp() = runTest {
        val (r, j) = nastav()
        j.prodej.stornoVysledek = ProdejVysledek.NeplatnaData
        r.stornuj()
        runCurrent()
        assertEquals(TypOperace.STORNO, assertIs<StavProdeje.Selhal>(r.stav.value).typ)
        // Storno obrazovka chybu nepřevzala (např. byla zavřena): prodej přesto projde a výsledek je jeho
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertEquals(TypOperace.PRODEJ_HOTOVE, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
    }

    @Test
    fun selhanyProdejNeblokujeStornoAStornoNeseVlastniTyp() = runTest {
        val (r, j) = nastav()
        j.prodej.prodej = ProdejVysledek.NeplatnaData
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertEquals(TypOperace.PRODEJ_HOTOVE, assertIs<StavProdeje.Selhal>(r.stav.value).typ)
        assertTrue(r.stornuj())
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.STORNO, s.typ)
        assertEquals(TypTrzby.STORNO, s.trzba.typ)
    }

    // --- dohledání po Chyba / DbNedostupna ---

    @Test
    fun dohledaneStornoNeseCastkuZTrzbyABezVarovani() = runTest {
        val (r, j) = nastav()
        j.prodej.stornoVysledek = ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA)
        j.prodej.posledniPoStornu = ProdejVysledek.Ok(hotovoStorno(11, 10_000))
        r.stornuj()
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertTrue(s.dohledana)
        // u dohledané není `celkem` z volání; částku nese tržba z core (REQ 6)
        assertNull(s.celkem)
        assertEquals(Halere(-10_000), s.trzba.celkem)
        assertTrue(s.trzba.varovani.isEmpty())
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun poChybeBezNoveTrzbySeVraciPuvodniVysledek() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        val chyba = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        j.prodej.stornoVysledek = chyba
        r.stornuj()
        runCurrent()
        assertEquals(StavProdeje.Selhal(chyba, TypOperace.STORNO), r.stav.value)
    }

    @Test
    fun poChybeNecitelnaPosledniTrzbaJeNejasnyAOverZnovuNajde() = runTest {
        val (r, j) = nastav()
        j.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
        // po chybě nejde přečíst ani poslední tržbu
        j.prodej.posledniPoStornu = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        r.stornuj()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), r.stav.value)
        // čtení stále nejde: zůstává nejasné
        r.overZnovu()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), r.stav.value)
        // čtení jde, storno se uložilo
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(12, 10_000))
        r.overZnovu()
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertTrue(s.dohledana)
        assertEquals(12L, s.trzba.id.hodnota)
        // ověřování storno neopakuje
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun overZnovuBezNoveTrzbyJeSelhalAStornoJdeZopakovat() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.stornuj()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), r.stav.value)
        // poslední tržba je stále ta před pokusem → storno nevzniklo
        r.overZnovu()
        runCurrent()
        val s = assertIs<StavProdeje.Selhal>(r.stav.value)
        assertEquals(TypOperace.STORNO, s.typ)
        assertIs<ProdejVysledek.Chyba>(s.vysledek)
        j.prodej.vyjimkaPriStornu = null
        assertTrue(r.stornuj())
        runCurrent()
        assertEquals(2, j.prodej.stornoVolani.size)
    }

    @Test
    fun overZnovuSVyjimkouCteniZustaneNejasny() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.stornuj()
        runCurrent()
        j.prodej.vyjimkaPriCteni = IllegalStateException("cteni")
        r.overZnovu()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), r.stav.value)
    }

    @Test
    fun overZnovuMimoNejasnyNicNedela() = runTest {
        val (r, j) = nastav()
        r.overZnovu()
        runCurrent()
        assertEquals(StavProdeje.Volny, r.stav.value)
        assertEquals(0, j.prodej.pocetCteni)
        r.stornuj()
        runCurrent()
        val hotovo = r.stav.value
        val cteni = j.prodej.pocetCteni
        r.overZnovu()
        runCurrent()
        assertSame(hotovo, r.stav.value)
        assertEquals(cteni, j.prodej.pocetCteni)
    }

    @Test
    fun overZnovuNajdeJinouCastkuJeSelhal() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.stornuj()
        runCurrent()
        // nová tržba je storno, ale na jinou částku (jiná operace by to být nemohla; konzervativně nevzniklo)
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(12, 9_900))
        r.overZnovu()
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
    }

    @Test
    fun posledniJeStornoStejneCastkyKJinePuvodniZPredPokusu_nepriradiSe() = runTest {
        // poslední tržba PŘED pokusem je storno 100 Kč jiné původní tržby; náš pokus skončil rollbackem (Chyba)
        // a poslední tržba je pořád ta stará → shoda podle `id != zaklad` ji správně nepřivlastní
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(8, 10_000))
        val chyba = ProdejVysledek.Chyba("rollback")
        j.prodej.stornoVysledek = chyba
        r.stornuj()
        runCurrent()
        assertEquals(StavProdeje.Selhal(chyba, TypOperace.STORNO), r.stav.value)
    }

    @Test
    fun posledniJeStornoStejneCastkyKJinePuvodniZPredPokusu_overZnovuNepriradiSe() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(8, 10_000))
        j.prodej.vyjimkaPriStornu = IllegalStateException("x")
        r.stornuj()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.STORNO), r.stav.value)
        r.overZnovu()
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
    }

    @Test
    fun noveStornoStejneCastkyKJinePuvodni_seBereJakoNase() = runTest {
        // DOKUMENTACE CHOVÁNÍ (známé omezení): `HotovaTrzba` nenese vazbu na původní tržbu, shoda je jen
        // „nová tržba (id ≠ základ), typ STORNO, celkem = −částka“. Objeví-li se po Chyba NOVÁ tržba storna stejné
        // částky k JINÉ původní tržbě, přijme se jako naše (Hotovo, dohledaná). Pod jedním Mutex v jednom procesu to
        // nastat nemá (žádná jiná operace mezi základem a ověřením neběží); zpřísnit lze až s vazbou v HotovaTrzba.
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        j.prodej.stornoVysledek = ProdejVysledek.Chyba("X")
        j.prodej.posledniPoStornu = ProdejVysledek.Ok(hotovoStorno(30, 10_000, "2710000030"))
        r.storno(TrzbaId(5), castka, ZpusobVraceni.HOTOVE)
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertTrue(s.dohledana)
        assertEquals(30L, s.trzba.id.hodnota)
    }
}
