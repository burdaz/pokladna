package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.udalosti
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `overCas()` (docs/36 REQ 1, 9, 13): kontrola hodin bez prodeje – stejný verdikt a token jako prodej, bez čísla,
 * tržby a auditu; token jde do `potvrdCasTelefonu` (bez PINu v core).
 */
@OptIn(JenProTesty::class)
class OverCasTest {
    private fun ProdejVysledek<*>.neverohodny(d: DuvodNeverohodnehoCasu): ProdejVysledek.NeverohodnyCas {
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(this, "$this")
        assertEquals(d, n.duvod)
        return n
    }

    private suspend fun PokladnaCore.prodej2(): ProdejVysledek<NovaTrzba> = prodej.prodejHotove(listOf(pol()), h(4_500))

    private fun PokladnaCore.pocetCisel() = driver.dotazLong("SELECT count(*) FROM cislo_dokladu")
    private fun PokladnaCore.pocetTrzeb() = driver.dotazLong("SELECT count(*) FROM trzba")

    /** Scénář z Motoroly: tržba v čase T, hodiny vráceny o 10 min → pravidlo 3 s tokenem, potvrzení, prodej projde. */
    @Test
    fun motorolaPravidlo3() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni()
        val t = o.hodiny.cas
        c.prodej2().ok()
        o.hodiny.cas = t - 600
        val udalostiPred = c.udalosti()
        val cislaPred = c.pocetCisel()
        val trzbyPred = c.pocetTrzeb()
        val n = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        val token = assertNotNull(n.potvrzeni)
        // REQ 9: hodnoty pro text karty
        assertEquals(t, n.casPoslednihoZaznamu)
        assertEquals(t - 600, n.aktualniCas)
        assertEquals(t - 300, n.mez)
        assertNull(n.casFs)
        assertNull(n.rok)
        assertEquals(2027, n.aktualniRok)
        // bez vedlejších efektů v DB: žádné číslo, tržba ani audit
        assertEquals(udalostiPred, c.udalosti())
        assertEquals(cislaPred, c.pocetCisel())
        assertEquals(trzbyPred, c.pocetTrzeb())
        // stejné hodnoty jako při pokusu o prodej (a ten audit zapíše)
        val zProdeje = c.prodej2().neverohodny(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        assertEquals(n.mez, zProdeje.mez)
        assertEquals(n.aktualniCas, zProdeje.aktualniCas)
        assertEquals(n.casPoslednihoZaznamu, zProdeje.casPoslednihoZaznamu)
        assertEquals(1, c.udalosti().size - udalostiPred.size)
        // potvrzení tokenem z overCas (bez PINu), pak prodej projde a audit potvrzení je podle kap. 4.5
        o.hodiny.posun(5)
        c.prodej.potvrdCasTelefonu(token).ok()
        assertTrue(c.udalosti().any { it.startsWith("NEVEROHODNY_CAS|potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;") })
        c.prodej.overCas().ok()
        c.prodej2().ok()
    }

