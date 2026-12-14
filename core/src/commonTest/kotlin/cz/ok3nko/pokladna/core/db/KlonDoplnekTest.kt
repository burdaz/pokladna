package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import cz.ok3nko.pokladna.core.zarizeni.Situace
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import cz.ok3nko.pokladna.core.zarizeni.ZarizeniNeovereneException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Doplňkové okrajové a záporné případy kroku 7 v PRODUKCI (docs/24 kap. 4, 6, 7, 8, 10; tester):
 * invariant přes všechny řádky, potlačení jen `CIZI_ZNACKA`, [K2 A] epizody zjištění, `zkusZapsatZnacku`
 * u všech důvodů, hranice okna K5, restart na hranici roku (SEČ), opakování z registru, oddělení prostředí.
 */
class KlonDoplnekTest {

    private val prodSoubor = SouborDb(PROD)

    /** Podadresář s vlastním registrem (klíč registru = adresář). */
    private fun podadresar(adresar: String, nazev: String): String = cesta(adresar, nazev).also { platforma.mkdir(it) }

    private fun zapisUdalost(adresar: String, cas: Long, typ: TypUdalosti, detail: String?) {
        pripravDb(adresar, PROD) { t -> t.db.udalostQueries.zapsat(cas, typ, detail) }
    }

    // --- pořadí: ř. 1 před ř. 3 ---

