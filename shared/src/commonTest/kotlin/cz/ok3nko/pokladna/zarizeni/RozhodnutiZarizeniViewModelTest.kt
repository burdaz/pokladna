@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.zarizeni

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.VolbaZ
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.test.TestScope
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** U10a: dialog klonu a K1 (docs/36 kap. 2.5). */
class RozhodnutiZarizeniViewModelTest {
    private class S(val vm: RozhodnutiZarizeniViewModel, val j: FakeJadro) {
        fun nastav(r: RozhodnutiZarizeni?) {
            j.rozhodnutiFlow.value = r
        }

        val dialog: DialogZarizeniUi? get() = vm.stav.value
    }

    private fun TestScope.sestav(): S {
        val j = FakeJadro()
        val z = FakeZdroj(j)
        return S(RozhodnutiZarizeniViewModel(z, ProdejRelace(z, backgroundScope), Random(1)), j)
    }

    private fun rozhodnuti(d: DuvodRozhodnuti, puvodniTelefon: Boolean = false) =
        TestovaciTovarny.rozhodnutiZarizeni(duvod = d, puvodniTelefonPovolen = puvodniTelefon)

    private fun rezervace(castkaQr: Long = 10_000, celkem: Long = 10_000) =
        QrRezervace("2710000007", Halere(castkaQr), Halere(celkem), 1_800_000_000L)

    @Test
    fun bezRozhodnutiNeniDialog() = testVm {
        val s = sestav()
        assertNull(s.dialog)
        s.nastav(rozhodnuti(DuvodRozhodnuti.NOVA_DB))
        assertNotNull(s.dialog)
        s.nastav(null)
        assertNull(s.dialog)
    }

    @Test
    fun kazdyDuvodMaDialogSVychozimJinymTelefonem() = testVm {
        listOf(DuvodRozhodnuti.NOVA_DB, DuvodRozhodnuti.JINA_INSTALACE, DuvodRozhodnuti.ZNACKA_CHYBI).forEach {
            val s = sestav()
            val r = rozhodnuti(it, puvodniTelefon = it == DuvodRozhodnuti.ZNACKA_CHYBI)
            s.nastav(r)
            val d = assertNotNull(s.dialog, it.name)
            assertEquals(FazeDialogu.VOLBA, d.faze, it.name)
            assertTrue(d.jinyTelefon, "výchozí „Jiný telefon“ ($it)")
            assertNull(d.puvodniProdava, it.name)
            assertNotNull(d.volba, it.name)
            assertEquals(1, s.j.zarizeni.nactenoRucne.size, it.name)
        }
    }

    @Test
    fun restartRadyBezRezervaceJdeRovnoNaVolbu() = testVm {
        val s = sestav()
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
        assertEquals(0, s.j.prodej.pocetZaplaceno)
    }

    @Test
    fun klonVyzadujeOdpovedOPuvodnimTelefonuANoveIdPokl() = testVm {
        val s = sestav()
        s.nastav(rozhodnuti(DuvodRozhodnuti.JINA_INSTALACE))
        s.vm.vyberZ(3)
        assertFalse(assertNotNull(s.dialog).lzeZvolit) // chybí „Prodává se na původním dál?“
        s.vm.odpovedPuvodniProdava(true)
        val d = assertNotNull(s.dialog)
        assertTrue(d.lzeZvolit)
        assertTrue(d.idPokl.startsWith("MOBIL-")) // originál prodává dál → nabídnuto nové ID pokladny
        s.vm.zvolZ()
        val v = s.j.zarizeni.zvolenoZ.single()
        assertEquals(3, v.z)
        assertEquals(true, v.odpovedi.puvodniProdava)
        assertEquals(d.idPokl, v.idPokl)
    }

    @Test
    fun nonKlonNepotrebujeOdpovedOKlonu() = testVm {
        val s = sestav()
        s.nastav(rozhodnuti(DuvodRozhodnuti.NOVA_DB))
        assertTrue(assertNotNull(s.dialog).lzeZvolit)
        s.vm.zvolZ()
        assertNull(s.j.zarizeni.zvolenoZ.single().odpovedi.puvodniProdava)
    }

    @Test
    fun neuplnaVolbaPotrebujePotvrzeniAZNavrhNema() = testVm {
        val s = sestav()
        s.j.zarizeni.volba = VolbaZ(emptyList(), listOf(Neuplnost.HodinyNeverohodne), listOf(2, 5))
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        assertNull(assertNotNull(s.dialog).vybraneZ)
        s.vm.vyberZ(5)
        assertFalse(assertNotNull(s.dialog).lzeZvolit)
        s.vm.potvrdNeuplnou(true)
        assertTrue(assertNotNull(s.dialog).lzeZvolit)
        s.vm.zvolZ()
        assertEquals(true, s.j.zarizeni.zvolenoZ.single().odpovedi.potvrzeniNeuplne)
    }

