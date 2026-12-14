package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Kontrola hodin v DB (docs/25 kap. 4; test `KontrolaHodinDbTest`): audit, potvrzení času s tokenem a snímkem. */
class KontrolaHodinDbTest {

    private fun neverohodny(v: ProdejVysledek<*>, duvod: DuvodNeverohodnehoCasu): ProdejVysledek.NeverohodnyCas {
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(v, "$v")
        assertEquals(duvod, n.duvod)
        return n
    }

    /** Audit `NEVEROHODNY_CAS` je commitnutý (odmítnutí bez výjimky), nejvýš 1× za 10 min pro důvod. */
    @Test
    fun auditCommitnutyARateLimit() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val t = o.hodiny.cas
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.cas = t - 3_600
        neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        neverohodny(c.prodej.rezervujQr(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        val audit = c.udalosti().filter { it.startsWith("NEVEROHODNY_CAS|") }
        assertEquals(listOf("NEVEROHODNY_CAS|duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=${t - 3_600};mez=${t - 300}"), audit)
        o.hodiny.posun(601)
        neverohodny(
            c.prodej.storno(cz.ok3nko.pokladna.core.model.TrzbaId(1), h(1), ZpusobVraceni.HOTOVE),
            DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
        )
        assertEquals(2, c.udalosti().count { it.startsWith("NEVEROHODNY_CAS|") })
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"), "odmítnutí nic dalšího nezapsalo")
    }

    /**
     * P2 A, bezpecak V1: potvrzení s tokenem → prodej projde; vyloučí jen záznamy před potvrzením. Prodej po
     * potvrzení v T a hodiny na T − 1 h → znovu `PRED_POSLEDNIM_ZAZNAMEM`.
     */
    @Test
    fun potvrzeniCasuSnimek() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val t0 = o.hodiny.cas
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.cas = t0 - 86_400 // hodiny o den zpět
        val token = assertNotNull(
            neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
                .potvrzeni,
        )
        o.hodiny.posun(30)
        c.prodej.potvrdCasTelefonu(token).ok()
        val potvrzeni = c.udalosti().single { it.startsWith("NEVEROHODNY_CAS|potvrzeno;") }
        assertTrue(
            Regex(
                "^NEVEROHODNY_CAS\\|potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=\\d+;idT=1;idC=1$",
            ).matches(potvrzeni),
        )
        val t = o.hodiny.cas
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        // nový záznam po snímku se počítá vždy: hodiny o hodinu zpět → znovu odmítnuto
        o.hodiny.cas = t - 3_600
        neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        overInvariantRady(c.driver)
    }

