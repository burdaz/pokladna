package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Opravy po review PR 2c (docs/24 kap. 0.5): rok volby, příznaky po zápisu značky, opakování z registru. */
class RozhodnutiDoplnekTest {

    /** op 1: detekce při hodinách v roce 2028, volba po opravě hodin na 2026 → letošní řady tvrdě, neúplná. */
    @Test
    fun rokVolbyPoOpraveHodin() = sCore { adresar ->
        pripravProdukci(adresar) { t ->
            t.provoz()
            t.cislo(rok = STARSI, z = 3)
        }
        val o = Otevirac(adresar, hodiny = cz.ok3nko.pokladna.core.platform.FakeHodiny(DETEKCE_2028))
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, r.duvod)
        assertEquals(2028, r.rok)
        o.hodiny.cas = VOLBA_2026
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertTrue(VyloucenaZ(3, STARSI, ZdrojZ.DB_RADA, true) in v.vyloucena, "${v.vyloucena}")
        assertTrue(VyloucenaZ(1, ROK, ZdrojZ.DB_RADA, true) in v.vyloucena, "${v.vyloucena}")
        assertFalse(3 in v.volnaZ)
        assertTrue(Neuplnost.HodinyNeverohodne in v.neuplnost)
        // hodiny beze změny → bez HodinyNeverohodne
        o.hodiny.cas = DETEKCE_2028
        val v2 = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertFalse(Neuplnost.HodinyNeverohodne in v2.neuplnost)
    }

    /** op 4: po `zavri()` je rozhodnutí neaktuální (ne výjimka). */
    @Test
    fun volbaPoZavreni() = sCore { adresar ->
        odlozProdukci(adresar)
        val c = Otevirac(adresar).prod()
        val r = c.rozhodnutiZarizeni.value!!
        c.zavri()
        assertEquals(VolbaZVysledek.Neaktualni, c.nactiVolbuZ(r))
    }

    /** ř. 9 se selhávajícím zápisem značky a nedostupnými stavy řady. */
    private suspend fun radek9BezStavu(adresar: String): Pair<Otevirac, cz.ok3nko.pokladna.core.PokladnaCore> {
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        o.trezor.zapisUspeje = false
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        val c = o.prod()
        assertEquals(StavZnacky.CEKA_NEBLOKUJE, c.krok7.znacka)
        assertFalse(c.krok7.uplny)
        assertEquals(-7, c.krok7.trezorNedostupny)
        return o to c
    }

    /** ke N1: zápis značky nezahodí příznaky čtení předchozího běhu. */
    @Test
    fun zapisZnackyZachovaPriznakyCteni() = sCore { adresar ->
        val (o, c) = radek9BezStavu(adresar)
        o.trezor.zapisUspeje = true
        assertTrue(c.zkusZapsatZnacku())
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertFalse(c.krok7.uplny)
        assertEquals(-7, c.krok7.trezorNedostupny)
        assertTrue(UpozorneniPriOtevreni.TrezorNedostupny(-7) in c.upozorneni.value, "${c.upozorneni.value}")
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.ZnackaNezapsana })
    }

    /**
     * ř. 9 + selhávající zápis značky + nedostupné stavy řady: opakování z registru spustí celý krok 7 –
     * znovu čte stavy (kontrola restartu se zopakuje), i když zápis značky dál selhává; po obnovení stavů
     * se restart řady zjistí v běžícím procesu.
     */
    @Test
    fun registrPoNeuplnemBehuZnovuCteStavy() = sCore { adresar ->
        val (o, c) = radek9BezStavu(adresar)
        val stavy = o.trezor.cteniStavu
        assertSame(c, o.prod())
        assertTrue(o.trezor.cteniStavu > stavy, "opakování z registru musí znovu číst stavy řady")
        assertEquals(StavZnacky.CEKA_NEBLOKUJE, c.krok7.znacka)
        assertFalse(c.krok7.uplny)
        // stavy zase dostupné a zápis značky projde → restart řady se zjistí
        o.trezor.stavyVysledek = null
        o.trezor.stavy[PROD] = mutableListOf(cz.ok3nko.pokladna.core.platform.StavRady(ROK, 1, 50))
        o.trezor.zapisUspeje = true
        assertSame(c, o.prod())
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertTrue(c.krok7.uplny)
        assertEquals(DuvodRozhodnuti.RESTART_RADY, c.rozhodnutiZarizeni.value?.duvod)
        assertEquals(1, c.udalosti().count { it == "TREZOR_ZNACKA_OBNOVENA|duvod=ALIAS" })
    }

    /** op 2: po vyřešení (potlačení `CIZI_ZNACKA`) se z registru jen zapisuje značka, detekce se nepřepočítává. */
    @Test
    fun registrPoVyreseniJenZapisZnacky() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        val inst = o.prod().let { c ->
            c.driver.dbInfo().instalace.also { c.zavri() }
        }
        pripravDb(adresar, PROD) { t ->
            t.vyreseni(cz.ok3nko.pokladna.core.zarizeni.Podklad.CiziZnacka(inst, "cizi"), "NOVA_DB")
        }
        o.trezor.zapisUspeje = false
        val c = o.prod()
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        assertTrue(c.krok7.poVyreseni)
        o.trezor.zapisUspeje = true
        val cteni = o.trezor.cteniZnacky
        assertSame(c, o.prod())
        assertEquals(cteni, o.trezor.cteniZnacky, "jen zápis značky, ne celá detekce")
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(1, c.udalosti().count { it == "TREZOR_ZNACKA_OBNOVENA|duvod=PO_ROZHODNUTI" })
    }

    /** op 2: souběh vrácení z registru a `zkusZapsatZnacku` – jeden audit, stav se nevrací ze ZAPSANA. */
    @Test
    fun soubehRegistruAZapisuZnacky() = sCore { adresar ->
        val (o, c) = radek9BezStavu(adresar)
        o.trezor.zapisUspeje = true
        realne {
            coroutineScope {
                (List(3) { async { o.prod() } } + List(3) { async { c.zkusZapsatZnacku() } }).awaitAll()
            }
        }
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(1, c.udalosti().count { it == "TREZOR_ZNACKA_OBNOVENA|duvod=ALIAS" })
        assertEquals(null, c.rozhodnutiZarizeni.value)
    }

    /** bz 5: výjimka z `podporujeStavRady` → audit `op=STAVY`, neúplný běh (ne tiché „bez podpory“). */
    @Test
    fun vyjimkaPodporyStavu() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.hazet = setOf("podporujeStavRady")
        val c = o.prod()
        assertFalse(c.krok7.uplny)
        assertEquals(KOD_VYJIMKA_TREZORU, c.krok7.trezorNedostupny)
        assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=$KOD_VYJIMKA_TREZORU"))
    }

    private companion object {
        const val DETEKCE_2028 = 1_843_430_400L // 2028-06-01 UTC
        const val VOLBA_2026 = 1_780_272_000L // 2026-06-01 UTC
    }
}