    @Test
    fun vsechnyVysledkyZvolZMajiHlasku() = testVm {
        val ocekavano = mapOf(
            ZmenaZVysledek.Neaktualni to HlaskaZarizeni.NEAKTUALNI,
            ZmenaZVysledek.ZNeniVolne to HlaskaZarizeni.Z_NENI_VOLNE,
            ZmenaZVysledek.VyzadujePotvrzeni to HlaskaZarizeni.VYZADUJE_POTVRZENI,
            ZmenaZVysledek.ZVycerpano to HlaskaZarizeni.Z_VYCERPANO,
            ZmenaZVysledek.IdPoklMusiBytNove to HlaskaZarizeni.ID_POKL_MUSI_BYT_NOVE,
            ZmenaZVysledek.ZnackaNezapsana to HlaskaZarizeni.ZNACKA_NEZAPSANA,
            ZmenaZVysledek.NeverohodnyCas(DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH) to HlaskaZarizeni.NEVEROHODNY_CAS,
            ZmenaZVysledek.NeplatneUdaje(listOf("idPokl")) to HlaskaZarizeni.NEPLATNE_UDAJE,
            ZmenaZVysledek.Nepovoleno to HlaskaZarizeni.NEPOVOLENO,
            ZmenaZVysledek.Zavreno to HlaskaZarizeni.ZAVRENO,
            ZmenaZVysledek.Chyba("X") to HlaskaZarizeni.CHYBA,
        )
        ocekavano.forEach { (vysledek, hlaska) ->
            val s = sestav()
            s.j.zarizeni.zvolVysledek = vysledek
            s.nastav(rozhodnuti(DuvodRozhodnuti.NOVA_DB))
            s.vm.zvolZ()
            // `Neaktualni` a `ZNeniVolne` navíc načtou volbu znovu (hláška zůstává)
            assertEquals(hlaska, s.dialog?.hlaska, vysledek.toString())
            assertFalse(assertNotNull(s.dialog).prace, vysledek.toString())
        }
    }

    @Test
    fun zmenenoZnamenaZeDialogMizi() = testVm {
        val s = sestav()
        s.nastav(rozhodnuti(DuvodRozhodnuti.NOVA_DB))
        s.vm.zvolZ()
        assertNull(assertNotNull(s.dialog).hlaska)
        // core po úspěchu vyprázdní rozhodnutí → dialog zmizí
        s.nastav(null)
        assertNull(s.dialog)
    }

    @Test
    fun jineRozhodnutiNahradiStarouVolbu() = testVm {
        val s = sestav()
        val r = rozhodnuti(DuvodRozhodnuti.NOVA_DB)
        s.nastav(r)
        s.nastav(rozhodnuti(DuvodRozhodnuti.JINA_INSTALACE)) // jiná instance = jiné rozhodnutí
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, s.dialog?.rozhodnuti?.duvod)
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    // --- potvrdPuvodniTelefon ---

    @Test
    fun puvodniTelefonJenPriPovolenemAPoPotvrzovacimDialogu() = testVm {
        val s = sestav()
        s.nastav(rozhodnuti(DuvodRozhodnuti.ZNACKA_CHYBI, puvodniTelefon = false))
        s.vm.vyberJinyTelefon(false) // není povoleno → zůstává „Jiný telefon“
        assertTrue(assertNotNull(s.dialog).jinyTelefon)
        s.vm.zeptejSeNaPuvodni()
        s.vm.potvrdPuvodniTelefon()
        assertEquals(0, s.j.zarizeni.pocetPuvodni)

        val povoleno = sestav()
        povoleno.nastav(rozhodnuti(DuvodRozhodnuti.ZNACKA_CHYBI, puvodniTelefon = true))
        assertTrue(assertNotNull(povoleno.dialog).jinyTelefon) // nikdy výchozí
        povoleno.vm.vyberJinyTelefon(false)
        // bez potvrzovacího dialogu se nic nezapíše
        povoleno.vm.potvrdPuvodniTelefon()
        assertEquals(0, povoleno.j.zarizeni.pocetPuvodni)
        povoleno.vm.zeptejSeNaPuvodni()
        assertTrue(assertNotNull(povoleno.dialog).potvrzeniPuvodni)
        povoleno.vm.zavriPotvrzeniPuvodni()
        povoleno.vm.potvrdPuvodniTelefon()
        assertEquals(0, povoleno.j.zarizeni.pocetPuvodni)
        povoleno.vm.zeptejSeNaPuvodni()
        povoleno.vm.potvrdPuvodniTelefon()
        assertEquals(1, povoleno.j.zarizeni.pocetPuvodni)
        assertNull(povoleno.dialog?.hlaska)
    }

