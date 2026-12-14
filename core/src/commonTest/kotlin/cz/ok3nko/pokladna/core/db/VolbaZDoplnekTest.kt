package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodNecitelnosti
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.CteniZarizeni
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * `nactiVolbuZ` end-to-end (docs/24 kap. 5.1, 5.2, [K3 A], [K4 A]; tester): vylučování ze všech zdrojů
 * vlastní DB a trezoru podle roku, neúplnost (trezor, hodiny, celkový rozpočet), chyba výpisu adresáře,
 * nevěrohodné hodiny, invariant volby (nic se nezapisuje).
 */
class VolbaZDoplnekTest {

    /**
     * Ř. 5 v roce 2028: `DB_POKLADNA` tvrdě, `DB_RADA` 2028 tvrdě a 2027 měkce (2026 se ignoruje), trezor
     * stejně (+ odlehlý 2099 tvrdě); volba nic nezapíše do DB ani do trezoru.
     */
    @Test
    fun vylouceniZDbATrezoru() = sCore { adresar ->
        pripravProdukci(adresar) { t ->
            t.pokladna(3)
            t.certifikat(ALIAS_PROD, aktivni = true)
            t.trzba(porad = t.cislo(rok = 2028, z = 3))
            t.rada(2027, 4)
            t.rada(2026, 2)
        }
        val o = Otevirac(adresar)
        o.hodiny.cas = LEDEN_2028
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        o.trezor.stavy[PROD] =
            mutableListOf(StavRady(2028, 5, 1), StavRady(2027, 6, 1), StavRady(2026, 7, 1), StavRady(2099, 8, 1))
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, r.duvod)
        assertEquals(2028, r.rok)
        val pred = c.udalosti()
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertTrue(v.uplne, "${v.neuplnost}")
        assertEquals(
            setOf(
                VyloucenaZ(3, null, ZdrojZ.DB_POKLADNA, true),
                VyloucenaZ(3, 2028, ZdrojZ.DB_RADA, true),
                VyloucenaZ(4, 2027, ZdrojZ.DB_RADA, false),
                VyloucenaZ(5, 2028, ZdrojZ.TREZOR, true),
                VyloucenaZ(6, 2027, ZdrojZ.TREZOR, false),
                VyloucenaZ(8, 2099, ZdrojZ.TREZOR, true),
            ),
            v.vyloucena.toSet(),
        )
        assertEquals(listOf(1, 2, 7, 9), v.volnaZ)
        assertEquals(pred, c.udalosti(), "volba Z nic nezapisuje")
        assertEquals(0, o.trezor.zapisyStavu)
        assertEquals(0, o.trezor.zapisyZnacky)
        assertEquals(0, o.neduveryhodnych)
    }

    /** Trezor stavů nedostupný nebo hází → `Neuplnost.TrezorNedostupny`, volba je neúplná, ale vrátí se. */
    @Test
    fun trezorNedostupnyVeVolbe() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(z = 2) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        o.trezor.stavyVysledek = Trezor.Nedostupny(-9)
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertEquals(listOf<Neuplnost>(Neuplnost.TrezorNedostupny(-9)), v.neuplnost)
        assertFalse(v.uplne)
        assertTrue(VyloucenaZ(2, null, ZdrojZ.DB_POKLADNA, true) in v.vyloucena)
        o.trezor.stavyVysledek = null
        o.trezor.hazet = setOf("stavyRady")
        val v2 = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertEquals(listOf<Neuplnost>(Neuplnost.TrezorNedostupny(KOD_VYJIMKA_TREZORU)), v2.neuplnost)
    }

    /** Hodiny mimo 2026–2099 (budoucnost i minulost) → `rok = null`, `HodinyNeverohodne`, vše tvrdě, řady od 2026. */
    @Test
    fun neverohodneHodiny() = sCore { adresar ->
        for ((nazev, cas) in listOf("budoucnost" to 4_200_000_000L, "minulost" to UNOR_2025)) {
            val a = cesta(adresar, nazev)
            platforma.mkdir(a)
            pripravProdukci(a) { t ->
                t.provoz(z = 1)
                t.rada(2026, 2)
            }
            val o = Otevirac(a)
            o.hodiny.cas = cas
            o.trezor.znacka = Trezor.Nalezeno("cizi")
            o.trezor.stavy[PROD] = mutableListOf(StavRady(2026, 3, 1))
            val c = o.prod()
            val r = c.rozhodnutiZarizeni.value!!
            assertNull(r.rok, nazev)
            val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
            assertTrue(Neuplnost.HodinyNeverohodne in v.neuplnost, nazev)
            assertTrue(v.vyloucena.all { it.tvrda }, "$nazev: ${v.vyloucena}")
            assertEquals(setOf(1, 2, 3), v.vyloucena.map { it.z }.toSet(), nazev)
            assertEquals(listOf(4, 5, 6, 7, 8, 9), v.volnaZ, nazev)
            c.zavri()
        }
    }

    /**
     * Celkový rozpočet ([D] kap. 5.1): rozpočet souboru = min(soubor, zbytek); po vyčerpání zbylé soubory
     * → `Limit`. Rozpočty zkrácené na 200 ms / 500 ms (výchozí 2 s / 5 s), čtení „trvá“ 170 ms (reálný čas):
     * 3. soubor dostane < 200 ms, 4. se nečte.
     */
    @Test
    fun celkovyRozpocet() = sCore { adresar ->
        val prod = SouborDb(PROD)
        for (i in 1..4) {
            platforma.zapis(
                cesta(adresar, prod.odlozeny(i.toLong(), 1).nazev),
                deterministickeBajty(4096, i.toLong()),
            )
        }
        val o = Otevirac(adresar)
        val rozpocty = mutableListOf<Long>()
        o.neduveryhodne = { puvodni ->
            { n, i, r ->
                rozpocty += r
                val z = TimeSource.Monotonic.markNow()
                while (z.elapsedNow().inWholeMilliseconds < 170) Unit
                puvodni(n, i, r)
            }
        }
        val c = o.prod()
        c.rozpocetSouboruMs = 200
        c.rozpocetCelkemMs = 500
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(c.rozhodnutiZarizeni.value!!))
        assertEquals(3, o.neduveryhodnych, "$rozpocty")
        assertEquals(listOf(200L, 200L), rozpocty.take(2))
        assertTrue(rozpocty[2] in 1 until 200, "$rozpocty")
        assertEquals(CteniZarizeni.ROZPOCET_SOUBORU_MS, 2_000L)
        assertEquals(CteniZarizeni.ROZPOCET_CELKEM_MS, 5_000L)
        assertTrue(Neuplnost.Limit(1) in v.neuplnost, "${v.neuplnost}")
        // nepřečtený je nejstarší soubor (čte se od nejnovějšího)
        assertTrue(
            v.neuplnost.filterIsInstance<Neuplnost.OdlozenaNecitelna>().none {
                it.nazev ==
                    prod.odlozeny(1, 1).nazev
            },
        )
    }

    /** Chyba výpisu adresáře ve volbě se propaguje (žádná volba, fail-closed; docs/24 kap. 0.5). */
    @Test
    fun chybaVypisuPropaguje() = sCore { adresar ->
        odlozProdukci(adresar)
        var hazet = false
        val o = Otevirac(adresar)
        o.upravy = { d ->
            object : UpravySouboruDb by d {
                override fun vypis(): List<String> =
                    if (hazet) throw ChybaSouboruException(5, ChybaSouboruException.POSIX, false) else d.vypis()
            }
        }
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        hazet = true
        assertFails { c.nactiVolbuZ(r) }
        assertEquals(0, o.neduveryhodnych)
        hazet = false
        assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r), "po chybě jde volba znovu (zámek uvolněn)")
    }

    /** Příznak v jakémkoli stavu (i `ZJISTENO`) s cílem T → T se nečte (op N-V2). */
    @Test
    fun priznakZjistenoTakePreskoci() = sCore { adresar ->
        val prod = SouborDb(PROD)
        platforma.zapis(cesta(adresar, prod.odlozeny(6, 1).nazev), deterministickeBajty(4096, 2))
        val o = Otevirac(adresar)
        val c = o.prod()
        platforma.zapis(
            cesta(adresar, prod.priznak.nazev),
            Priznak(StavPriznaku.ZJISTENO, 6, 1, DuvodPoskozeni.KONTROLA, 6).bajty(),
        )
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(c.rozhodnutiZarizeni.value!!))
        assertEquals(
            listOf<Neuplnost>(
                Neuplnost.OdlozenaNecitelna(prod.odlozeny(6, 1).nazev, DuvodNecitelnosti.ODKLADANI_NEDOKONCENO),
            ),
            v.neuplnost,
        )
        assertEquals(0, o.neduveryhodnych)
    }

    private companion object {
        /** 10. 1. 2028 12:00 UTC. */
        const val LEDEN_2028 = 1_831_118_400L

        /** 1. 2. 2025 (před platností řad). */
        const val UNOR_2025 = 1_738_368_000L
    }
}
