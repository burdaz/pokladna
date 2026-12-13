package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Poškození při otevření a za běhu (docs/22 kap. 6, 11 `PoskozeniTest`, `PriznakKontrolaTest`, `PoskozeniZaBehuTest`). */
class PoskozeniOtevreniTest {
    private val s = SouborDb(EetEnvironment.PRODUKCE)
    private val nazev = s.nazev

    /** Každý důvod z předkontroly → odložení bajtově shodné, příznak pryč; další otevření → `Chybi([T])`. */
    @Test
    fun kazdyDuvodPredkontrolyOdlozi() = sCore { adresar ->
        val pripady = mapOf<String, (String) -> Unit>(
            "OSIRELY_ZURNAL" to { a -> platforma.zapis(cesta(a, "$nazev-wal"), Random(1).nextBytes(4096)) },
            "KRATKY_SOUBOR" to { a -> platforma.zapis(cesta(a, nazev), ByteArray(50) { 1 }) },
            "HLAVICKA" to { a ->
                platforma.zapis(cesta(a, nazev), deterministickeBajty(8192, 3))
                platforma.zapis(cesta(a, "$nazev-wal"), Random(2).nextBytes(4096))
            },
            "ZAPORNA_VERZE" to { a ->
                pripravDb(a, EetEnvironment.PRODUKCE)
                val b = platforma.cti(cesta(a, nazev))
                b[60] = 0xFF.toByte()
                platforma.zapis(cesta(a, nazev), b)
            },
        )
        for ((duvod, priprav) in pripady) {
            val a = cesta(adresar, duvod)
            platforma.mkdir(a)
            priprav(a)
            val pred = otiskyAdresare(a)
            val o = Otevirac(a)
            val r =
                assertIs<OtevreniVysledek.Poskozena>(
                    o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT),
                    duvod,
                )
            assertTrue(r.odlozeniDokonceno, duvod)
            overNicSeNesmazalo(pred, otiskyAdresare(a))
            assertFalse(platforma.existuje(cesta(a, s.priznak.nazev)), duvod)
            assertEquals(
                OtevreniVysledek.Chybi(listOf(r.odlozenySoubor), false),
                o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT),
                duvod,
            )
            // nová DB vedle odložené: trvalé OdlozeneDb
            val c = assertIs<OtevreniVysledek.Ok>(o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.ZALOZIT)).core
            assertEquals(listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf(r.odlozenySoubor))), c.upozorneni.value)
            c.potvrd(c.upozorneni.value.single())
            assertEquals(1, c.upozorneni.value.size, "trvalé nejde potvrdit")
            c.zavri()
        }
    }

    /** Poškozená stránka (CORRUPT při otevření) → odložení; nic se neztratí. */
    @Test
    fun poskozenaStrankaOdlozi() = sCore { adresar ->
        val root = otevriDb(platforma.tovarna(adresar), parametry(EetEnvironment.PRODUKCE)).pouzij {
            it.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'db_info'")!!
        }
        val b = platforma.cti(cesta(adresar, nazev))
        b[((root - 1) * velikostStranky(b)).toInt()] = 0
        platforma.zapis(cesta(adresar, nazev), b)
        val pred = otiskyAdresare(adresar)
        val r = assertIs<OtevreniVysledek.Poskozena>(Otevirac(adresar).otevri(EetEnvironment.PRODUKCE))
        assertTrue(r.odlozeniDokonceno)
        assertContentEquals(b, platforma.cti(cesta(adresar, r.odlozenySoubor)))
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
    }

    /** Porucha na k-té souborové operaci odložení → další otevření dokončí se stejným T (bz pož. 1). */
    @Test
    fun poruchaOdlozeniSeDokonci() = sCore { adresar ->
        var k = 1
        while (k < 40) {
            val a = cesta(adresar, "k$k")
            platforma.mkdir(a)
            platforma.zapis(cesta(a, nazev), deterministickeBajty(8192, k.toLong()))
            val pred = otiskyAdresare(a)
            var porucha: PoruchoveUpravy? = null
            val o = Otevirac(a, upravy = { u -> PoruchoveUpravy(u, k).also { porucha = it } })
            val r1 = o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
            val nastala = porucha!!.operaci >= k
            overNicSeNesmazalo(pred, otiskyAdresare(a))
            o.upravy = { it }
            val r2 = o.otevri(EetEnvironment.PRODUKCE, zalozeni = Zalozeni.NEZAKLADAT)
            if (!nastala) break
            val t = (r1 as? OtevreniVysledek.Poskozena)?.odlozenySoubor
            when (r2) {
                is OtevreniVysledek.Poskozena -> {
                    assertTrue(r2.odlozeniDokonceno, "k=$k")
                    if (t != null && r1 is OtevreniVysledek.Poskozena &&
                        platforma.existuje(cesta(a, t))
                    ) {
                        assertEquals(t, r2.odlozenySoubor, "k=$k")
                    }
                }

                is OtevreniVysledek.Chybi -> assertEquals(1, r2.odlozene.size, "k=$k: $r1")

                else -> error("k=$k: $r1 → $r2")
            }
            overNicSeNesmazalo(pred, otiskyAdresare(a))
            assertNull(Odkladani(platforma.uloziste(a).upravy, s, { 0 }).nactiPriznak(), "k=$k")
            k++
        }
        assertTrue(k > 5, "málo operací: $k")
    }

    /** Příznak ZJISTENO + zdravá DB → `Ok` + `PoskozeniNepotvrzeno`; 2× do 30 dní → `opakovane` ([Q1 A]). */
    @Test
    fun priznakNaZdraveDb() = sCore { adresar ->
        pripravDb(adresar)
        val pg = SouborDb(EetEnvironment.PLAYGROUND)
        val zjisteno = Priznak(StavPriznaku.ZJISTENO, 1, 1, DuvodPoskozeni.SQLITE_CORRUPT, 1).bajty()
        val o = Otevirac(adresar)
        platforma.zapis(cesta(adresar, pg.priznak.nazev), zjisteno)
        val c1 = assertIs<OtevreniVysledek.Ok>(o.otevri()).core
        assertEquals(
            listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(false)),
            c1.upozorneni.value,
        )
        assertEquals(1, c1.db.udalostQueries.posledniTypu(TypUdalosti.POSKOZENI_NEPOTVRZENO).executeAsList().size)
        c1.zavri()
        o.hodiny.posun(10 * 86_400)
        platforma.zapis(cesta(adresar, pg.priznak.nazev), zjisteno)
        val c2 = assertIs<OtevreniVysledek.Ok>(o.otevri()).core
        assertEquals(
            listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(true)),
            c2.upozorneni.value,
        )
        // trvalé: potvrdit nejde, drží se i při dalším otevření bez příznaku
        c2.potvrd(c2.upozorneni.value.single())
        assertEquals(listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(true)), c2.upozorneni.value)
        c2.zavri()
        val c3 = o.ok()
        assertEquals(listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(true)), c3.upozorneni.value)
        c3.zavri()
        // zmizí samo, až v okně 30 dní zbude < 2 (první událost vypadne)
        o.hodiny.posun(21 * 86_400)
        assertEquals(emptyList(), o.ok().upozorneni.value)
    }

    /** Poškození za běhu: příznak, `POSKOZENA`, zavření ve scope registru; okamžité `otevri` → kontrola, ne stará instance. */
    @Test
    fun poskozeniZaBehu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.ok()
        c.brana.hlasPoskozeni(DuvodPoskozeni.SQLITE_CORRUPT)
        c.brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA) // idempotentní
        assertEquals(ZdraviDb.POSKOZENA, c.zdravi.value)
        val pg = SouborDb(EetEnvironment.PLAYGROUND)
        val prz = Odkladani(platforma.uloziste(adresar).upravy, pg, { 0 }).nactiPriznak()
        assertEquals(StavPriznaku.ZJISTENO, prz?.stav)
        assertEquals(DuvodPoskozeni.SQLITE_CORRUPT, prz?.duvod)
        val r = assertIs<OtevreniVysledek.Ok>(o.otevri())
        assertTrue(r.core !== c)
        assertEquals(listOf<UpozorneniPriOtevreni>(UpozorneniPriOtevreni.PoskozeniNepotvrzeno(false)), r.upozorneni)
        assertEquals(ZdraviDb.POSKOZENA, c.zdravi.value) // POSKOZENA zůstane i po zavření
        // zavření staré instance ve scope registru nesmí z registru vyřadit novou
        withContext(Dispatchers.Default) { delay(200) }
        assertTrue(RegistrDb.zaznam(o.klicRegistru()).instance === r.core)
    }

    /** Selhaný `quick_check` na pozadí → poškození za běhu (kap. 3.4). */
    @Test
    fun kontrolaNaPozadiHlasiPoskozeni() = sCore { adresar ->
        pripravDb(adresar) { t -> repeat(200) { t.udalost() } }
        val poskozeno = CompletableDeferred<Unit>()
        // kontrola na pozadí počká, až test soubor poškodí (spustit ji podruhé nejde, op N7)
        val c = Otevirac(adresar).ok(haky = HakyOtevreni(kontrolaNaPozadi = { poskozeno.await() }))
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        // poškodit list tabulky udalost v souboru (čtecí spojení čte z disku)
        val root = c.driver.dotazLong("SELECT rootpage FROM sqlite_master WHERE type = 'table' AND name = 'udalost'")!!
        val b = platforma.cti(cesta(adresar, SouborDb(EetEnvironment.PLAYGROUND).nazev))
        b[((root - 1) * velikostStranky(b)).toInt()] = 0
        platforma.zapis(cesta(adresar, SouborDb(EetEnvironment.PLAYGROUND).nazev), b)
        poskozeno.complete(Unit)
        c.pockejNaKontrolu()
        println("Kontrola na pozadí ${platforma.nazev}: ${c.zdravi.value}")
        // iOS a Android: otevřená spojení drží stránky v cache (WAL index beze změny) a změnu souboru mimo
        // SQLite nevidí – artefakt testu; JVM otevírá spojení znovu. Hlášení poškození ověřuje poskozeniZaBehu.
        if (platforma.nazev == "JVM") assertTrue(c.zdravi.value != ZdraviDb.OK, "poškození nebylo zjištěno")
    }
}
