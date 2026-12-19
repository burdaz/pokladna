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

    /**
     * REQ U10-1 po fázi 5 (docs/37 kap. 13): brána B-2 otevřená – v PRODUKCI se prodává hotově i stornuje bez
     * testovacího háku. QR platba v PRODUKCI je zapnutá (autor 19. 12. 2026): nová rezervace projde, existující jde
     * zaplatit a nezaplacenou jde zrušit. Logiku zavřené brány hlídají `vyhodnotPro`/`overeniPovolenoPro`
     * s výslovnými hodnotami (`BackoffLhutyTest`, `OvereniSpojeniTest`).
     */
    @Test
    fun produkceProdavaHotoveIQr() = sCore { adresar ->
        assertNull(PolitikaProstredi.vyhodnot(EetEnvironment.PRODUKCE, RezimDb.PLNY), "fáze 5: brána B-2 otevřená")
        val o = Otevirac(adresar)
        o.branaProdejeOtevrena = false // bez testovacího háku
        var porad = ""
        var trzba = 0L
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(10_000, 10_000, polozek = 2, rok = STARSI)
            trzba = t.trzba()
        }
        val trzebPred = c.driver.dotazLong("SELECT count(*) FROM trzba")
        // existující rezervace: Zaplaceno založí tržbu se stejným číslem (= VS v QR)
        assertEquals(porad, c.prodej.zaplacenoQr(porad, h(10_000), h(0)).ok().poradCis)
        assertEquals(trzebPred?.plus(1), c.driver.dotazLong("SELECT count(*) FROM trzba"))
        // nová rezervace: projde, číslo se spotřebuje, položky se zapíšou
        val cislaPred = c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu")
        val polozekPred = c.polozekRezervace()
        val nova = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        assertEquals(cislaPred?.plus(1), c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
        assertEquals(polozekPred?.plus(1), c.polozekRezervace())
        assertEquals("REZERVOVANO", c.stavCisla(nova.poradCis))
        // nezaplacenou rezervaci jde zrušit, tržbu nezaloží
        c.prodej.zrusQr(nova.poradCis).ok()
        assertEquals(trzebPred?.plus(1), c.driver.dotazLong("SELECT count(*) FROM trzba"), "zrušení tržbu nezaloží")
        // hotově a storno v PRODUKCI projdou bez háku
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.prodej.storno(TrzbaId(trzba), h(1_000), ZpusobVraceni.HOTOVE).ok()
        assertEquals(trzebPred?.plus(3), c.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    /** QR v PRODUKCI zapnuté (autor 19. 12. 2026); vypínač a výslovná hodnota přepínače; PLAYGROUND nikdy zákaz. */
    @Test
    fun qrZapnutoVProdukciVypinacFunguje() {
        assertTrue(PolitikaProstredi.QR_V_PRODUKCI, "QR v PRODUKCI zapnuté (autor 19. 12. 2026)")
        assertFalse(PolitikaProstredi.qrZakazano(EetEnvironment.PRODUKCE))
        assertFalse(PolitikaProstredi.qrZakazano(EetEnvironment.PLAYGROUND))
        assertTrue(PolitikaProstredi.qrZakazano(EetEnvironment.PRODUKCE, qrVProdukci = false))
        assertFalse(PolitikaProstredi.qrZakazano(EetEnvironment.PLAYGROUND, qrVProdukci = false))
        // vypnutý přepínač: zákaz jen v PRODUKCI
        assertTrue(PolitikaProstredi.qrZakazanoPro(EetEnvironment.PRODUKCE, qrVProdukci = false))
        assertFalse(PolitikaProstredi.qrZakazanoPro(EetEnvironment.PRODUKCE, qrVProdukci = true))
        assertFalse(PolitikaProstredi.qrZakazanoPro(EetEnvironment.PLAYGROUND, qrVProdukci = false))
        assertFalse(PolitikaProstredi.qrZakazanoPro(EetEnvironment.PLAYGROUND, qrVProdukci = true))
    }

    /**
     * Vypínač QR v PRODUKCI (háček `qrVProdukci = false`): nová rezervace skončí `ProstrediNepovoleno`, nic se
     * nezapíše, číslo se nespotřebuje; existující rezervaci jde dál zaplatit i zrušit; hotově projde.
     */
    @Test
    fun vypnutyVypinacQrOdmitneNovouRezervaciExistujiciJdeZaplatit() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.branaProdejeOtevrena = false
        var porad = ""
        val c = o.prodejni(EetEnvironment.PRODUKCE, haky = HakyOtevreni(qrVProdukci = false)) { t ->
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(10_000, 10_000, polozek = 2, rok = STARSI)
        }
        val pred = c.udalosti()
        val cislaPred = c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu")
        val trzebPred = c.driver.dotazLong("SELECT count(*) FROM trzba")
        val polozekPred = c.polozekRezervace()
        assertEquals(ProdejVysledek.ProstrediNepovoleno, c.prodej.rezervujQr(listOf(pol()), h(4_500)))
        assertEquals(pred, c.udalosti(), "bez auditu")
        assertEquals(cislaPred, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"), "číslo se nespotřebuje")
        assertEquals(trzebPred, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        assertEquals(polozekPred, c.polozekRezervace(), "položky rezervace beze změny")
        assertEquals("REZERVOVANO", c.driver.dotazString("SELECT stav FROM cislo_dokladu WHERE porad_cis = '$porad'"))
        // existující rezervace: Zaplaceno projde (zákaz jen pro novou rezervaci)
        assertEquals(porad, c.prodej.zaplacenoQr(porad, h(10_000), h(0)).ok().poradCis)
        assertEquals(trzebPred?.plus(1), c.driver.dotazLong("SELECT count(*) FROM trzba"))
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
    }

    /** Pojistka: produkční výchozí háky nemají bránu otevřenou. */
    @Test
    fun vychoziHakyMajiBranuZavrenou() {
        assertFalse(HakyOtevreni().prodejBezBranyB2)
    }

    /** Veřejné `PokladnaCore.otevri(p)` bez háků v PRODUKCI: hotově i QR projdou, tržba z QR nese číslo rezervace. */
    @Test
    fun verejneOtevriVProdukciProdavaHotoveIQr() = sCore { adresar ->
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
        val qr = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu"))
        assertEquals("REZERVOVANO", c.stavCisla(qr.poradCis))
        assertEquals(qr.poradCis, c.prodej.zaplacenoQr(qr.poradCis, h(4_500), h(0)).ok().poradCis, "číslo = VS")
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        val druhaQr = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        c.prodej.zrusQr(druhaQr.poradCis).ok()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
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
     * Q7 / REQ 22 v PRODUKCI bez testovacího háku (QR zapnuté od 19. 12. 2026): existující rezervace při
     * `RESTART_RADY` (stráž i při případném vypnutí QR se jí netýká). `zaplacenoQr` zapíše jen stisk (`RestartRady`),
     * bez čísla a tržby; po `zvolZ` provede [po] volbu obsluhy (zaevidovat pod novým číslem, nebo odmítnout).
     */
    private fun restartVProdukci(po: suspend (PokladnaCore, String, Long?) -> Unit) = sCore { adresar ->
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
        po(c, porad, trzebPred)
    }

    /** Zaplacenou QR po restartu jde v PRODUKCI zaevidovat pod novým číslem. */
    @Test
    fun stiskPriRestartuVProdukciZaevidovat() = restartVProdukci { c, porad, trzebPred ->
        assertTrue(c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(0)).ok().poradCis != porad)
        assertEquals(trzebPred?.plus(1), c.driver.dotazLong("SELECT count(*) FROM trzba"))
    }

    /** Platbu po restartu jde v PRODUKCI odmítnout (nic se neeviduje). */
    @Test
    fun stiskPriRestartuVProdukciOdmitnout() = restartVProdukci { c, porad, trzebPred ->
        c.prodej.odmitniPropadlouQr(porad).ok()
        assertEquals(trzebPred, c.driver.dotazLong("SELECT count(*) FROM trzba"))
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
