package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.FakePlanovac
import cz.ok3nko.pokladna.core.platform.ParametryEet
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** docs/56 kap. 3.2–3.4, N2: dotazy a zavírání zkušební DB v registru, oddělení úložišť a hledání souborů prostředí. */
class ZkouskaVProcesuTest {
    private fun zkouska(adresar: String) =
        Otevirac(adresar).also { it.eet = ParametryEet.bezOdesilani(FakePlanovac(), 7) }

    /** Otevírání zastavené uvnitř zámku záznamu, dokud test neuvolní [pustit]. */
    private class ZastaveneOtevirani {
        val zahajeno = CompletableDeferred<Unit>()
        val pustit = CompletableDeferred<Unit>()

        fun stuj() {
            zahajeno.complete(Unit)
            runBlocking { pustit.await() }
        }
    }

    // --- registr ---

    @Test
    fun registrDrziOtevrenouInstanciAzDoZavreni() = sCore { a ->
        val o = zkouska(a)
        assertFalse(o.uloziste().drziZkusebniInstanci(), "nic se neotevíralo")
        val c = o.ok()
        assertTrue(o.uloziste().drziZkusebniInstanci())
        c.zavri()
        assertFalse(o.uloziste().drziZkusebniInstanci())
    }

    @Test
    fun registrDrziInstanciUzBehemOtevirani() = sCore { a ->
        val zacatek = ZastaveneOtevirani()
        val konec = ZastaveneOtevirani()
        val o = zkouska(a)
        val u = o.uloziste()
        val haky = HakyOtevreni(priOtevirani = zacatek::stuj, poKroku7 = { konec.stuj() })
        val otevirani = CoroutineScope(Dispatchers.Default).async { o.ok(haky = haky) }
        try {
            for (krok in listOf(zacatek, konec)) {
                realne { krok.zahajeno.await() }
                assertTrue(u.drziZkusebniInstanci())
                krok.pustit.complete(Unit)
            }
        } finally {
            listOf(zacatek, konec).forEach { it.pustit.complete(Unit) }
        }
        val c = realne { otevirani.await() }
        assertTrue(u.drziZkusebniInstanci())
        c.zavri()
        assertFalse(u.drziZkusebniInstanci())
    }

    /** Neúspěšné otevření po sobě v registru nic nenechá: další zkouška smí začít. */
    @Test
    fun neuspesneOtevreniRegistrUvolni() = sCore { a ->
        platforma.zapis(cesta(a, "pokladna-playground.db"), deterministickeBajty(8192, 1))
        val o = zkouska(a)
        assertIs<OtevreniVysledek.Poskozena>(o.otevri())
        assertFalse(o.uloziste().drziZkusebniInstanci())
    }

    /** Ostrá DB téhož procesu dotaz ani zavření zkoušky neovlivní: jiný adresář i jiné prostředí v tomtéž adresáři. */
    @Test
    fun dotazAZavreniSeTykajiJenZkusebniDbUloziste() = sCore { a ->
        platforma.mkdir("$a/ostra")
        platforma.mkdir("$a/zkouska")
        val ostra = Otevirac("$a/ostra").ok()
        val produkce = Otevirac("$a/zkouska").prod()
        val u = zkouska("$a/zkouska").uloziste()
        assertFalse(u.drziZkusebniInstanci())
        u.zavriZkusebniInstanci()
        for (c in listOf(ostra, produkce)) assertEquals(ZdraviDb.OK, c.zdravi.value)
        assertTrue(Otevirac("$a/ostra").uloziste().drziZkusebniInstanci())
    }

    /** Kdyby zkouška omylem mířila do ostrého adresáře: ostré jádro nezavře a registr zůstane obsazený. */
    @Test
    fun zavreniNechaInstanciSOdesilanim() = sCore { a ->
        val o = Otevirac(a)
        val ostra = o.ok()
        o.uloziste().zavriZkusebniInstanci()
        assertEquals(ZdraviDb.OK, ostra.zdravi.value)
        assertTrue(o.uloziste().drziZkusebniInstanci())
    }

    @Test
    fun zavreniZbyleInstanceJeIdempotentniANovaZkouskaJdeOtevrit() = sCore { a ->
        val o = zkouska(a)
        val u = o.uloziste()
        u.zavriZkusebniInstanci() // prázdný registr = nic
        val stara = o.ok()
        repeat(2) { u.zavriZkusebniInstanci() }
        assertEquals(ZdraviDb.ZAVRENA, stara.zdravi.value)
        assertFalse(u.drziZkusebniInstanci())

        val nova = o.ok()
        assertNotSame(stara, nova)
        // opožděné zavření starého jádra (starý běh) novou instanci nezavře ani nevyřadí z registru
        stara.zavri()
        assertEquals(ZdraviDb.OK, nova.zdravi.value)
        assertTrue(u.drziZkusebniInstanci())
    }

    /**
     * N2: konec zkoušky zruší otevírání, které už běží pod zámkem záznamu. To doběhne a instanci zaregistruje, i když
     * ji nikdo nedostane; bez zavření by registr zkušební DB držel do konce procesu.
     */
    @Test
    fun zruseneOteviraniNechaInstanciAZavreniJiUvolni() = sCore { a ->
        val stoji = ZastaveneOtevirani()
        val o = zkouska(a)
        val u = o.uloziste()
        val otevirani = CoroutineScope(Dispatchers.Default).launch {
            o.ok(haky = HakyOtevreni(priOtevirani = stoji::stuj))
        }
        realne { stoji.zahajeno.await() }
        otevirani.cancel()
        assertTrue(u.drziZkusebniInstanci(), "otevírání nejde zrušit")
        stoji.pustit.complete(Unit)
        realne { otevirani.join() }
        assertTrue(otevirani.isCancelled)
        assertTrue(u.drziZkusebniInstanci(), "zbylá instance bez majitele")

        u.zavriZkusebniInstanci()
        assertFalse(u.drziZkusebniInstanci())
        assertEquals(ZdraviDb.OK, o.ok().zdravi.value)
    }