    /** Token jiného důvodu nebo starší než 10 min → nic se nezapíše, nový verdikt s novým tokenem. */
    @Test
    fun neplatnyToken() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val t0 = o.hodiny.cas
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.cas = t0 - 86_400
        val token = neverohodny(
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
            DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
        )
            .potvrzeni!!
        o.hodiny.posun(601)
        val novy = neverohodny(c.prodej.potvrdCasTelefonu(token), DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)
        assertNotNull(novy.potvrzeni)
        assertTrue(c.udalosti().none { it.contains("potvrzeno;") })
        // jiný důvod: hodiny před minimálním časem kódu (nelze potvrdit)
        o.hodiny.cas = EetFormat.parseDateTime("2026-11-01T10:00:00+01:00")!!
        val jiny = neverohodny(c.prodej.potvrdCasTelefonu(novy.potvrzeni!!), DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE)
        assertNull(jiny.potvrzeni)
        assertTrue(c.udalosti().none { it.contains("potvrzeno;") })
        // čas je zase v pořádku → potvrzení nic nezapíše a vrátí Ok
        o.hodiny.cas = t0 + 10
        c.prodej.potvrdCasTelefonu(novy.potvrzeni!!).ok()
        assertTrue(c.udalosti().none { it.contains("potvrzeno;") })
    }

    /** P1 A pravidlo 6: nová produkční DB bez času FS → jednorázové potvrzení data. */
    @Test
    fun overitDatumUNoveProdukcniDb() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE, casFs = false)
        val n = neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.OVERIT_DATUM)
        c.prodej.potvrdCasTelefonu(n.potvrzeni!!).ok()
        assertTrue(c.udalosti().any { it.startsWith("NEVEROHODNY_CAS|potvrzeno;duvod=OVERIT_DATUM;") })
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        // čas FS v trezoru stačí bez potvrzení
        val o2 = Otevirac(cesta(adresar, "fs").also { platforma.mkdir(it) })
        o2.prodejni(EetEnvironment.PRODUKCE, casFs = true).prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
    }

    /** Pravidlo 4 s časem FS z trezoru (nelze potvrdit). */
    @Test
    fun predCasemFs() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.casyFs[PROD] = o.hodiny.cas + 3_600
        val c = o.prodejni(EetEnvironment.PRODUKCE, casFs = false)
        assertNull(
            neverohodny(c.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.PRED_CASEM_FS).potvrzeni,
        )
    }

    /** Rok před potvrzeným rokem z trezoru (≥ 2 Z) a z `rokOdl` v auditu volby (i po restartu) – nelze potvrdit. */
    @Test
    fun rokPredPotvrzenym() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2028, 2, 3), StavRady(2028, 3, 1))
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        assertNull(
            neverohodny(
                c.prodej.prodejHotove(listOf(pol()), h(4_500)),
                DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM,
            ).potvrzeni,
        )
        // rokOdl z auditu volby (oponent 20) v PLAYGROUNDU
        val a = cesta(adresar, "pg").also { platforma.mkdir(it) }
        val o2 = Otevirac(a)
        val c2 = o2.prodejni { t -> t.auditZ("zmena;z=0->0;rokOdl=2028", kdy = t.cas - 10) }
        neverohodny(c2.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)
        // po restartu procesu ho drží audit volby
        c2.zavri()
        val c3 = o2.ok()
        neverohodny(c3.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)
        // rok odložených z poslední volby Z v běhu (paměť)
        val a3 = cesta(adresar, "pg3").also { platforma.mkdir(it) }
        val c4 = Otevirac(a3).prodejni()
        c4.rokyOdlozenych = 2028
        neverohodny(c4.prodej.prodejHotove(listOf(pol()), h(4_500)), DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)
        assertEquals(1, c4.udalosti().count { it.startsWith(TypUdalosti.NEVEROHODNY_CAS.kod) })
    }

    /**
     * `zvolZ` s rokem pod rokem odložených DB (kap. 4.3): čitelná odložená DB s řadou 2028, hodiny v 2027 →
     * `NeverohodnyCas(ROK_PRED_POTVRZENYM)` (nepotvrditelné), nic se nezapíše.
     */
    @Test
    fun zvolZSRokemPodOdlozenymi() = sCore { adresar ->
        pripravProdukci(adresar) { it.pokladna(1) }
        odlozCitelnou(adresar, 1_700_000_000) { t ->
            t.pokladna(5)
            t.trzba(porad = t.cislo(rok = 2028, z = 5))
        }
        val o = Otevirac(adresar)
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        val v = c.volba(r)
        assertTrue(v.uplne, "${v.neuplnost}")
        assertEquals(2028, v.token?.rokOdl)
        val pred = c.udalosti()
        assertEquals(
            ZmenaZVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM),
            c.zvolZ(v, 2, ID_POKL, OdpovediVolby(null, false)),
        )
        assertEquals(1L, c.zDb())
        assertEquals(pred, c.udalosti())
    }

    /** R22: `JEN_OVERENI` → vše `JenOvereni`, kontrola hodin se nespouští. */
    @Test
    fun jenOvereni() = sCore { adresar ->
        val c = Otevirac(adresar).ok(rezim = RezimDb.JEN_OVERENI)
        val p = c.prodej
        assertEquals(ProdejVysledek.JenOvereni, p.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(ProdejVysledek.JenOvereni, p.rezervujQr(listOf(pol()), h(4_500)))
        assertEquals(ProdejVysledek.JenOvereni, p.zaplacenoQr("2700000001", h(4_500), h(0)))
        assertEquals(ProdejVysledek.JenOvereni, p.zrusQr("2700000001"))
        assertEquals(
            ProdejVysledek.JenOvereni,
            p.storno(cz.ok3nko.pokladna.core.model.TrzbaId(1), h(1), ZpusobVraceni.HOTOVE),
        )
        assertTrue(c.udalosti().isEmpty())
    }
}
