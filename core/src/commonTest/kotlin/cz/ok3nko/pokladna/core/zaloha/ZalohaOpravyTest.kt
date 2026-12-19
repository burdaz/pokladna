package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.provoz
import cz.ok3nko.pokladna.core.db.realneNeboNull
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.StavRady
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlin.concurrent.Volatile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** Opravy po review zálohy (čas snímku, verze aplikace, stavy trezoru, společný zámek); nové testy v novém souboru. */
class ZalohaOpravyTest {
    private val pg = EetEnvironment.PLAYGROUND

    private class Zavora {
        @Volatile
        var otevrena = false

        @Volatile
        var cekaji = 0

        fun pockej() {
            cekaji++
            val t0 = TimeSource.Monotonic.markNow()
            while (!otevrena) check(t0.elapsedNow() < 20.seconds) { "Závora se neotevřela" }
        }
    }

    /** Čas v manifestu a v `InfoZalohy` je čas snímku; tržba vzniklá během kontrol v záloze není. */
    @Test
    fun vytvorenoJeCasSnimkuATrzbaPoSnimkuVZalozeNeni() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val o = Otevirac(adresar)
        o.hodiny.cas = CAS_SNIMKU
        var jadro: PokladnaCore? = null
        var vlozeno = false
        o.cteni = { puvodni ->
            { n: NazevSouboru ->
                if (".zaloha" in n.nazev && !vlozeno) {
                    vlozeno = true
                    o.hodiny.cas = CAS_SNIMKU + 10
                    TestDb(checkNotNull(jadro).driver, pg).trzba() // dat_trzby (1 800 000 000) > čas snímku
                }
                puvodni(n)
            }
        }
        val c = o.ok()
        jadro = c
        if (!c.uloziste.baleni.podporovano) return@sCore
        val z = c.vytvorNeboNull() ?: return@sCore
        assertEquals(CAS_SNIMKU, z.info.vytvoreno, "čas snímku, ne čas dokončení")
        assertEquals(CAS_SNIMKU, ManifestZalohy.parse(c.uloziste.baleni.zkontroluj(z.bajty).manifest).vytvoreno)
        val live = TestDb(c.driver, pg)
        assertEquals(5L, live.pocet("trzba"), "tržba vznikla za běhu zálohy")
        assertTrue(live.d.dotazLong("SELECT max(dat_trzby) FROM trzba")!! >= z.info.vytvoreno)
        val (kopie, adr) = rozbalDoAdresare(c.uloziste, z.bajty, pg)
        try {
            assertEquals(4, precti(kopie, SouborDb(pg).db).tabulky.getValue("trzba").size, "v záloze není")
            assertEquals(4L, z.info.trzbaMax)
        } finally {
            platforma.smaz(adr)
        }
    }

    @Test
    fun verzeAplikaceSeBereZParametruEet() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok() // FakeEet: verze 7
        val z = c.vytvorNeboNull() ?: return@sCore
        assertEquals(7, ManifestZalohy.parse(c.uloziste.baleni.zkontroluj(z.bajty).manifest).aplikace)
    }

    @Test
    fun vicNezSedmadvacetStavuTrezoruZapiseNejnovejsich() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val c = o.prod()
        if (!c.uloziste.baleni.podporovano) return@sCore
        o.trezor.stavy[EetEnvironment.PRODUKCE] =
            (2026..2029).flatMap { r -> (1..9).map { StavRady(r, it, 5) } }.toMutableList() // 36 stavů
        val z = c.vytvorNeboNull()!!
        val m = ManifestZalohy.parse(c.uloziste.baleni.zkontroluj(z.bajty).manifest)
        assertEquals(TrezorStavZalohy.OK, m.trezorStav)
        assertEquals(27, m.trezor.size)
        assertTrue(m.trezor.any { it.rok == 2029 && it.z == 9 }, "nejnovější stav je zapsán")
        assertTrue(m.trezor.none { it.rok == 2026 && it.z == 1 }, "nejstarší stavy odpadly")
    }

    /** Dvě instance služby nad týmž úložištěm sdílejí zámek (společné `.zaloha.tmp`). */
    @Test
    fun zamekJeSpolecnyProVsechnyInstance() = sCore { adresar ->
        pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        if (!c.uloziste.baleni.podporovano) return@sCore
        val zavora = Zavora()
        val obal = object : BaleniZalohy by c.uloziste.baleni {
            override fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray {
                zavora.pockej()
                return c.uloziste.baleni.zabal(manifest, db, cas)
            }
        }
        val prvni = ZalohaDb(c) { obal }
        val druha = ZalohaDb(c)
        val a = async(Dispatchers.Default) { prvni.vytvor() }
        cekejNa { zavora.cekaji > 0 }
        val b = async(Dispatchers.Default) { druha.vytvor() }
        assertNull(realneNeboNull(300.milliseconds) { b.await() }, "druhá instance čeká na zámek první")
        zavora.otevrena = true
        assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(a.await())
        assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(b.await())
        assertEquals(emptyList(), platforma.vypis(adresar).filter { ".zaloha" in it })
    }

    private companion object {
        const val CAS_SNIMKU = 1_799_999_990L
    }
}
