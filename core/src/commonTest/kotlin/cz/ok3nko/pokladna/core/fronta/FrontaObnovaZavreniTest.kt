@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicLong
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/** docs/28 kap. 11.3, 12, 6.6, 9 (FrontaObnovaTest, FrontaZavreniTest, PrvniPokusTest, PodpisProcesuTest). */
class FrontaObnovaZavreniTest {
    /** op 1: zrušení přesně na návratu z T4 → `PRED_ODESLANIM`, nic neodešlo, další pokus `prvni_zaslani = 1`. */
    @Test
    fun zruseniNaNavratuZT4() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        c.frontaImpl.hakPoZabrani = { job -> job?.cancel() }
        c.frontaImpl.odesliPrvni(TrzbaId(1))
        cekejNa { c.pokusy().isNotEmpty() && !c.pokusy()[0].startsWith("PROBIHA") }
        assertEquals(listOf("LOKALNI_CHYBA|PRED_ODESLANIM||1"), c.pokusy())
        assertEquals(0, f.odesilac.pocet)
        c.frontaImpl.hakPoZabrani = null
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals("PRIJATO|||1", c.pokusy()[1]) // R24, O9 [F1]
    }

    /** bz 4: zaseknutý podpis → zavírání skončí do limitu, pokus `PRED_ODESLANIM`, nic se neodešle. */
    @Test
    fun zaseknutyPodpisZavriDoLimitu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(
            trzeb = 1,
            nastaveni = NastaveniFronty(podpis = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 30.seconds)),
        )
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        f.eet.klice.priPodpisu = {
            uvnitr.store(true)
            zablokuj(pust)
        }
        try {
            realne {
                coroutineScope {
                    launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                    cekejNa { uvnitr.load() }
                    val z = TimeSource.Monotonic.markNow()
                    c.frontaImpl.zastavAPockej(1.seconds)
                    assertTrue(z.elapsedNow() < 3.seconds, "${z.elapsedNow()}")
                }
            }
            assertEquals(listOf("LOKALNI_CHYBA|PRED_ODESLANIM||1"), c.pokusy())
            assertEquals(0, f.odesilac.pocet)
        } finally {
            pust.store(true)
        }
    }

    /** op 3: zavri během HTTP dávky → výsledek se zapíše před zavřením brány. */
    @Test
    fun zavriBehemHttpZapiseVysledek() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val uvnitr = CompletableDeferred<Unit>()
        val pust = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { z, _ ->
            uvnitr.complete(Unit)
            pust.await()
            f.odesilac.prijato(z)
        }
        realne {
            coroutineScope {
                launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                uvnitr.await()
                val zavirani = async(Dispatchers.Default) { c.zavri() }
                kotlinx.coroutines.delay(300)
                pust.complete(Unit)
                zavirani.await()
            }
        }
        // znovu otevřít a ověřit zápis
        val c2 = f.o.ok()
        assertEquals(listOf("PRIJATO|||1"), c2.pokusy())
        assertEquals(listOf("POTVRZENA"), c2.stavyTrzeb())
    }

    /** Zavření po limitu během HTTP → T9 `PRERUSENO` ještě přes otevřenou bránu. */
    @Test
    fun zavriPoLimituBehemHttpPreruseno() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val uvnitr = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { _, _ ->
            uvnitr.complete(Unit)
            CompletableDeferred<Unit>().await()
            error("nedosažitelné")
        }
        realne {
            launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
            uvnitr.await()
            c.frontaImpl.zastavAPockej(500.milliseconds)
        }
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
    }

    /**
     * D1 (docs/52 kap. 4.5, 4.7; iOS uspání procesu během výměny): přerušený pokus skončí `PRERUSENO` a další pokus po
     * novém otevření má **nové `uuid_zpravy`**, `prvni_zaslani = false` a stejná Data. Na tento test odkazuje
     * `ObsluhaUlohyTest.vypreniDokonciFalseJednouADavkuNerusi` (iOS ho testuje jen proti falešné frontě).
     */
    @Test
    fun preruseniBehemHttpDalsiPokusNoveUuidAPrvniZaslaniFalse() = sCore { a ->
        val f = FrontaTest(a)
        // Reálný čas zprávy (`dat_odesl`) se mezi pokusy posune o 20 s (první pokus 20 s „v minulosti“, stále čerstvý).
        val zpozdeni = AtomicLong(20)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(realnyCas = { epochSecondsNow() - zpozdeni.load() }))
        val data = c.driver.radky("SELECT data_xml FROM trzba", 1)
        val uvnitr = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { _, _ ->
            uvnitr.complete(Unit)
            CompletableDeferred<Unit>().await()
            error("nedosažitelné")
        }
        realne {
            launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
            uvnitr.await()
            c.frontaImpl.zastavAPockej(500.milliseconds)
        }
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        val datOdeslPrvniho = c.driver.radky("SELECT dat_odesl FROM pokus_odeslani ORDER BY id", 1).single().toLong()
        realne { c.zavri() }
        zpozdeni.store(0)
        val c2 = f.o.ok()
        f.odesilac.skript(prijatoPg())
        assertEquals(VysledekDavky.Hotovo, realne { c2.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1", "PRIJATO|||0"), c2.pokusy())
        val z = f.odesilac.odeslane.load()
        assertEquals(2, z.size)
        assertTrue(z[0].prvniZaslani)
        assertFalse(z[1].prvniZaslani)
        assertNotEquals(z[0].uuidZpravy, z[1].uuidZpravy)
        assertEquals(datOdeslPrvniho, z[0].datOdesl)
        assertNotEquals(z[0].datOdesl, z[1].datOdesl, "nový dat_odesl")
        assertTrue(z[1].datOdesl > z[0].datOdesl)
        assertEquals(z.map { it.uuidZpravy }, c2.driver.radky("SELECT uuid_zpravy FROM pokus_odeslani ORDER BY id", 1))
        assertEquals(data, c2.driver.radky("SELECT data_xml FROM trzba", 1), "Data se nemění")
    }

    /** ke 5: prodej po zastavení fronty → `PRVNI_POKUS_BLOKOVAN(duvod=ZAVRENO)`. */
    @Test
    fun prodejPoZastaveniAuditZavreno() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        realne { c.frontaImpl.zastavAPockej() }
        val t = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
        assertEquals(listOf("trzba=${t.id.hodnota};duvod=ZAVRENO"), c.udalostiTypu("PRVNI_POKUS_BLOKOVAN"))
    }

    /** T8: „pád“ s PROBIHA → při otevření PRERUSENO, další pokus `prvni_zaslani = 0`. */
    @Test
    fun padT8() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1) { t -> t.pokus(1) }
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals("PRIJATO|||0", c.pokusy()[1])
    }

    // ---------------------------------------------------------------- první pokus (kap. 6.6)

    @Test
    fun prvniPokusNeblokujeProdejAOdesle() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        val pust = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { z, _ ->
            pust.await()
            f.odesilac.prijato(z)
        }
        val t = realne(3.seconds) { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() } // nečeká na HTTP
        pust.complete(Unit)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(
            1L,
            c.pocet("SELECT count(*) FROM pokus_odeslani WHERE spoustec = 'PRODEJ' AND trzba_id = ${t.id.hodnota}"),
        )
    }

    @Test
    fun prvniPokusPoPrijatoDoslaOstatni() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2) // dvě čekající z dřívějška
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA", "POTVRZENA") }
    }

    @Test
    fun prvniPokusZastarala3xAuditAPlan() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0, nastaveni = NastaveniFronty(realnyCas = { epochSecondsNow() - 100 }))
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
        assertEquals(List(3) { "LOKALNI_CHYBA|ZASTARALA||1" }, c.pokusy())
        assertTrue(c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").single().endsWith(";duvod=ZASTARALA"))
        assertTrue(f.eet.planovac.plany.load().isNotEmpty())
    }

    @Test
    fun r27BezCertifikatuVynechano() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0, cert = false)
        val t = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
        assertEquals(listOf("trzba=${t.id.hodnota};blokace=CERT_NEPOUZITELNY"), c.udalostiTypu("PRVNI_POKUS_BLOKOVAN"))
        assertEquals(emptyList(), c.pokusy())
        assertEquals(0, f.eet.klice.podepisovacu.load())
    }

    @Test
    fun r27PriEicBlokaciPokusSPriBlokaci() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(odmitnuto(6), prijatoPg())
        assertEquals(VysledekDavky.Blokovano(Blokace.EIC), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        // první pokus proběhl s pri_blokaci = 1; PRIJATO → blokaci zruší a doslání (§ 20)
        cekejNa { c.pocet("SELECT count(*) FROM pokus_odeslani WHERE pri_blokaci = 1 AND stav = 'PRIJATO'") == 1L }
        cekejNa { c.stavyTrzeb() == listOf("ODMITNUTA", "POTVRZENA", "POTVRZENA") }
    }

    // ---------------------------------------------------------------- PodpisProcesu (kap. 9)

    @Test
    fun podpisZaseknutyLimitPakZaseknutyPakOk() = sCore { _ ->
        val p = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 300.milliseconds)
        val pust = AtomicBoolean(false)
        val ok = cz.ok3nko.eet.odesilani.Priprava.Chyba(cz.ok3nko.eet.odesilani.DruhChybyPripravy.PODPIS, "x")
        assertEquals(
            PodpisVysledek.Limit,
            realne {
                p.priprav {
                    zablokuj(pust)
                    ok
                }
            },
        )
        cekejNa { p.zaseknuty }
        assertEquals(PodpisVysledek.Zaseknuty, realne { p.priprav { ok } })
        pust.store(true)
        cekejNa { !p.zaseknuty }
        val v = realne { p.priprav { ok } }
        assertTrue(v is PodpisVysledek.Ok && v.priprava === ok)
        // výjimka z bloku → Vyjimka(simpleName)
        val e = realne { p.priprav { throw IllegalStateException("TAJNE") } }
        assertTrue(e is PodpisVysledek.Vyjimka && e.typ == "IllegalStateException")
    }

    @Test
    fun podpisSouběžnyCekaNeselze() = sCore { _ ->
        val p = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 5.seconds)
        val pust = AtomicBoolean(false)
        val ok = cz.ok3nko.eet.odesilani.Priprava.Chyba(cz.ok3nko.eet.odesilani.DruhChybyPripravy.PODPIS, "x")
        val v = realne {
            coroutineScope {
                val prvni = async(Dispatchers.Default) {
                    p.priprav {
                        zablokuj(pust)
                        ok
                    }
                }
                kotlinx.coroutines.delay(100)
                val druhy = async(Dispatchers.Default) { p.priprav { ok } }
                kotlinx.coroutines.delay(200)
                assertTrue(!druhy.isCompleted) // čeká ve frontě
                pust.store(true)
                listOf(prvni.await(), druhy.await())
            }
        }
        assertTrue(v.all { it is PodpisVysledek.Ok })
    }

    @Test
    fun zruseniVolajicihoBehemPodpisu() = sCore { _ ->
        val p = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 600.milliseconds)
        val pust = AtomicBoolean(false)
        val ok = cz.ok3nko.eet.odesilani.Priprava.Chyba(cz.ok3nko.eet.odesilani.DruhChybyPripravy.PODPIS, "x")
        realne {
            coroutineScope {
                val prvni = launch(Dispatchers.Default) {
                    p.priprav {
                        zablokuj(pust)
                        ok
                    }
                }
                kotlinx.coroutines.delay(100)
                prvni.cancel() // zámek dál drží strážce
                val druhy = async(Dispatchers.Default) { p.priprav { ok } }
                kotlinx.coroutines.delay(200)
                assertTrue(!druhy.isCompleted) // další podpis nezačne dřív, než d skončí
                // po limitu: zaseknutý
                assertEquals(PodpisVysledek.Zaseknuty, druhy.await())
            }
        }
        pust.store(true)
        cekejNa { !p.zaseknuty }
    }

    /** ke 1: prodej během podpisu dávky → první pokus počká na podpis a proběhne. */
    @Test
    fun prodejBehemPodpisuDavky() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(
            trzeb = 1,
            nastaveni = NastaveniFronty(podpis = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 5.seconds)),
        )
        val pust = AtomicBoolean(false)
        val prvni = AtomicBoolean(true)
        f.eet.klice.priPodpisu = { if (prvni.compareAndSet(expectedValue = true, newValue = false)) zablokuj(pust) }
        realne {
            coroutineScope {
                launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                cekejNa { f.eet.klice.podpisu.load() == 1 }
                c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
                kotlinx.coroutines.delay(300)
                pust.store(true)
            }
        }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        assertEquals(0L, c.pocet("SELECT count(*) FROM pokus_odeslani WHERE stav != 'PRIJATO'"))
    }
}
