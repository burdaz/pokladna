package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodNecitelnosti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** `nactiVolbuZ` pod zámkem záznamu (docs/24 kap. 5.1, 8; op N-V2) – `VolbaZSoubehTest`. */
@OptIn(ExperimentalAtomicApi::class)
class VolbaZSoubehTest {
    private val prod = SouborDb(PROD)

    /** Příznak `ODKLADANI` s cílem T → T se přeskočí (`ODKLADANI_NEDOKONCENO`), ostatní se čtou. */
    @Test
    fun nedokonceneOdlozeniSePreskoci() = sCore { adresar ->
        platforma.zapis(cesta(adresar, prod.odlozeny(5, 1).nazev), deterministickeBajty(4096, 1))
        platforma.zapis(cesta(adresar, prod.odlozeny(6, 1).nazev), deterministickeBajty(4096, 2))
        val o = Otevirac(adresar)
        val c = o.prod()
        // odložení „rozběhnuté“ jiným během (pád mezi přesunem .db a -wal)
        platforma.zapis(
            cesta(adresar, prod.priznak.nazev),
            Priznak(StavPriznaku.ODKLADANI, 6, 1, DuvodPoskozeni.KONTROLA, 6).bajty(),
        )
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(c.rozhodnutiZarizeni.value!!))
        assertTrue(
            Neuplnost.OdlozenaNecitelna(prod.odlozeny(6, 1).nazev, DuvodNecitelnosti.ODKLADANI_NEDOKONCENO) in
                v.neuplnost,
        )
        assertTrue(Neuplnost.OdlozenaNecitelna(prod.odlozeny(5, 1).nazev, DuvodNecitelnosti.CHYBA_CTENI) in v.neuplnost)
        assertEquals(1, o.neduveryhodnych)
    }

    /** Volání zevnitř zámku záznamu → `IllegalStateException` (nereentrantní). */
    @Test
    fun zevnitrZamku() = sCore { adresar ->
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        RegistrDb.zaznam(o.klicRegistru(PROD)).zamkni {
            assertFailsWith<IllegalStateException> { c.nactiVolbuZ(r) }
        }
    }

    /** Neaktuální `r` (instance jiného otevření) → `Neaktualni`. */
    @Test
    fun neaktualni() = sCore { adresar ->
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        c.zavri()
        val c2 = o.prod()
        assertTrue(r !== c2.rozhodnutiZarizeni.value)
        assertEquals(VolbaZVysledek.Neaktualni, c2.nactiVolbuZ(r))
    }

    /** `nactiVolbuZ` × souběžné `otevri`: serializováno pod zámkem záznamu (otevri vrátí až po čtení). */
    @Test
    fun soubehSOtevrenimAOdlozenim() = sCore { adresar ->
        platforma.zapis(cesta(adresar, prod.odlozeny(5, 1).nazev), deterministickeBajty(4096, 1))
        val cteniBezi = AtomicBoolean(false)
        val prekryv = AtomicInt(0)
        val o = Otevirac(adresar)
        o.neduveryhodne = { puvodni ->
            { n, i, r ->
                cteniBezi.store(true)
                try {
                    // čtení „trvá“ (reálný čas): souběžné otevření musí čekat na zámek
                    val konec = kotlin.time.TimeSource.Monotonic.markNow()
                    while (konec.elapsedNow().inWholeMilliseconds < 300) Unit
                    puvodni(n, i, r)
                } finally {
                    cteniBezi.store(false)
                }
            }
        }
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        realne {
            coroutineScope {
                val volba = async { c.nactiVolbuZ(r) }
                while (!cteniBezi.load()) delay(1)
                val otevreni = async {
                    o.otevri(PROD).also { if (cteniBezi.load()) prekryv.addAndFetch(1) }
                }
                assertIs<VolbaZVysledek.Volba>(volba.await())
                assertIs<OtevreniVysledek.Ok>(otevreni.await())
            }
        }
        assertEquals(0, prekryv.load())
        assertFalse(cteniBezi.load())
    }

    /**
     * `zavri()` během `nactiVolbuZ` (docs/25 kap. 10, 11 `ProdejSoubehTest`): zavření čeká na zámek záznamu,
     * volba doběhne (čtení v počítadle brány); po zavření volba nejde zapsat (`Zavreno`) a nic se nezapíše.
     */
    @Test
    fun zavriBehemVolby() = sCore { adresar ->
        platforma.zapis(cesta(adresar, prod.odlozeny(5, 1).nazev), deterministickeBajty(4096, 1))
        val cteniBezi = AtomicBoolean(false)
        val operaciBehemCteni = AtomicInt(-1)
        val o = Otevirac(adresar)
        lateinit var c: PokladnaCore
        o.neduveryhodne = { puvodni ->
            { n, i, r ->
                cteniBezi.store(true)
                operaciBehemCteni.store(c.brana.operaci)
                val konec = kotlin.time.TimeSource.Monotonic.markNow()
                while (konec.elapsedNow().inWholeMilliseconds < 300) Unit
                puvodni(n, i, r)
            }
        }
        c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        val zavrenoPredKoncemVolby = AtomicBoolean(false)
        val v = realne {
            coroutineScope {
                val volba = async { c.nactiVolbuZ(r) }
                while (!cteniBezi.load()) delay(1)
                val zavreni = async { c.zavri() }
                val vysledek = volba.await()
                if (zavreni.isCompleted) zavrenoPredKoncemVolby.store(true)
                zavreni.await()
                vysledek
            }
        }
        assertFalse(zavrenoPredKoncemVolby.load(), "zavri čeká na zámek záznamu")
        assertEquals(1, operaciBehemCteni.load(), "volba je v počítadle operací brány")
        val volba = assertIs<VolbaZVysledek.Volba>(v)
        assertEquals(
            ZmenaZVysledek.Zavreno,
            c.konfigurace.zalozPokladnu(
                volba,
                UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000),
                volba.volnaZ.first(),
                OdpovediOnboardingu(false, RucniVylouceni(), true),
                emptySet(),
            ),
        )
        assertEquals(emptyList(), udalostiProdukce(adresar).filterNot { it.startsWith("TREZOR_") })
    }

    /**
     * `nactiVolbuZ` × souběžné **odložení** aktuální DB (s `-wal`; op 7, tester 4): rozběhnuté odložení
     * (příznak `ODKLADANI`) dokončí až další `otevri`, které čeká na zámek; přesun souborů se s čtením nepřekryje
     * a příznak doběhne (smaže se).
     */
    @Test
    fun soubehSOdlozenim() = sCore { adresar ->
        platforma.zapis(cesta(adresar, prod.odlozeny(5, 1).nazev), deterministickeBajty(4096, 1))
        val cteniBezi = AtomicBoolean(false)
        val prekryv = AtomicInt(0)
        val presunu = AtomicInt(0)
        val o = Otevirac(adresar)
        o.upravy = { d ->
            object : UpravySouboruDb by d {
                override fun presun(z: NazevSouboru, na: NazevSouboru): Boolean {
                    if (cteniBezi.load()) prekryv.addAndFetch(1)
                    return d.presun(z, na).also { if (it) presunu.addAndFetch(1) }
                }
            }
        }
        o.neduveryhodne = { puvodni ->
            { n, i, r ->
                cteniBezi.store(true)
                try {
                    val konec = kotlin.time.TimeSource.Monotonic.markNow()
                    while (konec.elapsedNow().inWholeMilliseconds < 300) Unit
                    puvodni(n, i, r)
                } finally {
                    cteniBezi.store(false)
                }
            }
        }
        val c = o.prod()
        // rámec ve WAL
        c.zapis.zapis { udalostQueries.zapsat(1, cz.ok3nko.pokladna.core.model.TypUdalosti.MIGRACE, null) }
        val r = c.rozhodnutiZarizeni.value!!
        val cil = prod.odlozeny(7, 1)
        val vysledek = realne {
            coroutineScope {
                val volba = async { c.nactiVolbuZ(r) }
                while (!cteniBezi.load()) delay(1)
                // rozběhnuté odložení jiným během: příznak ODKLADANI s cílem T(7)
                platforma.zapis(
                    cesta(adresar, prod.priznak.nazev),
                    Priznak(StavPriznaku.ODKLADANI, 7, 1, DuvodPoskozeni.KONTROLA, 7).bajty(),
                )
                // poškození za běhu: instance se zavře ve scope registru (čeká na zámek), otevri odložení dokončí
                c.brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
                val otevreni = async { o.otevri(PROD) }
                assertIs<VolbaZVysledek.Volba>(volba.await())
                otevreni.await()
            }
        }
        assertEquals(OtevreniVysledek.Poskozena(cil.nazev, true), vysledek)
        assertEquals(0, prekryv.load(), "přesun souborů během čtení odložené DB")
        assertTrue(presunu.load() >= 1)
        assertFalse(platforma.existuje(cesta(adresar, prod.priznak.nazev)), "příznak doběhl")
        assertTrue(platforma.existuje(cesta(adresar, cil.nazev)))
        assertFalse(platforma.existuje(cesta(adresar, prod.nazev)))
    }
}