    @Test
    fun verohodnyCasJeOkABezZapisu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni()
        c.prodej2().ok()
        val udalostiPred = c.udalosti()
        val cislaPred = c.pocetCisel()
        c.prodej.overCas().ok()
        assertEquals(udalostiPred, c.udalosti())
        assertEquals(cislaPred, c.pocetCisel())
    }

    /** Nepotvrditelné pravidlo (1/2: čas před verzí kódu) – token nevznikne. */
    @Test
    fun nepotvrditelnePravidloBezTokenu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni()
        o.hodiny.cas = EetFormat.parseDateTime("2026-11-01T10:00:00+01:00")!!
        val n = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE)
        assertNull(n.potvrzeni)
        assertEquals(n.aktualniCas, o.hodiny.cas)
        assertEquals(0, c.udalosti().count { it.contains("potvrzeno;") })
    }

    /** Pravidlo 4 (čas FS z trezoru) – nepotvrditelné, hodnota času FS v odpovědi. */
    @Test
    fun pravidlo4BezTokenuSCasemFs() = sCore { a ->
        val o = Otevirac(a)
        val fs = o.hodiny.cas + 3_600
        o.trezor.casyFs[EetEnvironment.PRODUKCE] = fs
        val c = o.prodejni(EetEnvironment.PRODUKCE, casFs = false)
        val n = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.PRED_CASEM_FS)
        assertNull(n.potvrzeni)
        assertEquals(fs, n.casFs)
    }

    /** Neplatné tokeny: stáří, jiný důvod, jiné prostředí a testovací token z továrny. */
    @Test
    fun neplatneTokeny() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni()
        val t = o.hodiny.cas
        c.prodej2().ok()
        o.hodiny.cas = t - 86_400
        val token = assertNotNull(
            c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM).potvrzeni,
        )
        // jiné prostředí
        c.prodej.potvrdCasTelefonu(TokenPotvrzeni(o.hodiny.cas, token.duvod, EetEnvironment.PRODUKCE))
            .neverohodny(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        // jiný důvod
        c.prodej.potvrdCasTelefonu(TokenPotvrzeni(o.hodiny.cas, DuvodNeverohodnehoCasu.OVERIT_DATUM, c.prostredi))
            .neverohodny(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        // testovací token z továrny se shodnými hodnotami
        val tov = TestovaciTovarny.tokenPotvrzeni(
            DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
            c.prostredi,
            o.hodiny.cas,
        )
        c.prodej.potvrdCasTelefonu(tov).neverohodny(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        assertEquals(0, c.udalosti().count { it.contains("potvrzeno;") })
        // zastaralý (> 600 s)
        o.hodiny.posun(601)
        val novy = c.prodej.potvrdCasTelefonu(token).neverohodny(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        assertNotNull(novy.potvrzeni)
        assertEquals(0, c.udalosti().count { it.contains("potvrzeno;") })
        // čerstvý token z nového overCas platí
        val cerstvy = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        c.prodej.potvrdCasTelefonu(assertNotNull(cerstvy.potvrzeni)).ok()
        assertEquals(1, c.udalosti().count { it.contains("potvrzeno;") })
    }

    /** Pravidlo 2a: token z overCas (bez zápisu blokace), potvrzení bez PINu v core, pak prodej projde. */
    @Test
    fun pravidlo2a() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val ted = o.hodiny.cas
        val n = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(ted - 900, n.ocekavanyCas)
        assertEquals(ted - 900, n.mez)
        // overCas nezapisuje ani blokaci 2a (to dělá až pokus o prodej)
        assertEquals(emptyList(), c.auditTypu("NEVEROHODNY_CAS"))
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        assertTrue(c.auditTypu("NEVEROHODNY_CAS").single().startsWith("potvrzeno;duvod=ODCHYLKA_OD_FS;"))
        c.prodej.overCas().ok()
        c.prodej2().ok()
    }

    /** Odchylka 2a se po potvrzení změní o víc než 120 s → starý token neplatí. */
    @Test
    fun pravidlo2aZmenenaOdchylka() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        val token = assertNotNull(c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS).potvrzeni)
        o.hodiny.skok(121)
        val n = c.prodej.potvrdCasTelefonu(token).neverohodny(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertNotNull(n.potvrzeni)
        assertEquals(0, c.auditTypu("NEVEROHODNY_CAS").count { it.startsWith("potvrzeno;") })
    }

    /** REQ 9 u 2a: hodnoty kryté pravidlo 3 přes skutečný `overCas` (tržba v budoucnu, hodiny zpět, kotva napřed). */
    @Test
    fun pravidlo2aSKrytymPravidlem3() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        val t = o.hodiny.cas
        c.prodej2().ok()
        o.hodiny.cas = t - 3_600
        o.mereni(c, napredS = 900)
        val n = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(setOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM), n.kryje)
        assertEquals(t, n.casPoslednihoZaznamu)
        assertNull(n.rok)
    }

    /** Typované hodnoty u 2a z továrny: kryté pravidlo 3 i 5. */
    @Test
    fun tovarna2aSKryjeAHodnotami() {
        val n = TestovaciTovarny.neverohodnyCas(
            DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS,
            aktualniCas = 2_000,
            casPoslednihoZaznamu = 5_000,
            rok = 2028,
            ocekavanyCas = 1_100,
            kryje = setOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM),
        )
        assertEquals(5_000L, n.casPoslednihoZaznamu)
        assertEquals(2028, n.rok)
        assertNull(n.casFs)
    }

    /** `Nenakonfigurovano` před hodinami: bez pokladny žádný token (ani `OVERIT_DATUM`). */
    @Test
    fun bezPokladnyNenakonfigurovano() = sCore { a ->
        val c = Otevirac(a).ok()
        assertEquals(ProdejVysledek.Nenakonfigurovano, c.prodej.overCas())
    }

    /** PRODUKCE: neověřené zařízení → `ZarizeniNeovereno`, nic se nezapíše. */
    @Test
    fun produkceZarizeniNeovereno() = sCore { a ->
        val o = Otevirac(a)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        val pred = c.udalosti()
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ZNACKA_NEZAPSANA),
            c.prodej.overCas(),
        )
        assertEquals(pred, c.udalosti())
    }

    @Test
    fun jenOvereni() = sCore { a ->
        val c = Otevirac(a).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ProdejVysledek.JenOvereni, c.prodej.overCas())
    }

    @Test
    fun zavrenaDbJeNedostupna() = sCore { a ->
        val c = Otevirac(a).prodejni()
        c.zavri()
        assertIs<ProdejVysledek.DbNedostupna>(c.prodej.overCas())
    }

    @Test
    fun rokMimoRozsah() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni()
        o.hodiny.cas = 1_700_000_000 // 2023
        val n = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH)
        assertNull(n.potvrzeni)
        assertEquals(2023, n.rok)
        assertEquals(2023, n.aktualniRok)
    }

    @Test
    fun rokPredPotvrzenym() = sCore { a ->
        val o = Otevirac(a)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2028, 2, 3), StavRady(2028, 3, 1))
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val n = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)
        assertNull(n.potvrzeni)
        assertEquals(2028, n.rok)
    }

    /** `Ok` z `overCas` je jen „hodiny věrohodné“: prodej pak ještě vrátí `RestartRady` (krok (b)). */
    @Test
    fun okNeznamenaProdejProjde() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 5))
        c.prodej.overCas().ok()
        assertEquals(ProdejVysledek.RestartRady, c.prodej2())
    }

    /** 2a: `overCas` nespotřebuje rate-limit blokace – následný prodej ji zapíše. */
    @Test
    fun overCasNespotrebujeRateLimit2a() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 900)
        c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(0, c.auditTypu("NEVEROHODNY_CAS").size)
        c.prodej2().neverohodny(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        assertEquals(1, c.auditTypu("NEVEROHODNY_CAS").count { it.startsWith("duvod=ODCHYLKA_OD_FS;") })
    }

    /** PRODUKCE: nová DB bez času FS → `OVERIT_DATUM` přes `overCas`, potvrzení, prodej projde. */
    @Test
    fun overitDatumPresOverCas() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni(EetEnvironment.PRODUKCE, casFs = false)
        val n = c.prodej.overCas().neverohodny(DuvodNeverohodnehoCasu.OVERIT_DATUM)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        c.prodej.overCas().ok()
        c.prodej2().ok()
    }

    /** O-C8: `overCas` vrátí `Ok` bez auditu `zdroj=FS`; ten zapíše až prodej. */
    @Test
    fun automatickePotvrzeniZapiseAzProdej() = sCore { a ->
        val o = Otevirac(a)
        val c = o.core()
        o.mereni(c, napredS = 3_600)
        val n = c.prodej2().neverohodny(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS)
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        c.prodej2().ok() // tržba s časem o hodinu napřed
        o.hodiny.skok(-3_600) // obsluha hodiny opravila
        c.hlidaniCasu.prepocitej()
        val pred = c.udalosti()
        c.prodej.overCas().ok()
        assertEquals(pred, c.udalosti())
        c.prodej2().ok()
        assertTrue(c.auditTypu("NEVEROHODNY_CAS").last().contains(";zdroj=FS;"))
    }

    /** Souběh `overCas` a prodeje: nic navíc (jedna tržba, žádný audit, souvislá řada). */
    @Test
    fun soubehSProdejem() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni()
        val pred = c.udalosti()
        val vysledky = (1..10).map { i ->
            async(Dispatchers.Default) { if (i % 2 == 0) c.prodej.overCas() else c.prodej2() }
        }
        val v = realne { vysledky.awaitAll() }
        assertTrue(v.all { it is ProdejVysledek.Ok<*> }, "$v")
        assertEquals(5L, c.pocetTrzeb())
        assertEquals(5L, c.pocetCisel())
        assertEquals(pred, c.udalosti())
    }

    /** `rozhodnutiZarizeni` z továrny `core` odmítne jako neaktuální (`potvrdPuvodniTelefon`, `nactiVolbuZ`). */
    @Test
    fun tovarnaRozhodnutiNeniAktualni() = sCore { a ->
        val c = Otevirac(a).prodejni()
        val r = TestovaciTovarny.rozhodnutiZarizeni(DuvodRozhodnuti.ZNACKA_CHYBI, puvodniTelefonPovolen = true)
        assertEquals(PotvrzeniZarizeni.Neaktualni, c.potvrdPuvodniTelefon(r))
        assertEquals(VolbaZVysledek.Neaktualni, c.nactiVolbuZ(r))
    }

    @Test
    fun tovarnaStavFronty() {
        assertTrue(TestovaciTovarny.stavFronty().prepocteno)
        assertEquals(3, TestovaciTovarny.stavFronty { it.copy(cekajici = 3) }.cekajici)
    }

    /** REQ 13: továrna vrací použitelné veřejné modely; testovací token nese jen zvolené hodnoty. */
    @Test
    fun tovarny() {
        val n = TestovaciTovarny.neverohodnyCas(
            DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM,
            rok = 2028,
            aktualniCas = 1_800_000_000,
        )
        assertEquals(2028, n.rok)
        assertNotNull(n.potvrzeni)
        assertNull(TestovaciTovarny.neverohodnyCas(potvrditLze = false).potvrzeni)
        assertEquals("TokenPotvrzeni(PRED_POSLEDNIM_ZAZNAMEM)", TestovaciTovarny.tokenPotvrzeni().toString())
        val t = TestovaciTovarny.novaTrzba(id = 7, poradCis = "2710000007")
        assertEquals(7L, t.id.hodnota)
        assertEquals(10_000L, TestovaciTovarny.rezervaceQr().castkaQr.hodnota)
    }
}
