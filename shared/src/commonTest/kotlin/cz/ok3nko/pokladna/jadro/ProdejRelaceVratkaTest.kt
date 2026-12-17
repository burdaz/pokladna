@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeProdej.VratkaVolani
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
 * Vratka bez vazby v automatu operací (C3-REQ23, docs/36 kap. 2.7 a 4.2 bod 7–8, docs/38 kap. 6): vlastní typ
 * [TypOperace.VRATKA], `Obsazeno` u všech blokujících stavů, nepřevzatý `Hotovo`, oddělení od storna a prodeje,
 * dohledání po `Chyba`/`DbNedostupna` a `overZnovu`.
 */
class ProdejRelaceVratkaTest {
    private val castka = Halere(10_000)
    private val ucet = ParametryQr(null, null, true)

    private fun TestScope.nastav(j: FakeJadro = FakeJadro()): Pair<ProdejRelace, FakeJadro> =
        ProdejRelace(FakeZdroj(j), backgroundScope) to j

    private fun ProdejRelace.vrat(
        c: Halere = castka,
        zpusob: ZpusobVraceni = ZpusobVraceni.HOTOVE,
        duvod: DuvodBezVazby = DuvodBezVazby.JINE_ZARIZENI,
        cislo: String? = null,
    ) = vratkaBezVazby(c, zpusob, duvod, cislo)

    private fun ProdejRelace.stornuj() = storno(TrzbaId(5), castka, ZpusobVraceni.HOTOVE)

    // --- úspěch ---

