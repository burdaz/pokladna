package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * docs/29 kap. 2.2, 3.1, 4.2, 6 (tester): hystereze pásem v provozu (z kotvy přes `prepocitejCas`), kotva po skoku
 * hodin oběma směry, zahozená měření kotvu nemění, kotva přes přechod letního času, souběh T5 a prodeje.
 */
class HysterezeAKotvaTest {
    private suspend fun PokladnaCore.prodej2(): ProdejVysledek<NovaTrzba> = prodej.prodejHotove(listOf(pol()), h(4_500))

    private fun PokladnaCore.pasmoPo(): PasmoCasu {
        hlidaniCasu.prepocitej()
        return cas.value.pasmo
    }

    /**
     * Kotva s nejistotou 1 500 ms (trvání 0): dolní mez `m = |o| − 1 500`. Hranice tabulky kap. 3.1 přes skutečný
     * stav v paměti: z `OK` do `VAROVANI` nad 120 000, zpět do `OK` až na 90 000.
     */
    @Test
    fun hysterezePasemZKotvy() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0)
        assertEquals(PasmoCasu.OK, c.cas.value.pasmo)
        o.hodiny.skok(121) // m = 119 500
        assertEquals(PasmoCasu.OK, c.pasmoPo())
        o.hodiny.skok(1) // m = 120 500
        assertEquals(PasmoCasu.VAROVANI, c.pasmoPo())
        o.hodiny.skok(-30) // m = 90 500: v pásmu hystereze zůstává VAROVANI
        assertEquals(PasmoCasu.VAROVANI, c.pasmoPo())
        o.hodiny.monotonic += 500 // FS o 0,5 s dál, hodiny stojí: o = 91 500, m = 90 000
        assertEquals(PasmoCasu.OK, c.pasmoPo())
        o.hodiny.skok(29) // m = 119 000: z OK platí mez 120 000
        assertEquals(PasmoCasu.OK, c.pasmoPo())
        o.hodiny.skok(481) // o = 601 500, m = 600 000: hrana, ještě VAROVANI
        assertEquals(PasmoCasu.VAROVANI, c.pasmoPo())
        assertFalse(c.cas.value.blokujeProdej)
        o.hodiny.skok(1) // m = 601 000
        assertEquals(PasmoCasu.KRITICKE, c.pasmoPo())
        assertTrue(c.cas.value.blokujeProdej)
        o.hodiny.skok(-1) // KRITICKE bez hystereze: hned zpět VAROVANI, 2a neplatí
        assertEquals(PasmoCasu.VAROVANI, c.pasmoPo())
        assertFalse(c.cas.value.blokujeProdej)
        c.prodej2().ok()
    }

    /**
     * NESOULAD SE SPECIFIKACÍ (tester, k rozhodnutí): kap. 4.2 „`VarovaniProdeje.OdchylkaCasu` u `VAROVANI` jen při
     * `zivy`“, ale `KontrolaHodin` varuje podle dolní meze > 120 s bez hystereze. V pásmu hystereze (dolní mez
     * 90–120 s po návratu z `VAROVANI`) ukazuje `StavCasu` `VAROVANI`, prodej ale varování nevrátí.
     */
    @Ignore // nesoulad KontrolaHodin.bezBlokace (varování podle meze 120 s) × StavCasu.pasmo (hystereze)
    @Test
    fun varovaniProdejeOdpovidaPasmuIVHysterezi() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 300)
        assertEquals(PasmoCasu.VAROVANI, c.cas.value.pasmo)
        o.hodiny.skok(-200) // o = 100 000, m = 98 500
        assertEquals(PasmoCasu.VAROVANI, c.pasmoPo())
        val t = c.prodej2().ok()
        assertTrue(t.varovani.any { it is VarovaniProdeje.OdchylkaCasu }, "${t.varovani}")
    }

    // ---------------------------------------------------------------- kotva po skoku hodin

    /** Skok hodin dozadu (−15 min) se pozná z kotvy stejně jako dopředu: záporná odchylka, 2a, PIN; oprava hned. */
    @Test
    fun skokDozaduBlokujeAOpravaHned() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0)
        o.hodiny.posun(60)
        o.hodiny.skok(-900)
        assertEquals(PasmoCasu.KRITICKE, c.pasmoPo())
        assertEquals(-900L, c.cas.value.odchylkaS)
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej2())
        assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, n.duvod)
        assertEquals(o.hodiny.cas + 900, n.ocekavanyCas)
        o.hodiny.skok(900)
        assertEquals(PasmoCasu.OK, c.pasmoPo())
        c.prodej2().ok()
    }

    /**
     * Kotva po skoku hodin přežívá podle monotónních hodin, ne `ted`: skok o +2 dny nic nezruší (2a dál), a po 24 h
     * monotónního času kotva přestane dávat odhad, ale stav drží poslední měření (`zivy = false`, bez blokace).
     */
    @Test
    fun kotvaPoSkokuHodinZijePodleMono() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0)
        o.hodiny.skok(2 * 86_400)
        assertEquals(PasmoCasu.KRITICKE, c.pasmoPo())
        assertTrue(c.cas.value.zivy)
        o.hodiny.skok(-2 * 86_400)
        o.hodiny.posun(86_400)
        assertEquals(PasmoCasu.OK, c.pasmoPo())
        assertTrue(c.cas.value.zivy)
        o.hodiny.posun(1)
        o.hodiny.skok(900)
        c.hlidaniCasu.prepocitej()
        val s = c.cas.value
        assertFalse(s.zivy)
        assertFalse(s.blokujeProdej)
        assertEquals(0L, s.odchylkaS) // poslední měření
        c.prodej2().ok() // bez živé kotvy 2a neplatí (kap. 2.5)
    }

    /** Měření se skokem hodin během požadavku (> 2 s) se zahodí a kotvu ani pásmo nezmění. */
    @Test
    fun skokBehemPozadavkuKotvuNemeni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0)
        val h = o.hodiny
        // požadavek 1 s, během něj obsluha posunula hodiny o +900 s; FS vrátil čas odpovídající +900 s
        val p = prijeti(
            datPrij = h.cas,
            tedOdeslani = h.cas,
            monoOdeslani = h.monotonic,
            trvaniMs = 1_000,
            tedOdpovedi = h.cas + 901,
            pokusId = 2,
            trzbaId = 2,
        )
        h.monotonic += 1_000
        h.cas += 1
        val z = c.prijmiT5(p)
        assertEquals(DuvodZahozeni.SKOK_BEHEM_POZADAVKU, assertIs<Mereni.Zahozene>(z.mereni).duvod)
        assertEquals(null, z.odchylkaPokusuS)
        assertEquals(PasmoCasu.OK, c.pasmoPo())
        assertEquals(0L, c.cas.value.odchylkaS)
        assertTrue(c.auditTypu("ODCHYLKA_CASU").none { it.startsWith("zdroj=FS;pasmo=") })
    }

    /** Přechod na letní čas (28. 3. 2027, 02:00 → 03:00) kotvu neovlivní: výpočet je v epoch s, ne v místním čase. */
    @Test
    fun kotvaPresJarniAPodzimniPrechodVProvozu() = sCore { a ->
        for ((i, pred) in listOf("2027-03-28T01:59:30+01:00", "2027-10-31T02:59:30+02:00").withIndex()) {
            val dir = cesta(a, "dst$i").also { platforma.mkdir(it) }
            val o = Otevirac(dir, FakeHodiny(assertNotNull(EetFormat.parseDateTime(pred))))
            val c = o.core()
            o.mereni(c, napredS = 0)
            o.hodiny.posun(60) // 03:00:30+02:00, resp. 02:00:30+01:00
            assertEquals(PasmoCasu.OK, c.pasmoPo(), pred)
            assertEquals(0L, c.cas.value.odchylkaS, pred)
            c.prodej2().ok()
            // ruční „oprava“ o hodinu (obsluha přičte posun sama) → KRITICKE
            o.hodiny.skok(3_600)
            assertEquals(PasmoCasu.KRITICKE, c.pasmoPo(), pred)
            c.zavri()
        }
    }

    // ---------------------------------------------------------------- souběh T5 a prodeje (kap. 3.2)

    /**
     * Bez kotvy (nový běh) a s hodinami +15 min: T5 s prvním měřením `KRITICKE` souběžně s prodeji. Vše běží na
     * zápisovém dispečeru, takže každý prodej je buď celý před `poZapisu` (projde), nebo po něm (2a) – nic mezi
     * tím: počet tržeb v DB = počet `Ok`, audit blokace nejvýš jeden (limit v paměti), po doběhnutí blokuje stav
     * i další prodej.
     */
    @Test
    fun soubehPrvnihoMereniKritickeAProdeju() = sCore { a ->
        repeat(5) { kolo ->
            val dir = cesta(a, "s$kolo").also { platforma.mkdir(it) }
            val o = Otevirac(dir, FakeHodiny())
            val c = o.core()
            val h = o.hodiny
            h.skok(900)
            val p = prijeti(datPrij = h.cas - 900, tedOdeslani = h.cas, monoOdeslani = h.monotonic)
            val trzebPred = assertNotNull(c.driver.dotazLong("SELECT count(*) FROM trzba"))
            val vysledky = withContext(Dispatchers.Default) {
                val prodeje = (1..8).map { async { c.prodej2() } }
                val t5 = async { c.prijmiT5(p) }
                t5.await()
                prodeje.awaitAll()
            }
            val ok = vysledky.count { it is ProdejVysledek.Ok }
            val blok = vysledky.count {
                it is ProdejVysledek.NeverohodnyCas && it.duvod == DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS
            }
            assertEquals(vysledky.size, ok + blok, "kolo $kolo: $vysledky")
            assertEquals(trzebPred + ok, c.driver.dotazLong("SELECT count(*) FROM trzba"), "kolo $kolo")
            val blokace = c.auditTypu("NEVEROHODNY_CAS").filter { it.startsWith("duvod=ODCHYLKA_OD_FS;") }
            assertEquals(if (blok > 0) 1 else 0, blokace.size, "kolo $kolo: $blokace")
            assertTrue(c.cas.value.blokujeProdej)
            assertEquals(900L, c.cas.value.odchylkaS)
            assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej2())
            c.zavri()
        }
    }

    /** Souběh: T5 `OK` (oprava hodin potvrzená měřením) a prodeje – žádný prodej po T5 neblokuje, stav je `OK`. */
    @Test
    fun soubehT5OkAProdejuPoOprave() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 0)
        val h = o.hodiny
        val vysledky = withContext(Dispatchers.Default) {
            val t5 = (2..4).map { i ->
                async {
                    c.prijmiT5(
                        prijeti(
                            prostredi = EetEnvironment.PLAYGROUND,
                            datPrij = h.cas,
                            tedOdeslani = h.cas,
                            monoOdeslani = h.monotonic,
                            pokusId = i.toLong(),
                            trzbaId = i.toLong(),
                        ),
                    )
                }
            }
            val prodeje = (1..6).map { async { c.prodej2() } }
            t5.awaitAll()
            prodeje.awaitAll()
        }
        vysledky.forEach { it.ok() }
        assertEquals(PasmoCasu.OK, c.pasmoPo())
        assertTrue(c.auditTypu("NEVEROHODNY_CAS").isEmpty())
    }
}
