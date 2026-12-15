@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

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
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Q-4b-2 A (autor 15. 12. 2026): blokace `CERT_NEPOUZITELNY` kvůli `platny_od > teď` naplánuje pokus přesně na
 * `platny_od` (přes `PlanovacOdesilani`, nejvýš jednou pro tentýž `platny_od`); po začátku platnosti `PLAN` dosílá.
 */
class CertPlatnostOdTest {
    /** Aktivní certifikát s danou platností (místo výchozího z fixture – certifikát je v DB neměnný). */
    private fun certOd(od: Long, doo: Long = 1_900_000_000L): (TestDb) -> Unit = { t ->
        t.vlozCertifikat(t.certifikatRadek(aktivni = true) + mapOf("platny_od" to "$od", "platny_do" to "$doo"))
    }

    private suspend fun PokladnaCore.stav(): StavFronty {
        realne { frontaImpl.prepocitejStav() }
        return fronta.stav.value
    }

    @Test
    fun davkaBlokujeANaplanujeNaPlatnyOd() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certOd(od))
        assertEquals(VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf(7_200.seconds), f.eet.planovac.plany.load())
        assertEquals(emptyList(), c.pokusy())
        assertEquals(0, f.eet.klice.podepisovacu.load())
        // stav: blokace; časovač se probudí na platny_od jen kvůli přepočtu (nic nezařazuje)
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY), c.stav().blokace)
        assertEquals(od, c.frontaImpl.dalsiProbuzeni)
    }

    /** Žádné opakované plánování pro tentýž `platny_od` (dávka, RUCNE, první pokus, přepočet, posun hodin). */
    @Test
    fun proTentyzPlatnyOdNejvysJednou() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certOd(od))
        repeat(3) {
            assertEquals(
                VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY),
                realne { c.fronta.zpracuj(Spoustec.PLAN) },
            )
        }
        assertEquals(
            VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY),
            realne { c.fronta.zpracuj(Spoustec.RUCNE) },
        )
        c.frontaImpl.odesliPrvni(TrzbaId(1))
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
        c.stav()
        f.hodiny.posun(3_600) // stále před platny_od
        assertEquals(VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        c.stav()
        assertEquals(listOf(7_200.seconds), f.eet.planovac.plany.load())
        assertEquals(emptyList(), c.pokusy())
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
        cekejNa { f.eet.planovac.plany.load().contains(7_200.seconds) }
        assertEquals(emptyList(), c.pokusy())
        assertEquals(0, f.odesilac.pocet)
        // před platny_od PLAN neodešle, po něm ano
        f.hodiny.posun(7_199)
        assertEquals(VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        f.hodiny.posun(1)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertTrue(c.stav().blokace.isEmpty())
    }

    /** T4 porovnává `platny_od` s `dat_odesl` (týž zdroj jako trigger `pokus_vznik`) → plán podle něj. */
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
        assertEquals(VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf(100.seconds), f.eet.planovac.plany.load())
        assertEquals(emptyList(), c.pokusy())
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
        val pred = f.eet.planovac.plany.load()
        assertEquals(VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(pred, f.eet.planovac.plany.load())
    }
}
