package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.fronta.PolitikaProstredi
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Požadavky z UI U10 (docs/36 REQ U10-1 až U10-4): brána B-2 v prodeji, stráž `zrusQr`, značka, továrna volby Z. */
@OptIn(JenProTesty::class)
class PozadavkyU10Test {

    private fun PokladnaCore.polozekRezervace(): Long? = driver.dotazLong("SELECT count(*) FROM rezervace_polozka")

    /** REQ U10-1: v PRODUKCI se zavřenou bránou B-2 každá cesta tržby skončí `ProstrediNepovoleno`, nic se nezapíše. */
    @Test
    fun branaB2ZastaviProdejVProdukci() = sCore { adresar ->
        assertNotNull(PolitikaProstredi.vyhodnot(EetEnvironment.PRODUKCE, RezimDb.PLNY), "fáze 5: test upravit")
        val o = Otevirac(adresar)
        o.branaProdejeOtevrena = false
        var porad = ""
        var trzba = 0L
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(10_000, 10_000, polozek = 2, rok = STARSI)
            trzba = t.trzba()
        }
        val pred = c.udalosti()
        val cislaPred = c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu")
        val trzebPred = c.driver.dotazLong("SELECT count(*) FROM trzba")
        val polozekPred = c.polozekRezervace()
        val ocekavano = ProdejVysledek.ProstrediNepovoleno
        assertEquals(ocekavano, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(ocekavano, c.prodej.rezervujQr(listOf(pol()), h(4_500)))
        assertEquals(ocekavano, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals(ocekavano, c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)))
        assertEquals(ocekavano, c.prodej.storno(TrzbaId(trzba), h(1_000), ZpusobVraceni.HOTOVE))
        assertEquals(pred, c.udalosti(), "bez auditu")
        assertEquals(cislaPred, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"), "číslo se nespotřebuje")
        assertEquals(trzebPred, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        assertEquals(polozekPred, c.polozekRezervace(), "položky rezervace beze změny")
        assertEquals("REZERVOVANO", c.driver.dotazString("SELECT stav FROM cislo_dokladu WHERE porad_cis = '$porad'"))
        // zrušení nic neeviduje: projde i při zavřené bráně
        c.prodej.zrusQr(porad).ok()
        assertEquals("PROPADLO/NEDOKONCENO", c.stavCisla(porad))
    }

    /** Pojistka: produkční výchozí háky nemají bránu otevřenou. */
    @Test
    fun vychoziHakyMajiBranuZavrenou() {
        assertFalse(HakyOtevreni().prodejBezBranyB2)
    }

    /** Pojistka: veřejné `PokladnaCore.otevri(p)` bez háků v PRODUKCI prodej odmítne. */
    @Test
    fun verejneOtevriVProdukciOdmitneProdej() = sCore { adresar ->
        val o = Otevirac(adresar)
        val inst = pripravProdukci(adresar) { it.pokladna(1) }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.casyFs[EetEnvironment.PRODUKCE] = o.hodiny.cas - 60
        val p = OtevreniParametry(
            prostredi = EetEnvironment.PRODUKCE,
            rezim = RezimDb.PLNY,
            uloziste = o.uloziste(),
            trezor = o.trezor,
            hodiny = o.hodiny,
            zalozeni = Zalozeni.ZALOZIT,
            eet = o.eet,
        )
        val c = assertIs<OtevreniVysledek.Ok>(PokladnaCore.otevri(p)).core
        assertEquals(ProdejVysledek.ProstrediNepovoleno, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
        c.zavri()
    }

    /** PLAYGROUND se nemění: brána B-2 se ho netýká ani při zavřené bráně. */
    @Test
    fun playgroundBezZmeny() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.branaProdejeOtevrena = false
        val c = o.prodejni()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
    }

    /**
     * Q7 při zavřené bráně: `RESTART_RADY` z otevření → `zaplacenoQr` zapíše jen stisk (`RestartRady`), bez čísla a
     * tržby; po `zvolZ` `zaevidujPropadlouQr` vrátí `ProstrediNepovoleno`, `odmitniPropadlouQr` projde.
     */
    @Test
    fun stiskPriRestartuPrisZavrenaBrana() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.branaProdejeOtevrena = false
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            porad = t.rezervace(polozek = 2)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 5))
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        val cislaPred = c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu")
        val trzebPred = c.driver.dotazLong("SELECT count(*) FROM trzba")
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        assertEquals(cislaPred, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
        assertEquals(trzebPred, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(ProdejVysledek.ProstrediNepovoleno, c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)))
        c.prodej.odmitniPropadlouQr(porad).ok()
    }

    /** REQ U10-2: stisk Zaplaceno před restartem řady → `zrusQr` rezervaci nezruší. */
    @Test
    fun zrusQrNezrusiZaplacenouPredRestartem() = sCore { adresar ->
        val o = Otevirac(adresar)
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(10_000, 10_000, polozek = 2, rok = STARSI)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        o.hodiny.posun(600)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        assertEquals("QR_PO_RESTARTU|zaplaceno;porad=$porad", c.udalosti().last())
        val pred = c.udalosti()
        assertEquals(ProdejVysledek.ZaplacenoPredRestartem, c.prodej.zrusQr(porad))
        assertEquals(ProdejVysledek.ZaplacenoPredRestartem, c.prodej.zrusQr(porad), "opakovaně totéž")
        assertEquals(pred, c.udalosti(), "nic se nezapsalo")
        assertEquals("REZERVOVANO", c.stavCisla(porad))
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka WHERE porad_cis = '$porad'"))
    }

    /**
     * REQ U10-2: rezervace `REZERVOVANO` se stiskem, ale restart netrvá: `zrusQr` ji také nezruší; `zaplacenoQr`
     * ji dokončí jako běžnou tržbu (cesta pro UI).
     */
    @Test
    fun stiskBezTrvajicihoRestartu() = sCore { adresar ->
        val o = Otevirac(adresar)
        var porad = ""
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            porad = t.rezervace(10_000, 10_000, polozek = 1)
            val detail = "zaplaceno;porad=$porad"
            t.sql("INSERT INTO udalost (cas, typ, detail) VALUES (${t.cas}, 'QR_PO_RESTARTU', '$detail')")
        }
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(ProdejVysledek.ZaplacenoPredRestartem, c.prodej.zrusQr(porad))
        assertEquals("REZERVOVANO", c.stavCisla(porad))
        assertEquals(porad, c.prodej.zaplacenoQr(porad, h(10_000), h(0)).ok().poradCis)
    }

    /** REQ U10-2: bez stisku se `zrusQr` chová jako dřív. */
    @Test
    fun zrusQrBezStiskuFunguje() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        c.prodej.zrusQr(r.poradCis).ok()
        assertEquals("PROPADLO/ZRUSENO", c.stavCisla(r.poradCis))
    }

    /** REQ U10-3: veřejné `zkusZapsatZnacku` – značka zapsaná → `true`, opakované volání nic nezapíše. */
    @Test
    fun zkusZapsatZnackuJeIdempotentni() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni(EetEnvironment.PRODUKCE)
        assertTrue(c.zkusZapsatZnacku())
        val pred = c.udalosti()
        assertTrue(c.zkusZapsatZnacku())
        assertEquals(pred, c.udalosti())
    }

    /** REQ U10-3: značka čeká (`CEKA_BLOKUJE`), DB se zavře → `false` bez výjimky (větev `DbZavrenaException`). */
    @Test
    fun zkusZapsatZnackuPoZavreniNehazi() = sCore { adresar ->
        pripravProdukci(adresar)
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        val r = assertNotNull(c.rozhodnutiZarizeni.value)
        o.trezor.zapisUspeje = false
        val udaje = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000)
        val odpovedi = OdpovediOnboardingu(false, RucniVylouceni())
        assertEquals(
            ZmenaZVysledek.Zmeneno(false),
            c.konfigurace.zalozPokladnu(c.volba(r), udaje, 3, odpovedi, emptySet()),
        )
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        assertFalse(c.zkusZapsatZnacku(), "zápis do trezoru selže")
        c.zavri()
        o.trezor.zapisUspeje = true
        assertFalse(c.zkusZapsatZnacku(), "zavřená DB: false bez výjimky")
    }

    /** REQ U10-3: `JEN_OVERENI` jen doplní značku, do DB nic nezapíše. */
    @Test
    fun zkusZapsatZnackuVJenOvereni() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        val c = o.ok(rezim = RezimDb.JEN_OVERENI)
        o.trezor.zapisUspeje = true
        val pred = c.udalosti()
        c.zkusZapsatZnacku()
        assertEquals(pred, c.udalosti(), "bez auditu")
    }

    /** REQ U10-4: továrna `volbaZ` – volná Z, neúplnost; skutečné `zvolZ` ji odmítne jako `Neaktualni`. */
    @Test
    fun tovarnaVolbyZ() = sCore { adresar ->
        val vychozi = TestovaciTovarny.volbaZ()
        assertEquals((1..9).toList(), vychozi.volnaZ)
        assertTrue(vychozi.uplne)
        val vsechnaVyloucena = TestovaciTovarny.volbaZ(
            vyloucena = (1..9).map { VyloucenaZ(it, 2026, ZdrojZ.OBSLUHA, tvrda = true) },
            neuplnost = listOf(Neuplnost.HodinyNeverohodne),
        )
        assertEquals(emptyList(), vsechnaVyloucena.volnaZ)
        assertFalse(vsechnaVyloucena.uplne)
        assertNull(vsechnaVyloucena.navrhZ())

        val c = Otevirac(adresar).prodejni(EetEnvironment.PRODUKCE)
        assertEquals(
            ZmenaZVysledek.Neaktualni,
            c.zvolZ(vychozi, 2, "MOBIL-AB23", OdpovediVolby(null, false)),
        )
    }
}
