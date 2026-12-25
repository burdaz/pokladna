package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.SbirkaCile
import cz.ok3nko.pokladna.core.export.parsujCsv
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.zaloha.NahledObnovy
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.core.zaloha.ObnovaZalohyDb
import cz.ok3nko.pokladna.core.zaloha.VysledekObnovy
import cz.ok3nko.pokladna.core.zaloha.vlozCertifikat
import cz.ok3nko.pokladna.core.zaloha.vytvorNeboNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Volba Z na iPhonu v PRODUKCI (docs/54 kap. 7.3) – doplněk testera k [VolbaZTest]: záznamy dialogu rozhodnutí se
 * zadanými čísly (`neuplna=1;rucne=…;posledni=…`) projdou obnovou zálohy i ročním exportem, nejdelší skutečný detail
 * se vejde do 200 znaků a potvrzení neúplné volby neobejde kontrolu tokenu ani volných Z v transakci.
 */
class VolbaZIPhoneDoplnekTest {
    private fun iPhone(adresar: String, hodiny: FakeHodiny = FakeHodiny()) =
        Otevirac(adresar, hodiny, FakeTrezor(produkcni = true, staryStav = true))

    /** iPhone s provozem na Z = 1 a cizí značkou: čeká rozhodnutí `JINA_INSTALACE`. */
    private suspend fun klon(adresar: String): Pair<Otevirac, PokladnaCore> {
        pripravProdukci(adresar) { t ->
            t.pokladna(1)
            vlozCertifikat(t)
            t.trzba(porad = t.cislo(z = 1))
        }
        val o = iPhone(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, c.rozhodnutiZarizeni.value?.duvod)
        return o to c
    }