    @Test
    fun puvodniTelefonVysledkyMajiHlasku() = testVm {
        val ocekavano = mapOf(
            PotvrzeniZarizeni.Neaktualni to HlaskaZarizeni.NEAKTUALNI,
            PotvrzeniZarizeni.Zavreno to HlaskaZarizeni.ZAVRENO,
            PotvrzeniZarizeni.Chyba("X") to HlaskaZarizeni.CHYBA,
        )
        ocekavano.forEach { (v, hlaska) ->
            val s = sestav()
            s.j.zarizeni.puvodniVysledek = v
            s.nastav(rozhodnuti(DuvodRozhodnuti.ZNACKA_CHYBI, puvodniTelefon = true))
            s.vm.vyberJinyTelefon(false)
            s.vm.zeptejSeNaPuvodni()
            s.vm.potvrdPuvodniTelefon()
            assertEquals(hlaska, s.dialog?.hlaska, v.toString())
        }
    }

    // --- K1: platba za otevřenou QR ---

    @Test
    fun k1AnoZapiseStiskPredVolbouZ() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        val d = assertNotNull(s.dialog)
        assertEquals(FazeDialogu.QR_OTAZKA, d.faze)
        assertEquals("2710000007", d.qr?.poradCis)
        assertTrue(s.j.zarizeni.zvolenoZ.isEmpty())
        s.vm.qrAno()
        assertEquals(listOf(Triple("2710000007", Halere(10_000), Halere(0))), s.j.prodej.zaplacenoVolani)
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
        // `zvolZ` ještě nešlo; až po stisku a volbě obsluhy
        assertTrue(s.j.zarizeni.zvolenoZ.isEmpty())
        s.vm.zvolZ()
        assertEquals(1, s.j.zarizeni.zvolenoZ.size)
    }

    @Test
    fun k1NevimJeStejneJakoAno() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrNevim()
        assertEquals(1, s.j.prodej.pocetZaplaceno)
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    @Test
    fun k1NeUCisteQrPropadneBezStiskuABezKarty() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrNe()
        assertEquals(0, s.j.prodej.pocetZaplaceno)
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
        assertNotNull(s.dialog?.volba)
    }

    @Test
    fun k1NeUKombinovanePlatbyVzdyPresStisk() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace(castkaQr = 6_000, celkem = 10_000)
        s.j.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrNe()
        assertEquals(listOf(Triple("2710000007", Halere(10_000), Halere(4_000))), s.j.prodej.zaplacenoVolani)
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    @Test
    fun k1NeverohodnyCasNepokracujeNaZvolZ() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas()
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrAno()
        val d = assertNotNull(s.dialog)
        assertEquals(FazeDialogu.QR_OTAZKA, d.faze)
        assertEquals(HlaskaZarizeni.QR_NEZAPSANO, d.hlaska)
        assertNull(d.volba)
        assertTrue(s.j.zarizeni.zvolenoZ.isEmpty())
        // hodiny opraveny → opakování projde
        s.j.prodej.blokaceCasu = null
        s.j.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.vm.qrAno()
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    @Test
    fun k1JinaChybaStiskuNepokracuje() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.zaplaceno = ProdejVysledek.DbNedostupna(ZdraviDb.OK)
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrAno()
        assertEquals(HlaskaZarizeni.QR_CHYBA, s.dialog?.hlaska)
        assertEquals(FazeDialogu.QR_OTAZKA, s.dialog?.faze)
    }

    @Test
    fun k1RezervaceJizNeniOtevrenaPokracujeNaVolbu() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.zaplaceno = ProdejVysledek.RezervaceNeplatna
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrAno()
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    @Test
    fun k1SelhaniCteniRezervaceBlokujeVolbuZ() = testVm {
        val s = sestav()
        s.j.prodej.otevrenaVynucena = ProdejVysledek.DbNedostupna(ZdraviDb.OK)
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        assertEquals(FazeDialogu.QR_CTENI_SELHALO, s.dialog?.faze)
        assertNull(s.dialog?.volba)
        s.vm.zvolZ()
        assertTrue(s.j.zarizeni.zvolenoZ.isEmpty())
        s.j.prodej.otevrenaVynucena = null
        s.vm.zkusZnovuRezervaci()
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    @Test
    fun k1JenProRestartRady() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.nastav(rozhodnuti(DuvodRozhodnuti.JINA_INSTALACE))
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
        assertEquals(0, s.j.prodej.pocetOtevrena)
        assertIs<DialogZarizeniUi>(s.dialog)
    }
}
