@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Q-4b-2 A (autor 15. 12. 2026): blokace `CERT_NEPOUZITELNY` kvůli `platny_od > teď` naplánuje pokus na
 * `platny_od + 60 s` (přes `PlanovacOdesilani`); plán se obnovuje při každém blokovaném průchodu a po začátku
 * platnosti `PLAN` dosílá.
 */
class CertPlatnostOdTest {
    private val blokovano = VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY)

    /** Aktivní certifikát s danou platností (místo výchozího z fixture – certifikát je v DB neměnný). */
    private fun certOd(od: Long, doo: Long = 1_900_000_000L): (TestDb) -> Unit = { t ->
        t.vlozCertifikat(t.certifikatRadek(aktivni = true) + mapOf("platny_od" to "$od", "platny_do" to "$doo"))
    }

    private suspend fun PokladnaCore.stav(): StavFronty {
        realne { frontaImpl.prepocitejStav() }
        return fronta.stav.value
    }

    private fun FrontaTest.plany() = eet.planovac.plany.load()

    @Test
    fun davkaBlokujeANaplanujeNaPlatnyOdPlus60() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certOd(od))
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(60L, FrontaEet.REZERVA_PLATNOSTI_OD_S)
        assertEquals(listOf(7_260.seconds), f.plany())
        assertEquals(emptyList(), c.pokusy())
        assertEquals(0, f.eet.klice.podepisovacu.load())
        // stav: blokace; časovač se probudí na platny_od jen kvůli přepočtu (nic nezařazuje)
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY), c.stav().blokace)
        assertEquals(od, c.frontaImpl.dalsiProbuzeni)
    }

    /** Každý blokovaný průchod plán obnoví, vždy na týž cíl `platny_od + 60`; bez průchodu žádný plán (bez smyčky). */
    @Test
    fun nikdyNaJinyCilZadnaSmycka() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certOd(od))
        repeat(3) { assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) }) }
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        c.frontaImpl.odesliPrvni(TrzbaId(1))
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
        cekejNa { f.plany().size == 5 }
        c.stav()
        realne { delay(300.milliseconds) } // přepočty a časovač nic neplánují
        assertEquals(List(5) { 7_260.seconds }, f.plany())
        f.hodiny.posun(3_600) // stále před platny_od: týž absolutní cíl
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        c.stav()
        assertEquals(List(5) { 7_260.seconds } + 3_660.seconds, f.plany())
        assertEquals(emptyList(), c.pokusy())
    }

    /** Jiný `naplanuj` plán přepíše (jeden slot, REPLACE) → další dávka z `PLAN` před `platny_od` ho obnoví. */
    @Test
    fun prepsanyPlanObnoviDalsiDavka() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certOd(od))
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        f.eet.planovac.naplanuj(EetEnvironment.PLAYGROUND, 1.minutes) // např. NikdoNeceka, backoff
        f.hodiny.posun(60)
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(7_200.seconds, f.plany().last())
    }

    /** Hodiny telefonu zpět → další průchod plánuje podle nového „teď“ na týž absolutní cíl. */
    @Test
    fun posunHodinZpet() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certOd(od))
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        f.hodiny.cas -= 3_600
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf(7_260.seconds, 10_860.seconds), f.plany())
    }

    /** Výjimku plánovače fronta spolkne (log W) a další průchod plán zopakuje. */
    @Test
    fun vyjimkaPlanovaceDalsiPruchodPlanuje() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certOd(od))
        f.eet.planovac.vyjimka = IllegalStateException("plánovač")
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(emptyList(), f.plany())
        assertTrue(f.log.text().contains("Plánovač: IllegalStateException"), f.log.text())
        f.eet.planovac.vyjimka = null
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf(7_260.seconds), f.plany())
    }

    /** První pokus (R27 ho vynechá) → audit `PRVNI_POKUS_BLOKOVAN` a plán; po `platny_od` ho `PLAN` odešle. */
    @Test
    fun prvniPokusAuditAPlanPakPlanOdesle() = sCore { a ->
        val f = FrontaTest(a)
        // reálné hodiny zprávy (jeCerstva) musí sedět s dat_odesl po posunu → začít 2 h před skutečným časem
        f.hodiny.cas = epochSecondsNow() - 7_200
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(
            trzeb = 0,
            cert = false,
            nastaveni = NastaveniFronty(realnyCas = { f.hodiny.cas }),
            priprava = certOd(od),
        )
        val t = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
        assertEquals(
            listOf("trzba=${t.id.hodnota};blokace=CERT_NEPOUZITELNY"),
            c.udalostiTypu("PRVNI_POKUS_BLOKOVAN"),
        )
        cekejNa { f.plany().isNotEmpty() }
        assertEquals(7_260.seconds, f.plany().last())
        assertEquals(emptyList(), c.pokusy())
        assertEquals(0, f.odesilac.pocet)
        // podmínka blokace je bez rezervy: před platny_od PLAN neodešle, od něj ano
        f.hodiny.posun(7_199)
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        f.hodiny.posun(1)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertTrue(c.stav().blokace.isEmpty())
    }

    /**
     * T4 porovnává `platny_od` s `dat_odesl` (týž zdroj jako trigger `pokus_vznik`) → plán podle něj; u prvního
     * pokusu je plán na `platny_od` poslední plánovací akcí (žádná 1 min).
     */
    @Test
    fun kontrolaT4PlanujePodleDatOdesl() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas - 10 // podle hodin telefonu platí, dat_odesl je 100 s před platny_od
        val c = f.otevri(
            trzeb = 1,
            cert = false,
            nastaveni = NastaveniFronty(realnyCas = { od - 100 }),
            priprava = certOd(od),
        )
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf(160.seconds), f.plany())
        c.frontaImpl.odesliPrvni(TrzbaId(1))
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
        assertEquals(listOf("trzba=1;blokace=CERT_NEPOUZITELNY"), c.udalostiTypu("PRVNI_POKUS_BLOKOVAN"))
        cekejNa { f.plany().size == 2 }
        assertEquals(listOf(160.seconds, 160.seconds), f.plany())
        assertFalse(1.minutes in f.plany())
        assertEquals(emptyList(), c.pokusy())
    }

    /**
     * Review Q-4b-2: `CERT` (`platny_od` za 5 min) + `PODPIS` (N14 za 10 min) → plán `min` = 360 s (dávka i R27);
     * průchod v `platny_od + 60` skončí na `PODPIS` mimo automat a naplánuje zbytek N14 (240 s).
     */
    @Test
    fun certAPodpisPlanujeMinAPakN14() = sCore { a ->
        val f = FrontaTest(a)
        val podpisOd = f.hodiny.cas // ukonceno pokusu z fixture (TestDb.cas)
        val od = podpisOd + 600
        val c = f.otevri(trzeb = 1, cert = false) { t ->
            certOd(od)(t)
            // pokus s aktivním certifikátem (trigger: dat_odesl ≥ platny_od), ukončený KLIC_CHYBI → PODPIS
            t.vloz("pokus_odeslani", t.pokusRadek(1) + ("dat_odesl" to "$od"))
            t.lokalniChyba(t.maxId("pokus_odeslani"), cz.ok3nko.pokladna.core.model.DuvodPokusu.KLIC_CHYBI)
        }
        f.hodiny.posun(300)
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY, Blokace.PODPIS), c.stav().blokace)
        assertTrue(realne { c.fronta.zpracuj(Spoustec.PLAN) } is VysledekDavky.Blokovano)
        assertEquals(360.seconds, f.plany().last())
        // R27: týž min
        f.eet.planovac.naplanuj(EetEnvironment.PLAYGROUND, 1.minutes)
        c.frontaImpl.odesliPrvni(TrzbaId(1))
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
        cekejNa { f.plany().last() == 360.seconds }
        // průchod v platny_od + 60: jen PODPIS, N14 ještě nenastal → plán na N14
        f.hodiny.posun(360)
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(240.seconds, f.plany().last())
        assertEquals(0, f.odesilac.pocet)
    }

    /** Hranice `platny_od` i `platny_do − 600` v časovači; konec platnosti nic neplánuje. */
    @Test
    fun hraniceOdADoMinus600() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 3_600
        val doo = od + 1_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certOd(od, doo))
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY), c.stav().blokace)
        assertEquals(od, c.frontaImpl.dalsiProbuzeni)
        f.hodiny.posun(3_600)
        assertTrue(c.stav().blokace.isEmpty())
        assertEquals(doo - 600, c.frontaImpl.dalsiProbuzeni)
        f.hodiny.posun(600)
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY), c.stav().blokace)
        val pred = f.plany()
        assertEquals(blokovano, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(pred, f.plany())
    }
}
