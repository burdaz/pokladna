package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.CteciSpojeni
import cz.ok3nko.pokladna.core.db.DriverFactory
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.volba
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Opravy po revizi Z3b: chyba `fsync` po přejmenování nevrací staré pomocné soubory k obnovené DB, PLAYGROUND nikdy
 * nezakládá `obnova.vylouceno`, zaplacené QR přežije restart a další obnovu, `PokusDetailu.umely`. Na iOS (balení
 * stub) se přeskočí.
 */
class ObnovaOpravy2Test {
    private val pg = EetEnvironment.PLAYGROUND
    private val s = SouborDb(pg)

    /** Úložiště, jehož `fsyncAdresare` po přejmenování `.tmp` na DB jednou selže. */
    private class SFsyncem(private val z: UlozisteDb, private val s: SouborDb) : UlozisteDb() {
        var selhalo = false
        private var poPrejmenovani = false
        override val klic get() = z.klic
        override val tovarna: DriverFactory get() = z.tovarna
        override val jeIos get() = z.jeIos
        override val baleni get() = z.baleni
        override fun otevriJenProCteni(n: NazevSouboru): CteciSpojeni = z.otevriJenProCteni(n)
        override fun otevriNeduveryhodnou(n: NazevSouboru, immutable: Boolean, rozpocetMs: Long): CteciSpojeni =
            z.otevriNeduveryhodnou(n, immutable, rozpocetMs)

        override fun otevriNeduveryhodnouZapis(n: NazevSouboru.Smazatelny.ObnovaTmp, rozpocetMs: Long) =
            z.otevriNeduveryhodnouZapis(n, rozpocetMs)

        override val upravy: UpravySouboruDb = object : UpravySouboruDb by z.upravy {
            override fun presun(z: NazevSouboru, na: NazevSouboru): Boolean {
                val r = this@SFsyncem.z.upravy.presun(z, na)
                if (na.nazev == s.nazev && z.nazev == s.obnovaTmp.nazev) poPrejmenovani = true
                return r
            }

            override fun fsyncAdresare() {
                if (poPrejmenovani && !selhalo) {
                    selhalo = true
                    error("fsync adresáře selhal")
                }
                this@SFsyncem.z.upravy.fsyncAdresare()
            }
        }
    }

