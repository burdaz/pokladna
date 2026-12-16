package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ProdejRelaceTest {
    private val celkem = Halere(10_000)

    private fun TestScope.nastav(j: FakeJadro = FakeJadro()): Pair<ProdejRelace, FakeJadro> =
        ProdejRelace(FakeZdroj(j), backgroundScope) to j

    @Test
    fun uspesnyProdejJeHotovo() = runTest {
        val (r, j) = nastav()
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertEquals(1L, s.trzba.id.hodnota)
        assertEquals(celkem, s.celkem)
        assertEquals(1, j.prodej.pocetProdeju)
    }

    @Test
    fun dvojityTapJedenProdej() = runTest {
        val (r, j) = nastav()
        j.prodej.brana = CompletableDeferred()
        r.prodejHotove(listOf(polozka()), celkem)
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertEquals(StavProdeje.Probiha(), r.stav.value)
        j.prodej.brana!!.complete(Unit)
        runCurrent()
        assertEquals(1, j.prodej.pocetProdeju)
    }

    @Test
    fun vyjimkaPoZakladuJeNejasny() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriProdeji = IllegalStateException("x")
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertEquals(StavProdeje.Nejasny(), r.stav.value)
    }

    @Test
    fun vyjimkaPriCteniZakladuJeSelhalBezProdeje() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriCteni = IllegalStateException("x")
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
        assertEquals(0, j.prodej.pocetProdeju)
    }

    @Test
    fun neotevreneJadroJeSelhal() = runTest {
        val r = ProdejRelace(FakeZdroj(), backgroundScope)
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
    }

    @Test
    fun zruseniOperacePriZijicimScopeJeNejasnyNeTrvaleProbiha() = runTest {
        // CancellationException z operace (ne ze zrušení scope) nesmí nechat stav trvale v Probiha
        val (r, j) = nastav()
        j.prodej.vyjimkaPriProdeji = kotlinx.coroutines.CancellationException("operace")
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertEquals(StavProdeje.Nejasny(), r.stav.value)
    }

    @Test
    fun poslednTrzbaSeCtePredProdejem() = runTest {
        val (r, j) = nastav()
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertTrue(j.prodej.pocetCteni >= 1)
    }

    @Test
    fun vypadekCteniPredStartemProdejNezacne() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.DbNedostupna(cz.ok3nko.pokladna.core.ZdraviDb.POSKOZENA)
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
        assertEquals(0, j.prodej.pocetProdeju)
    }

    @Test
    fun selhaniBezRollbackuJeSelhal() = runTest {
        val (r, j) = nastav()
        j.prodej.prodej = ProdejVysledek.NeplatnaData
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertEquals(ProdejVysledek.NeplatnaData, (r.stav.value as StavProdeje.Selhal).vysledek)
        // po Selhal lze zopakovat
        j.prodej.prodej = ProdejVysledek.Ok(hotova(2))
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertIs<StavProdeje.Hotovo>(r.stav.value)
    }

    @Test
    fun chybaANoveIdJeHotovoDohledana() = runTest {
        val (r, j) = nastav()
        j.prodej.prodej = ProdejVysledek.Chyba("X")
        j.prodej.posledniPoProdeji = ProdejVysledek.Ok(
            hotova(7).copy(
                varovani = listOf(
                    cz.ok3nko.pokladna.core.prodej.VarovaniProdeje.PredMinimalnimDatem,
                ),
            ),
        )
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        val s = assertIs<StavProdeje.Hotovo>(r.stav.value)
        assertTrue(s.dohledana)
        assertTrue(s.trzba.varovani.isEmpty())
        assertEquals(null, s.celkem)
    }

    @Test
    fun chybaAStejneIdJeSelhal() = runTest {
        val (r, j) = nastav()
        j.prodej.posledni = ProdejVysledek.Ok(hotova(5))
        j.prodej.prodej = ProdejVysledek.DbNedostupna(cz.ok3nko.pokladna.core.ZdraviDb.ZAVRENA)
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
    }

    @Test
    fun chybaACteniSelzeJeNejasnyAOverZnovu() = runTest {
        val (r, j) = nastav()
        j.prodej.prodej = ProdejVysledek.Chyba("X")
        r.prodejHotove(listOf(polozka()), celkem)
        // druhé čtení (po chybě) selže
        j.prodej.brana = null
        j.prodej.posledniPoProdeji = ProdejVysledek.Chyba("cteni")
        runCurrent()
        assertEquals(StavProdeje.Nejasny(), r.stav.value)
        // nový prodej je zakázán
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertEquals(1, j.prodej.pocetProdeju)
        // Ověřit znovu: čtení už funguje a tržba nevznikla → Selhal (lze zopakovat)
        j.prodej.posledni = ProdejVysledek.Ok(null)
        r.overZnovu()
        runCurrent()
        assertIs<StavProdeje.Selhal>(r.stav.value)
    }

    @Test
    fun overZnovuNalezneTrzbu() = runTest {
        val (r, j) = nastav()
        j.prodej.prodej = ProdejVysledek.Chyba("X")
        j.prodej.posledniPoProdeji = ProdejVysledek.Chyba("cteni")
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertEquals(StavProdeje.Nejasny(), r.stav.value)
        j.prodej.posledni = ProdejVysledek.Ok(hotova(9))
        r.overZnovu()
        runCurrent()
        assertTrue(assertIs<StavProdeje.Hotovo>(r.stav.value).dohledana)
    }

    @Test
    fun overZnovuPouzivaAktualniInstanciJadra() = runTest {
        val stare = FakeJadro()
        val zdroj = FakeZdroj(stare)
        val r = ProdejRelace(zdroj, backgroundScope)
        stare.prodej.prodej = ProdejVysledek.Chyba("X")
        stare.prodej.posledniPoProdeji = ProdejVysledek.Chyba("cteni")
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        assertEquals(StavProdeje.Nejasny(), r.stav.value)
        // jádro se mezitím znovu otevřelo
        val nove = FakeJadro()
        nove.prodej.posledni = ProdejVysledek.Ok(hotova(11))
        zdroj.stavFlow.value = StavJadra.Otevreno(nove)
        val staraCteni = stare.prodej.pocetCteni
        r.overZnovu()
        runCurrent()
        assertEquals(staraCteni, stare.prodej.pocetCteni)
        assertEquals(1, nove.prodej.pocetCteni)
        assertIs<StavProdeje.Hotovo>(r.stav.value)
    }

    @Test
    fun zruseniScopePropustiCancellationBezNejasny() = runTest {
        val j = FakeJadro()
        val scope = CoroutineScope(coroutineContext + Job())
        val r = ProdejRelace(FakeZdroj(j), scope)
        j.prodej.brana = CompletableDeferred()
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        scope.cancel()
        runCurrent()
        assertEquals(StavProdeje.Probiha(), r.stav.value)
    }

    @Test
    fun vykonejJeSerializovanyJednimMutexem() = runTest {
        val (r, _) = nastav()
        var soucasne = 0
        var maximum = 0
        val op: suspend (ProdejPristup) -> Unit = {
            soucasne++
            maximum = maxOf(maximum, soucasne)
            delay(100)
            soucasne--
        }
        backgroundScope.launch { r.vykonej(op) }
        backgroundScope.launch { r.vykonej(op) }
        runCurrent()
        testScheduler.advanceUntilIdle()
        assertEquals(1, maximum)
    }

    @Test
    fun noveZPrazdnehoStavuAJenZHotovoSelhal() = runTest {
        val (r, j) = nastav()
        j.prodej.brana = CompletableDeferred()
        r.prodejHotove(listOf(polozka()), celkem)
        runCurrent()
        r.novy() // Probiha se ignoruje
        assertEquals(StavProdeje.Probiha(), r.stav.value)
        j.prodej.brana!!.complete(Unit)
        runCurrent()
        r.novy()
        assertEquals(StavProdeje.Volny, r.stav.value)
    }

    @Test
    fun nactiPosledniVraciNullPriChybeCteni() = runTest {
        val (r, j) = nastav()
        j.prodej.vyjimkaPriCteni = IllegalStateException("x")
        assertEquals(null, r.nactiPosledni())
        j.prodej.vyjimkaPriCteni = null
        j.prodej.posledni = ProdejVysledek.Ok(hotova(3))
        assertEquals(3L, r.nactiPosledni()?.id?.hodnota)
    }
}
