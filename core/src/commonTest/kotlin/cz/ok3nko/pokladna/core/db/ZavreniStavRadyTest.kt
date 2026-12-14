package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.concurrent.atomics.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Souběh `zavri()` × prodej × zápis stavu řady do trezoru (docs/25 kap. 3.4, 10): čekání `dokonci()` má limit 2 s
 * a zavírání nikdy nezablokuje – ani zaseklý, ani selhávající, ani výjimkou končící zápis.
 */
@OptIn(ExperimentalAtomicApi::class)
class ZavreniStavRadyTest {

    /** Zachytí logy (bez sdíleného měnitelného seznamu; zápis z více vláken). */
    private class Zachyt : LogWriter() {
        val zaznamy = AtomicReference<List<String>>(emptyList())
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy.update { it + "$severity $message ${throwable?.message ?: ""}" }
        }

        fun text() = zaznamy.load().joinToString("\n")
    }

    private fun Otevirac.sLogem(): Zachyt {
        val z = Zachyt()
        logger = Logger(StaticConfig(Severity.Verbose, listOf(z)))
        return z
    }

    /** Zápis do trezoru, který stojí, dokud ho test nepustí (aktivní čekání – commonTest bez blokujícího API). */
    private fun FakeTrezor.zasekni(uvnitr: AtomicBoolean, pust: AtomicBoolean, hotovo: AtomicBoolean? = null) {
        priZapisuStavu = {
            uvnitr.store(true)
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // zaseklý zápis do Keychain/AndroidKeyStore
            }
            hotovo?.store(true)
        }
    }

    /**
     * Zaseklý zápis stavu: výsledek prodeje na zápis nečeká; `zavri()` počká nejvýš limit `dokonci()` (2 s)
     * a dokončí se; po uvolnění trezoru zápis doběhne a znovuotevřená DB pokračuje v řadě.
     */
    @Test
    fun zavriNeblokujeZaseklyZapis() = sCore { adresar ->
        val o = Otevirac(adresar)
        val log = o.sLogem()
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        o.trezor.zasekni(uvnitr, pust)
        try {
            val t = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)) }.ok()
            assertEquals("2710000001", t.poradCis)
            cekejNa { uvnitr.load() }
            val zacatek = TimeSource.Monotonic.markNow()
            realne(timeout = 8.seconds) { c.zavri() }
            val trvani = zacatek.elapsedNow()
            assertTrue(trvani >= 1.5.seconds, "dokonci nečekalo na rozběhnutý zápis ($trvani)")
            assertTrue(trvani < 6.seconds, "zavírání čekalo déle než limity ($trvani)")
            assertEquals(ZdraviDb.ZAVRENA, c.zdravi.value)
            assertEquals(0, c.brana.operaci)
            assertTrue(log.text().contains("Zápis stavu řady nedoběhl do zavření"), log.text())
        } finally {
            pust.store(true)
        }
        cekejNa { o.trezor.stavy[PROD]?.toList()?.contains(StavRady(2027, 1, 1)) == true }
        o.trezor.priZapisuStavu = null
        val c2 = o.prod()
        assertEquals(listOf("1"), c2.driver.radky("SELECT count(*) FROM trzba", 1))
        assertEquals("2710000002", c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        overInvariantRady(c2.driver)
        assertFalse(log.text().contains("Nezachycená výjimka"), log.text())
    }

    /**
     * Zaseklý **a selhávající** zápis (trezor vrátí `false`): audit `ZAPIS_RADY` po uvolnění narazí na zavřenou
     * DB – nic nespadne, žádná nezachycená výjimka, zavření doběhne v limitu, evidence je konzistentní.
     */
    @Test
    fun zavriPriSelhavajicimZapisu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val log = o.sLogem()
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        o.trezor.zapisStavuUspeje = false
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        val hotovo = AtomicBoolean(false)
        o.trezor.zasekni(uvnitr, pust, hotovo)
        try {
            c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
            cekejNa { uvnitr.load() }
            realne(timeout = 8.seconds) { c.zavri() }
            assertEquals(ZdraviDb.ZAVRENA, c.zdravi.value)
        } finally {
            pust.store(true)
        }
        cekejNa { hotovo.load() }
        realne { delay(300) } // zápis po zavření doběhne (zrušený scope, audit na zavřenou DB se nezapíše)
        o.trezor.priZapisuStavu = null
        o.trezor.zapisStavuUspeje = true
        val c2 = o.prod()
        val stav = "SELECT posledni, (SELECT count(*) FROM trzba) FROM ciselna_rada"
        assertEquals(listOf("1|1"), c2.driver.radky(stav, 2))
        overInvariantRady(c2.driver)
        assertFalse(log.text().contains("Nezachycená výjimka"), log.text())
    }

    /**
     * Zaseklé **čtení** stavu řady před 1. prodejem (mimo dispečer a mimo počítadlo brány): `zavri()` na něj
     * nečeká; po uvolnění prodej skončí `DbNedostupna(ZAVRENA)` a nic nezapíše.
     */
    @Test
    fun zavriNecekaNaZasekleCteniStavu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        o.trezor.priCteniStavu = {
            uvnitr.store(true)
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // zaseklé čtení trezoru
            }
        }
        try {
            val prodej = async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) }
            cekejNa { uvnitr.load() }
            val zacatek = TimeSource.Monotonic.markNow()
            realne(timeout = 8.seconds) { c.zavri() }
            assertTrue(zacatek.elapsedNow() < 1.5.seconds, "zavri čekalo na čtení trezoru")
            pust.store(true)
            assertEquals(ProdejVysledek.DbNedostupna(ZdraviDb.ZAVRENA), realne { prodej.await() })
        } finally {
            pust.store(true)
        }
        o.trezor.priCteniStavu = null
        val c2 = o.prod()
        assertEquals(0L, c2.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
    }

    /**
     * Výjimka z trezoru při zápisu (obal ji převede na `Zapis(false, KOD_VYJIMKA)`): prodej `Ok`, audit
     * `op=ZAPIS_RADY;kod=-1`, zámek zápisů se uvolní – další zápis projde; zpráva výjimky nikdy do logu.
     */
    @Test
    fun vyjimkaZapisuNezablokujeDalsiZapisAniZavreni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val log = o.sLogem()
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) }
        o.trezor.hazet = setOf("ulozStavRady")
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        realne { c.stavRady.dokonci() }
        cekejNa { c.udalosti().any { it.startsWith("TREZOR_NEDOSTUPNY|op=ZAPIS_RADY;kod=") } }
        o.trezor.hazet = emptySet()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        realne { c.stavRady.dokonci() }
        cekejNa { o.trezor.stavy[PROD]?.toList()?.contains(StavRady(2027, 1, 3)) == true }
        realne(timeout = 8.seconds) { c.zavri() }
        assertFalse(log.text().contains(FakeTrezor.TAJEMSTVI), log.text())
        assertFalse(log.text().contains("Nezachycená výjimka"), log.text())
    }

    /**
     * Souběh: 20 prodejů × `zavri()` × pomalý zápis stavu. Každý výsledek je `Ok` nebo `DbNedostupna`, zavření
     * doběhne v limitech, po znovuotevření sedí počet tržeb a invariant řady; trezor nikdy nepřeskočí stav DB.
     */
    @Test
    fun soubehProdejuZavreniAPomalehoTrezoru() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val zapisu = AtomicInt(0)
        o.trezor.priZapisuStavu = {
            zapisu.incrementAndFetch()
            @Suppress("ControlFlowWithEmptyBody")
            for (i in 0 until 3_000_000) {
                // pomalý zápis
            }
        }
        val prodeje = (1..20).map { async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) } }
        cekejNa { zapisu.load() > 0 }
        realne(timeout = 10.seconds) { c.zavri() }
        val v = realne { prodeje.awaitAll() }
        assertTrue(v.all { it is ProdejVysledek.Ok || it is ProdejVysledek.DbNedostupna }, "$v")
        val ok = v.filterIsInstance<ProdejVysledek.Ok<*>>().size
        assertTrue(ok >= 1)
        o.trezor.priZapisuStavu = null
        val c2 = o.prod()
        assertEquals(ok.toLong(), c2.driver.dotazLong("SELECT count(*) FROM trzba"))
        overInvariantRady(c2.driver)
        // trezor smí být pozadu (R3), nikdy napřed před DB
        val vTrezoru = o.trezor.stavy[PROD]?.toList()?.singleOrNull { it.rok == 2027 && it.z == 1 }?.posledni ?: 0
        assertTrue(vTrezoru <= ok, "trezor $vTrezoru > DB $ok")
        // další prodej po znovuotevření pokračuje bez RESTART_RADY
        assertEquals(
            "271" + (ok + 1).toString().padStart(7, '0'),
            c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis,
        )
    }
}
