@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.overInvariantRady
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Ukončení procesu, zrušení a souběh mazání s prodejem, frontou EET a zavřením (docs/48 kap. 8, 15). */
class MazaniSoubehTest {
    private val y = 2026
    private val soubor = SouborDb(EetEnvironment.PLAYGROUND).nazev

    /** Stav disku, jaký by zůstal po ukončení procesu právě teď (DB a WAL; `-shm` si SQLite obnoví). */
    private fun otiskDisku(adresar: String): List<Pair<String, ByteArray>> = listOf(soubor, "$soubor-wal")
        .filter { platforma.existuje(cesta(adresar, it)) }
        .map { it to platforma.cti(cesta(adresar, it)) }

    /** Otevře [disk] v novém adresáři jako po restartu aplikace a vrátí obsah evidence. */
    private suspend fun poRestartu(disk: List<Pair<String, ByteArray>>): Map<String, List<String>> {
        val a = platforma.novyAdresar()
        disk.forEach { (n, data) -> platforma.zapis(cesta(a, n), data) }
        val c = Otevirac(a, FakeHodiny(CAS_MAZANI)).ok()
        val o = c.obsah()
        c.overIntegritu()
        c.zavri()
        platforma.smaz(a)
        return o
    }

    /** Proces skončí po kterémkoli kroku: po restartu je v DB celý rok, po dokončené transakci nic z něj. */
    @Test
    fun ukonceniProcesuPoKazdemKroku() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val m = c.mazani as RocniMazaniDb
        val n = c.navrhOk(y)
        val pred = poRestartu(otiskDisku(a))
        c.driver.exec("PRAGMA cache_size = 1") // stránky transakce jdou do WAL ještě před commitem
        val disky = mutableMapOf<RocniMazaniDb.Krok, List<Pair<String, ByteArray>>>()
        m.poKroku = { disky[it] = otiskDisku(a) }
        c.mazani.smaz(n, "$y").ok()
        val hotovo = otiskDisku(a)
        assertEquals(RocniMazaniDb.Krok.entries, disky.keys.toList())
        for ((krok, disk) in disky) assertEquals(pred, poRestartu(disk), "ukončení po $krok")
        val po = poRestartu(hotovo)
        assertEquals(c.obsah(), po, "potvrzená transakce je na disku")
        assertTrue(po.getValue("ciselna_rada").size < pred.getValue("ciselna_rada").size)
    }

    /** Zrušení obrazovky po kterémkoli kroku mazání nepřeruší ani nerozdělí. */
    @Test
    fun zruseniPoKazdemKroku() = sCore { a ->
        for (krok in RocniMazaniDb.Krok.entries) {
            val adresar = platforma.novyAdresar()
            val (_, c) = pokladnaSDaty(adresar)
            val n = c.navrhOk(y)
            val obrazovka = CoroutineScope(Job() + Dispatchers.Default)
            (c.mazani as RocniMazaniDb).poKroku = { if (it == krok) obrazovka.cancel() }
            val uloha = obrazovka.launch { c.mazani.smaz(n, "$y") }
            realne { uloha.join() }
            assertTrue(uloha.isCancelled, "$krok ($a)")
            assertEquals(listOf(y), c.mazani.smazane().ok().map { it.rok }, "$krok")
            assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM ciselna_rada WHERE rok = $y"), "$krok")
            c.overIntegritu()
            c.zavri()
            platforma.smaz(adresar)
        }
    }

    /** Volání zrušené dřív, než transakce začne, nic nesmaže. */
    @Test
    fun zruseniPredZacatkem() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        val pred = c.obsah()
        val uloha = CoroutineScope(Dispatchers.Default).launch(start = CoroutineStart.UNDISPATCHED) {
            this.cancel()
            c.mazani.smaz(n, "$y")
        }
        realne { uloha.join() }
        assertTrue(uloha.isCancelled)
        assertEquals(pred, c.obsah())
        c.mazani.smaz(n, "$y").ok()
    }

    /** Zavření pokladny uprostřed mazání počká na konec transakce; po otevření je rok pryč celý. */
    @Test
    fun zavreniUprostredMazani() = sCore { a ->
        val (o, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        val scope = CoroutineScope(Dispatchers.Default)
        var zavreni: Job? = null
        (c.mazani as RocniMazaniDb).poKroku = {
            if (it == RocniMazaniDb.Krok.REZERVACE) {
                zavreni = scope.launch { c.zavri() }
                // ať zavírání skutečně začne, než mazání pokračuje
                val start = TimeSource.Monotonic.markNow()
                @Suppress("ControlFlowWithEmptyBody")
                while (c.zdravi.value == ZdraviDb.OK && start.elapsedNow() < 2.seconds) {
                    // blokující háček testu: korutina čekat neumí
                }
            }
        }
        val v = realne { c.mazani.smaz(n, "$y") }
        realne { zavreni!!.join() }
        val c2 = o.ok()
        assertEquals(listOf(y), c2.mazani.smazane().ok().map { it.rok }, "výsledek volání: $v")
        assertEquals(0L, c2.driver.dotazLong("SELECT count(*) FROM cislo_dokladu WHERE rok = $y"))
        c2.overIntegritu()
    }

    /** Prodeje běžící zároveň s mazáním: všechny uspějí, řada nemá mezeru a rok zmizí celý. */
    @Test
    fun soubehSProdejem() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        val pred = c.driver.dotazLong("SELECT posledni FROM ciselna_rada WHERE rok = 2027")!!
        val cisla = realne(30.seconds) {
            coroutineScope {
                val prodeje = List(8) { async { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis } }
                val mazani = async { c.mazani.smaz(n, "$y").ok() }
                val r = prodeje.awaitAll()
                mazani.await()
                r
            }
        }
        assertEquals((pred + 1..pred + 8).map { "270" + it.toString().padStart(7, '0') }, cisla.sorted())
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu WHERE rok = $y"))
        overInvariantRady(c.driver)
        c.overIntegritu()
    }

    /** Dvojí potvrzení téhož návrhu zároveň: smaže se jednou, v evidenci je jediná dvojice auditů. */
    @Test
    fun dvojiPotvrzeni() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        val v = realne(30.seconds) { coroutineScope { List(2) { async { c.mazani.smaz(n, "$y") } }.awaitAll() } }
        assertEquals(1, v.count { it is MazaniVysledek.Ok }, "$v")
        assertEquals(1, v.count { it is MazaniVysledek.Odmitnuto }, "$v")
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = 'ROCNI_MAZANI'"))
        c.overIntegritu()
    }

    private suspend fun PokladnaCore.odesliRucne() = realne(30.seconds) { fronta.zpracuj(Spoustec.RUCNE) }

    /**
     * Rok se smaže, zatímco zpráva o stornu z pozdějšího roku čeká na odpověď FS (pokus `PROBIHA`): odpověď se
     * zapíše ke stejnému pokusu a storno se potvrdí s nezměněnými Daty.
     */
    @Test
    fun mazaniBehemOdesilani() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.cas = CAS_MAZANI
        var id = 0L
        val c = f.otevri(trzeb = 0) { t -> id = t.dvaRoky() }
        val xml = "SELECT hex(data_xml) FROM trzba WHERE id = $id"
        val pred = c.driver.dotazString(xml)
        var behem: List<String> = emptyList()
        var mazani: MazaniVysledek<SmazanyRok>? = null
        f.odesilac.odpoved = { z, _ ->
            val navrh = c.ulozExport(y).let { (e, bajty) -> c.mazani.navrh(e, bajty) }
            behem = c.driver.radky("SELECT trzba_id, stav FROM pokus_odeslani ORDER BY id DESC LIMIT 1", 2)
            mazani = c.mazani.smaz(navrh.ok(), "$y")
            f.odesilac.prijato(z)
        }
        f.hodiny.posun(3_600)
        c.odesliRucne()
        assertEquals(listOf("$id|PROBIHA"), behem)
        assertIs<MazaniVysledek.Ok<SmazanyRok>>(mazani, "$mazani")
        assertEquals(1, f.odesilac.pocet)
        val sloupce = "stav_eet, duvod_bez_vazby, (SELECT stav FROM pokus_odeslani p WHERE p.trzba_id = t.id " +
            "ORDER BY p.id DESC LIMIT 1)"
        assertEquals(
            listOf("POTVRZENA|PRODEJ_NEDOSTUPNY|PRIJATO"),
            c.driver.radky("SELECT $sloupce FROM trzba t WHERE id = $id", 3),
        )
        assertEquals(pred, c.driver.dotazString(xml))
        c.overIntegritu()
    }

    /** Právě odesílaná tržba mazaného roku mazání zastaví; po přijetí je potřeba ještě jeden prodej. */
    @Test
    fun odesilaSeTrzbaMazanehoRoku() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.cas = CAS_MAZANI
        val c = f.otevri(trzeb = 0) { t ->
            t.celyRok(y)
            val stara = t.prodejV(y, zacatekRoku(2027) - 60)
            t.prijatyProdej(2027)
            t.ukonci(t.pokus(stara), StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
            t.prijatyProdej(2027, den = 12)
        }
        var behem: Set<PrekazkaMazani> = emptySet()
        f.odesilac.odpoved = { z, _ ->
            behem = c.prekazky(y)
            f.odesilac.prijato(z)
        }
        f.hodiny.posun(3_600)
        c.odesliRucne()
        assertTrue(PrekazkaMazani.CEKAJICI_TRZBY in behem, "$behem")
        val poPrijeti = setOf(PrekazkaMazani.CEKA_NA_DALSI_PRODEJ, PrekazkaMazani.BEZ_OVERENEHO_EXPORTU)
        assertEquals(poPrijeti, c.prekazky(y))
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.odesliRucne()
        c.smazRok(y)
        c.overIntegritu()
    }

    /** Fronta odesílá a obsluha maže zároveň, bez řízeného pořadí. */
    @Test
    fun soubehSFrontou() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.cas = CAS_MAZANI
        val c = f.otevri(trzeb = 0) { it.dvaRoky() }
        val n = c.navrhOk(y)
        realne(30.seconds) {
            coroutineScope {
                listOf(
                    launch { c.fronta.zpracuj(Spoustec.RUCNE) },
                    launch { c.mazani.smaz(n, "$y").ok() },
                ).joinAll()
            }
        }
        f.hodiny.posun(3_600)
        c.odesliRucne()
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba WHERE stav_eet <> 'POTVRZENA'"))
        assertEquals(1, f.odesilac.pocet, "storno odešlo jednou")
        c.overIntegritu()
    }
}
