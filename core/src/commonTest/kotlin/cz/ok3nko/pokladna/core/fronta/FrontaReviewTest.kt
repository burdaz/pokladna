@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Opravy z review PR 6 (oponent, bezpecak, kontrolor-eet, tester). */
class FrontaReviewTest {
    private fun cz.ok3nko.pokladna.core.PokladnaCore.dalsiPokusPo(id: Long): Long =
        driver.dotazLong("SELECT dalsi_pokus_po FROM trzba WHERE id = $id")!!

    /** op 1: první pokus s kódem 8 → plán = konec backoffu tržby (ne pevná 1 min) a PLAN tržbu po něm odešle. */
    @Test
    fun prvniPokusKod8NaplanujeKonecBackoffuTrzby() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.odesilac.skript(docasna(8), prijatoPg())
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.pokusy() == listOf("DOCASNA_CHYBA||8|1") }
        val po = c.dalsiPokusPo(1)
        val ocekavano = (po - f.hodiny.cas).seconds
        cekejNa { f.eet.planovac.plany.load().contains(ocekavano) }
        // časovač se probudí na konec backoffu tržby
        realne { c.frontaImpl.prepocitejStav() }
        assertEquals(po, c.frontaImpl.dalsiProbuzeni)
        // před koncem PLAN tržbu přeskočí, po konci ji odešle
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(1, f.odesilac.pocet)
        f.hodiny.posun(po - f.hodiny.cas)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
    }

    /** op 1: K6 v dávce (první 8 → pokračuje) → po Hotovo se naplánuje konec backoffu tržby. */
    @Test
    fun k6VDavceNaplanujeKonecBackoffu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3)
        val neplatna: (cz.ok3nko.eet.odesilani.PripravenaZprava) -> cz.ok3nko.eet.api.EetResult = { z ->
            cz.ok3nko.eet.api.EetResult.NeplatnaOdpoved(
                cz.ok3nko.eet.api.DuvodNeplatnosti.STRUKTURA,
                null,
                z.uuidZpravy,
                "p",
                200,
                null,
            )
        }
        // t1: 8 (K6 pokračuje), t2: neplatná (backoff tržby, pokračuje), t3: PRIJATO (N10 zruší backoff 8 u t1)
        // → průchod znovu od začátku: t1 PRIJATO; t2 v backoffu → Hotovo + plán konce jejího backoffu
        f.odesilac.skript(docasna(8), neplatna, prijatoPg())
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf("POTVRZENA", "CEKA", "POTVRZENA"), c.stavyTrzeb())
        val po = c.dalsiPokusPo(2)
        assertTrue(f.eet.planovac.plany.load().contains((po - f.hodiny.cas).seconds), "${f.eet.planovac.plany.load()}")
        f.hodiny.posun(po - f.hodiny.cas)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf("POTVRZENA", "POTVRZENA", "POTVRZENA"), c.stavyTrzeb())
    }

    /** op 1: K6 – první 8, pak PRIJATO jiné tržby (N10) → průchod tutéž tržbu ještě jednou zkusí. */
    @Test
    fun k6PoPrijatoZnovuOdZacatku() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(docasna(8), prijatoPg())
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(listOf("POTVRZENA", "POTVRZENA"), c.stavyTrzeb())
        assertEquals(3, f.odesilac.pocet)
    }

    /** op 1: časovač po konci backoffu tržby sám zařadí PLAN (bez vnějšího spouštěče). */
    @Test
    fun casovacZaradiPlanPoKonciBackoffu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(docasna(8), prijatoPg())
        realne { c.fronta.zpracuj(Spoustec.PLAN) }
        f.hodiny.posun(c.dalsiPokusPo(1) - f.hodiny.cas)
        realne { c.frontaImpl.prepocitejStav() }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
    }

    /** op 2 = bz 4: blokace nevypadne z okna po 21 dalších auditech BLOKACE. */
    @Test
    fun blokaceNevypadnePo21Auditech() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(odmitnuto(3))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        // SYSTEMOVA i ze zápisu (zdroj=ZAPIS) a 21 auditů jiných pokusů (např. první pokusy při blokaci)
        c.driver.exec(
            "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'BLOKACE', " +
                "'blokace=SYSTEMOVA;zdroj=ZAPIS;pokus=2;verze=7')",
        )
        repeat(21) { i ->
            c.driver.exec(
                "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'BLOKACE', " +
                    "'blokace=EIC;zdroj=POKUS;pokus=${1000 + i};verze=7')",
            )
        }
        assertEquals(setOf(Blokace.SYSTEMOVA), realne { c.frontaImpl.blokace() }.blokace)
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(2, f.odesilac.pocet)
    }

    /** op 3 = bz 2: Error z podepisovače → PODPIS (Vyjimka), smyčka žije. */
    @Test
    fun errorZPodepisovaceNeukonciSmycku() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.eet.klice.priPodpisu = { throw NotImplementedError("Error z KeyStore") }
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("LOKALNI_CHYBA|PODPIS||1"), c.pokusy())
        assertEquals(listOf("podepisovac: NotImplementedError"), c.driver.radky("SELECT text FROM pokus_odeslani", 1))
        assertTrue(c.frontaImpl.davkovac!!.isActive)
    }

    /** bz 1: produkční otevření předá frontě přesně `zdrojOvereniPro(prostredi)`. */
    @Test
    fun otevriPredaZdrojOvereniPro() = sCore { a ->
        val f = FrontaTest(a)
        pripravDb(a, EetEnvironment.PLAYGROUND)
        val r = PokladnaCore.otevri(
            OtevreniParametry(
                EetEnvironment.PLAYGROUND,
                RezimDb.PLNY,
                f.o.uloziste(),
                f.o.trezor,
                f.o.hodiny,
                Zalozeni.ZALOZIT,
                f.eet.parametry,
            ),
        )
        val c = assertIs<OtevreniVysledek.Ok>(r).core
        assertSame(ZdrojOvereniPodpisu.zdrojOvereniPro(EetEnvironment.PLAYGROUND), c.frontaImpl.pouzityZdrojOvereni)
        c.zavri()
    }

    /**
     * bz 1 (cílené ověření): i v PRODUKCI dostane fronta přesně instanci ze `zdrojOvereniPro(PRODUKCE)`. Dnes je test
     * slabý (obě prostředí vrací `VYCHOZI`); požadavek fáze 5 je v KDoc `zdrojOvereniPro` (stabilní instance).
     */
    @Test
    fun otevriPredaZdrojOvereniProVProdukci() = sCore { a ->
        val f = FrontaTest(a, EetEnvironment.PRODUKCE)
        val inst = cz.ok3nko.pokladna.core.db.pripravProdukci(a)
        f.o.trezor.znacka = cz.ok3nko.pokladna.core.platform.Trezor.Nalezeno(inst)
        val r = PokladnaCore.otevri(
            OtevreniParametry(
                EetEnvironment.PRODUKCE,
                RezimDb.PLNY,
                f.o.uloziste(),
                f.o.trezor,
                f.o.hodiny,
                Zalozeni.ZALOZIT,
                f.eet.parametry,
            ),
        )
        val c = assertIs<OtevreniVysledek.Ok>(r).core
        assertSame(ZdrojOvereniPodpisu.zdrojOvereniPro(EetEnvironment.PRODUKCE), c.frontaImpl.pouzityZdrojOvereni)
        c.zavri()
    }

    /** op 7: `Potvrzena` – rovnost podle hodnot (distinctUntilChanged), `toString` bez POK. */
    @Test
    fun potvrzenaRovnost() {
        val v = listOf(VarovaniFs(1, "x"))
        val a = StavEetTrzby.Potvrzena("p".repeat(39), 5, v)
        assertEquals(a, StavEetTrzby.Potvrzena("p".repeat(39), 5, v))
        assertEquals(a.hashCode(), StavEetTrzby.Potvrzena("p".repeat(39), 5, v).hashCode())
        assertNotEquals(a, StavEetTrzby.Potvrzena("q".repeat(39), 5, v))
        assertTrue(!a.toString().contains("ppp"))
    }

    /** op 8: nekonečný limit = bez limitu. */
    @Test
    fun nekonecnyLimitJeBezLimitu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.POZADI, Duration.INFINITE) })
    }

    /** kontrolor 3: opakování – `<v4:Data>` obou zpráv bajtově = `data_xml`, nové `dat_odesl` a UUID. */
    @Test
    fun opakovaniDataBajtoveANovyDatOdesl() = sCore { a ->
        val f = FrontaTest(a)
        var cas = cz.ok3nko.eet.epochSecondsNow()
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(realnyCas = { cas }))
        f.odesilac.skript(nedoruceno, prijatoPg())
        // reálné hodiny zprávy (jeCerstva) musí odpovídat → injektovaný čas sleduje skutečný
        cas = cz.ok3nko.eet.epochSecondsNow()
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        cas = cz.ok3nko.eet.epochSecondsNow() + 2
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val data = c.driver.radky("SELECT data_xml FROM trzba", 1).single()
        val p = f.odesilac.pripravene.load()
        assertEquals(2, p.size)
        p.forEach { (_, d) -> assertContentEquals(data.encodeToByteArray(), d.encodeToByteArray()) }
        assertNotEquals(p[0].first.datOdesl, p[1].first.datOdesl)
        assertNotEquals(p[0].first.uuidZpravy, p[1].first.uuidZpravy)
        assertEquals(listOf(true, false), p.map { it.first.prvniZaslani })
        val db = c.driver.radky("SELECT dat_odesl FROM pokus_odeslani ORDER BY id", 1).map { it.toLong() }
        assertEquals(p.map { it.first.datOdesl }, db)
    }

    /**
     * Q-b = A (autor 15. 12. 2026): pokus, který po T4 čekal na zámek podpisu, zatímco předchozí podpis přesáhl limit,
     * se zapíše jako `PRED_ODESLANIM` (ne další `LOKALNI_CHYBA/PODPIS`, neposouvá N14); `PODPIS` zakládá jen pokus,
     * který limit sám přesáhl. Výsledek prvního pokusu = audit `PRVNI_POKUS_BLOKOVAN(duvod=PODPIS_ZASEKNUTY)`.
     */
    @Test
    fun cekajiciNaZaseknutyPodpisJePredOdeslanim() = sCore { a ->
        val f = FrontaTest(a)
        val podpis = PodpisProcesu(
            kotlinx.coroutines.Dispatchers.Default,
            kotlinx.coroutines.Dispatchers.Default,
            1_500.milliseconds,
        )
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(podpis = podpis))
        val pust = kotlin.concurrent.atomics.AtomicBoolean(false)
        val prvni = kotlin.concurrent.atomics.AtomicBoolean(true)
        f.eet.klice.priPodpisu = { if (prvni.compareAndSet(expectedValue = true, newValue = false)) zablokuj(pust) }
        try {
            val v = realne {
                coroutineScope {
                    val davka = async(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                    cekejNa { f.eet.klice.podpisu.load() == 1 }
                    // prodej během blokujícího podpisu: první pokus projde T4 a čeká na zámek
                    c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
                    cekejNa { c.pokusy().size == 2 }
                    davka.await()
                }
            }
            assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), v)
            cekejNa { c.pokusy().none { it.startsWith("PROBIHA") } }
            assertEquals(listOf("LOKALNI_CHYBA|PODPIS||1", "LOKALNI_CHYBA|PRED_ODESLANIM||1"), c.pokusy())
            assertEquals(1L, c.pocet("SELECT count(*) FROM pokus_odeslani WHERE duvod = 'PODPIS'"))
            cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").isNotEmpty() }
            assertEquals(listOf("trzba=2;duvod=PODPIS_ZASEKNUTY"), c.udalostiTypu("PRVNI_POKUS_BLOKOVAN"))
            // N14 se počítá od pokusu, který limit přesáhl (PRED_ODESLANIM není relevantní ani neposouvá čas)
            val b = realne { c.frontaImpl.blokace() }
            assertEquals(setOf(Blokace.PODPIS), b.blokace)
            assertEquals(c.pocet("SELECT ukonceno FROM pokus_odeslani WHERE id = 1"), b.podpisOd)
            assertEquals(0, f.odesilac.pocet)
        } finally {
            pust.store(true)
        }
    }
}

