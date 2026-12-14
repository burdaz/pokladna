package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zarizeni.Podklad
import cz.ok3nko.pokladna.core.zarizeni.Situace
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Zápis nového Z (docs/25 kap. 6.3, 6.4, 6.6; `VolbaZZapisTest` [MERGE 5b], 15.1 ř. 6, 9, 13, 18, 19): token
 * (`r ===`, generace, rok), volná Z a situace znovu v transakci, neúplná volba, klon s novou instalací a auditem
 * před změnou, `CIZI_ZNACKA` s novou instalací, značka po commitu (i po `zavri()`), `RESTART_RADY` bez
 * `CEKA_BLOKUJE`, vyčerpání Z, PLAYGROUND.
 */
class VolbaZZapisTest {

    /** Klon `JINA_INSTALACE` (ř. 5): pokladna Z 1 s tržbou 2710000001, cizí značka v trezoru. */
    private suspend fun Otevirac.klon(): PokladnaCore {
        pripravProdukci(adresar) { it.provoz(z = 1) }
        trezor.znacka = Trezor.Nalezeno(CIZI)
        val c = prod()
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, c.rozhodnutiZarizeni.value?.duvod)
        return c
    }

    /** Nakonfigurovaná pokladna Z 1 bez rozhodnutí (značka = instalace) – nastavení. */
    private suspend fun Otevirac.nastaveni(priprava: (TestDb) -> Unit = {}): PokladnaCore {
        val inst = pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            priprava(t)
        }
        trezor.znacka = Trezor.Nalezeno(inst)
        val c = prod()
        assertNull(c.rozhodnutiZarizeni.value)
        return c
    }

    /**
     * Klon: jedna transakce – audit vyřešení (situace z NOVÉ instalace, D6 konec staré řady), Z, `id_pokl`, nová
     * instalace; pak rozhodnutí `null` a značka nové instalace; prodej jde hned (nová řada nového Z).
     */
    @Test
    fun klonNovaInstalace() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.klon()
        val stara = c.instalaceDb()
        val v = c.volba()
        assertEquals(listOf(2, 3, 4, 5, 6, 7, 8, 9), v.volnaZ)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 2, "MOBIL-AB23", OdpovediVolby(true, false)))
        assertEquals(2L, c.zDb())
        assertEquals("MOBIL-AB23", c.idPoklDb())
        val nova = c.instalaceDb()
        assertNotEquals(stara, nova)
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(PROD to nova, o.trezor.zapisy.last(), "značka nové instalace")
        val s = Situace.spocti(Podklad.CiziZnacka(nova, CIZI))
        assertEquals(
            listOf(
                "KLON_INSTALACE|situace=$s;duvod=JINA_INSTALACE;volba=NOVE_Z;z=1->2;puvodniProdava=1;idPokl=NOVE;" +
                    "konec=2710000001",
                "KLON_INSTALACE|spotrebovano;instalace", // Q2 A: audit povolil právě jednu změnu instalace
            ),
            c.udalosti().takeLast(2),
        )
        assertEquals("2720000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        overInvariantRady(c.driver)
    }

    /** `r !==` (jiná instance), generace (souběžná volba) a rok tokenu → `Neaktualni`, nic se nezapíše. */
    @Test
    fun neaktualniToken() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.klon()
        val stara = c.volba()
        c.zavri()
        val c2 = o.prod()
        assertEquals(ZmenaZVysledek.Neaktualni, c2.zvolZ(stara, 2, "MOBIL-AB23", OdpovediVolby(true, false)))
        assertEquals(1L, c2.zDb())
        // dvě volby bez rozhodnutí: první zápis zvýší generaci, druhá volba neplatí
        val v1 = c2.volba()
        assertEquals(ZmenaZVysledek.Zmeneno(true), c2.zvolZ(v1, 2, "MOBIL-AB23", OdpovediVolby(true, false)))
        val n1 = c2.volba(null)
        val n2 = c2.volba(null)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c2.zvolZ(n1, 3, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals(ZmenaZVysledek.Neaktualni, c2.zvolZ(n2, 4, "MOBIL-AB23", OdpovediVolby(null, false)))
        // rok tokenu: volba v 2027, zápis v 2028
        val n3 = c2.volba(null)
        o.hodiny.cas = LEDEN_2028
        assertEquals(ZmenaZVysledek.Neaktualni, c2.zvolZ(n3, 5, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals(3L, c2.zDb())
        // volba bez tokenu (jen z testu) neprojde
        val bez = VolbaZVysledek.Volba(emptyList(), emptyList())
        assertEquals(ZmenaZVysledek.Neaktualni, c2.zvolZ(bez, 6, "MOBIL-AB23", OdpovediVolby(null, false)))
    }

    /** Volná Z se přepočítají v transakci: Z obsazené po volbě (trezor, řada v DB) → `ZNeniVolne`. */
    @Test
    fun volnaZVTransakci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.nastaveni()
        val v = c.volba(null)
        assertTrue(3 in v.volnaZ && 4 in v.volnaZ)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 3, 1))
        TestDb(c.driver, PROD).rada(ROK, 4)
        val pred = c.udalosti()
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 3, "pokl-1", OdpovediVolby(null, false)))
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 4, "pokl-1", OdpovediVolby(null, false)))
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 1, "pokl-1", OdpovediVolby(null, false)))
        assertEquals(1L, c.zDb())
        assertEquals(pred, c.udalosti().filterNot { it.startsWith("TREZOR_") })
    }

    /** Neúplná volba (trezor nedostupný) jen s výslovným potvrzením; audit `neuplna=1`. */
    @Test
    fun neuplnaVolba() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.nastaveni()
        o.trezor.stavyVysledek = Trezor.Nedostupny(-5)
        val v = c.volba(null)
        assertTrue(!v.uplne)
        assertNull(v.navrhZ(Random(1)))
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.zvolZ(v, 3, "pokl-1", OdpovediVolby(null, false)))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 3, "pokl-1", OdpovediVolby(null, true)))
        assertEquals(
            "ZMENA_POKLADNY|zmena;z=1->3;idPokl=BEZE_ZMENY;neuplna=1;konec=2710000001",
            c.udalosti().last(),
        )
    }

    /**
     * `CIZI_ZNACKA` s novou instalací: zápis značky po commitu selže → `Zmeneno(false)`, prodej stojí; další
     * otevření situaci (nová instalace + cizí značka) potlačí auditem vyřešení a značku zapíše.
     */
    @Test
    fun ciziZnackaSNovouInstalaci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.klon()
        o.trezor.zapisUspeje = false
        assertEquals(
            ZmenaZVysledek.Zmeneno(false),
            c.zvolZ(c.volba(), 2, "MOBIL-AB23", OdpovediVolby(true, false)),
        )
        assertEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ZNACKA_NEZAPSANA),
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
        )
        c.zavri()
        o.trezor.zapisUspeje = true
        val c2 = o.prod()
        assertNull(c2.rozhodnutiZarizeni.value, "situace s novou instalací je vyřešená (potlačení)")
        assertEquals(StavZnacky.ZAPSANA, c2.krok7.znacka)
        assertEquals(PROD to c2.instalaceDb(), o.trezor.zapisy.last())
        assertEquals("TREZOR_ZNACKA_OBNOVENA|duvod=PO_ROZHODNUTI", c2.udalosti().last())
    }

    /** Oponent 7: `zavri()` mezi commitem a zápisem značky → `Zmeneno(true)`, značka nové instalace přímo v trezoru. */
    @Test
    fun zavriMeziCommitemAZnackou() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.klon()
        val v = c.volba()
        val scope = this
        var zavirani: Job? = null
        c.volbaZ.hakPoCommitu = {
            zavirani = scope.launch(Dispatchers.Default) { c.zavri() }
            cekejNa { c.zdravi.value == ZdraviDb.ZAVRENA }
        }
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 2, "MOBIL-AB23", OdpovediVolby(true, false)))
        realne { zavirani!!.join() }
        var inst = ""
        var z = 0L
        pripravDb(adresar, PROD) { t ->
            inst = t.d.dbInfo().instalace
            z = t.d.dotazLong("SELECT cislo_zarizeni FROM pokladna")!!
        }
        assertEquals(2L, z)
        assertEquals(PROD to inst, o.trezor.zapisy.last())
        assertEquals(Trezor.Nalezeno(inst), o.trezor.znackaInstalace(PROD))
    }

    /** TransakceNonCancellable (kap. 11): `zvolZ` zrušené po commitu → změna i značka proběhnou, ztratí se výsledek. */
    @Test
    fun zruseniPoCommitu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.klon()
        val v = c.volba()
        val job = CompletableDeferred<Job>()
        c.volbaZ.hakPoCommitu = { job.await().cancel() }
        var vysledek: ZmenaZVysledek? = null
        job.complete(launch(Dispatchers.Default) { vysledek = c.zvolZ(v, 2, "MOBIL-AB23", OdpovediVolby(true, false)) })
        realne { job.await().join() }
        assertTrue(job.await().isCancelled)
        assertNull(vysledek)
        assertEquals(2L, c.zDb())
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertEquals(PROD to c.instalaceDb(), o.trezor.zapisy.last())
    }

    /**
     * „Originál prodává dál“ = ano → `id_pokl` musí být nové; ne → smí zůstat (audit `puvodniProdava=0`,
     * `idPokl=BEZE_ZMENY`); u klonu je odpověď povinná.
     */
    @Test
    fun idPoklUKlonu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.klon()
        val v = c.volba()
        val pred = c.udalosti()
        assertEquals(ZmenaZVysledek.IdPoklMusiBytNove, c.zvolZ(v, 2, ID_POKL, OdpovediVolby(true, false)))
        assertEquals(
            ZmenaZVysledek.NeplatneUdaje(listOf("puvodniProdava")),
            c.zvolZ(v, 2, ID_POKL, OdpovediVolby(null, false)),
        )
        assertEquals(
            ZmenaZVysledek.NeplatneUdaje(listOf("idPokl")),
            c.zvolZ(v, 2, "MOBIL-ř", OdpovediVolby(false, false)),
        )
        assertEquals(pred, c.udalosti())
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 2, ID_POKL, OdpovediVolby(false, false)))
        assertEquals(ID_POKL, c.idPoklDb())
        val audit = c.udalosti().last { it.startsWith("KLON_INSTALACE|situace=") }
        assertTrue(audit.contains(";z=1->2;puvodniProdava=0;idPokl=BEZE_ZMENY;"), audit)
    }

    /** `RESTART_RADY`: nové Z bez `CEKA_BLOKUJE` a bez zápisu značky (oponent 21); prodej jde hned. */
    @Test
    fun restartBezCekaBlokuje() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 5))
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.RESTART_RADY, r.duvod)
        val zapisy = o.trezor.zapisyZnacky
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(zapisy, o.trezor.zapisyZnacky, "značka se po RESTART_RADY nezapisuje")
        assertNotEquals(StavZnacky.CEKA_BLOKUJE, c.krok7.znacka)
        assertEquals(inst, c.instalaceDb(), "instalace beze změny")
        assertEquals(
            "RESTART_RADY|situace=${r.situace};duvod=RESTART_RADY;volba=NOVE_Z;z=1->2;idPokl=BEZE_ZMENY;" +
                "konec=2710000005",
            c.udalosti().last(),
        )
        assertEquals("2720000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        // vyřešené rozhodnutí se z výsledku kroku 7 nevrátí ani při vrácení instance z registru
        assertNull(c.krok7.rozhodnuti)
        val zRegistru = o.prod()
        assertTrue(zRegistru === c)
        assertNull(zRegistru.rozhodnutiZarizeni.value)
    }

    /**
     * T2a přes přelom roku (kap. 0.8): rezervace 2026, trezor (2026, 1) = 3, prodej v 2027 → `RESTART_RADY` s
     * rozdílem roku 2026 ≠ rok rozhodnutí; volba ho uzná (`posledni` v DB < trezor) a rezervace propadne
     * (`CISLO_PROPADLO` před auditem vyřešení).
     */
    @Test
    fun restartZRezervacePresRok() = sCore { adresar ->
        var porad = ""
        val inst = pripravProdukci(adresar) { t ->
            t.pokladna(1)
            t.certifikat(ALIAS_PROD, aktivni = true)
            porad = t.rezervace(rok = STARSI)
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        assertNull(c.rozhodnutiZarizeni.value)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(0)))
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(ROK, r.rok)
        assertEquals(listOf(RozdilRady(STARSI, 1, 1, 3)), r.rozdily)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(r), 2, ID_POKL, OdpovediVolby(null, false)))
        assertEquals("PROPADLO/NEDOKONCENO", c.stavCisla(porad))
        assertEquals(
            listOf(
                "CISLO_PROPADLO|porad=$porad;duvod=NEDOKONCENO;restart=1",
                "RESTART_RADY|situace=${r.situace};duvod=RESTART_RADY;volba=NOVE_Z;z=1->2;idPokl=BEZE_ZMENY;" +
                    "konec=2610000003",
            ),
            c.udalosti().takeLast(2),
        )
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr })
        overInvariantRady(c.driver)
    }

    /** Vyčerpání Z (P5 A): `ZVycerpano`, nic se nezapíše; `navrhZ` nic nenavrhne. */
    @Test
    fun vycerpano() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.nastaveni()
        val v = c.volba(null, RucniVylouceni((1..9).toSet()))
        assertEquals(emptyList(), v.volnaZ)
        assertNull(v.navrhZ())
        assertEquals(ZmenaZVysledek.ZVycerpano, c.zvolZ(v, 2, ID_POKL, OdpovediVolby(null, true)))
        assertEquals(1L, c.zDb())
    }

    /**
     * Nastavení (bez rozhodnutí): Z z `navrhZ`, audit `zmena;…` s ručním vyloučením; otevřená rezervace zůstane
     * (kap. 5.4 „změna Z v nastavení“).
     */
    @Test
    fun nastaveniRucneARezervace() = sCore { adresar ->
        var porad = ""
        val o = Otevirac(adresar)
        val c = o.nastaveni { t -> porad = t.rezervace() }
        val v = c.volba(null, RucniVylouceni(setOf(3, 4, 5, 6, 7, 8, 9), "2731234567"))
        assertEquals(listOf(2), v.volnaZ)
        val z = v.navrhZ(Random(11))!!
        // mimo klon se puvodniProdava nepoužije (kap. 6.4): stejné id_pokl projde i s odpovědí „ano“
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, z, ID_POKL, OdpovediVolby(true, false)))
        assertEquals(
            "ZMENA_POKLADNY|zmena;z=1->2;idPokl=BEZE_ZMENY;rucne=3,4,5,6,7,8,9;posledni=2731234567;" +
                "konec=2710000002",
            c.udalosti().last(),
        )
        assertEquals("REZERVOVANO", c.stavCisla(porad))
        // ruční vyloučení se čte zpět z auditu i v další volbě
        val dalsi = c.volba(null)
        assertEquals(emptyList(), dalsi.volnaZ.filter { it in 3..9 })
    }

    /** PLAYGROUND a `JEN_OVERENI`: `zvolZ` → `Nepovoleno` (Z = 0, kap. 9). */
    @Test
    fun playgroundNepovoleno() = sCore { adresar ->
        val o = Otevirac(adresar)
        val bez = VolbaZVysledek.Volba(emptyList(), emptyList())
        val pg = o.ok()
        assertEquals(ZmenaZVysledek.Nepovoleno, pg.zvolZ(bez, 1, ID_POKL, OdpovediVolby(null, false)))
        pg.zavri()
        val a2 = cesta(adresar, "jo")
        platforma.mkdir(a2)
        val jo = Otevirac(a2).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ZmenaZVysledek.Nepovoleno, jo.zvolZ(bez, 1, ID_POKL, OdpovediVolby(null, false)))
        assertIs<VolbaZVysledek.Neaktualni>(jo.nactiVolbuZ())
    }

    /**
     * Review 5b (bezpecak 5): hodiny volby z čerstvého čtení trezoru, ne ze snímku `StavRadyTrezor` – čas FS zapsaný po
     * prvním prodeji volbu zastaví; nečitelný čas FS = neúplná volba (potvrzení, audit `neuplna=1`).
     */
    @Test
    fun casFsZCerstvehoCteni() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.nastaveni()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // snímek stavRady načten
        o.trezor.casyFs[PROD] = o.hodiny.cas + 3_600
        assertEquals(
            ZmenaZVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.PRED_CASEM_FS),
            c.zvolZ(c.volba(null), 3, ID_POKL, OdpovediVolby(null, false)),
        )
        o.trezor.casyFs.clear()
        o.trezor.casFsVysledek = Trezor.Nedostupny(-7)
        val v = c.volba(null)
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, false)))
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 3, ID_POKL, OdpovediVolby(null, true)))
        assertTrue(c.udalosti().last().contains(";neuplna=1;"), c.udalosti().last())
    }

    private companion object {
        const val CIZI = "cizi-znacka"

        /** 10. 1. 2028 12:00 UTC. */
        const val LEDEN_2028 = 1_831_118_400L
    }
}