    /** Zvolí [z] se zadanými čísly a potvrzením; vrátí detail zapsaného záznamu volby i s typem. */
    private suspend fun PokladnaCore.zvol(z: Int, rucne: RucniVylouceni, puvodni: Boolean?, idPokl: String): String {
        val v = volba(rucne = rucne)
        assertTrue(Neuplnost.TrezorMuzeBytStary in v.neuplnost, "${v.neuplnost}")
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, zvolZ(v, z, idPokl, OdpovediVolby(puvodni, false)))
        assertEquals(ZmenaZVysledek.Zmeneno(true), zvolZ(v, z, idPokl, OdpovediVolby(puvodni, true)))
        assertEquals(z.toLong(), zDb())
        return udalosti().last { ";z=" in it }
    }

    /** Obnova zálohy do nového iPhonu; validátor zálohu přijme a čeká volba `OBNOVA`. */
    private suspend fun obnov(novy: String, hodiny: FakeHodiny, zip: ByteArray): PokladnaCore {
        val o = iPhone(novy, hodiny)
        o.prod().zavri()
        val ob = ObnovaZalohyDb(platforma.uloziste(novy), PROD, hodiny, 0, null)
        val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
        assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token))
        val c = o.prod()
        assertEquals(DuvodRozhodnuti.OBNOVA, c.rozhodnutiZarizeni.value?.duvod)
        return c
    }

    /** Přechody Z z dialogu rozhodnutí v exportu roku: `důvod z->z konec neúplné`. */
    private suspend fun PokladnaCore.prechodyVExportu(): List<String> {
        val cil = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(export.zapisRocniNeuplny(ROK, cil))
        return parsujCsv(cil.bajty).typ("PRECHOD_Z").filter { ':' in it["duvod_udalosti"].orEmpty() }.map {
            "${it["duvod_udalosti"]} ${it["z_puvodni"]}->${it["z"]} ${it["konec_stare_rady"]} ${it["neuplne"]}"
        }
    }

    /** Klon → restart řady → obnova, pokaždé se zadanými čísly: tvar záznamů, dvojí obnova zálohy, roční export. */
    @Test
    fun zaznamyDialoguProjdouObnovouAExportem() = sCore { adresar ->
        val (o, c) = klon(adresar)
        val zKlonu = c.zvol(2, RucniVylouceni(setOf(5), "2760000001"), puvodni = true, idPokl = NOVE_ID)
        assertTrue(zKlonu.startsWith("KLON_INSTALACE|situace="), zKlonu)
        val konecKlonu = ";duvod=JINA_INSTALACE;volba=NOVE_Z;z=1->2;puvodniProdava=1;idPokl=NOVE;neuplna=1;" +
            "rucne=5;posledni=2760000001;konec=2710000001"
        assertTrue(zKlonu.endsWith(konecKlonu), zKlonu)
        c.zavri()

        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 2, 9))
        val c2 = o.prod()
        assertEquals(DuvodRozhodnuti.RESTART_RADY, c2.rozhodnutiZarizeni.value?.duvod)
        val zRestartu = c2.zvol(3, RucniVylouceni(setOf(7), "2780000002"), puvodni = null, idPokl = NOVE_ID)
        assertTrue(zRestartu.startsWith("RESTART_RADY|situace="), zRestartu)
        val konecRestartu = ";duvod=RESTART_RADY;volba=NOVE_Z;z=2->3;idPokl=BEZE_ZMENY;neuplna=1;" +
            "rucne=7;posledni=2780000002;konec=2720000009"
        assertTrue(zRestartu.endsWith(konecRestartu), zRestartu)
        val prechody = listOf(
            "KLON_INSTALACE:JINA_INSTALACE 1->2 2710000001 1",
            "RESTART_RADY:RESTART_RADY 2->3 2720000009 1",
        )
        assertEquals(prechody, c2.prechodyVExportu())
        val zip = c2.vytvorNeboNull()?.bajty
        c2.zavri()
        if (zip == null) return@sCore // platforma bez balení

        val druhy = platforma.novyAdresar()
        val treti = platforma.novyAdresar()
        try {
            val c3 = obnov(druhy, o.hodiny, zip)
            // ručně zadaná čísla z obou dřívějších voleb platí i po obnově na jiném telefonu
            assertEquals(listOf(4, 9), c3.volba().volnaZ)
            val zObnovy = c3.zvol(9, RucniVylouceni(setOf(4), "2740000009"), puvodni = null, idPokl = NOVE_ID)
            assertTrue(zObnovy.startsWith("ROZHODNUTI_ZARIZENI|situace="), zObnovy)
            val konecObnovy = ";duvod=OBNOVA;volba=NOVE_Z;z=3->9;idPokl=BEZE_ZMENY;neuplna=1;" +
                "rucne=4;posledni=2740000009"
            assertTrue(zObnovy.endsWith(konecObnovy), zObnovy)
            assertEquals(prechody + "ROZHODNUTI_ZARIZENI:OBNOVA 3->9 null 1", c3.prechodyVExportu())
            val zip2 = assertNotNull(c3.vytvorNeboNull()).bajty
            c3.zavri()
            // i záznam `ROZHODNUTI_ZARIZENI` projde validátorem; všechna Z jsou vyloučená
            val c4 = obnov(treti, o.hodiny, zip2)
            assertEquals(emptyList(), c4.volba().volnaZ)
            c4.zavri()
        } finally {
            platforma.smaz(druhy)
            platforma.smaz(treti)
        }
    }

    /** Skutečný nejdelší zápis: klon, ručně 1–8, poslední číslo, rok odložené DB i konec řady; přijme ho i obnova. */
    @Test
    fun nejdelsiZaznamKlonuSeZapiseAObnovi() = sCore { adresar ->
        odlozCitelnou(adresar, 1_700_000_000) { t ->
            t.pokladna(5)
            t.trzba(porad = t.cislo(z = 5))
        }
        val (o, c) = klon(adresar)
        val rucne = RucniVylouceni((1..8).toSet(), "2780000123")
        assertEquals(listOf(9), c.volba(rucne = rucne).volnaZ)
        val zaznam = c.zvol(9, rucne, puvodni = false, idPokl = ID_POKL)
        val detail = zaznam.substringAfter('|')
        val konec = ";duvod=JINA_INSTALACE;volba=NOVE_Z;z=1->9;puvodniProdava=0;idPokl=BEZE_ZMENY;neuplna=1;" +
            "rucne=1,2,3,4,5,6,7,8;posledni=2780000123;rokOdl=$ROK;konec=2710000001"
        assertTrue(detail.endsWith(konec), detail)
        assertTrue(detail.length <= 200, "${detail.length}: $detail")
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return@sCore
        val novy = platforma.novyAdresar()
        try {
            val po = obnov(novy, o.hodiny, zip)
            assertEquals(zaznam, po.udalosti().last { ";z=" in it })
            po.zavri()
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Potvrzení neúplné volby neplatí pro starý token: vyřešené rozhodnutí, jiná volba, jiný rok hodin. */
    @Test
    fun potvrzeniNeobejdeStaryToken() = sCore { adresar ->
        val (o, c) = klon(adresar)
        val ano = OdpovediVolby(null, true)
        val prvni = c.volba()
        val druha = c.volba()
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(prvni, 2, NOVE_ID, OdpovediVolby(true, true)))
        assertNull(c.rozhodnutiZarizeni.value)
        val poKlonu = c.udalosti()
        assertEquals(ZmenaZVysledek.Neaktualni, c.zvolZ(druha, 3, "MOBIL-NEW2", OdpovediVolby(true, true)))
        assertEquals(poKlonu, c.udalosti())
        // totéž v nastavení (bez rozhodnutí): token zneplatní generace, ne rozhodnutí
        val a = c.volba(null)
        val b = c.volba(null)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(a, 3, NOVE_ID, ano))
        val poZmene = c.udalosti()
        assertEquals(ZmenaZVysledek.Neaktualni, c.zvolZ(b, 4, NOVE_ID, ano))
        val predRokem = c.volba(null)
        o.hodiny.skok(366 * 86_400L)
        assertEquals(ZmenaZVysledek.Neaktualni, c.zvolZ(predRokem, 4, NOVE_ID, ano))
        assertEquals(poZmene, c.udalosti())
        assertEquals(3L, c.zDb())
    }

    /** Změna trezoru mezi načtením a zápisem: nové Z z trezoru zvolit nejde ani s potvrzením, neúplnost trvá. */
    @Test
    fun zmenaTrezoruMeziNactenimAZapisem() = sCore { adresar ->
        val (o, c) = klon(adresar)
        val v = c.volba()
        assertTrue(4 in v.volnaZ)
        o.trezor.stavy.getOrPut(PROD) { mutableListOf() }.add(StavRady(ROK, 4, 7))
        val pred = c.udalosti()
        assertEquals(ZmenaZVysledek.ZNeniVolne, c.zvolZ(v, 4, NOVE_ID, OdpovediVolby(true, true)))
        // neúplnost nese token: čitelný trezor při zápisu z ní úplnou volbu neudělá
        o.trezor.staryStav = false
        assertEquals(ZmenaZVysledek.VyzadujePotvrzeni, c.zvolZ(v, 5, NOVE_ID, OdpovediVolby(true, false)))
        assertEquals(pred, c.udalosti())
        assertNotNull(c.rozhodnutiZarizeni.value)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(v, 5, NOVE_ID, OdpovediVolby(true, true)))
        assertTrue(";neuplna=1" in c.udalosti().last { ";z=" in it })
        assertFalse(4 in c.volba(null).volnaZ)
    }

    private companion object {
        const val NOVE_ID = "MOBIL-NEW1"
    }
}
