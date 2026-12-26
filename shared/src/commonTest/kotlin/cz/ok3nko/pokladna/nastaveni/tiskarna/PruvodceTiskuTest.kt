package cz.ok3nko.pokladna.nastaveni.tiskarna

import cz.ok3nko.pokladna.printing.BleCil
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.FormatProfilu
import cz.ok3nko.pokladna.printing.PosunEscJ
import cz.ok3nko.pokladna.printing.PrikazRastru
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.printing.testProfil
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PruvodceTiskuTest {
    private val cil = BleCil(
        "0000ff00-0000-1000-8000-00805f9b34fb",
        "0000ff02-0000-1000-8000-00805f9b34fb",
        sOdezvou = true,
    )
    private val spp = testProfil(overeno = true).copy(prodlevaMs = ProfilTiskarny.PRODLEVA_SPP)
    private val ble = ProfilTiskarny(
        druh = DruhPripojeni.BLE,
        adresa = "00:11:22:33:44:55",
        nazev = "BLE",
        ble = cil,
        prodlevaMs = 0,
    )

    private class Prubeh(val kroky: List<KrokPruvodce.Zkusit>, val konec: KrokPruvodce)

    /** Opakuje stejnou odpověď, dokud průvodce něco nabízí; zároveň hlídá, že každý krok mění jednu věc. */
    private fun projdi(start: ProfilTiskarny, odpoved: OdpovedTisku): Prubeh {
        var p = start
        var h = HistoriePruvodce()
        val kroky = mutableListOf<KrokPruvodce.Zkusit>()
        repeat(MAX_KROKU) {
            when (val k = PruvodceTisku.dalsiKrok(p, odpoved, h)) {
                is KrokPruvodce.Zkusit -> {
                    overJednuZmenu(p, h, k)
                    kroky += k
                    p = k.profil
                    h = k.historie
                }

                else -> return Prubeh(kroky, k)
            }
        }
        error("Žebříček $odpoved neskončil")
    }

    private fun overJednuZmenu(pred: ProfilTiskarny, h: HistoriePruvodce, k: KrokPruvodce.Zkusit) {
        val po = k.profil
        assertFalse(po.overeno)
        assertTrue(FormatProfilu.jePlatny(po))
        assertNotEquals(pred.copy(overeno = false), po)
        // vrácení zkusmé šířky na původní se k dalšímu kroku nepočítá
        val zaklad = if (k.zmena != ZmenaPruvodce.SIRKA && k.historie.puvodniSirka == null) {
            h.puvodniSirka?.let { pred.copy(sirkaBodu = it.first, znakuNaRadek = it.second) } ?: pred
        } else {
            pred
        }.copy(overeno = false)
        // přechod z GS v 0 na ESC * u SPP navíc zpomalí přenos (docs/47 kap. 13.4, O4): `sPrikazem`
        val povolene = when (k.zmena) {
            ZmenaPruvodce.TYP_ZAPISU -> zaklad.copy(ble = po.ble, prodlevaMs = po.prodlevaMs)
            ZmenaPruvodce.PRIKAZ_RASTRU -> zaklad.sPrikazem(po.prikazRastru)
            ZmenaPruvodce.POMALEJSI_PRENOS -> zaklad.copy(paketB = po.paketB, prodlevaMs = po.prodlevaMs)
            ZmenaPruvodce.DELSI_DOTISK -> zaklad.copy(dotiskNavicMs = po.dotiskNavicMs, prodlevaMs = po.prodlevaMs)
            ZmenaPruvodce.MENSI_BLOK -> zaklad.copy(paketB = po.paketB)
            ZmenaPruvodce.SIRKA -> zaklad.copy(sirkaBodu = po.sirkaBodu, znakuNaRadek = po.znakuNaRadek)
            ZmenaPruvodce.PRESKAKOVANI -> zaklad.copy(preskakovatPrazdne = po.preskakovatPrazdne)
        }
        assertEquals(povolene, po, "změna ${k.zmena}")
    }

    @Test
    fun nicNevyjeloSppPrepneJenPrikazRastru() {
        val r = projdi(spp, OdpovedTisku.NIC_NEVYJELO)
        assertEquals(
            listOf(PrikazRastru.ESC_HVEZDICKA_24, PrikazRastru.ESC_HVEZDICKA_8),
            r.kroky.map { it.profil.prikazRastru },
        )
        assertEquals(KrokPruvodce.NicNepomuze(spp.copy(overeno = false)), r.konec)
    }

    @Test
    fun prechodNaHvezdickuUSppNastaviPomalyPrenosVNicNevyjelo() {
        val rychly = spp.copy(paketB = 256, prodlevaMs = 10)
        val k = zkus(rychly, OdpovedTisku.NIC_NEVYJELO, HistoriePruvodce())
        assertEquals(PrikazRastru.ESC_HVEZDICKA_24, k.profil.prikazRastru)
        assertEquals(20 to 25, k.profil.paketB to k.profil.prodlevaMs)
        // dál mezi ESC * se přenos nemění
        val dalsi = zkus(k.profil, OdpovedTisku.NIC_NEVYJELO, k.historie)
        assertEquals(PrikazRastru.ESC_HVEZDICKA_8, dalsi.profil.prikazRastru)
        assertEquals(20 to 25, dalsi.profil.paketB to dalsi.profil.prodlevaMs)
    }

    @Test
    fun prechodNaHvezdickuUSppNastaviPomalyPrenosVRoztazene() {
        val rychly = spp.copy(paketB = 256, prodlevaMs = 10, preskakovatPrazdne = false)
        var k = zkus(rychly, OdpovedTisku.ROZTAZENE, HistoriePruvodce())
        assertEquals(ZmenaPruvodce.SIRKA, k.zmena)
        k = zkus(k.profil, OdpovedTisku.ROZTAZENE, k.historie)
        assertEquals(ZmenaPruvodce.PRIKAZ_RASTRU, k.zmena)
        assertEquals(20 to 25, k.profil.paketB to k.profil.prodlevaMs)
    }

    @Test
    fun prechodNaHvezdickuUBleNemeniPrenos() {
        val k = zkus(ble.copy(paketB = 180), OdpovedTisku.NIC_NEVYJELO, HistoriePruvodce(zapisPrepnut = true))
        assertEquals(PrikazRastru.ESC_HVEZDICKA_24, k.profil.prikazRastru)
        assertEquals(180, k.profil.paketB)
    }

    @Test
    fun nicNevyjeloBleNejdrivPrepneTypZapisuJednou() {
        val r = projdi(ble, OdpovedTisku.NIC_NEVYJELO)
        assertEquals(
            listOf(ZmenaPruvodce.TYP_ZAPISU, ZmenaPruvodce.PRIKAZ_RASTRU, ZmenaPruvodce.PRIKAZ_RASTRU),
            r.kroky.map { it.zmena },
        )
        assertFalse(r.kroky.first().profil.ble!!.sOdezvou)
        assertEquals(ProfilTiskarny.PRODLEVA_BLE, r.kroky.first().profil.prodlevaMs)
    }

    @Test
    fun nesmyslyZpomaliPrenosAPakZmeniPrikaz() {
        val r = projdi(spp, OdpovedTisku.NESMYSLY)
        assertEquals(listOf(25, 50, 100, 100), r.kroky.map { it.profil.prodlevaMs })
        assertTrue(r.kroky.all { it.profil.paketB == ProfilTiskarny.PAKET_MIN })
        assertEquals(PrikazRastru.ESC_HVEZDICKA_24, r.kroky.last().profil.prikazRastru)
        assertEquals(KrokPruvodce.NicNepomuze(spp.copy(overeno = false)), r.konec)
    }

    @Test
    fun useknuteProdlouziDotiskAPakZmensiBlok() {
        val r = projdi(spp, OdpovedTisku.USEKNUTE)
        assertEquals(listOf(5_000, 15_000, 15_000, 15_000), r.kroky.map { it.profil.dotiskNavicMs })
        assertEquals(listOf(256, 256, 64, 20), r.kroky.map { it.profil.paketB })
        assertEquals(KrokPruvodce.NicNepomuze(spp.copy(overeno = false)), r.konec)
    }

    @Test
    fun roztazeneZkusiSirkuJednouVratiJiAKonciRucnim() {
        val r = projdi(spp.copy(preskakovatPrazdne = true), OdpovedTisku.ROZTAZENE)
        assertEquals(
            listOf(ZmenaPruvodce.SIRKA, ZmenaPruvodce.PRESKAKOVANI, ZmenaPruvodce.PRIKAZ_RASTRU),
            r.kroky.map { it.zmena },
        )
        assertEquals(listOf(576, 384, 384), r.kroky.map { it.profil.sirkaBodu })
        assertEquals(listOf(48, 32, 32), r.kroky.map { it.profil.znakuNaRadek })
        val konec = assertIs<KrokPruvodce.RucniSirka>(r.konec).profil
        assertEquals(384 to 32, konec.sirkaBodu to konec.znakuNaRadek)
    }

    /** Zkusmá šířka obraz rozbila: další kroky už s ní nesmějí pokračovat. */
    @Test
    fun poZkusmeSirceSeNesmyslyANicVratiNaPuvodni() {
        val start = spp.copy(preskakovatPrazdne = true)
        for (odpoved in listOf(OdpovedTisku.NESMYSLY, OdpovedTisku.NIC_NEVYJELO)) {
            val siroky = zkus(start, OdpovedTisku.ROZTAZENE, HistoriePruvodce())
            assertEquals(576, siroky.profil.sirkaBodu)
            val dalsi = zkus(siroky.profil, odpoved, siroky.historie)
            assertEquals(ZmenaPruvodce.PRESKAKOVANI, dalsi.zmena)
            assertEquals(start.copy(preskakovatPrazdne = false, overeno = false), dalsi.profil)
        }
    }

    /** Useknutí může být i s novou šířkou správně; po neúspěchu se vrátí celý výchozí profil. */
    @Test
    fun poZkusmeSirceUseknuteKonciVychozimProfilem() {
        var k = zkus(spp, OdpovedTisku.ROZTAZENE, HistoriePruvodce())
        while (true) {
            val rozpracovany = k.profil.copy(mozneRozpracovano = true)
            val dalsi = PruvodceTisku.dalsiKrok(rozpracovany, OdpovedTisku.USEKNUTE, k.historie)
            if (dalsi !is KrokPruvodce.Zkusit) {
                assertEquals(KrokPruvodce.NicNepomuze(spp.copy(overeno = false, mozneRozpracovano = true)), dalsi)
                break
            }
            assertEquals(576, dalsi.profil.sirkaBodu)
            k = dalsi
        }
    }

    @Test
    fun vychoziProfilJineTiskarnySeNevrati() {
        val h = HistoriePruvodce(vychozi = ble)
        val text = spp.copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)
        val konec = PruvodceTisku.dalsiKrok(text, OdpovedTisku.NIC_NEVYJELO, h)
        assertEquals(KrokPruvodce.NicNepomuze(text.copy(overeno = false)), konec)
    }

    private fun zkus(p: ProfilTiskarny, odpoved: OdpovedTisku, h: HistoriePruvodce) =
        assertIs<KrokPruvodce.Zkusit>(PruvodceTisku.dalsiKrok(p, odpoved, h))

    @Test
    fun roztazeneZ80MmZkusi58Mm() {
        val k = PruvodceTisku.dalsiKrok(spp.copy(sirkaBodu = 576), OdpovedTisku.ROZTAZENE, HistoriePruvodce())
        assertEquals(384, assertIs<KrokPruvodce.Zkusit>(k).profil.sirkaBodu)
    }

    @Test
    fun textovyRezimNezkousiPrikazyRastru() {
        val text = spp.copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)
        for (odpoved in OdpovedTisku.entries - OdpovedTisku.V_PORADKU) {
            assertTrue(projdi(text, odpoved).kroky.none { it.zmena == ZmenaPruvodce.PRIKAZ_RASTRU }, "$odpoved")
        }
    }

    /** Libovolné střídání odpovědí skončí: kroků, které něco mění, je omezeně. */
    @Test
    fun stridaniOdpovediNecykli() {
        val odpovedi = OdpovedTisku.entries - OdpovedTisku.V_PORADKU
        repeat(200) { beh ->
            val nahoda = Random(beh)
            var p = if (beh % 2 == 0) spp else ble
            var h = HistoriePruvodce()
            var zmen = 0
            repeat(300) {
                val k = PruvodceTisku.dalsiKrok(p, odpovedi.random(nahoda), h)
                if (k is KrokPruvodce.Zkusit) {
                    p = k.profil
                    h = k.historie
                    zmen++
                }
            }
            assertTrue(zmen < MAX_KROKU, "běh $beh: $zmen změn")
        }
    }

    @Test
    fun zrychleni() {
        val rychly = PruvodceTisku.zrychli(spp)!!
        assertEquals(spp.copy(preskakovatPrazdne = true, overeno = false), rychly)
        assertNull(PruvodceTisku.zrychli(rychly))
        assertNull(PruvodceTisku.zrychli(spp.copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)))
        assertEquals(360, PruvodceTisku.zrychli(ble)!!.paketB)
    }

    @Test
    fun zrychleniBleNejdrivBlokPakPreskakovani() {
        val blok = assertNotNull(PruvodceTisku.zrychli(ble))
        assertEquals(ble.copy(paketB = 360, overeno = false), blok, "první krok mění jen blok")
        val preskakovani = assertNotNull(PruvodceTisku.zrychli(blok))
        assertEquals(blok.copy(preskakovatPrazdne = true), preskakovani)
        assertNull(PruvodceTisku.zrychli(preskakovani))
        // od 180 B už se blok nemění
        assertEquals(180, PruvodceTisku.zrychli(ble.copy(paketB = 180))!!.paketB)
        assertEquals(360, PruvodceTisku.zrychli(ble.copy(paketB = 179))!!.paketB)
        assertEquals(500, PruvodceTisku.zrychli(ble.copy(paketB = 500))!!.paketB)
    }

    @Test
    fun nedostupnyBlokSeVynechaAZapnePreskakovani() {
        val p = assertNotNull(PruvodceTisku.zrychli(ble, blokNedostupny = true))
        assertEquals(ble.copy(preskakovatPrazdne = true, overeno = false), p, "blok se nezvětší")
        assertNull(PruvodceTisku.zrychli(p, blokNedostupny = true))
    }

    @Test
    fun cilBlokuPodleTypuZapisu() {
        val bezOdezvy = ble.sCilem(cil.copy(sOdezvou = false))
        assertEquals(180, PruvodceTisku.zrychli(bezOdezvy)!!.paketB)
        assertEquals(180, PruvodceTisku.zrychli(ble.copy(ble = null))!!.paketB, "cíl ještě neznáme")
    }

    @Test
    fun trvalaNabidkaZrychleni() {
        val overeny = ble.copy(overeno = true)
        fun nabidnout(p: ProfilTiskarny, lze: Boolean = false, selhalo: Boolean = false, nedostupny: Boolean = false) =
            NabidkaZrychleni.nabidnout(p, lze, selhalo, nedostupny)

        assertTrue(nabidnout(overeny), "po 20 B")
        assertFalse(nabidnout(ble), "neověřený")
        assertFalse(nabidnout(overeny.copy(prodlevaMs = 25)), "průvodce tisk zpomalil")
        val bezOdezvy = overeny.sCilem(cil.copy(sOdezvou = false)).copy(overeno = true)
        assertFalse(nabidnout(bezOdezvy), "bez odezvy to z prodlevy poznat nejde")
        assertTrue(nabidnout(bezOdezvy, lze = true), "hned po „V pořádku“ jako dřív")
        assertFalse(nabidnout(overeny, selhalo = true))
        assertTrue(nabidnout(overeny, nedostupny = true), "bez většího bloku rovnou přeskakování")
        assertTrue(nabidnout(overeny, lze = true, nedostupny = true))
        val bezPreskakovani = overeny.copy(posunEscJ = PosunEscJ.NESEDI)
        assertFalse(nabidnout(bezPreskakovani, lze = true, nedostupny = true), "bez bloku a s NESEDI není co")
        // s větším blokem jen u pomalého tisku
        val vetsi = overeny.copy(paketB = 200)
        assertFalse(nabidnout(vetsi))
        assertTrue(nabidnout(vetsi.copy(zmerenoBps = 500)))
        assertTrue(nabidnout(vetsi.copy(zmerenoBps = 500), nedostupny = true), "přeskakování blok nemění")
        // SPP beze změny: jen po „V pořádku“
        assertFalse(nabidnout(spp.copy(zmerenoBps = 500)))
        assertTrue(nabidnout(spp, lze = true))
    }

    @Test
    fun navratKDiakriticeSVetsimBlokem() {
        val text = ble.copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY, overeno = true)
        fun zpet(p: ProfilTiskarny, selhalo: Boolean = false, nedostupny: Boolean = false) =
            NabidkaZrychleni.sDiakritikouSBlokem(p, selhalo, nedostupny)

        assertEquals(text.copy(rezim = RezimTisku.RASTR, paketB = 360, overeno = false), zpet(text))
        // ručně zapnuté přeskakování zůstane jen s ověřenou jednotkou
        val preskakuje = text.copy(preskakovatPrazdne = true)
        assertFalse(zpet(preskakuje)!!.preskakovatPrazdne)
        assertTrue(zpet(preskakuje.copy(posunEscJ = PosunEscJ.SEDI))!!.preskakovatPrazdne)
        assertNull(zpet(text, selhalo = true))
        assertNull(zpet(text, nedostupny = true))
        assertNull(zpet(text.copy(paketB = 180)))
        assertNull(zpet(text.copy(prodlevaMs = 25)))
        assertNull(zpet(text.sCilem(cil.copy(sOdezvou = false))))
        assertNull(zpet(spp.copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)))
    }

    @Test
    fun zrychleniUTiskarnyKdeJednotkaNesediNezapneVynechavani() {
        val nesedi = spp.copy(posunEscJ = PosunEscJ.NESEDI)
        assertNull(PruvodceTisku.zrychli(nesedi), "u SPP není jiné zrychlení")
        val bleNesedi = ble.copy(posunEscJ = PosunEscJ.NESEDI, paketB = 20)
        val rychly = assertNotNull(PruvodceTisku.zrychli(bleNesedi))
        assertFalse(rychly.preskakovatPrazdne)
        assertEquals(360, rychly.paketB, "u BLE jen větší blok")
        assertNull(PruvodceTisku.zrychli(rychly), "po bloku už s touto jednotkou nic")
        assertNull(PruvodceTisku.zrychli(bleNesedi, blokNedostupny = true))
        // ověřená jednotka přeskakování povolí jako dřív
        assertTrue(PruvodceTisku.zrychli(spp.copy(posunEscJ = PosunEscJ.SEDI))!!.preskakovatPrazdne)
        // už zapnuté ruční přeskakování zrychlení nevypíná
        assertTrue(PruvodceTisku.zrychli(bleNesedi.copy(preskakovatPrazdne = true))!!.preskakovatPrazdne)
    }

    @Test
    fun odhadDobyUctenky() {
        assertNull(PruvodceTisku.odhadSekund(spp))
        // 800 řádků × 48 B = 38 400 B
        assertEquals(40, PruvodceTisku.odhadSekund(spp.copy(zmerenoBps = 960)))
        assertEquals(27, PruvodceTisku.odhadSekund(spp.copy(zmerenoBps = 960, preskakovatPrazdne = true)))
        val text = spp.copy(zmerenoBps = 960, rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)
        assertEquals(2, PruvodceTisku.odhadSekund(text))
        assertTrue(PruvodceTisku.jePomaly(spp.copy(zmerenoBps = 3_000)))
        assertFalse(PruvodceTisku.jePomaly(spp.copy(zmerenoBps = 3_840)))
        assertFalse(PruvodceTisku.jePomaly(text))
    }

    private companion object {
        const val MAX_KROKU = 20
    }
}