    @Test
    fun vratkaJeHotovoSTypemVratkaZapornouCastkouAJadruJdeKladnaCastka() = runTest {
        val (r, j) = nastav()
        assertTrue(r.vrat(Halere(2_450), ZpusobVraceni.PREVOD, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123"))
        assertEquals(StavProdeje.Probiha(TypOperace.VRATKA), r.stav.value)
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.VRATKA, s.typ)
        assertFalse(s.dohledana)
        assertEquals(Halere(-2_450), s.celkem)
        assertEquals(TypTrzby.STORNO, s.trzba.typ)
        assertEquals(
            listOf(VratkaVolani(Halere(2_450), ZpusobVraceni.PREVOD, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123")),
            j.prodej.vratkaVolani,
        )
        assertTrue(j.prodej.stornoVolani.isEmpty())
    }

    @Test
    fun vratkaNemeniRezervaciAStornoSeNevola() = runTest {
        val (r, j) = nastav()
        val pred = r.zmenaRezervace.value
        r.vrat()
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r.stav.value)
        // vratka není operace nad rezervací: QR obrazovky ani karta „Nedokončená QR“ se znovu nečtou
        assertEquals(pred, r.zmenaRezervace.value)
        assertEquals(0, j.prodej.pocetOtevrena)
    }

    @Test
    fun cisloNullSePredaJakoNull() = runTest {
        val (r, j) = nastav()
        r.vrat(cislo = null)
        runCurrent()
        assertNull(j.prodej.vratkaVolani.single().cislo)
    }

    @Test
    fun dvojityStiskJeJednoVolani() = runTest {
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        assertTrue(r.vrat())
        assertFalse(r.vrat())
        runCurrent()
        assertFalse(r.vrat())
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertEquals(1, j.prodej.vratkaVolani.size)
        assertEquals(1, j.prodej.maxSoucasne)
    }

    // --- Obsazeno: vratka se nespustí a jádro se nevolá ---

    @Test
    fun vratkaBehemBeziciProdejeJeObsazenoAProdejDobehne() = runTest {
        val (r, j) = nastav()
        j.prodej.brana = CompletableDeferred()
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        assertFalse(r.vrat())
        assertEquals(StavProdeje.Probiha(TypOperace.PRODEJ_HOTOVE), r.stav.value)
        j.prodej.brana!!.complete(Unit)
        runCurrent()
        assertEquals(TypOperace.PRODEJ_HOTOVE, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
    }

    @Test
    fun vratkaBehemBezicihoStornaJeObsazenoAStornoDobehne() = runTest {
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        assertTrue(r.stornuj())
        runCurrent()
        assertFalse(r.vrat())
        assertEquals(StavProdeje.Probiha(TypOperace.STORNO), r.stav.value)
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertEquals(TypOperace.STORNO, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun vratkaBehemRezervaceQrJeObsazeno() = runTest {
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        val rez = async { r.rezervujQr(listOf(polozka()), Halere(10_000), ucet) }
        runCurrent()
        assertEquals(StavProdeje.Probiha(TypOperace.QR_REZERVACE), r.stav.value)
        assertFalse(r.vrat())
        j.prodej.branaQr!!.complete(Unit)
        assertIs<VysledekRezervace.Ok>(assertIs<Odpoved.Hotova<*>>(rez.await()).hodnota)
        assertEquals(StavProdeje.Volny, r.stav.value)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
    }

    @Test
    fun vratkaBehemZaplacenoQrJeObsazeno() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        j.prodej.branaQr = CompletableDeferred()
        assertTrue(r.zaplacenoQr("2710000002", Halere(10_000), Halere(0)))
        runCurrent()
        assertFalse(r.vrat())
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertEquals(TypOperace.QR_ZAPLACENO, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
    }

    @Test
    fun vratkaBehemZruseniQrJeObsazeno() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        j.prodej.branaQr = CompletableDeferred()
        val zrus = async { r.zrusQr("2710000002") }
        runCurrent()
        assertEquals(StavProdeje.Probiha(TypOperace.QR_ZRUSENO), r.stav.value)
        assertFalse(r.vrat())
        j.prodej.branaQr!!.complete(Unit)
        assertEquals(VysledekZruseni.Zruseno, assertIs<Odpoved.Hotova<*>>(zrus.await()).hodnota)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
    }

    @Test
    fun vratkaBehemPotvrzeniCasuJeObsazenoAPakProjde() = runTest {
        val (r, j) = nastav()
        j.prodej.branaPotvrdCas = CompletableDeferred()
        val potvrzeni = async { r.potvrdCas(TestovaciTovarny.tokenPotvrzeni()) }
        runCurrent()
        assertEquals(StavProdeje.Probiha(TypOperace.POTVRZENI_CASU), r.stav.value)
        assertFalse(r.vrat())
        j.prodej.branaPotvrdCas!!.complete(Unit)
        assertIs<Odpoved.Hotova<*>>(potvrzeni.await())
        assertEquals(StavProdeje.Volny, r.stav.value)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
        assertTrue(r.vrat())
        runCurrent()
        assertEquals(1, j.prodej.vratkaVolani.size)
    }

    @Test
    fun nejasneOperaceJinehoTypuBlokujiVratku() = runTest {
        // nejasný prodej, nejasné storno, nejasné Zaplaceno QR a nejasná rezervace: vratka nesmí začít
        val pripady = listOf<Pair<TypOperace, suspend (ProdejRelace, FakeJadro) -> Unit>>(
            TypOperace.PRODEJ_HOTOVE to { r, j ->
                j.prodej.vyjimkaPriProdeji = IllegalStateException("x")
                r.prodejHotove(listOf(polozka()), Halere(10_000))
            },
            TypOperace.STORNO to { r, j ->
                j.prodej.vyjimkaPriStornu = IllegalStateException("x")
                r.stornuj()
            },
            TypOperace.QR_ZAPLACENO to { r, j ->
                j.prodej.vyjimkaPriZaplaceno = IllegalStateException("x")
                r.zaplacenoQr("2710000002", Halere(10_000), Halere(0))
            },
            TypOperace.QR_REZERVACE to { r, j ->
                j.prodej.rezervuj = ProdejVysledek.Chyba("X")
                j.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
                r.rezervujQr(listOf(polozka()), Halere(10_000), ucet)
            },
        )
        for ((typ, spust) in pripady) {
            val (r, j) = nastav()
            spust(r, j)
            runCurrent()
            val nejasny = StavProdeje.Nejasny(typ)
            assertEquals(nejasny, r.stav.value, typ.name)
            assertFalse(r.vrat(), typ.name)
            runCurrent()
            assertEquals(nejasny, r.stav.value, typ.name)
            assertTrue(j.prodej.vratkaVolani.isEmpty(), typ.name)
        }
    }

    @Test
    fun nejasnaVratkaBlokujeProdejStornoQrIPotvrzeniCasu() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriVratce = IllegalStateException("x")
        r.vrat()
        runCurrent()
        val nejasny = StavProdeje.Nejasny(TypOperace.VRATKA)
        assertEquals(nejasny, r.stav.value)
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        assertFalse(r.stornuj())
        assertFalse(r.vrat())
        assertFalse(r.zaplacenoQr("2710000002", Halere(10_000), Halere(0)))
        assertFalse(r.zaevidujPropadlouQr("2710000002", Halere(10_000), Halere(0)))
        assertEquals(Odpoved.Obsazeno(nejasny), r.rezervujQr(listOf(polozka()), Halere(10_000), ucet))
        assertEquals(Odpoved.Obsazeno(nejasny), r.zrusQr("2710000002"))
        assertEquals(Odpoved.Obsazeno(nejasny), r.odmitniPropadlouQr("2710000002"))
        assertEquals(Odpoved.Obsazeno(nejasny), r.potvrdCas(TestovaciTovarny.tokenPotvrzeni()))
        runCurrent()
        assertEquals(0, j.prodej.pocetProdeju)
        assertTrue(j.prodej.stornoVolani.isEmpty())
        assertEquals(1, j.prodej.vratkaVolani.size)
        assertEquals(0, j.prodej.pocetZaplaceno)
        assertEquals(0, j.prodej.pocetRezervaci)
        assertEquals(0, j.prodej.pocetPotvrdCas)
        // `novy()` z Nejasny nic nezahodí
        r.novy()
        assertEquals(nejasny, r.stav.value)
    }

    // --- nepřevzatý Hotovo ---

    @Test
    fun nepreveztyHotovoJineOperaceVratkaNeprepise() = runTest {
        val pripady = listOf<Pair<TypOperace, (ProdejRelace, FakeJadro) -> Unit>>(
            TypOperace.PRODEJ_HOTOVE to { r, _ -> r.prodejHotove(listOf(polozka()), Halere(10_000)) },
            TypOperace.STORNO to { r, _ -> r.stornuj() },
            TypOperace.QR_ZAPLACENO to { r, j ->
                j.prodej.rezervace = qrRezervace()
                r.zaplacenoQr("2710000002", Halere(10_000), Halere(0))
            },
            TypOperace.PROPADLA_ZAEVIDOVANA to { r, _ ->
                r.zaevidujPropadlouQr("2710000002", Halere(10_000), Halere(0))
            },
        )
        for ((typ, spust) in pripady) {
            val (r, j) = nastav()
            spust(r, j)
            runCurrent()
            val hotovo = assertIs<StavProdeje.Hotovo>(r.stav.value, typ.name)
            assertEquals(typ, hotovo.typ)
            assertFalse(r.vrat(), typ.name)
            runCurrent()
            assertSame(hotovo, r.stav.value, typ.name)
            assertTrue(j.prodej.vratkaVolani.isEmpty(), typ.name)
        }
    }

    @Test
    fun nepreveztyHotovoVratkyBlokujeProdejStornoIQrANeprepiseSe() = runTest {
        val (r, j) = nastav()
        j.prodej.vratkaVysledek = ProdejVysledek.Ok(hotovoStorno(21, 10_000, "2710000021"))
        r.vrat()
        runCurrent()
        val hotovo = assertIs<StavProdeje.Hotovo>(r.stav.value)
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        assertFalse(r.stornuj())
        assertFalse(r.vrat())
        assertFalse(r.zaplacenoQr("2710000002", Halere(10_000), Halere(0)))
        assertEquals(Odpoved.Obsazeno(hotovo), r.rezervujQr(listOf(polozka()), Halere(10_000), ucet))
        runCurrent()
        assertSame(hotovo, r.stav.value)
        assertEquals(TypOperace.VRATKA, hotovo.typ)
        assertEquals(21L, hotovo.trzba.id.hodnota)
        assertEquals(0, j.prodej.pocetProdeju)
        assertTrue(j.prodej.stornoVolani.isEmpty())
        assertEquals(1, j.prodej.vratkaVolani.size)
    }

    // --- vratka a pak storno nebo prodej (a naopak) ---

    @Test
    fun vratkaAPakStorno() = runTest {
        val (r, j) = nastav()
        r.vrat()
        runCurrent()
        assertEquals(TypOperace.VRATKA, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
        r.novy()
        assertTrue(r.stornuj())
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.STORNO, s.typ)
        assertEquals(1, j.prodej.vratkaVolani.size)
        assertEquals(1, j.prodej.stornoVolani.size)
    }

    @Test
    fun vratkaAPakProdej() = runTest {
        val (r, j) = nastav()
        j.prodej.prodej = ProdejVysledek.Ok(hotova(22, "2710000022", Halere(10_000)))
        r.vrat()
        runCurrent()
        r.novy()
        assertEquals(StavProdeje.Volny, r.stav.value)
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.PRODEJ_HOTOVE, s.typ)
        assertEquals(22L, s.trzba.id.hodnota)
        assertEquals(Halere(10_000), s.celkem)
        assertEquals(1, j.prodej.pocetProdeju)
    }

    @Test
    fun stornoAPakVratka() = runTest {
        val (r, j) = nastav()
        r.stornuj()
        runCurrent()
        r.novy()
        assertTrue(r.vrat())
        runCurrent()
        assertEquals(TypOperace.VRATKA, assertIs<StavProdeje.Hotovo>(r.stav.value).typ)
        assertEquals(1, j.prodej.stornoVolani.size)
        assertEquals(1, j.prodej.vratkaVolani.size)
    }

    @Test
    fun selhanaVratkaNeblokujeProdejAniStornoAKazdyNeseSvujTyp() = runTest {
        for (dalsi in listOf(TypOperace.PRODEJ_HOTOVE, TypOperace.STORNO)) {
            val (r, j) = nastav()
            j.prodej.vratkaVysledek = ProdejVysledek.NeplatnaData
            r.vrat()
            runCurrent()
            assertEquals(StavProdeje.Selhal(ProdejVysledek.NeplatnaData, TypOperace.VRATKA), r.stav.value)
            // Vratka obrazovka chybu nepřevzala (zavřena): další operace přesto projde a výsledek je její
            if (dalsi == TypOperace.PRODEJ_HOTOVE) {
                r.prodejHotove(listOf(polozka()), Halere(10_000))
            } else {
                assertTrue(r.stornuj())
            }
            runCurrent()
            assertEquals(dalsi, assertIs<StavProdeje.Hotovo>(r.stav.value).typ, dalsi.name)
            assertEquals(1, j.prodej.vratkaVolani.size)
        }
    }

    @Test
    fun selhaneStornoAProdejNeblokujiVratku() = runTest {
        for (pred in listOf(TypOperace.PRODEJ_HOTOVE, TypOperace.STORNO)) {
            val (r, j) = nastav()
            if (pred == TypOperace.PRODEJ_HOTOVE) {
                j.prodej.prodej = ProdejVysledek.NeplatnaData
                r.prodejHotove(listOf(polozka()), Halere(10_000))
            } else {
                j.prodej.stornoVysledek = ProdejVysledek.NeplatnaData
                r.stornuj()
            }
            runCurrent()
            assertEquals(pred, assertIs<StavProdeje.Selhal>(r.stav.value).typ)
            assertTrue(r.vrat(), pred.name)
            runCurrent()
            assertEquals(TypOperace.VRATKA, assertIs<StavProdeje.Hotovo>(r.stav.value).typ, pred.name)
        }
    }

    // --- výsledky bez dohledání ---

    @Test
    fun odmitnutiCoreJeSelhalVratkyBezDohledani() = runTest {
        for (v in listOf(
            ProdejVysledek.ProstrediNepovoleno,
            ProdejVysledek.NeplatnaData,
            ProdejVysledek.RestartRady,
            ProdejVysledek.JenOvereni,
            TestovaciTovarny.neverohodnyCas(),
        )) {
            val (r, j) = nastav()
            j.prodej.vratkaVysledek = v
            r.vrat()
            runCurrent()
            assertEquals(StavProdeje.Selhal(v, TypOperace.VRATKA), r.stav.value, v.toString())
            // jen čtení základu, žádné ověřovací čtení
            assertEquals(1, j.prodej.pocetCteni, v.toString())
        }
    }

    @Test
    fun necitelnyZakladPredVratkouJeSelhalAJadroSeNevola() = runTest {
        val (r, j) = nastav()
        val chyba = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        j.prodej.posledni = chyba
        r.vrat()
        runCurrent()
        assertEquals(StavProdeje.Selhal(chyba, TypOperace.VRATKA), r.stav.value)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
    }

    @Test
    fun vyjimkaPriCteniZakladuJeSelhalNeNejasny() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriCteni = IllegalStateException("cteni")
        r.vrat()
        runCurrent()
        val s = assertIs<StavProdeje.Selhal>(r.stav.value)
        assertEquals(TypOperace.VRATKA, s.typ)
        assertTrue(j.prodej.vratkaVolani.isEmpty())
    }

    // --- dohledání po Chyba / DbNedostupna ---

    @Test
    fun dohledanaVratkaPoChybeIDbNedostupnaNeseCastkuZTrzbyABezVarovani() = runTest {
        for (v in listOf(ProdejVysledek.Chyba("X"), ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA))) {
            val (r, j) = nastav()
            j.prodej.vratkaVysledek = v
            j.prodej.posledniPoVratce = ProdejVysledek.Ok(
                hotovoStorno(11, 10_000).copy(varovani = listOf(VarovaniProdeje.PredMinimalnimDatem)),
            )
            r.vrat()
            runCurrent()
            val s = assertIs<StavProdeje.Hotovo>(r.stav.value, v.toString())
            assertEquals(TypOperace.VRATKA, s.typ)
            assertTrue(s.dohledana)
            assertNull(s.celkem)
            assertEquals(Halere(-10_000), s.trzba.celkem)
            assertTrue(s.trzba.varovani.isEmpty())
            assertEquals(1, j.prodej.vratkaVolani.size)
        }
    }

