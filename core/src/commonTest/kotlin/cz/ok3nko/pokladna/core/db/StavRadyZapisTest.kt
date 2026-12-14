package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.rada.Prideleni
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Stav řady v trezoru za běhu (docs/25 kap. 3.4; test `StavRadyZapisTest`). */
@OptIn(ExperimentalAtomicApi::class)
class StavRadyZapisTest {

    /** Po commitu: paměť hned, trezor asynchronně; `dokonci` počká; rok = rok přidělení. */
    @Test
    fun zapisPoCommituJenProdukce() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE, z = 3)
        c.stavRady.nactiJednou()
        val p = assertIs<Prideleni.Ok>(c.pridel())
        withContext(c.zapis.dispatcher) { c.stavRady.poCommitu(p.stav!!) }
        assertEquals(1L, c.stavRady.maximum(2027, 3), "paměť ihned")
        realne { c.stavRady.dokonci() }
        assertEquals(listOf(StavRady(2027, 3, 1)), o.trezor.stavy[PROD]?.toList())
        // PG: nic se nečte ani nezapisuje
        val pg = Otevirac(cesta(adresar, "pg").also { platforma.mkdir(it) })
        val cpg = pg.prodejni()
        cpg.stavRady.nactiJednou()
        assertEquals(0, pg.trezor.cteniStavu)
        assertNull(assertIs<Prideleni.Ok>(cpg.pridel()).stav)
        assertFailsWith<IllegalArgumentException> { cpg.stavRady.poCommitu(StavRady(2027, 1, 1)) }
        cpg.zavri()
    }

    /** Sloučení: víc zápisů za sebou → trezor má nejvyšší `n`, nikdy nižší. */
    @Test
    fun slouceniANejvyssi() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        withContext(c.zapis.dispatcher) {
            c.stavRady.poCommitu(StavRady(2027, 1, 5))
            c.stavRady.poCommitu(StavRady(2027, 1, 3))
            c.stavRady.poCommitu(StavRady(2027, 1, 7))
        }
        realne { c.stavRady.dokonci() }
        assertEquals(listOf(StavRady(2027, 1, 7)), o.trezor.stavy[PROD]?.toList())
        assertEquals(7L, c.stavRady.maximum(2027, 1))
    }

    /** Selhání zápisu prodej neruší: audit `op=ZAPIS_RADY` 1×/24 h; po K5 (4 za 96 h) trvalé upozornění. */
    @Test
    fun selhaniZapisuAuditAK5() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) }
        o.trezor.zapisStavuUspeje = false
        val detail = "TREZOR_NEDOSTUPNY|op=ZAPIS_RADY;kod=0"
        repeat(4) { i ->
            withContext(c.zapis.dispatcher) { c.stavRady.poCommitu(StavRady(2027, 1, 10L + i)) }
            realne { c.stavRady.dokonci() }
            if (i == 0) {
                withContext(c.zapis.dispatcher) { c.stavRady.poCommitu(StavRady(2027, 1, 20)) }
                realne { c.stavRady.dokonci() }
                assertEquals(1, c.udalosti().count { it == detail }, "rate-limit 24 h")
            }
            if (i < 3) {
                assertNull(c.stavRady.zapisDlouhodobe)
                o.hodiny.posun(KROK_S)
            }
        }
        assertEquals(4, c.udalosti().count { it == detail })
        assertEquals(0, c.stavRady.zapisDlouhodobe)
        cekejNa { c.upozorneni.value.contains(UpozorneniPriOtevreni.TrezorNedostupny(0, true, false)) }
        c.overZarizeniProProdej() // zápis stavu prodej neblokuje
        // úspěšný zápis upozornění zruší
        o.trezor.zapisStavuUspeje = true
        withContext(c.zapis.dispatcher) { c.stavRady.poCommitu(StavRady(2027, 1, 30)) }
        realne { c.stavRady.dokonci() }
        assertNull(c.stavRady.zapisDlouhodobe)
        cekejNa { c.upozorneni.value.none { it is UpozorneniPriOtevreni.TrezorNedostupny } }
    }

    /** `nactiJednou` single-flight: 2 souběžná volání → jedno čtení trezoru. */
    @Test
    fun nactiJednouSingleFlight() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val pred = o.trezor.cteniStavu
        val behem = AtomicInt(0)
        o.trezor.priCteniStavu = {
            behem.incrementAndFetch()
            @Suppress("ControlFlowWithEmptyBody")
            for (i in 0 until 2_000_000) {
                // krátké zdržení čtení (souběh druhého volání)
            }
        }
        realne { (1..2).map { async(Dispatchers.Default) { c.stavRady.nactiJednou() } }.awaitAll() }
        assertEquals(pred + 1, o.trezor.cteniStavu)
        assertEquals(1, behem.load())
        c.stavRady.nactiJednou()
        assertEquals(pred + 1, o.trezor.cteniStavu, "po úspěchu se už nečte")
    }

    /** Neúspěšné načtení: další volání zkusí znovu; čas FS se čte se stavy. */
    @Test
    fun neuspechZkusiZnovuACasFs() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        c.stavRady.nactiJednou()
        assertNull(c.stavRady.podpora)
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=-7"))
        o.trezor.stavyVysledek = null
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 4))
        o.trezor.casyFs[PROD] = 1_800_000_123
        c.stavRady.nactiJednou()
        assertEquals(true, c.stavRady.podpora)
        assertEquals(4L, c.stavRady.maximum(2027, 1))
        assertEquals(1_800_000_123L, c.stavRady.casFs)
        // čas FS nečitelný = celé načtení neúspěšné (fail-safe jako Nedostupny)
        val o2 = Otevirac(cesta(adresar, "druha").also { platforma.mkdir(it) })
        val c2 = o2.prodejni(EetEnvironment.PRODUKCE)
        o2.trezor.casFsVysledek = Trezor.Nedostupny(-9)
        c2.stavRady.nactiJednou()
        assertNull(c2.stavRady.podpora)
        assertTrue(c2.udalosti().contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=-9"))
        c2.zavri()
    }

    /** `zavri()` počká na rozběhnutý zápis stavu (limit 2 s). */
    @Test
    fun zavriPockaNaZapis() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        withContext(c.zapis.dispatcher) { c.stavRady.poCommitu(StavRady(2027, 1, 2)) }
        realne { c.zavri() }
        assertEquals(listOf(StavRady(2027, 1, 2)), o.trezor.stavy[PROD]?.toList())
    }

    private companion object {
        /** Krok mezi chybami: > 24 h (rate-limit), 4 záznamy se vejdou do 96 h. */
        const val KROK_S = 86_400L + 60
    }
}
