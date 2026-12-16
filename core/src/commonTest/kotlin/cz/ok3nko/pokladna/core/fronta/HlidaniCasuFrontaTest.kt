@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.Varovani
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.cas.HlidaniCasu
import cz.ok3nko.pokladna.core.cas.KontextCasu
import cz.ok3nko.pokladna.core.cas.PrijetiFs
import cz.ok3nko.pokladna.core.cas.UdalostCasu
import cz.ok3nko.pokladna.core.cas.ZaverCasu
import cz.ok3nko.pokladna.core.db.KodSqlite
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.SqliteKodException
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.emptyFlow
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.fetchAndIncrement
import kotlin.concurrent.atomics.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * docs/28 kap. 13 (rozhraní s PR 8) na úrovni fronty: co fronta předá hlídání času ([PrijetiFs]: `fsNemohlVidet`,
 * `podpisOveren`, časy, varování), výjimka z `kontext`/`vyhodnot` → zápis bez času (do T5r se nepočítá), výjimka
 * z `poZapisu` výsledek nemění. Hlídání času je v `PokladnaCore` pevně `HlidaniCasuZaklad`, proto test staví vlastní
 * [FrontaEet] nad DB otevřeného jádra s fake [HlidaniCasu] (jádro je pasivní, jeho dávka stojí).
 */
class HlidaniCasuFrontaTest {
    private val odchylka999 = ZaverCasu(
        listOf(UdalostCasu(TypUdalosti.ODCHYLKA_CASU, "zdroj=POTVRZENI;odchylka=999")),
        ulozitCasFs = true,
        odchylkaPokusuS = null,
    )

    /** Fake hlídání: zaznamená vstupy, volitelně vyhodí výjimku v dané fázi. */
    private class FakeHlidani : HlidaniCasu {
        val prijeti = AtomicReference<List<PrijetiFs>>(emptyList())
        val kontextu = AtomicInt(0)
        val vyhodnoceni = AtomicInt(0)
        val poZapisu = AtomicInt(0)
        var chybaKontext: Exception? = null
        var chybaVyhodnot: Exception? = null
        var chybaPoZapisu: Exception? = null
        var zaver: ZaverCasu = ZaverCasu.PRAZDNY

        override fun kontext(db: PokladnaDb): KontextCasu {
            kontextu.fetchAndIncrement()
            chybaKontext?.let { throw it }
            return KontextCasu(null, uzVyhodnoceno = false)
        }

        override fun vyhodnot(p: PrijetiFs, k: KontextCasu): ZaverCasu {
            vyhodnoceni.fetchAndIncrement()
            prijeti.update { it + p }
            chybaVyhodnot?.let { throw it }
            return zaver
        }

        override suspend fun poZapisu(p: PrijetiFs, z: ZaverCasu) {
            poZapisu.fetchAndIncrement()
            chybaPoZapisu?.let { throw it }
        }
    }

    /** Vlastní fronta nad DB jádra (pasivní: bez přepočtu a prvního pokusu; dávka na `zpracuj` běží). */
    private class Vlastni(f: FrontaTest, c: PokladnaCore, h: HlidaniCasu, zdroj: ZdrojOvereniPodpisu) {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val fronta = FrontaEet(
            prostredi = f.prostredi,
            rezim = RezimDb.PLNY,
            zapis = c.zapis,
            brana = c.brana,
            db = c.db,
            zdravi = c.brana.zdravi,
            p = f.eet.parametry,
            hodiny = f.hodiny,
            hlidani = h,
            casFs = { null },
            zmeny = emptyFlow(),
            existujiOdlozene = { false },
            scope = scope,
            logger = null,
            zdrojOvereni = zdroj,
            n = NastaveniFronty(pasivni = true),
        ).also { it.spust() }

        suspend fun zavri() {
            fronta.zastavAPockej()
            scope.cancel()
        }
    }

    private suspend fun FrontaTest.vlastni(
        trzeb: Int,
        h: HlidaniCasu,
        zdroj: ZdrojOvereniPodpisu = ZdrojOvereniPodpisu.VYCHOZI,
    ): Pair<PokladnaCore, Vlastni> {
        val c = otevri(trzeb = trzeb, nastaveni = NastaveniFronty(pasivni = true))
        return c to Vlastni(this, c, h, zdroj)
    }