    @Test
    fun dohledaniVPrazdneDbNajdePrvniTrzbu() = runTest {
        // základ = žádná tržba (`null`): nová tržba storna se shodnou částkou je naše
        val (r, j) = nastav()
        j.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
        j.prodej.posledniPoVratce = ProdejVysledek.Ok(hotovoStorno(1, 10_000))
        r.vrat()
        runCurrent()
        assertTrue(assertIs<StavProdeje.Hotovo>(r.stav.value).dohledana)
    }

    @Test
    fun poChybeBezNoveTrzbySeVraciPuvodniVysledek() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        val chyba = ProdejVysledek.Chyba("rollback")
        j.prodej.vratkaVysledek = chyba
        r.vrat()
        runCurrent()
        assertEquals(StavProdeje.Selhal(chyba, TypOperace.VRATKA), r.stav.value)
    }

    @Test
    fun dohledaniOdmitneProdejStejneCastkyIJinouCastkuStorna() = runTest {
        for (nova in listOf(
            hotova(12, "2710000012", Halere(10_000)), // prodej (kladné celkem, typ PRODEJ)
            hotova(12, "2710000012", Halere(-10_000)), // záporné celkem, ale typ PRODEJ
            hotovoStorno(12, 9_999), // storno o haléř jiné
            hotovoStorno(12, 10_001),
            hotovoStorno(12, 10_000).copy(celkem = null), // bez částky
        )) {
            val (r, j) = nastav()
            val chyba = ProdejVysledek.Chyba("X")
            j.prodej.vratkaVysledek = chyba
            j.prodej.posledniPoVratce = ProdejVysledek.Ok(nova)
            r.vrat()
            runCurrent()
            assertEquals(StavProdeje.Selhal(chyba, TypOperace.VRATKA), r.stav.value, nova.toString())
        }
    }

    @Test
    fun poChybeNecitelnaPosledniTrzbaJeNejasnyAOverZnovuNajde() = runTest {
        val (r, j) = nastav()
        j.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
        j.prodej.posledniPoVratce = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        r.vrat()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.VRATKA), r.stav.value)
        r.overZnovu()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.VRATKA), r.stav.value)
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(13, 10_000))
        r.overZnovu()
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.VRATKA, s.typ)
        assertTrue(s.dohledana)
        assertEquals(13L, s.trzba.id.hodnota)
        // ověřování vratku neopakuje
        assertEquals(1, j.prodej.vratkaVolani.size)
    }

    @Test
    fun overZnovuBezNoveTrzbyJeSelhalAVratkaJdeZopakovat() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        j.prodej.vyjimkaPriVratce = IllegalStateException("x")
        r.vrat()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.VRATKA), r.stav.value)
        r.overZnovu()
        assertEquals(StavProdeje.Probiha(TypOperace.VRATKA), r.stav.value)
        runCurrent()
        val s = assertIs<StavProdeje.Selhal>(r.stav.value)
        assertEquals(TypOperace.VRATKA, s.typ)
        assertIs<ProdejVysledek.Chyba>(s.vysledek)
        j.prodej.vyjimkaPriVratce = null
        assertTrue(r.vrat())
        runCurrent()
        assertEquals(2, j.prodej.vratkaVolani.size)
    }

    @Test
    fun overZnovuSVyjimkouCteniZustaneNejasny() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriVratce = IllegalStateException("x")
        r.vrat()
        runCurrent()
        j.prodej.vyjimkaPriCteni = IllegalStateException("cteni")
        r.overZnovu()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.VRATKA), r.stav.value)
        assertEquals(1, j.prodej.vratkaVolani.size)
    }

    @Test
    fun overZnovuNejasneVratkyHledaZapornouCastkuVratky() = runTest {
        // shoda pro ověření je zmrazená z pokusu: hledá storno −castka, ne prodej +castka
        val (r, j) = nastav()
        j.prodej.vyjimkaPriVratce = IllegalStateException("x")
        r.vrat(Halere(3_300))
        runCurrent()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(14, "2710000014", Halere(3_300)))
        r.overZnovu()
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
        // nová nejasná vratka: dohledá se jen záporná tržba typu STORNO
        r.vrat(Halere(3_300))
        runCurrent()
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(15, 3_300))
        r.overZnovu()
        runCurrent()
        assertEquals(15L, assertIs<StavProdeje.Hotovo>(r.stav.value).trzba.id.hodnota)
    }

    // --- poslední tržba je storno (s vazbou) stejné částky ---

    @Test
    fun posledniJeStornoStejneCastkyZPredVratky_poChybeSeNepriradi() = runTest {
        // storno s vazbou na 100 Kč vzniklo PŘED vratkou; vratka skončila rollbackem (Chyba) a poslední tržba je pořád
        // to storno → shoda `id != zaklad` ho nepřivlastní, vratka nevznikla (obsluha ji smí zopakovat)
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(8, 10_000, "2710000008"))
        val chyba = ProdejVysledek.Chyba("rollback")
        j.prodej.vratkaVysledek = chyba
        r.vrat()
        runCurrent()
        assertEquals(StavProdeje.Selhal(chyba, TypOperace.VRATKA), r.stav.value)
    }

    @Test
    fun posledniJeStornoStejneCastkyZPredVratky_overZnovuSeNepriradi() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(8, 10_000, "2710000008"))
        j.prodej.vyjimkaPriVratce = IllegalStateException("x")
        r.vrat()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.VRATKA), r.stav.value)
        r.overZnovu()
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
    }

    @Test
    fun posledniJeStornoStejneCastkyZPredVratky_poNecitelnemOvereniSeNepriradi() = runTest {
        // Chyba → čtení nejde (Nejasny) → čtení jde, ale poslední je pořád storno z před pokusu → Selhal
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(8, 10_000, "2710000008"))
        j.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
        j.prodej.posledniPoVratce = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        r.vrat()
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.VRATKA), r.stav.value)
        j.prodej.posledni = ProdejVysledek.Ok(hotovoStorno(8, 10_000, "2710000008"))
        r.overZnovu()
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
    }

    @Test
    fun noveStornoSVazbouStejneCastkyPoChybe_seBereJakoVratka() = runTest {
        // DOKUMENTACE CHOVÁNÍ (známé omezení, docs/36 kap. 4.2 bod 9): `HotovaTrzba` nenese vazbu ani důvod bez vazby,
        // shoda je jen „nová tržba (id ≠ základ), typ STORNO, celkem = −částka“. Objeví-li se po Chyba NOVÁ tržba
        // storna s vazbou na stejnou částku, přijme se jako dohledaná vratka. Pod jedním Mutex v jednom procesu mezi
        // čtením základu a ověřením žádná jiná operace neběží (storno i vratka jdou přes `vykonej`), takže to v praxi
        // nastat nemá; zpřísnit lze až s vazbou v `HotovaTrzba` (požadavek na core).
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(4, "2710000004", Halere(10_000)))
        j.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
        j.prodej.posledniPoVratce = ProdejVysledek.Ok(hotovoStorno(30, 10_000, "2710000030"))
        r.vrat()
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.VRATKA, s.typ)
        assertTrue(s.dohledana)
        assertEquals(30L, s.trzba.id.hodnota)
    }

    @Test
    fun stornoSVazbouSeVBehuVratkyNespustiATakNemuzeVzniknoutMeziZaklademAOverenim() = runTest {
        // předpoklad předchozího testu: dokud vratka běží nebo je nejasná, storno (ani prodej) nezačne
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        j.prodej.vratkaVysledek = ProdejVysledek.Chyba("X")
        r.vrat()
        runCurrent()
        assertFalse(r.stornuj())
        r.prodejHotove(listOf(polozka()), Halere(10_000))
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertTrue(j.prodej.stornoVolani.isEmpty())
        assertEquals(0, j.prodej.pocetProdeju)
        assertEquals(StavProdeje.Selhal(ProdejVysledek.Chyba("X"), TypOperace.VRATKA), r.stav.value)
    }
}