    /** Ř. 1 (iOS před prvním odemčením) má přednost i před ř. 3: nic se neotevře, nic nezapíše. */
    @Test
    fun radek1MaPrednostPredRadkem3() = sCore { adresar ->
        odlozProdukci(adresar)
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-25308)
        val pred = platforma.vypis(adresar)
        assertEquals(OtevreniVysledek.NedostupnaDoOdemceni, o.otevri(PROD))
        assertEquals(pred, platforma.vypis(adresar), "krok 1a nic nezakládá ani nepřejmenovává")
        assertEquals(0, o.trezor.zapisyZnacky)
        assertEquals(0, o.trezor.dotazyAlias)
        assertEquals(0, o.neduveryhodnych)
    }

    // --- invariant přes všechny řádky (op N4, bz) ---

    /**
     * Každý řádek tabulky kap. 4 i restart a potlačení: obsah všech tabulek kromě `udalost` beze změny,
     * `udalost` jen povolené typy, `ulozStavRady` 0×, žádné zpevněné čtení odložených DB.
     */
    @Test
    fun invariantVsechRadku() = sCore { adresar ->
        class Scenar(val nazev: String, val priprav: (String) -> String?, val nastav: (Otevirac, String?) -> Unit)
        val provoz: (String) -> String? = { a -> pripravProdukci(a) { it.provoz(trzeb = 3) } }
        val scenare = listOf(
            Scenar("r2", provoz) { o, _ -> o.trezor.znacka = Trezor.Nedostupny(-34018) },
            Scenar("r2vyjimka", provoz) { o, _ -> o.trezor.hazet = setOf("znackaInstalace") },
            Scenar("r3", {
                odlozProdukci(it)
                null
            }) { _, _ -> },
            Scenar("r3nedostupny", {
                odlozProdukci(it)
                null
            }) { o, _ -> o.trezor.znacka = Trezor.Nedostupny(-34018) },
            Scenar("r4", { null }) { o, _ -> o.trezor.znacka = Trezor.Nalezeno("cizi") },
            Scenar("r5", provoz) { o, _ -> o.trezor.znacka = Trezor.Nalezeno("cizi") },
            Scenar("r6", provoz) { o, inst -> o.trezor.znacka = Trezor.Nalezeno(inst!!) },
            Scenar("r7", { null }) { _, _ -> },
            Scenar("r7selhani", { null }) { o, _ -> o.trezor.zapisUspeje = false },
            Scenar("r7vyjimka", { null }) { o, _ -> o.trezor.hazet = setOf("ulozZnackuInstalace") },
            Scenar("r8", { pripravProdukci(it) }) { _, _ -> },
            Scenar("r8selhani", { pripravProdukci(it) }) { o, _ -> o.trezor.zapisUspeje = false },
            Scenar("r9", provoz) { o, _ -> o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true) },
            Scenar("r9selhani", provoz) { o, _ ->
                o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
                o.trezor.zapisUspeje = false
            },
            Scenar("r10", provoz) { _, _ -> },
            Scenar("r10bezCert", { a -> pripravProdukci(a) { it.provoz(certifikat = false) } }) { _, _ -> },
            Scenar("r11", provoz) { o, _ -> o.trezor.aliasy[ALIAS_PROD] = Trezor.Nedostupny(-25300) },
            Scenar("restart", provoz) { o, inst ->
                o.trezor.znacka = Trezor.Nalezeno(inst!!)
                o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 50))
            },
            Scenar("stavyNedostupne", provoz) { o, inst ->
                o.trezor.znacka = Trezor.Nalezeno(inst!!)
                o.trezor.stavyVysledek = Trezor.Nedostupny(-5)
            },
            Scenar("stavyVyjimka", provoz) { o, inst ->
                o.trezor.znacka = Trezor.Nalezeno(inst!!)
                o.trezor.hazet = setOf("stavyRady")
            },
            Scenar("potlaceni", { a ->
                pripravProdukci(a) { t ->
                    t.provoz()
                    t.vyreseni(Podklad.CiziZnacka(t.d.dbInfo().instalace, "cizi"), "JINA_INSTALACE")
                }
            }) { o, _ -> o.trezor.znacka = Trezor.Nalezeno("cizi") },
        )
        for (s in scenare) {
            val a = podadresar(adresar, s.nazev)
            val inst = s.priprav(a)
            val o = Otevirac(a)
            s.nastav(o, inst)
            val inv = InvariantKroku7()
            val c = o.prod(haky = inv.haky())
            try {
                inv.over(o.trezor)
            } catch (e: AssertionError) {
                throw AssertionError("scénář ${s.nazev}: ${e.message}", e)
            }
            assertEquals(0, o.neduveryhodnych, "${s.nazev}: otevri nesmí číst odložené DB")
            c.zavri()
        }
    }

    // --- potlačení (kap. 7.3, ŘS 1) ---

    /**
     * Klon DB s auditem vyřešení `CIZI_ZNACKA` na zařízení **bez** značky: podklad nese značku původního
     * zařízení, klon ji nemá → `ZNACKA_CHYBI` (nepotlačeno); na zařízení se stejnou značkou potlačeno.
     */
    @Test
    fun vyreseniCiziZnackyNepotlaciKlonBezZnacky() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { t ->
            t.provoz()
            t.vyreseni(Podklad.CiziZnacka(t.d.dbInfo().instalace, "cizi"), "JINA_INSTALACE")
        }
        val o = Otevirac(adresar)
        val k = o.krok7Prod()
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, k.rozhodnuti!!.duvod)
        assertEquals(0, o.trezor.zapisyZnacky)
        // „původní“ zařízení (značka z podkladu): potlačeno, značka se zapíše
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        val k2 = o.krok7Prod()
        assertNull(k2.rozhodnuti)
        assertEquals(StavZnacky.ZAPSANA, k2.znacka)
        assertEquals(Trezor.Nalezeno(inst), o.trezor.znackaInstalace(PROD))
    }

    /** Restart řady se nepotlačuje nikdy (podklad bez hodnoty vázané na zařízení), ani auditem typu RESTART_RADY. */
    @Test
    fun restartRadySeNepotlacuje() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(trzeb = 2) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 9))
        val r = o.krok7Prod().rozhodnuti!!
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r.duvod)
        for (typ in listOf(TypUdalosti.ROZHODNUTI_ZARIZENI, TypUdalosti.RESTART_RADY, TypUdalosti.KLON_INSTALACE)) {
            zapisUdalost(adresar, 1, typ, "situace=${r.situace};duvod=RESTART_RADY;volba=PUVODNI")
        }
        val r2 = o.krok7Prod().rozhodnuti!!
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r2.duvod)
        assertEquals(r.situace, r2.situace)
    }

    /**
     * Ř. 3 se nepotlačuje ani auditem se **skutečným** podkladem (název odloženého souboru) – existující
     * `PotlaceniTest.novaDbOdlozeneJenZnackou` zapisuje podklad s jiným názvem, takže situaci netrefí.
     */
    @Test
    fun novaDbOdlozeneSeSpravnymPodklademNepotlaci() = sCore { adresar ->
        val n = odlozProdukci(adresar)
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        val inst = c.driver.dbInfo().instalace
        c.zavri()
        val podklad = Podklad.NovaDbOdlozene(inst, listOf(n))
        assertEquals(r.situace, Situace.spocti(podklad), "test musí trefit skutečnou situaci")
        for (typ in listOf(TypUdalosti.ROZHODNUTI_ZARIZENI, TypUdalosti.KLON_INSTALACE, TypUdalosti.RESTART_RADY)) {
            zapisUdalost(adresar, 1, typ, "situace=${r.situace};duvod=NOVA_DB;volba=NOVE_Z;z=1->2")
        }
        val r2 = o.krok7Prod().rozhodnuti!!
        assertEquals(DuvodRozhodnuti.NOVA_DB, r2.duvod)
        assertEquals(0, o.trezor.zapisyZnacky)
    }

    /** Potlačí jen správný typ a přesný prefix `situace=<16 hex>;` (25 znaků). */
    @Test
    fun potlaceniJenSpravnymTypemAPrefixem() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val s = Situace.spocti(Podklad.CiziZnacka(inst, "cizi"))
        // jiný typ události, bez středníku, velká písmena hex, mezera navíc → nepotlačí
        zapisUdalost(adresar, 1, TypUdalosti.TREZOR_ZNACKA_OBNOVENA, "situace=$s;duvod=JINA_INSTALACE;volba=NOVE_Z")
        zapisUdalost(adresar, 1, TypUdalosti.ROZHODNUTI_ZARIZENI, "situace=$s")
        zapisUdalost(adresar, 1, TypUdalosti.ROZHODNUTI_ZARIZENI, "situace=${s.uppercase()};duvod=X")
        zapisUdalost(adresar, 1, TypUdalosti.ROZHODNUTI_ZARIZENI, " situace=$s;duvod=X")
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        val k = o.krok7Prod()
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, k.rozhodnuti!!.duvod)
        assertEquals(0, o.trezor.zapisyZnacky)
        // správný typ i prefix → potlačeno (typ KLON_INSTALACE se situací je také vyřešení)
        zapisUdalost(adresar, 1, TypUdalosti.KLON_INSTALACE, "situace=$s;duvod=JINA_INSTALACE;volba=NOVE_Z")
        val k2 = o.krok7Prod()
        assertNull(k2.rozhodnuti)
        assertEquals(StavZnacky.ZAPSANA, k2.znacka)
    }

    // --- [K2 A] epizody zjištění klonu ---

    /**
     * Zjištění klonu se zapíše jednou za epizodu: po vyřešení (`situace=…`) a novém `ZNACKA_CHYBI` přibude
     * druhé zjištění a nevyřešený klon zase vypne ř. 9 (import certifikátu klon nevypere).
     */
    @Test
    fun zjisteniKlonuJednouZaEpizodu() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod)
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod)
        assertEquals(1, udalostiProdukce(adresar).count { it.startsWith("KLON_INSTALACE|zjisteno;") })
        // vyřešení PUVODNI, ale zápis značky se nepovedl (trezor pořád Chybi) → nová epizoda
        pripravDb(adresar, PROD) { t -> t.vyreseni(Podklad.ZnackaChybi(inst), "ZNACKA_CHYBI", "PUVODNI") }
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod)
        assertEquals(2, udalostiProdukce(adresar).count { it.startsWith("KLON_INSTALACE|zjisteno;") })
        // import certifikátu po novém zjištění klon nevypere
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        val dotazy = o.trezor.dotazyAlias
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod)
        assertEquals(dotazy, o.trezor.dotazyAlias)
        assertEquals(0, o.trezor.zapisyZnacky)
    }

    /** Zjištění klonu bez vyřešení: neplatný „vyřešovací“ záznam (jiný typ nebo bez `situace=`) klon nevyřeší. */
    @Test
    fun klonNevyresiJinyZaznam() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod)
        zapisUdalost(adresar, 1, TypUdalosti.TREZOR_ZNACKA_OBNOVENA, "situace=0000000000000000;duvod=X")
        zapisUdalost(adresar, 1, TypUdalosti.ROZHODNUTI_ZARIZENI, "duvod=ZNACKA_CHYBI;volba=PUVODNI")
        zapisUdalost(adresar, 1, TypUdalosti.KLON_INSTALACE, "zjisteno;duvod=ZNACKA_CHYBI")
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, o.krok7Prod().rozhodnuti!!.duvod, "klon pořád nevyřešený")
        assertEquals(0, o.trezor.zapisyZnacky)
    }

    // --- zkusZapsatZnacku (op N-V1) ---

    /** `zkusZapsatZnacku` odmítne u **každého** důvodu rozhodnutí (trezor 0×) a prodej stojí. */
    @Test
    fun zkusZapsatZnackuOdmitaUVsechDuvodu() = sCore { adresar ->
        val provoz: (String) -> Unit = { a -> pripravProdukci(a) { it.provoz(trzeb = 2) } }
        val pripady = listOf<Triple<DuvodRozhodnuti, (String) -> Unit, (Otevirac) -> Unit>>(
            Triple(DuvodRozhodnuti.NOVA_DB, { }, { it.trezor.znacka = Trezor.Nalezeno("cizi") }),
            Triple(DuvodRozhodnuti.JINA_INSTALACE, provoz, { it.trezor.znacka = Trezor.Nalezeno("cizi") }),
            Triple(DuvodRozhodnuti.ZNACKA_CHYBI, provoz, { }),
            Triple(DuvodRozhodnuti.RESTART_RADY, provoz, {
                it.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true) // ř. 9: značka se zapíše napřed, pak restart
                it.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 50))
            }),
        )
        for ((duvod, priprav, nastav) in pripady) {
            val a = podadresar(adresar, duvod.name)
            priprav(a)
            val o = Otevirac(a)
            nastav(o)
            val c = o.prod()
            val r = c.rozhodnutiZarizeni.value
            assertEquals(duvod, r?.duvod, duvod.name)
            val zapisy = o.trezor.zapisyZnacky
            assertFalse(c.zkusZapsatZnacku(), duvod.name)
            assertEquals(zapisy, o.trezor.zapisyZnacky, "${duvod.name}: trezor se nesmí volat")
            assertSame(r, c.rozhodnutiZarizeni.value)
            assertFailsWith<ZarizeniNeovereneException>(duvod.name) { c.overZarizeniProProdej() }
            c.zavri()
        }
    }

    /** Přeskočená detekce (ř. 2, 11 → `NEZJISTENO`): `zkusZapsatZnacku` nic nezapíše, prodej neblokuje. */
    @Test
    fun zkusZapsatZnackuPriNezjistenem() = sCore { adresar ->
        for ((nazev, nastav) in listOf<Pair<String, (Otevirac) -> Unit>>(
            "r2" to { it.trezor.znacka = Trezor.Nedostupny(-34018) },
            "r11" to { it.trezor.aliasy[ALIAS_PROD] = Trezor.Nedostupny(-25300) },
        )) {
            val a = podadresar(adresar, nazev)
            pripravProdukci(a) { it.provoz() }
            val o = Otevirac(a)
            nastav(o)
            val c = o.prod()
            assertEquals(StavZnacky.NEZJISTENO, c.krok7.znacka, nazev)
            assertFalse(c.zkusZapsatZnacku(), nazev)
            assertEquals(0, o.trezor.zapisyZnacky, nazev)
            c.overZarizeniProProdej()
            assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.ZnackaNezapsana }, nazev)
            c.zavri()
        }
    }

    // --- K5 A: hranice okna 96 h ---

    /** Záznam přesně `teď − 96 h` se do okna počítá, o sekundu starší ne (≥ 4 záznamy téhož detailu). */
    @Test
    fun k5HraniceOkna() = sCore { adresar ->
        val detail = "op=ZNACKA;kod=-34018"
        for ((nazev, nejstarsi, ocekavano) in listOf(
            Triple("presne96h", KONEC_OKNA, true),
            Triple("starsi", KONEC_OKNA + 1, false),
        )) {
            val a = podadresar(adresar, nazev)
            pripravProdukci(a) { it.provoz() }
            val o = Otevirac(a)
            val ted = o.hodiny.cas
            zapisUdalost(a, ted - nejstarsi, TypUdalosti.TREZOR_NEDOSTUPNY, detail)
            zapisUdalost(a, ted - 200_000, TypUdalosti.TREZOR_NEDOSTUPNY, detail)
            zapisUdalost(a, ted - 100_000, TypUdalosti.TREZOR_NEDOSTUPNY, detail)
            o.trezor.znacka = Trezor.Nedostupny(-34018)
            val k = o.krok7Prod() // 4. záznam (poslední je > 24 h starý)
            assertEquals(4, udalostiProdukce(a).count { it == "TREZOR_NEDOSTUPNY|$detail" }, nazev)
            assertEquals(ocekavano, k.dlouhodobe, nazev)
            assertEquals(ocekavano, k.k5Blokuje, nazev)
        }
    }

    /** Budoucí záznamy (hodiny zpět) se do okna počítají; jiný kód (jiný detail) ne. */
    @Test
    fun k5BudouciAJinyKod() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        val ted = o.hodiny.cas
        for (d in listOf(1_000L, 2_000L, 3_000L)) {
            zapisUdalost(adresar, ted + d, TypUdalosti.TREZOR_NEDOSTUPNY, "op=ZNACKA;kod=-1")
        }
        repeat(5) {
            zapisUdalost(adresar, ted - 1_000L * (it + 1), TypUdalosti.TREZOR_NEDOSTUPNY, "op=ALIAS;kod=-34018")
        }
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        val k = o.krok7Prod()
        assertFalse(k.dlouhodobe, "jiný detail se nepočítá")
        o.trezor.znacka = Trezor.Nedostupny(-1)
        val k2 = o.krok7Prod() // poslední stejný detail je v budoucnosti → zapsat → 4 v okně
        assertTrue(k2.dlouhodobe)
        assertTrue(k2.k5Blokuje)
    }

    /** K5 u zápisu značky s prázdnou evidencí (ř. 8): nikdy dlouhodobá blokace, ale první konfigurace stojí. */
    @Test
    fun k5ZapisZnackyPrazdnaEvidence() = sCore { adresar ->
        pripravProdukci(adresar)
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        repeat(5) {
            val k = o.krok7Prod()
            assertEquals(StavZnacky.CEKA_BLOKUJE, k.znacka)
            assertFalse(k.znackaDlouhodobe)
            assertFalse(k.k5Blokuje)
            o.hodiny.posun(86_400)
        }
        assertEquals(5, udalostiProdukce(adresar).count { it == "TREZOR_NEDOSTUPNY|op=ZAPIS;kod=0" })
    }

    // --- restart řady (kap. 6) ---

    /** Hranice roku v SEČ: 31. 12. 23:59:59 SEČ je ještě aktuální rok (restart), 00:00:00 už předchozí (nehlásí se). */
    @Test
    fun restartNaHraniciRokuSec() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(trzeb = 5) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 10))
        o.hodiny.cas = SILVESTR_2027_SEC_235959
        val r = o.krok7Prod().rozhodnuti
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r?.duvod)
        assertEquals(2027, r!!.rok)
        assertEquals(listOf(RozdilRady(2027, 1, 5, 10)), r.rozdily)
        o.hodiny.cas = SILVESTR_2027_SEC_235959 + 1
        assertNull(o.krok7Prod().rozhodnuti, "2027 je po půlnoci SEČ předchozí rok")
        // v novém roce: položka 2028 bez řady v DB → (vDb ?: 0) < posledni
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 10), StavRady(2028, 1, 3))
        val r2 = o.krok7Prod().rozhodnuti!!
        assertEquals(2028, r2.rok)
        assertEquals(listOf(RozdilRady(2028, 1, null, 3)), r2.rozdily)
    }

    /** Budoucí rok potvrzený řadou v DB (libovolné Z) i dvěma Z v trezoru; osamělý ne. */
    @Test
    fun restartPotvrzenyBudouciRok() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { t ->
            t.provoz(trzeb = 1)
            t.cislo(rok = 2028, z = 2) // řada 2028 v DB (Z 2) potvrzuje rok 2028
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2028, 1, 4))
        assertEquals(listOf(RozdilRady(2028, 1, null, 4)), o.krok7Prod().rozhodnuti!!.rozdily)
        // osamělý rok 2099 neblokuje; potvrzený dvěma Z ano
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2099, 1, 1))
        assertNull(o.krok7Prod().rozhodnuti)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2099, 1, 1), StavRady(2099, 7, 1))
        assertEquals(listOf(RozdilRady(2099, 1, null, 1)), o.krok7Prod().rozhodnuti!!.rozdily)
        // předchozí rok se nehlásí ani s obrovským rozdílem
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2026, 1, 9_999_999))
        assertNull(o.krok7Prod().rozhodnuti)
    }

    /** Restart z úplného běhu se z registru nepřepočítá (stavy 0× navíc), instance zůstane. */
    @Test
    fun restartZRegistruStabilni() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(trzeb = 2) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 9))
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r.duvod)
        val cteni = o.trezor.cteniStavu
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 99))
        assertSame(c, o.prod())
        assertEquals(cteni, o.trezor.cteniStavu)
        assertSame(r, c.rozhodnutiZarizeni.value)
    }

    // --- opakování z registru (kap. 8, 0.5) ---

    /** Ř. 11 → z registru s dostupným aliasem → ř. 9: značka zapsaná s auditem ALIAS, běh úplný. */
    @Test
    fun radek11ZRegistruNaRadek9() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nedostupny(-25300)
        val c = o.prod()
        assertFalse(c.krok7.uplny)
        assertTrue(UpozorneniPriOtevreni.TrezorNedostupny(-25300) in c.upozorneni.value)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        assertSame(c, o.prod())
        assertTrue(c.krok7.uplny)
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(Trezor.Nalezeno(inst), o.trezor.znackaInstalace(PROD))
        assertTrue(c.udalosti().contains("TREZOR_ZNACKA_OBNOVENA|duvod=ALIAS"))
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.TrezorNedostupny })
    }

    /** Před prvním odemčením (iOS −25308) se krok 7 z registru neopakuje: stav, audit ani upozornění se nemění. */
    @Test
    fun registrPredOdemcenimNeopakuje() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nedostupny(-34018)
        val c = o.prod()
        val k = c.krok7
        val udalosti = c.udalosti()
        o.trezor.znacka = Trezor.Nedostupny(-25308)
        o.hodiny.posun(2 * 86_400) // i po uplynutí rate-limitu
        assertSame(c, assertIs<OtevreniVysledek.Ok>(o.otevri(PROD)).core)
        assertSame(k, c.krok7)
        assertEquals(udalosti, c.udalosti())
    }

    // --- oddělení prostředí ---

    /** Odložená DB playgroundu PRODUKCI neovlivní: žádné `NOVA_DB`, volba Z ji nečte. */
    @Test
    fun odlozenaPlaygrounduNeovlivniProdukci() = sCore { adresar ->
        platforma.zapis(cesta(adresar, SouborDb(EetEnvironment.PLAYGROUND).odlozeny(5, 1).nazev), ByteArray(4096) { 3 })
        val o = Otevirac(adresar)
        val k = o.krok7Prod()
        assertNull(k.rozhodnuti, "PG odložená DB není ř. 3 pro PRODUKCI")
        assertEquals(1, o.trezor.zapisyZnacky) // ř. 7
        // PRODUKCE s vlastní odloženou DB: volba čte jen ji
        val a2 = podadresar(adresar, "b")
        platforma.zapis(cesta(a2, SouborDb(EetEnvironment.PLAYGROUND).odlozeny(5, 1).nazev), ByteArray(4096) { 3 })
        odlozProdukci(a2)
        val o2 = Otevirac(a2)
        val c2 = o2.prod()
        val v = c2.nactiVolbuZ(c2.rozhodnutiZarizeni.value!!)
        assertEquals(1, o2.neduveryhodnych)
        assertIs<cz.ok3nko.pokladna.core.VolbaZVysledek.Volba>(v)
        assertTrue(
            v.neuplnost.filterIsInstance<cz.ok3nko.pokladna.core.Neuplnost.OdlozenaNecitelna>().all {
                it.nazev.startsWith("pokladna-produkce.db.poskozena-")
            },
        )
    }

    /**
     * PG (kap. 9): nezapsaná značka nic neblokuje, `zkusZapsatZnacku` i registr ji doplní; do DB se nezapíše nic,
     * stavy řady ani alias se nečtou, ani u nakonfigurované DB s tržbami a cizí značkou.
     */
    @Test
    fun playgroundZnackaZRegistruBezZapisuDoDb() = sCore { adresar ->
        val pg = EetEnvironment.PLAYGROUND
        pripravDb(adresar, pg) { it.provoz(z = 0, certifikat = false) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        o.trezor.zapisUspeje = false
        val c = o.ok()
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(StavZnacky.CEKA_NEBLOKUJE, c.krok7.znacka)
        c.overZarizeniProProdej()
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.ZnackaNezapsana && it.blokuje })
        assertFalse(c.zkusZapsatZnacku())
        o.trezor.zapisUspeje = true
        assertSame(c, o.ok()) // registr: nový pokus
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(Trezor.Nalezeno(c.driver.dbInfo().instalace), o.trezor.znackaInstalace(pg))
        assertTrue(c.zkusZapsatZnacku())
        assertEquals(emptyList(), c.udalosti())
        assertEquals(0, o.trezor.cteniStavu)
        assertEquals(0, o.trezor.dotazyAlias)
        assertTrue(o.trezor.zapisy.all { it.first == pg }, "PG nezapisuje značku PRODUKCE")
    }

    /** Situace `NOVA_DB` se po `nactiVolbuZ` nezmění (Android založí `T-wal`/`T-shm` – týž záznam výpisu). */
    @Test
    fun situaceStabilniPoVolbe() = sCore { adresar ->
        val zdroj = podadresar(adresar, "zdroj")
        pripravDb(zdroj, PROD) { it.provoz(z = 4) }
        val n = prodSoubor.odlozeny(1_700_000_000, 1)
        platforma.zapis(cesta(adresar, n.nazev), platforma.cti(cesta(zdroj, prodSoubor.nazev)))
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertIs<cz.ok3nko.pokladna.core.VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        c.zavri()
        val r2 = o.krok7Prod().rozhodnuti!!
        assertEquals(DuvodRozhodnuti.NOVA_DB, r2.duvod)
        assertEquals(r.situace, r2.situace)
    }

    /** Výjimka trezoru u stavů řady (krok 7) → `Nedostupny(KOD_VYJIMKA_TREZORU)`, audit STAVY, neúplný běh. */
    @Test
    fun vyjimkaStavuRady() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz() }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.hazet = setOf("stavyRady")
        val c = o.prod()
        assertNull(c.rozhodnutiZarizeni.value)
        assertFalse(c.krok7.uplny)
        assertNotNull(c.krok7.trezorNedostupny)
        assertTrue(c.udalosti().any { it.startsWith("TREZOR_NEDOSTUPNY|op=STAVY;kod=") })
        assertTrue(c.udalosti().none { "/tajna/cesta" in it })
    }

    private companion object {
        /** 96 h (okno K5). */
        const val KONEC_OKNA = 96L * 3_600

        /** 31. 12. 2027 23:59:59 SEČ = 22:59:59 UTC. */
        const val SILVESTR_2027_SEC_235959 = 1_830_293_999L
    }
}