/** Cílené ověření Q-a/Q-b (oponent, kontrolor-eet). */
class FrontaQaQbTest {
    private val nic = cz.ok3nko.eet.odesilani.Priprava.Chyba(cz.ok3nko.eet.odesilani.DruhChybyPripravy.PODPIS, "x")

    /** Zasekne procesní podpis mimo frontu (limit vyprší, v DB nic) a vrátí uvolnění. */
    private suspend fun zasekni(podpis: PodpisProcesu): kotlin.concurrent.atomics.AtomicBoolean {
        val pust = kotlin.concurrent.atomics.AtomicBoolean(false)
        realne {
            coroutineScope {
                async(Dispatchers.Default) {
                    podpis.priprav {
                        zablokuj(pust)
                        nic
                    }
                }
                cekejNa { podpis.zaseknuty }
            }
        }
        return pust
    }

    /** op 1: zaseknutý podpis při blokaci EIC – první pokusy (pri_blokaci) žádný pokus PODPIS nezapisují. */
    @Test
    fun zaseknutyPodpisPriEicBezPokusuPodpis() = sCore { a ->
        val f = FrontaTest(a)
        val podpis = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 300.milliseconds)
        val c = f.otevri(trzeb = 2, nastaveni = NastaveniFronty(podpis = podpis))
        f.odesilac.skript(odmitnuto(6))
        assertEquals(VysledekDavky.Blokovano(Blokace.EIC), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val pust = zasekni(podpis)
        try {
            val pred = c.pokusy().size
            repeat(2) { realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() } }
            cekejNa { c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").size == 2 }
            assertEquals(pred, c.pokusy().size)
            assertEquals(0L, c.pocet("SELECT count(*) FROM pokus_odeslani WHERE duvod = 'PODPIS'"))
            assertTrue(c.udalostiTypu("PRVNI_POKUS_BLOKOVAN").all { it.endsWith(";duvod=PODPIS_ZASEKNUTY") })
            assertEquals(setOf(Blokace.EIC), realne { c.frontaImpl.blokace() }.blokace)
        } finally {
            pust.store(true)
        }
    }