    /** Prázdný telefon s osiřelým `-wal` (bez tržeb), obnova s chybou `fsync` po přejmenování, pak běžné otevření. */
    @Test
    fun chybaFsyncPoPrejmenovaniNevratiStareSoubory() = sCore { a ->
        pripravNaplnenou(a)
        if (!platforma.uloziste(a).baleni.podporovano) return@sCore
        val zip = zabalDb(a)
        val novy = platforma.novyAdresar()
        try {
            val hodiny = FakeHodiny(CAS_ZALOHY)
            assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core.zavri()
            val wal = ByteArray(32 + 4096 + 24) { 1 }
            platforma.zapis(cesta(novy, "${s.nazev}-wal"), wal)
            val u = SFsyncem(platforma.uloziste(novy), s)
            val o = ObnovaZalohyDb(u, pg, hodiny, 0, null)
            val n = o.nahled(zip)
            o.obnov(n.token)
            assertTrue(u.selhalo, "fsync po přejmenování měl selhat")
            // vedle obnovené DB nesmí být cizí pomocný soubor
            assertFalse(platforma.vypis(novy).any { it == "${s.nazev}-wal" }, platforma.vypis(novy).toString())
            val c = assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core
            try {
                assertEquals(
                    "ok",
                    c.driver.radky("PRAGMA integrity_check", 1).single(),
                )
                assertTrue(c.dataTrzeb().isNotEmpty(), "tržby ze zálohy")
            } finally {
                c.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    /** PLAYGROUND: obnova v novém roce (i záloha bez prodeje) neblokuje prodej, klíče vyloučení nevznikají. */
    @Test
    fun playgroundObnovaVNovemRoceProdava() = sCore { a ->
        pripravNaplnenou(a)
        if (!platforma.uloziste(a).baleni.podporovano) return@sCore
        val zip = zabalDb(a)
        val novy = platforma.novyAdresar()
        try {
            val hodiny = FakeHodiny(CAS_ZALOHY + 366 * 86_400L)
            assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core.zavri()
            val ob = ObnovaZalohyDb(platforma.uloziste(novy), pg, hodiny, 0, null)
            val n = ob.nahled(zip)
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token))
            val c = assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core
            try {
                val klice = "'obnova.vylouceno', 'obnova.neuplna'"
                assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM nastaveni WHERE klic IN ($klice)"))
                c.prodejPoPotvrzeni("PG nový rok")
            } finally {
                c.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Mimo obnovu se zakládání řady nezměnilo: bez klíče i s klíčem pro jiný rok či Z se prodává, vlastní Z ne. */
    @Test
    fun zakladaniRadyMimoObnovuBezeZmeny() = sCore { a ->
        for ((klic, ocekavanoOk) in listOf(null to true, "2020:1" to true, "2027:5" to true, "2027:1" to false)) {
            val o = Otevirac(platforma.novyAdresar(), FakeHodiny(CAS_ZALOHY))
            try {
                val c = o.prodejni(PROD) { t ->
                    vlozCertifikat(t)
                    if (klic != null) t.db.konfiguraceQueries.ulozitNastaveni("obnova.vylouceno", klic)
                }
                val p = c.prodej.prodejHotove(listOf(pol()), h(4_500))
                if (ocekavanoOk) {
                    assertIs<ProdejVysledek.Ok<*>>(p, "klíč $klic")
                } else {
                    assertEquals(ProdejVysledek.RestartRady, p, "klíč $klic")
                }
                c.zavri()
            } finally {
                platforma.smaz(o.adresar)
            }
        }
    }

    /** Dřívější propadlá QR po restartu řady (NEDOKONCENO) jde po obnově zaevidovat právě jednou. */
    @Test
    fun drivejsiPropadlaQrJdePoObnoveZaevidovatJednou() = sCore { a ->
        val o = Otevirac(a)
        var porad = ""
        val inst = pripravProdukci(a) { t ->
            t.pokladna(1)
            vlozCertifikat(t)
            porad = t.rezervace(6_000, 10_000, polozek = 2, rok = STARSI)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        o.hodiny.posun(600)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(4_000)))
        o.hodiny.posun(600)
        val volba = c.volba(c.rozhodnutiZarizeni.value!!)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(volba, 2, "MOBIL-AB23", OdpovediVolby(null, false)))
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return@sCore
        val t2 = novyTelefonProdukce(o.hodiny.cas)
        try {
            val ob = obnovaNad(platforma.uloziste(t2.adresar), t2.hodiny.cas, PROD)
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(ob.nahled(zip).token))
            val c2 = t2.prod()
            c2.zvolPoObnove("po obnově")
            t2.hodiny.posun(600)
            assertIs<ProdejVysledek.Ok<*>>(c2.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)))
            val podruhe = c2.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000))
            assertIs<ProdejVysledek.UzVyrizeno>(podruhe, "podruhé: $podruhe")
            c2.zavri()
        } finally {
            platforma.smaz(t2.adresar)
        }
    }

    /** Běžná rezervace QR bez stisku „Zaplaceno“ se po obnově do seznamu nevrací. */
    @Test
    fun rezervaceBezZaplacenoSeNevraci() = sCore { a ->
        val o = Otevirac(a)
        val inst = pripravProdukci(a) { t ->
            t.pokladna(1)
            vlozCertifikat(t)
            t.rezervace(6_000, 10_000, polozek = 2, rok = STARSI)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return@sCore
        val t2 = novyTelefonProdukce(o.hodiny.cas)
        try {
            val ob = obnovaNad(platforma.uloziste(t2.adresar), t2.hodiny.cas, PROD)
            val v = assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(ob.nahled(zip).token)).hodnota
            assertEquals(emptyList(), v.zaplaceneQr.map { it.poradCis })
            val c2 = t2.prod()
            assertEquals(emptyList(), c2.zaplaceneQrPoObnove().map { it.poradCis })
            c2.zavri()
        } finally {
            platforma.smaz(t2.adresar)
        }
    }

    /** PRODUKCE: QR zaplacená před restartem řady přežije obnovu, restart i další obnovu; zaevidování ji odebere. */
    @Test
    fun zaplacenaQrPrezijeRestartADruhouObnovu() = sCore { a ->
        val o = Otevirac(a)
        var porad = ""
        val inst = pripravProdukci(a) { t ->
            t.pokladna(1)
            vlozCertifikat(t)
            porad = t.rezervace(6_000, 10_000, polozek = 2, rok = STARSI)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        o.hodiny.posun(600)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(4_000)))
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return@sCore
        val t2 = novyTelefonProdukce(o.hodiny.cas)
        try {
            val ob = obnovaNad(platforma.uloziste(t2.adresar), t2.hodiny.cas, PROD)
            val v = ob.obnov(ob.nahled(zip).token)
            val vysledek = assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(v).hodnota
            assertEquals(listOf(porad), vysledek.zaplaceneQr.map { it.poradCis })
            assertEquals(1, vysledek.propadlychQr)
            var c2 = t2.prod()
            assertEquals(listOf(porad), c2.zaplaceneQrPoObnove().map { it.poradCis })
            assertEquals(10_000L, c2.zaplaceneQrPoObnove().single().castka)
            c2.zavri()
            // restart po obnově: seznam zůstává; další záloha a obnova na třetí telefon ho nese dál (slučuje se)
            c2 = t2.prod()
            assertEquals(listOf(porad), c2.zaplaceneQrPoObnove().map { it.poradCis })
            val zip2 = c2.vytvorNeboNull()?.bajty
            c2.zaevidovanoPoObnove(porad)
            assertEquals(emptyList(), c2.zaplaceneQrPoObnove().map { it.poradCis }, "zaevidováno = odebráno")
            c2.zavri()
            if (zip2 != null) {
                val t3 = novyTelefonProdukce(t2.hodiny.cas)
                try {
                    val ob3 = obnovaNad(platforma.uloziste(t3.adresar), t3.hodiny.cas, PROD)
                    assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob3.obnov(ob3.nahled(zip2).token))
                    val c3 = t3.prod()
                    assertEquals(listOf(porad), c3.zaplaceneQrPoObnove().map { it.poradCis }, "druhá obnova")
                    c3.zavri()
                } finally {
                    platforma.smaz(t3.adresar)
                }
            }
        } finally {
            platforma.smaz(t2.adresar)
        }
    }
}
