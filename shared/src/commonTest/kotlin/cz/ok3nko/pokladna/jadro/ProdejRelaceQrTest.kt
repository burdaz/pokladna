package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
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
import kotlin.test.assertTrue

/** Automat operací s rezervací QR a „Zaplaceno“ (docs/36 kap. 2.7, 5). */
class ProdejRelaceQrTest {
    private val ucet = ParametryQr("19-2000145399/0800", null, true)
    private val celkem = Halere(10_000)

    private fun TestScope.nastav(j: FakeJadro = FakeJadro()): Pair<ProdejRelace, FakeJadro> =
        ProdejRelace(FakeZdroj(j), backgroundScope) to j

    private fun <T> Odpoved<T>.hodnota(): T = (this as Odpoved.Hotova<T>).hodnota

    @Test
    fun rezervaceVraciOkASestaviQr() = runTest {
        val (r, j) = nastav()
        val v = r.rezervujQr(listOf(polozka()), celkem, ucet).hodnota()
        assertIs<VysledekRezervace.Ok>(v)
        assertEquals("2710000002", v.rezervace.poradCis)
        assertEquals(1, j.prodej.pocetRezervaci)
        assertEquals(StavProdeje.Volny, r.stav.value)
        assertTrue(j.prodej.zrusena.isEmpty())
    }

    @Test
    fun sestaveniQrSelheRezervaceSeZrusi() = runTest {
        val (r, j) = nastav()
        j.prodej.sestav = ProdejVysledek.Ok(VysledekQrPlatby.Kodovani)
        val v = r.rezervujQr(listOf(polozka()), celkem, ucet).hodnota()
        assertIs<VysledekRezervace.SestaveniSelhalo>(v)
        assertTrue(v.zruseno)
        assertEquals(listOf("2710000002"), j.prodej.zrusena)
        assertNull(j.prodej.rezervace)
        assertEquals(StavProdeje.Volny, r.stav.value)
    }