    /** `fsNemohlVidet` = `prvni_zaslani` pokusu (R24/D7); `podpisOveren` jen ze zdroje; časy a varování beze změny. */
    @Test
    fun prijetiFsNeseFsNemohlVidetPodpisACasy() = sCore { a ->
        val f = FrontaTest(a)
        val h = FakeHlidani()
        val (c, v) = f.vlastni(trzeb = 2, h = h, zdroj = ZdrojOvereniPodpisu { _, _ -> false })
        f.odesilac.skript(
            nedoruceno,
            { z -> f.odesilac.prijato(z).result },
            { z -> f.odesilac.prijato(z, varovani = listOf(Varovani(4, "v4"), Varovani(1, "v1"))).result },
        )
        assertIs<VysledekDavky.Backoff>(realne { v.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(0, h.vyhodnoceni.load()) // NEDORUCENO hlídání nevolá
        assertEquals(VysledekDavky.Hotovo, realne { v.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("NEDORUCENO|SIT||1", "PRIJATO|||0", "PRIJATO|||1"), c.pokusy())
        val p = h.prijeti.load()
        assertEquals(2, p.size)
        val z = f.odesilac.odeslane.load()
        // opakování tržby 1: FS mohl vidět předchozí zprávu (duplicita, původní dat_prij)
        assertFalse(p[0].fsNemohlVidet)
        assertEquals(1L, p[0].trzbaId)
        assertEquals(2L, p[0].pokusId)
        assertEquals(z[1].datOdesl, p[0].datOdeslS)
        assertEquals(z[1].datOdesl, p[0].datPrijS)
        // první zaslání tržby 2
        assertTrue(p[1].fsNemohlVidet)
        assertEquals(2L, p[1].trzbaId)
        assertEquals(setOf(4, 1), p[1].varovaniKody)
        for (x in p) {
            assertEquals(EetEnvironment.PLAYGROUND, x.prostredi)
            assertEquals(false, x.podpisOveren) // hodnota zdroje beze změny (Z18)
            assertEquals(1_800_000_000L, x.datTrzbyS)
            assertTrue(x.tedOdeslaniS <= x.tedOdpovediS)
            assertTrue(x.odeslaniMonoMs <= x.odpovedMonoMs)
        }
        assertEquals(2, h.poZapisu.load())
        v.zavri()
    }

    /**
     * Výjimka z `vyhodnot` → rollback a opakování bez času: PRIJATO zapsáno, `poZapisu` se nevolá, `vyhodnot` se
     * znovu nevolá a pokus se do T5r nepočítá (2 přechodná selhání zápisu po něm ještě projdou, MAX_T5R = 3).
     */
    @Test
    fun vyjimkaZVyhodnotJeBezCasuANepocitaSeDoT5r() = sCore { a ->
        val f = FrontaTest(a)
        val h = FakeHlidani().apply {
            chybaVyhodnot = IllegalStateException("TAJNE hlidani")
            zaver = odchylka999
        }
        val (c, v) = f.vlastni(trzeb = 1, h = h)
        var n = 0
        v.fronta.repo.hak = { faze ->
            if (faze == RepozitarFronty.FazeHaku.T5 && n++ < 2) throw SqliteKodException(KodSqlite.BUSY)
        }
        assertEquals(VysledekDavky.Hotovo, realne { v.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(1, h.kontextu.load())
        assertEquals(1, h.vyhodnoceni.load())
        assertEquals(0, h.poZapisu.load())
        assertEquals(3, n) // 1× hlídání (bez T5) + 2× BUSY + úspěch
        assertTrue(c.udalostiTypu("ODCHYLKA_CASU").isEmpty())
        assertTrue(c.udalostiTypu("ZAPIS_POK_SELHAL").isEmpty())
        v.zavri()
    }

    @Test
    fun vyjimkaZKontextuJeBezCasu() = sCore { a ->
        val f = FrontaTest(a)
        val h = FakeHlidani().apply { chybaKontext = IllegalStateException("kontext") }
        val (c, v) = f.vlastni(trzeb = 1, h = h)
        assertEquals(VysledekDavky.Hotovo, realne { v.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(1, h.kontextu.load())
        assertEquals(0, h.vyhodnoceni.load())
        assertEquals(0, h.poZapisu.load())
        v.zavri()
    }

    /** Události času se zapíší v T5 jednou; výjimka z `poZapisu` výsledek pokusu ani tržby nemění (kap. 13.1 bod 3). */
    @Test
    fun udalostCasuVT5AVyjimkaZPoZapisu() = sCore { a ->
        val f = FrontaTest(a)
        val h = FakeHlidani().apply {
            zaver = odchylka999
            chybaPoZapisu = IllegalStateException("trezor")
        }
        val (c, v) = f.vlastni(trzeb = 2, h = h)
        assertEquals(VysledekDavky.Hotovo, realne { v.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|||1", "PRIJATO|||1"), c.pokusy())
        assertEquals(listOf("POTVRZENA", "POTVRZENA"), c.stavyTrzeb())
        assertEquals(List(2) { "zdroj=POTVRZENI;odchylka=999" }, c.udalostiTypu("ODCHYLKA_CASU"))
        assertEquals(2, h.poZapisu.load())
        v.zavri()
    }

    /**
     * Kap. 13.1 bod 3 (review PR 6, tester 1 – noční rozhodnutí): událost hlídání času, kterou DB odmítne (zde typ se
     * strážním triggerem formátu), výsledek pokusu nemění – rollback a T5 bez času, do T5r se nepočítá.
     */
    @Test
    fun odmitnutaUdalostCasuNemeniVysledek() = sCore { a ->
        val f = FrontaTest(a)
        val h = FakeHlidani().apply {
            zaver = ZaverCasu(listOf(UdalostCasu(TypUdalosti.OVERENI_SPOJENI, "neplatny")), false, null)
        }
        val (c, v) = f.vlastni(trzeb = 1, h = h)
        assertEquals(VysledekDavky.Hotovo, realne { v.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertTrue(c.udalostiTypu("BLOKACE").isEmpty())
        v.zavri()
    }
}