    /** N2 v souběhu: zavření přijde během zrušeného otevírání, počká na něj a uklidí instanci, která teprve vznikne. */
    @Test
    fun zavreniPockaNaRozbehnuteZruseneOtevirani() = sCore { a ->
        val stoji = ZastaveneOtevirani()
        val o = zkouska(a)
        val u = o.uloziste()
        val vedlejsi = CoroutineScope(Dispatchers.Default)
        val otevirani = vedlejsi.launch { o.ok(haky = HakyOtevreni(priOtevirani = stoji::stuj)) }
        realne { stoji.zahajeno.await() }
        otevirani.cancel()
        val zavirani = vedlejsi.async { u.zavriZkusebniInstanci() }
        try {
            assertNull(realneNeboNull(200.milliseconds) { zavirani.await() }, "zavření čeká na otevírání")
        } finally {
            stoji.pustit.complete(Unit)
        }
        realne {
            zavirani.await()
            otevirani.join()
        }
        assertFalse(u.drziZkusebniInstanci())
        assertEquals(ZdraviDb.OK, o.ok().zdravi.value)
    }

    // --- úložiště ---

    @Test
    fun stejneUlozisteJeJenTentyzAdresar() = sCore { a ->
        platforma.mkdir("$a/pokladna")
        platforma.mkdir("$a/$NAZEV_ADRESARE_ZKOUSKY")
        platforma.mkdir("$a/$NAZEV_ADRESARE_ZNACKY")
        val uloziste = { n: String -> Otevirac("$a/$n").uloziste() }
        val nazvy = listOf("pokladna", NAZEV_ADRESARE_ZKOUSKY, NAZEV_ADRESARE_ZNACKY)
        for ((x, y) in nazvy.flatMap { x -> nazvy.map { y -> x to y } }) {
            // pokaždé nový objekt: rozhoduje adresář, ne instance
            assertEquals(x == y, uloziste(x).stejneUloziste(uloziste(y)), "$x × $y")
        }
    }

    // --- soubory prostředí ---

    private val produkce = EetEnvironment.PRODUKCE
    private val playground = EetEnvironment.PLAYGROUND

    @Test
    fun prazdnyNeboChybejiciAdresarNemaSoubory() = sCore { a ->
        for (p in EetEnvironment.entries) {
            assertEquals(false, Otevirac(a).uloziste().maSouboryProstredi(p))
            assertEquals(false, Otevirac("$a/neni").uloziste().maSouboryProstredi(p))
        }
        assertFalse(platforma.existuje("$a/neni"), "dotaz adresář nezakládá")
    }

    /** Stačí jediný soubor: i odložená DB, snímek nebo příznak znamená, že tu ostrá evidence byla. */
    @Test
    fun kazdySouborProdukceSePozna() = sCore { a ->
        val nazvy = listOf(
            "pokladna-produkce.db",
            "pokladna-produkce.db-wal",
            "pokladna-produkce.db.poskozena-1800000000",
            "pokladna-produkce.db.poskozena-1800000000-2-wal",
            "pokladna-produkce.db.pred-migraci-v1",
            "pokladna-produkce.poskozena",
            "pokladna-produkce.neshoda-schematu",
        )
        nazvy.forEachIndexed { i, n ->
            platforma.mkdir("$a/$i")
            platforma.zapis("$a/$i/$n", byteArrayOf(1))
            val u = Otevirac("$a/$i").uloziste()
            assertEquals(true, u.maSouboryProstredi(produkce), n)
            assertEquals(false, u.maSouboryProstredi(playground), n)
            assertEquals(setOf(n), platforma.vypis("$a/$i"), "jen čte")
        }
    }

    @Test
    fun jenPlaygroundNeboCiziSouborNeniProdukce() = sCore { a ->
        Otevirac(a).ok().zavri()
        for (n in listOf("pokladna-produkce", "pokladna-produkce2.db", "x-pokladna-produkce.db")) {
            platforma.zapis("$a/$n", byteArrayOf(1))
        }
        val u = Otevirac(a).uloziste()
        assertEquals(false, u.maSouboryProstredi(produkce))
        assertEquals(true, u.maSouboryProstredi(playground))
    }

    /** Chyba čtení není „žádná DB“: volající ji musí odlišit. */
    @Test
    fun chybaCteniJeNezjisteno() = sCore { a ->
        platforma.zapis("$a/pokladna-produkce.db", byteArrayOf(1))
        for (k in 1..2) {
            lateinit var poruchy: PoruchoveUpravyVse
            val u = Otevirac(a, upravy = { d -> PoruchoveUpravyVse(d, k).also { poruchy = it } }).uloziste()
            assertNull(u.maSouboryProstredi(produkce), "porucha $k")
            assertTrue(poruchy.nastala, "porucha $k se neprojevila: ${poruchy.operace}")
        }
        // odkaz místo adresáře
        platforma.symlink("$a-odkaz", a)
        try {
            assertNull(Otevirac("$a-odkaz").uloziste().maSouboryProstredi(produkce))
        } finally {
            platforma.smaz("$a-odkaz")
        }
    }
}