    @Test
    fun rezervaceExistujeJeSelhala() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervuj = ProdejVysledek.RezervaceExistuje("2710000001")
        val v = r.rezervujQr(listOf(polozka()), celkem, ucet).hodnota()
        assertIs<VysledekRezervace.Selhala>(v)
        assertIs<ProdejVysledek.RezervaceExistuje>(v.vysledek)
    }

    @Test
    fun nejasnaRezervaceKterouJdeDohledatJeOk() = runTest {
        // rezervace vznikla, výsledek se ztratil (rollback/Chyba): ověří se přes otevrenaRezervace()
        val (r, j) = nastav()
        j.prodej.rezervuj = ProdejVysledek.Chyba("x")
        j.prodej.rezervaceVznikla = qrRezervace("2710000007")
        val v = r.rezervujQr(listOf(polozka()), celkem, ucet).hodnota()
        assertIs<VysledekRezervace.Ok>(v)
        assertTrue(v.dohledana)
        assertEquals("2710000007", v.rezervace.poradCis)
        assertEquals(StavProdeje.Volny, r.stav.value)
    }

    @Test
    fun nejasnaRezervaceBezNalezuJeSelhala() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervuj = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        val v = r.rezervujQr(listOf(polozka()), celkem, ucet).hodnota()
        assertIs<VysledekRezervace.Selhala>(v)
        assertEquals(StavProdeje.Volny, r.stav.value)
    }

    @Test
    fun nejasnaRezervaceKdyzCteniSelheJeNejasnyAOverZnovuHoVyresi() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervuj = ProdejVysledek.Chyba("x")
        j.prodej.otevrenaVynucena = ProdejVysledek.Chyba("cteni")
        assertEquals(VysledekRezervace.Nejasna, r.rezervujQr(listOf(polozka()), celkem, ucet).hodnota())
        assertEquals(StavProdeje.Nejasny(TypOperace.QR_REZERVACE), r.stav.value)
        // nová operace se nezahodí tiše: dostane Obsazeno
        val druha = r.rezervujQr(listOf(polozka()), celkem, ucet)
        assertIs<Odpoved.Obsazeno>(druha)
        j.prodej.otevrenaVynucena = null
        r.overZnovu()
        runCurrent()
        assertEquals(StavProdeje.Volny, r.stav.value)
    }

    @Test
    fun zaplacenoQrJeHotovoATypQrZaplaceno() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        assertTrue(r.zaplacenoQr("2710000002", celkem, Halere(0)))
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(TypOperace.QR_ZAPLACENO, s.typ)
        assertEquals(celkem, s.celkem)
        assertEquals(listOf(Triple("2710000002", celkem, Halere(0))), j.prodej.zaplacenoVolani)
    }

    @Test
    fun neverohodnyCasNechaRezervaciOtevrenou() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        j.prodej.zaplaceno = ProdejVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, null)
        r.zaplacenoQr("2710000002", celkem, Halere(0))
        runCurrent()
        val s = assertIs<StavProdeje.Selhal>(r.stav.value)
        assertEquals(TypOperace.QR_ZAPLACENO, s.typ)
        assertIs<ProdejVysledek.NeverohodnyCas>(s.vysledek)
        assertEquals("2710000002", j.prodej.rezervace?.poradCis)
        // po opravě hodin lze Zaplaceno zopakovat ze stavu Selhal
        j.prodej.zaplaceno = ProdejVysledek.Ok(hotova(5, "2710000002"))
        assertTrue(r.zaplacenoQr("2710000002", celkem, Halere(0)))
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r.stav.value)
    }

    @Test
    fun ostatniVysledkyZaplacenoJsouSelhal() = runTest {
        val vysledky = listOf(
            ProdejVysledek.RestartRady,
            ProdejVysledek.NesouladCastky,
            ProdejVysledek.RezervaceNeplatna,
            ProdejVysledek.UzVyrizeno("2710000009"),
            ProdejVysledek.JenOvereni,
        )
        for (v in vysledky) {
            val (r, j) = nastav()
            j.prodej.rezervace = qrRezervace()
            j.prodej.zaplaceno = v
            r.zaplacenoQr("2710000002", celkem, Halere(0))
            runCurrent()
            val s = assertIs<StavProdeje.Selhal>(r.stav.value)
            assertEquals(v, s.vysledek)
        }
    }

    @Test
    fun chybaZaplacenoSNovouTrzbouJeHotovoDohledana() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        j.prodej.zaplaceno = ProdejVysledek.Chyba("x")
        // commit proběhl, výsledek se ztratil: poslední tržba má číslo rezervace
        j.prodej.posledniPoZaplaceno = ProdejVysledek.Ok(hotova(8, "2710000002"))
        r.zaplacenoQr("2710000002", celkem, Halere(0))
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertTrue(s.dohledana)
        assertEquals(8L, s.trzba.id.hodnota)
    }

    @Test
    fun chybaZaplacenoBezNoveTrzbyJeSelhalARezervaceZustava() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        j.prodej.zaplaceno = ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA)
        r.zaplacenoQr("2710000002", celkem, Halere(0))
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
        assertEquals("2710000002", j.prodej.rezervace?.poradCis)
    }

    @Test
    fun chybaZaplacenoPoslednTrzbaNeniOtevrenaJeNejasny() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        j.prodej.vyjimkaPriZaplaceno = IllegalStateException("x")
        r.zaplacenoQr("2710000002", celkem, Halere(0))
        runCurrent()
        assertEquals(StavProdeje.Nejasny(TypOperace.QR_ZAPLACENO), r.stav.value)
    }

    @Test
    fun jedenMutexQrAHotoveSePrekryvajiAleNezahodiSe() = runTest {
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        val rezervace = async { r.rezervujQr(listOf(polozka()), celkem, ucet) }
        runCurrent()
        // během rezervace nejde spustit prodej hotově (stav Probiha) ani druhá QR operace
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertEquals(0, j.prodej.pocetProdeju)
        assertIs<Odpoved.Obsazeno>(r.zrusQr("2710000002"))
        assertEquals(StavProdeje.Probiha(TypOperace.QR_REZERVACE), r.stav.value)
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertIs<Odpoved.Hotova<*>>(rezervace.await())
        assertEquals(1, j.prodej.maxSoucasne)
        // po dokončení lze prodávat hotově
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(1, j.prodej.maxSoucasne)
    }

    @Test
    fun zrusQrVraciZrusenoASmazeRezervaci() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        assertEquals(VysledekZruseni.Zruseno, r.zrusQr("2710000002").hodnota())
        assertNull(j.prodej.rezervace)
    }

    @Test
    fun zrusQrChybaSRezervacíJeSelhalo() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervace = qrRezervace()
        j.prodej.zrus = ProdejVysledek.Chyba("x")
        assertIs<VysledekZruseni.Selhalo>(r.zrusQr("2710000002").hodnota())
        assertFalse(j.prodej.rezervace == null)
    }

    @Test
    fun nactiQrNeniKdyzRezervaceChybi() = runTest {
        val (r, _) = nastav()
        assertEquals(NactenoQr.Neni, r.nactiQr("2710000002", ucet))
    }

    @Test
    fun dohledanaRezervaceSJinouCastkouSePrivlastnenaNeniAJeRezervaceExistuje() = runTest {
        val (r, j) = nastav()
        j.prodej.rezervuj = ProdejVysledek.Chyba("x")
        j.prodej.rezervaceVznikla = qrRezervace("2710000007", kc = 250)
        val v = r.rezervujQr(listOf(polozka()), celkem, ucet).hodnota()
        assertIs<VysledekRezervace.Selhala>(v)
        val e = assertIs<ProdejVysledek.RezervaceExistuje>(v.vysledek)
        assertEquals("2710000007", e.poradCis)
    }

    @Test
    fun sestaveniSelheAZrusSelheRezervaceZustavaOtevrena() = runTest {
        val (r, j) = nastav()
        j.prodej.sestav = ProdejVysledek.Ok(VysledekQrPlatby.Kodovani)
        j.prodej.zrus = ProdejVysledek.Chyba("x")
        val v = r.rezervujQr(listOf(polozka()), celkem, ucet).hodnota()
        assertIs<VysledekRezervace.SestaveniSelhalo>(v)
        assertFalse(v.zruseno)
        assertEquals("2710000002", v.rezervace.poradCis)
        assertEquals("2710000002", j.prodej.rezervace?.poradCis)
    }

    @Test
    fun zaevidovanaPropadlaDohledanaJenSeShodnouCastkou() = runTest {
        val (r, j) = nastav()
        j.prodej.zaevidujPropadlou = ProdejVysledek.Chyba("x")
        // commit proběhl s jinou částkou než žádanou: nepřivlastní se
        j.prodej.posledniPoPropadle = ProdejVysledek.Ok(hotova(9, "2710000009", Halere(5_000)))
        r.zaevidujPropadlouQr("2710000004", celkem, Halere(0))
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
        // se shodnou částkou je to hledaná tržba
        val (r2, j2) = nastav()
        j2.prodej.zaevidujPropadlou = ProdejVysledek.Chyba("x")
        j2.prodej.posledniPoPropadle = ProdejVysledek.Ok(hotova(9, "2710000009", celkem))
        r2.zaevidujPropadlouQr("2710000004", celkem, Halere(0))
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r2.stav.value)
    }

    @Test
    fun ctenaRezervaceCekaDokudBeziRezervaceJedenMutex() = runTest {
        val (r, j) = nastav()
        j.prodej.branaQr = CompletableDeferred()
        val rezervace = async { r.rezervujQr(listOf(polozka()), celkem, ucet) }
        runCurrent()
        val cteni = async { r.nactiRezervaci() }
        runCurrent()
        // čtení nesmí vstoupit do `core`, dokud rezervace drží Mutex
        assertEquals(0, j.prodej.pocetOtevrena)
        assertFalse(cteni.isCompleted)
        j.prodej.branaQr!!.complete(Unit)
        runCurrent()
        assertTrue(rezervace.isCompleted)
        assertTrue(cteni.isCompleted)
        assertEquals(1, j.prodej.maxSoucasne)
        // čtení vidí rezervaci vzniklou předchozí operací
        val c = cteni.await()
        assertEquals("2710000002", ((c as ProdejVysledek.Ok).hodnota)?.poradCis)
    }

    @Test
    fun zmenaRezervaceSeZvysujePoOperaci() = runTest {
        val (r, j) = nastav()
        val pred = r.zmenaRezervace.value
        j.prodej.rezervace = qrRezervace()
        r.zrusQr("2710000002")
        assertTrue(r.zmenaRezervace.value > pred)
    }
}
