@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.Varovani
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.EetPodpisException
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.EetOdesilac
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.pokladna.core.db.KodSqlite
import cz.ok3nko.pokladna.core.db.SqliteKodException
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.ParametryEet
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.update
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * docs/28 kap. 15 – doplněk testera: zavření po limitu s čekajícím volajícím (invarianty 4, 6), první pokus při
 * zavírání, vlastní limit BG bez interních požadavků (5), N14 a časovač, B-2 přes vnitřní vstupy, cizí UUID v dávce,
 * varování, storno se zápornou částkou, log bez textů FS, T5r na hranici, T7 přechodně, souběh prvních pokusů
 * s úklidem, duplicitní UUID, backoff a audit při hodinách zpět, lhůty.
 */
class FrontaDoplnekTest {
    private val klicChybi: () -> Unit = { throw EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, null, "X") }

    // ---------------------------------------------------------------- zavírání (kap. 6.1 invarianty 4, 6; 11.3)

    @Test
    fun zavriPoLimituCekajiciDostaneNeaktivniNeCe() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        val uvnitr = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { _, _ ->
            uvnitr.complete(Unit)
            CompletableDeferred<Unit>().await()
            error("nedosažitelné")
        }
        val v = realne {
            coroutineScope {
                val cekajici = async(Dispatchers.Default) { runCatching { c.fronta.zpracuj(Spoustec.RUCNE) } }
                uvnitr.await()
                c.frontaImpl.zastavAPockej(500.milliseconds)
                cekajici.await()
            }
        }
        // volající sám zrušený není → výsledek, ne CancellationException
        assertEquals(VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO), v.getOrThrow())
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy()) // T9 ještě přes otevřenou bránu
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
        assertEquals(1, f.odesilac.pocet)
        assertTrue(c.frontaImpl.davkovac!!.isCompleted)
    }

    /** kap. 15 FrontaZavreniTest: `zavri` během HTTP prvního pokusu počká a výsledek se zapíše. */
    @Test
    fun zavriBehemHttpPrvnihoPokusuZapiseVysledek() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        val uvnitr = CompletableDeferred<Unit>()
        val pust = CompletableDeferred<Unit>()
        f.odesilac.odpoved = { z, _ ->
            uvnitr.complete(Unit)
            pust.await()
            f.odesilac.prijato(z)
        }
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        realne {
            coroutineScope {
                uvnitr.await()
                val zavirani = async(Dispatchers.Default) { c.zavri() }
                delay(300)
                assertFalse(zavirani.isCompleted) // čeká na sledovaný první pokus
                pust.complete(Unit)
                zavirani.await()
            }
        }
        val c2 = f.o.ok()
        assertEquals(listOf("PRIJATO|||1"), c2.pokusy())
        assertEquals(listOf("POTVRZENA"), c2.stavyTrzeb())
    }

    // ---------------------------------------------------------------- vlastní limit (invariant 5)

    /** BG s limitem kratším než mezní doba opakování + rezerva nic nezabere ani nepodepíše a vrátí `Limit` hned. */
    @Test
    fun bgSKratkymLimitemNicNeodesle() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val z = TimeSource.Monotonic.markNow()
        assertEquals(VysledekDavky.Limit, realne { c.fronta.zpracuj(Spoustec.POZADI, limit = 5.seconds) })
        assertTrue(z.elapsedNow() < 3.seconds, "${z.elapsedNow()}") // odpověď průchodu, ne vlastní timeout
        assertEquals(emptyList(), c.pokusy())
        assertEquals(0, f.eet.klice.podepisovacu.load())
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
    }

    // ---------------------------------------------------------------- podpis ve frontě (kap. 9)

    /** Zrušení volajícího během podpisu dávku nepřeruší (invariant 3): podpis doběhne, tržba se potvrdí. */
    @Test
    fun zruseniVolajicihoBehemPodpisuPokusDobehne() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(
            trzeb = 1,
            nastaveni = NastaveniFronty(podpis = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 5.seconds)),
        )
        val pust = AtomicBoolean(false)
        f.eet.klice.priPodpisu = { zablokuj(pust) }
        try {
            realne {
                coroutineScope {
                    val v = launch(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                    cekejNa { f.eet.klice.podpisu.load() == 1 }
                    v.cancelAndJoin()
                    pust.store(true)
                }
            }
            cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
            assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        } finally {
            pust.store(true)
        }
    }

    /**
     * Zaseknutý podpis (limit vypršel, podpis neskončil): dávka bez pokusu → `Blokovano(PODPIS)` a plán 15 min; první
     * pokus → audit `PODPIS_ZASEKNUTY`; po doběhnutí podpisu se odesílá zase normálně.
     */
    @Test
    fun zaseknutyPodpisDavkaIPrvniPokus() = sCore { a ->
        val podpis = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 300.milliseconds)
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(podpis = podpis))
        val pust = AtomicBoolean(false)
        val jednou = AtomicBoolean(true)
        f.eet.klice.priPodpisu = { if (jednou.compareAndSet(expectedValue = true, newValue = false)) zablokuj(pust) }
        try {
            assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
            assertEquals(listOf("LOKALNI_CHYBA|PODPIS||1"), c.pokusy())
            cekejNa { podpis.zaseknuty }
            f.eet.planovac.plany.store(emptyList())
            // zásah obsluhy při dál zaseknutém podpisu: blokace se nesmí skrýt (cílené ověření Q-b) – další pokus
            // ji zapíše znovu jako LOKALNI_CHYBA/PODPIS („podpis: zaseknuty“), pak už pokusy nevznikají
            assertEquals(ZasahVysledek.Ok, realne { c.fronta.uvolnitBlokaci(Blokace.PODPIS) })
            assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
            assertEquals(listOf("LOKALNI_CHYBA|PODPIS||1", "LOKALNI_CHYBA|PODPIS||1"), c.pokusy())
            cekejNa { c.fronta.stav.value.blokace == setOf(Blokace.PODPIS) }
            assertTrue(f.eet.planovac.plany.load().contains(15.minutes), "${f.eet.planovac.plany.load()}")
            assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
            assertEquals(2, c.pokusy().size)
            val t = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
            cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
            assertEquals(
                listOf("trzba=${t.id.hodnota};blokace=PODPIS"),
                c.udalostiTypu("PRVNI_POKUS_BLOKOVAN"),
            )
            assertEquals(2, c.pokusy().size)
            pust.store(true)
            cekejNa { !podpis.zaseknuty }
            // blokace PODPIS trvá do N14 nebo zásahu
            assertEquals(ZasahVysledek.Ok, realne { c.fronta.uvolnitBlokaci(Blokace.PODPIS) })
            cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
            assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
            assertEquals(listOf("POTVRZENA", "POTVRZENA"), c.stavyTrzeb())
        } finally {
            pust.store(true)
        }
    }

    // ---------------------------------------------------------------- N14 (kap. 5.1, 5.2, 7.4)

    /** N14: před 15 min nic; po nich jedna tržba; bez `PRIJATO` dávka stojí a další automat až za dalších 15 min. */
    @Test
    fun n14AutomatJednaTrzbaABezPrijatoStoji() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2, nastaveni = NastaveniFronty(pasivni = true))
        f.eet.klice.priPodpisu = klicChybi
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("LOKALNI_CHYBA|KLIC_CHYBI||1"), c.pokusy())
        f.hodiny.posun(899)
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(1, c.pokusy().size)
        f.hodiny.posun(1)
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(2, c.pokusy().size) // právě jedna tržba
        assertEquals(0L, c.pocet("SELECT count(*) FROM pokus_odeslani WHERE trzba_id = 2"))
        // nový PODPIS z automatického pokusu: další automat až za 15 min
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(2, c.pokusy().size)
        assertEquals(0, f.odesilac.pocet)
    }

    /** b81a821: časovač zařadí automatický pokus N14 nejvýš jednou pro tentýž čas (bez smyčky přepočtu). */
    @Test
    fun n14CasovacZaradiJenJednou() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.eet.klice.priPodpisu = klicChybi
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.eet.klice.priPodpisu = {}
        f.odesilac.skript(nedoruceno) // výsledek bez relevantního pokusu: PODPIS i čas N14 zůstanou
        f.hodiny.posun(900)
        realne { c.frontaImpl.prepocitejStav() }
        cekejNa { f.odesilac.pocet == 1 }
        cekejNa { c.pokusy().size == 2 && !c.pokusy()[1].startsWith("PROBIHA") && !c.frontaImpl.pruchodBezi }
        assertEquals("NEDORUCENO|SIT||1", c.pokusy()[1])
        realne { delay(300) }
        val pruchodu = c.frontaImpl.pruchodu
        repeat(3) { realne { c.frontaImpl.prepocitejStav() } }
        realne { delay(300) }
        assertEquals(pruchodu, c.frontaImpl.pruchodu)
        assertEquals(1, f.odesilac.pocet)
        assertEquals(setOf(Blokace.PODPIS), realne { c.frontaImpl.blokace() }.blokace)
    }

    // ---------------------------------------------------------------- B-2 přes vnitřní vstupy (kap. 10.3)

    /**
     * PRODUKCE s blokací `PODPIS` po 15 min (N14), časovač, `zaradit(PLAN)`, háček aktivace certifikátu, přímý první
     * pokus a zásah: nikdy `vytvor`, podepisovač ani `sign`; žádný nový pokus.
     */
    @Test
    fun produkceZavrenaIProN14HakCertifikatuAZasah() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 2) { t -> t.lokalniChyba(t.pokus(1), DuvodPokusu.KLIC_CHYBI) }
        val pokusuPred = c.pocet("SELECT count(*) FROM pokus_odeslani")
        f.hodiny.posun(1_000)
        val b = realne { c.frontaImpl.blokace() }
        assertEquals(setOf(Blokace.PROSTREDI_NEPOVOLENO, Blokace.PODPIS), b.blokace)
        assertFalse(b.automat) // N14 jen při jediné blokaci PODPIS
        realne { c.frontaImpl.prepocitejStav() }
        c.frontaImpl.zaradit(Spoustec.PLAN)
        c.frontaImpl.poAktivaciCertifikatu(zmena = true)
        c.frontaImpl.poAktivaciCertifikatu(zmena = false)
        c.frontaImpl.odesliPrvni(TrzbaId(2))
        assertEquals(ZasahVysledek.Ok, realne { c.fronta.uvolnitBlokaci(Blokace.PODPIS) })
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").contains("trzba=2;blokace=PROSTREDI_NEPOVOLENO") }
        for (s in Spoustec.entries) {
            assertEquals(VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO), realne { c.fronta.zpracuj(s) }, "$s")
        }
        realne { delay(300) }
        cekejNa { !c.frontaImpl.pruchodBezi }
        assertEquals(0, f.eet.tovarna.vytvoreni.load())
        assertEquals(0, f.eet.klice.podepisovacu.load())
        assertEquals(0, f.eet.klice.podpisu.load())
        assertEquals(0, f.odesilac.pocet)
        assertEquals(pokusuPred, c.pocet("SELECT count(*) FROM pokus_odeslani"))
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
    }

    // ---------------------------------------------------------------- klasifikace v dávce

    /** [F11] cizí UUID v `Prijato`: tržba čeká s backoffem tržby, POK se nepřiřadí, bez blokace, dávka pokračuje. */
    @Test
    fun ciziUuidVDavceCekaAPokracuje() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        val cizi = "00000000-0000-4000-8000-000000000000"
        f.odesilac.skript(
            { z -> EetResult.Prijato(pokPro(cizi, PLAYGROUND), cizi, z.datOdesl, true, emptyList(), false, 200, "tx") },
            prijatoPg(),
        )
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("NEPLATNA_ODPOVED|UUID_NESOUHLASI||1", "PRIJATO|||1"), c.pokusy())
        assertEquals(listOf("CEKA", "POTVRZENA"), c.stavyTrzeb())
        assertEquals(1L, c.pocet("SELECT count(*) FROM trzba WHERE id = 1 AND dalsi_pokus_po IS NOT NULL"))
        assertEquals(0L, c.pocet("SELECT count(*) FROM trzba WHERE id = 1 AND pok IS NOT NULL"))
        val text = c.driver.radky("SELECT text FROM pokus_odeslani WHERE id = 1", 1).single()
        assertEquals("pok=${pokPro(cizi, PLAYGROUND)}", text)
        assertTrue(c.udalostiTypu("BLOKACE").isEmpty())
        assertEquals(emptySet(), realne { c.frontaImpl.blokace() }.blokace)
    }

    /** Varování nebrání přijetí; 10 varování + zkrácení → text pokusu a `StavEetTrzby.Potvrzena.varovani`. */
    @Test
    fun varovaniNebraniPrijetiAZkracena() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript({ z ->
            EetResult.Prijato(
                pokPro(z.uuidZpravy, PLAYGROUND),
                z.uuidZpravy,
                z.datOdesl,
                true,
                List(10) { Varovani(it + 1, "varovani $it") },
                true,
                200,
                "tx",
            )
        })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val s = assertIs<StavEetTrzby.Potvrzena>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() })
        assertEquals((1..10).toList(), s.varovani.map { it.kod })
        assertEquals(listOf("varovani zkracena"), c.driver.radky("SELECT text FROM pokus_odeslani", 1))
    }

    // ---------------------------------------------------------------- částky (haléře, záporné)

    /** Storno (záporná částka, liché haléře): první pokus odešle Data přesně podle DB, bajtově beze změny. */
    @Test
    fun stornoZapornaCastkaDataBezeZmeny() = sCore { a ->
        val f = FrontaTest(a)
        val data = AtomicReference<List<String>>(emptyList())
        val o = object : EetOdesilac by f.odesilac {
            override fun priprav(signer: EetSigner, hlavicka: TrzbaHlavicka, dataElement: String): Priprava {
                data.update { it + dataElement }
                return f.odesilac.priprav(signer, hlavicka, dataElement)
            }
        }
        f.o.eet = ParametryEet(FakeOdesilacFactory(mapOf(PLAYGROUND to o)), f.eet.klice, f.eet.planovac, 7)
        val c = f.otevri(trzeb = 0)
        val p = realne { c.prodej.prodejHotove(listOf(pol(cena = 4_501)), h(4_501)).ok() }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        realne { c.prodej.storno(p.id, h(4_501), ZpusobVraceni.HOTOVE).ok() }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        val db = c.driver.radky("SELECT data_xml FROM trzba ORDER BY id", 1)
        assertEquals(db, data.load())
        assertTrue(db[0].contains("celk_trzba=\"45.01\""), db[0])
        assertTrue(db[1].contains("celk_trzba=\"-45.01\""), db[1])
        assertEquals(listOf("PRIJATO|||1", "PRIJATO|||1"), c.pokusy())
    }

    // ---------------------------------------------------------------- log (kap. 14.1)

    /** Log bez textů FS (chyba, Fault, nedoručení, odmítnutí) a bez zpráv výjimek (`odesli`, `vytvor`). */
    @Test
    fun logBezTextuFsAZprav() = sCore { a ->
        val f = FrontaTest(a)
        f.eet.tovarna.vyjimka = IllegalStateException("TAJNE engine")
        val c = f.otevri(trzeb = 6)
        assertEquals(VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.eet.tovarna.vyjimka = null
        f.odesilac.skript({ z -> EetResult.DocasnaChyba(-1, "TAJNE-FS docasna", z.uuidZpravy, false, 500, "tx") })
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.odesilac.skript({ EetResult.SoapFault(DruhFaultu.SERVER, "soap:Server", "TAJNE-FS fault", 500, null) })
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.odesilac.skript({ EetResult.Nedoruceno(DuvodNedoruceni.HTTP, "TAJNE-FS popis", 503, null) })
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.odesilac.skript({ z -> EetResult.Odmitnuto(7, "TAJNE-FS odmitnuto", z.uuidZpravy, false, 200, null) })
        assertEquals(VysledekDavky.KonecPoOdmitnuti, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.odesilac.odpoved = { _, _ -> throw IllegalStateException("TAJNE vyjimka") }
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val text = f.log.text()
        assertFalse(text.contains("TAJNE"), text)
        assertFalse(text.contains("THROWABLE"), text)
        assertTrue(text.contains("Chyba programu z odesli: IllegalStateException"), text)
        assertTrue(text.contains("Odesílač nevznikl: IllegalStateException"), text)
        // texty FS zůstaly jen v DB (audit pokusu)
        assertEquals(1L, c.pocet("SELECT count(*) FROM pokus_odeslani WHERE text = 'soap:Server: TAJNE-FS fault'"))
    }

    // ---------------------------------------------------------------- zápis (kap. 4.1, 6.4)

    /** T5r na hranici: 2 přechodná selhání ještě projdou (MAX_T5R = 3). */
    @Test
    fun t5PrechodnaDvakratProjde() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        var n = 0
        c.frontaImpl.repo.hak = { faze ->
            if (faze == RepozitarFronty.FazeHaku.T5 && n++ < 2) throw SqliteKodException(KodSqlite.BUSY)
        }
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(3, n)
        assertTrue(c.udalostiTypu("ZAPIS_POK_SELHAL").isEmpty())
    }

    /** Vlastní kontrola konzistence (`check` → `NekonzistenceFrontyException`) je deterministická → `SYSTEMOVA`. */
    @Test
    fun t5NekonzistenceJeDeterministicka() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        c.frontaImpl.repo.hak = { faze ->
            if (faze == RepozitarFronty.FazeHaku.T5) throw NekonzistenceFrontyException("test")
        }
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        assertEquals(listOf("pokus=1;trzba=1"), c.udalostiTypu("ZAPIS_POK_SELHAL"))
        assertTrue(c.udalostiTypu("BLOKACE").single().startsWith("blokace=SYSTEMOVA;zdroj=ZAPIS;pokus=1;"))
    }

    /** T7 přechodně: odmítnutí se nezapíše → pokus `PRERUSENO`, tržba zůstane `CEKA` (ne `ODMITNUTA`). */
    @Test
    fun t7PrechodnaTrzbaZustaneCeka() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(odmitnuto(3))
        c.frontaImpl.repo.hak = { faze ->
            if (faze == RepozitarFronty.FazeHaku.T6) throw SqliteKodException(KodSqlite.BUSY)
        }
        assertEquals(VysledekDavky.Chyba("ZapisSelhal"), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        assertTrue(c.udalostiTypu("BLOKACE").isEmpty())
        assertTrue(f.eet.planovac.plany.load().contains(1.minutes))
    }

    // ---------------------------------------------------------------- souběh prvních pokusů s úklidem (kap. 4.1)

    /**
     * 30 prodejů (první pokusy drží `PROBIHA` přes pomalé HTTP) a 10 dávek s úklidem osiřelých: úklid nikdy nepřevede
     * registrovaný pokus, každá tržba má právě jeden pokus `PRIJATO` s `prvni_zaslani = 1`, žádný audit ani blokace.
     */
    @Test
    fun souberPrvnichPokusuAUkliduBezPrerusenych() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.odesilac.odpoved = { z, _ ->
            delay(20)
            f.odesilac.prijato(z)
        }
        realne(60.seconds) {
            coroutineScope {
                val prodeje = List(30) {
                    async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
                }
                val davky = List(10) { i ->
                    async(Dispatchers.Default) {
                        delay(i * 15L)
                        c.fronta.zpracuj(Spoustec.RUCNE)
                    }
                }
                prodeje.awaitAll()
                davky.awaitAll()
            }
        }
        cekejNa(30.seconds) { c.stavyTrzeb().size == 30 && c.stavyTrzeb().all { it == "POTVRZENA" } }
        cekejNa { c.pocet("SELECT count(*) FROM pokus_odeslani WHERE stav = 'PROBIHA'") == 0L }
        assertEquals(List(30) { "PRIJATO|||1" }, c.pokusy())
        assertTrue(c.udalostiTypu("PRERUSENY_POKUS").isEmpty())
        assertTrue(c.udalostiTypu("BLOKACE").isEmpty())
        assertTrue(c.udalostiTypu("ZAPIS_POK_SELHAL").isEmpty())
        assertTrue(c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isEmpty())
    }

    // ---------------------------------------------------------------- duplicity, backoff, hodiny zpět

    /** Duplicitní `uuid_zpravy` (vadný generátor) → T4 selže deterministicky (UNIQUE) → `SYSTEMOVA`, nic neodejde. */
    @Test
    fun duplicitniUuidT4Systemova() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2, nastaveni = NastaveniFronty(uuid = { "3f1a2b4c-5d6e-4f70-8a9b-0c1d2e3f4a5b" }))
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(listOf("POTVRZENA", "CEKA"), c.stavyTrzeb())
        assertEquals(1, f.odesilac.pocet)
        assertTrue(c.udalostiTypu("BLOKACE").single().startsWith("blokace=SYSTEMOVA;zdroj=ZAPIS;pokus=1;"))
        assertEquals(setOf(Blokace.SYSTEMOVA), realne { c.frontaImpl.blokace() }.blokace)
    }

    /** Backoff tržby a hodiny zpět: do 1 h zpět se čeká, víc než 1 h zpět = pojistka výběru (strop backoffu 1 h). */
    @Test
    fun backoffTrzbyHodinyZpet() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(pasivni = true))
        f.odesilac.skript(
            { z -> EetResult.NeplatnaOdpoved(DuvodNeplatnosti.STRUKTURA, null, z.uuidZpravy, "p", 200, null) },
            prijatoPg(),
        )
        val t = f.hodiny.cas
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PRODEJ) })
        val po = c.pocet("SELECT dalsi_pokus_po FROM trzba WHERE id = 1")
        assertTrue(po in t + 48..t + 72, "$po")
        f.hodiny.cas = t - 1_800
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PRODEJ) })
        assertEquals(1, f.odesilac.pocet) // backoff tržby platí
        f.hodiny.cas = po - 3_601
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PRODEJ) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb()) // dalsi_pokus_po > ted + 3600 → vybrána
    }

    /** O4 B: audit `NEPLATNA_ODPOVED` nejvýš 1×/24 h; záznam „v budoucnosti“ (hodiny zpět) okno neblokuje (bz 9). */
    @Test
    fun neplatnaOdpovedAudit24hAHodinyZpet() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2, nastaveni = NastaveniFronty(pasivni = true))
        f.odesilac.skript({ z ->
            EetResult.NeplatnaOdpoved(DuvodNeplatnosti.POK_NEPLATNY, "X", z.uuidZpravy, "p", 200, null)
        })
        val t = f.hodiny.cas
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(1, c.udalostiTypu("NEPLATNA_ODPOVED").size)
        f.hodiny.cas = t - 100 // hodiny zpět: poslední audit je „v budoucnosti“
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(2, c.udalostiTypu("NEPLATNA_ODPOVED").size)
        f.hodiny.cas = t - 50
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(2, c.udalostiTypu("NEPLATNA_ODPOVED").size)
        f.hodiny.cas = t - 100 + 86_400
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(3, c.udalostiTypu("NEPLATNA_ODPOVED").size)
    }

    /** 2× `ZASTARALA` 3× v prvních pokusech = 6 po sobě → `PODPIS`; další první pokus se vynechá (R27). */
    @Test
    fun zastaralaSestkratVPrvnichPokusechVynechaDalsi() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0, nastaveni = NastaveniFronty(realnyCas = { epochSecondsNow() - 100 }))
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").size == 1 }
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").size == 2 }
        assertEquals(List(6) { "LOKALNI_CHYBA|ZASTARALA||1" }, c.pokusy())
        val t3 = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").size == 3 }
        assertEquals("trzba=${t3.id.hodnota};blokace=PODPIS", c.udalostiTypu("PRVNI_POKUS_BLOKOVAN")[2])
        assertEquals(6, c.pokusy().size)
        assertEquals(0, f.odesilac.pocet)
    }

    // ---------------------------------------------------------------- lhůty (R7, F5)

    /** Lhůta tržby v budoucnosti: do `tedRef + 300 s` OK, nad ní varování 24 h; i ve `stavTrzby`. */
    @Test
    fun stavTrzbyBudouciTrzba() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(pasivni = true))
        f.hodiny.cas = 1_800_000_000L - 300
        assertEquals(Lhuta.OK, assertIs<StavEetTrzby.Ceka>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() }).lhuta)
        f.hodiny.cas = 1_800_000_000L - 301
        assertEquals(
            Lhuta.VAROVANI_24H,
            assertIs<StavEetTrzby.Ceka>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() }).lhuta,
        )
        f.hodiny.cas = 1_800_000_000L + 172_800
        assertEquals(
            Lhuta.KRITICKE_48H,
            assertIs<StavEetTrzby.Ceka>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() }).lhuta,
        )
    }

    /** Lhůty 24/48 h jsou v sekundách od epochy, ne v kalendářních dnech: přechod SEČ↔SELČ je neposune. */
    @Test
    fun lhutyPresPrechodLetnihoCasu() {
        // 27. 3. 2027 12:00 SEČ (11:00 UTC); 28. 3. 2027 02:00 SEČ → 03:00 SELČ
        val jaro = 1_806_145_200L
        assertEquals(Lhuta.OK, Lhuty.lhuta(jaro, jaro + 86_399)) // 28. 3. 12:59:59 SELČ
        assertEquals(Lhuta.VAROVANI_24H, Lhuty.lhuta(jaro, jaro + 86_400)) // 28. 3. 13:00 SELČ, ne 12:00
        assertEquals(Lhuta.KRITICKE_48H, Lhuty.lhuta(jaro, jaro + 172_800))
        // 30. 10. 2027 13:00 SELČ (11:00 UTC); 31. 10. 2027 03:00 SELČ → 02:00 SEČ
        val podzim = 1_824_894_000L
        assertEquals(Lhuta.OK, Lhuty.lhuta(podzim, podzim + 86_399))
        assertEquals(Lhuta.VAROVANI_24H, Lhuty.lhuta(podzim, podzim + 86_400)) // 31. 10. 12:00 SEČ, ne 13:00
    }

    /**
     * Review po merge PR 6 (op 4): alias aktivního certifikátu musí být `AliasKlice.pro(prostredi, otisk)` – alias
     * správného tvaru, ale jiného certifikátu (jiný otisk16) → `PROSTREDI_NEPOVOLENO`, podepisovač se nevytvoří.
     */
    @Test
    fun aliasNesvazanySOtiskemBlokuje() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, cert = false) { t ->
            // takový řádek odmítne už DB (certifikat_alias_presny, docs/35 kap. 3.7); T4 je druhá vrstva – ověřit
            // i bez stráže schématu
            // (trigger se po vložení vrátí v původním znění, jinak by otisk schématu DB odmítl už při otevření)
            val triggerSql = t.d.dotazString("SELECT sql FROM sqlite_master WHERE name = 'certifikat_alias_presny'")!!
            t.sql("DROP TRIGGER certifikat_alias_presny")
            t.vlozCertifikat(t.certifikatRadek(aktivni = true) + ("otisk_sha256" to "'${"f".repeat(64)}'"))
            t.sql(triggerSql)
        }
        assertEquals(VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(0, f.eet.klice.podepisovacu.load())
        assertEquals(0, f.odesilac.pocet)
    }
}