    /** op 2: podpis se uvolní mezi kontrolou zaseknutí a T4 → pokus normálně podepíše (bez falešné blokace PODPIS). */
    @Test
    fun podpisUvolnenyMeziKontrolouAT4PodepiseNormalne() = sCore { a ->
        val f = FrontaTest(a)
        val podpis = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 300.milliseconds)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(podpis = podpis))
        val pust = zasekni(podpis)
        c.frontaImpl.hakPoZabrani = {
            pust.store(true) // podpis doběhne mezi kontrolou (před T4) a podpisem tohoto pokusu
            val z = kotlin.time.TimeSource.Monotonic.markNow()
            @Suppress("ControlFlowWithEmptyBody")
            while (podpis.zaseknuty && z.elapsedNow() < 5.seconds) {
                // čekání na strážce, který po doběhnutí zaseknutí zruší
            }
        }
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(emptySet(), realne { c.frontaImpl.blokace() }.blokace)
    }

    /**
     * Zrušení pokusu, který drží zámek zaseknutého podpisu (zavírání před limitem) → `PRED_ODESLANIM`, strážce pak
     * nastaví `zaseknuty`. Další pokus zapíše `LOKALNI_CHYBA/PODPIS`, takže blokace `PODPIS` je v DB i ve StavFronty.
     */
    @Test
    fun zruseniBehemZaseknutehoPodpisuBlokacePodpisVDb() = sCore { a ->
        val f = FrontaTest(a)
        val podpis = PodpisProcesu(Dispatchers.Default, Dispatchers.Default, 1_000.milliseconds)
        val c = f.otevri(trzeb = 2, nastaveni = NastaveniFronty(podpis = podpis))
        val pust = kotlin.concurrent.atomics.AtomicBoolean(false)
        f.eet.klice.priPodpisu = { zablokuj(pust) }
        try {
            realne {
                coroutineScope {
                    async(Dispatchers.Default) { c.fronta.zpracuj(Spoustec.RUCNE) }
                    cekejNa { f.eet.klice.podpisu.load() == 1 }
                    c.frontaImpl.zastavAPockej(200.milliseconds) // zrušení před limitem podpisu
                }
            }
            assertEquals(listOf("LOKALNI_CHYBA|PRED_ODESLANIM||1"), c.pokusy())
            c.zavri()
            cekejNa { podpis.zaseknuty }
            val c2 = f.o.ok()
            assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c2.fronta.zpracuj(Spoustec.RUCNE) })
            assertEquals(listOf("LOKALNI_CHYBA|PRED_ODESLANIM||1", "LOKALNI_CHYBA|PODPIS||1"), c2.pokusy())
            val text = c2.driver.radky("SELECT text FROM pokus_odeslani WHERE id = 2", 1).single()
            assertEquals("podpis: zaseknuty", text)
            assertEquals(setOf(Blokace.PODPIS), realne { c2.frontaImpl.blokace() }.blokace)
            cekejNa { c2.fronta.stav.value.blokace == setOf(Blokace.PODPIS) }
            // dokud je PODPIS v DB, další pokusy během zaseknutí už pokus nezakládají
            assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c2.fronta.zpracuj(Spoustec.RUCNE) })
            assertEquals(2, c2.pokusy().size)
        } finally {
            pust.store(true)
        }
    }

    /** IAE z `odesli` při neplatné kontrole před I/O (prostředí odesílače ≠ zprávy) → `SESTAVENI`, prvni = 1. */
    @Test
    fun iaeSNeplatnouKontrolouPredIoJeSestaveni() = sCore { a ->
        val f = FrontaTest(a)
        var prepnuto = false
        val o = object : cz.ok3nko.eet.odesilani.EetOdesilac by f.odesilac {
            override val prostredi: EetEnvironment
                get() = if (prepnuto) EetEnvironment.PRODUKCE else EetEnvironment.PLAYGROUND
        }
        f.o.eet = cz.ok3nko.pokladna.core.platform.ParametryEet(
            FakeOdesilacFactory(mapOf(EetEnvironment.PLAYGROUND to o)),
            f.eet.klice,
            f.eet.planovac,
            7,
        )
        val c = f.otevri(trzeb = 1)
        f.odesilac.odpoved = { _, _ ->
            prepnuto = true // odesílač po vytvoření hlásí jiné prostředí → kontrola prostředí by IAE vysvětlila
            throw IllegalArgumentException("prostředí")
        }
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("LOKALNI_CHYBA|SESTAVENI||1"), c.pokusy())
        assertEquals(listOf("odesli: IllegalArgumentException"), c.driver.radky("SELECT text FROM pokus_odeslani", 1))
        prepnuto = false
        f.odesilac.skript(prijatoPg())
        realne { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertEquals("PRIJATO|||1", c.pokusy()[1]) // nic neodešlo → první zaslání
    }
}

private val Int.milliseconds: Duration get() = Duration.parse("${this}ms")
