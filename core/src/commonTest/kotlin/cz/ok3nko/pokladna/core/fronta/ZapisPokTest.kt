@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.db.KodSqlite
import cz.ok3nko.pokladna.core.db.SqliteKodException
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes

/** docs/28 kap. 4.1, 6.4 (T5r, ZabraniTest): selhání zápisů T4, T4a, T5, T6, úklid osiřelých PROBIHA. */
class ZapisPokTest {
    private fun hak(
        faze: RepozitarFronty.FazeHaku,
        kod: Int,
        kolikrat: Int = Int.MAX_VALUE,
    ): (RepozitarFronty.FazeHaku) -> Unit {
        var n = 0
        return { f -> if (f == faze && n++ < kolikrat) throw SqliteKodException(kod) }
    }

    @Test
    fun t5PrechodnaJednouUspeje() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        c.frontaImpl.repo.hak = hak(RepozitarFronty.FazeHaku.T5, KodSqlite.BUSY, 1)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
    }

    @Test
    fun t5PrechodnaTrikratPrerusenoAAudit() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        c.frontaImpl.repo.hak = hak(RepozitarFronty.FazeHaku.T5, KodSqlite.BUSY)
        assertEquals(VysledekDavky.Chyba("ZapisSelhal"), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
        assertEquals(listOf("pokus=1;trzba=1"), c.udalostiTypu("ZAPIS_POK_SELHAL")) // bez POK, EIČ, Dat
        assertTrue(c.udalostiTypu("BLOKACE").isEmpty())
        assertTrue(f.eet.planovac.plany.load().contains(1.minutes))
        // POK se získá znovu (deduplikace FS); další pokus prvni_zaslani = 0
        c.frontaImpl.repo.hak = null
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals("PRIJATO|||0", c.pokusy()[1])
    }

    @Test
    fun t5DeterministickaSystemova() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        c.frontaImpl.repo.hak = hak(RepozitarFronty.FazeHaku.T5, KodSqlite.CONSTRAINT)
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        assertTrue(c.udalostiTypu("BLOKACE").single().startsWith("blokace=SYSTEMOVA;zdroj=ZAPIS;pokus=1;verze=7"))
        assertTrue(c.udalostiTypu("ZAPIS_POK_SELHAL").none { it.contains("-ff") })
        // pozdější PRIJATO SYSTEMOVA(zdroj=ZAPIS) zruší (op 9)
        c.frontaImpl.repo.hak = null
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.odesilac.skript(prijatoPg())
        assertEquals(ZasahVysledek.Ok, realne { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) })
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
    }

    @Test
    fun t4DeterministickaPredT4() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        c.frontaImpl.repo.hak = hak(RepozitarFronty.FazeHaku.T4, KodSqlite.CONSTRAINT)
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(emptyList(), c.pokusy()) // T4 se nezapsal (rollback)
        assertTrue(c.udalostiTypu("BLOKACE").single().startsWith("blokace=SYSTEMOVA;zdroj=ZAPIS;pokus=0;"))
        assertEquals(0, f.odesilac.pocet)
    }

    @Test
    fun t6PrechodnaPrerusitTicho() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(docasna(-1))
        c.frontaImpl.repo.hak = hak(RepozitarFronty.FazeHaku.T6, KodSqlite.BUSY)
        assertIs<VysledekDavky.Chyba>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
    }

    @Test
    fun t4aPrechodnaLokalniTicho() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.eet.klice.priPodpisu = {
            throw cz.ok3nko.eet.crypto.EetPodpisException(cz.ok3nko.eet.crypto.DruhChybyPodpisu.PODPIS, null, "X")
        }
        c.frontaImpl.repo.hak = hak(RepozitarFronty.FazeHaku.T4A, KodSqlite.BUSY)
        assertIs<VysledekDavky.Chyba>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        // tichý zápis T9: nic neodešlo → PRED_ODESLANIM (další pokus prvni_zaslani = 1)
        assertEquals(listOf("LOKALNI_CHYBA|PRED_ODESLANIM||1"), c.pokusy())
    }

    @Test
    fun osirelyProbihaUklidiDalsiPruchod() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(docasna(-1))
        var t6 = true
        c.frontaImpl.repo.hak = { faze ->
            if (faze == RepozitarFronty.FazeHaku.TICHO || (faze == RepozitarFronty.FazeHaku.T6 && t6)) {
                throw SqliteKodException(KodSqlite.IOERR)
            }
        }
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(listOf("PROBIHA|||1"), c.pokusy()) // selhal i prerusitTicho
        c.frontaImpl.repo.hak = null
        t6 = false
        f.odesilac.skript(prijatoPg())
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1", "PRIJATO|||0"), c.pokusy())
        assertEquals(listOf("pokus=1;trzba=1;zdroj=BEH"), c.udalostiTypu("PRERUSENY_POKUS"))
    }

    @Test
    fun osirelyZaBehuPrimoVDb() = sCore { a ->
        val f = FrontaTest(a)
        // PROBIHA z fixture převede T8 při otevření
        val c = f.otevri(trzeb = 1) { t -> t.pokus(1) }
        // T8 při otevření už převedl na PRERUSENO; vytvoříme osiřelý za běhu přímo v DB
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        c.driver.exec(
            "INSERT INTO pokus_odeslani (trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, " +
                "certifikat_id, stav) " +
                "VALUES (1, '00000000-0000-4000-8000-000000000001', 0, 1800000000, 'PLAN', 1, 'PROBIHA')",
        )
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1", "PRERUSENO|||0", "PRIJATO|||0"), c.pokusy())
    }
}
