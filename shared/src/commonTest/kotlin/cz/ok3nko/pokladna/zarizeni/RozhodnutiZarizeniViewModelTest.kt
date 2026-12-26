@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.zarizeni

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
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
import kotlinx.coroutines.CompletableDeferred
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
    private class S(val vm: RozhodnutiZarizeniViewModel, val j: FakeJadro, val relace: ProdejRelace) {
        fun nastav(r: RozhodnutiZarizeni?) {
            j.rozhodnutiFlow.value = r
        }

        val dialog: DialogZarizeniUi? get() = vm.stav.value
    }

    private fun TestScope.sestav(): S {
        val j = FakeJadro()
        val z = FakeZdroj(j)
        val relace = ProdejRelace(z, backgroundScope)
        return S(RozhodnutiZarizeniViewModel(z, relace, Random(1)), j, relace)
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

    /**
     * iPhone (docs/54 R-Z1): zadaná čísla se do volby dostanou až tlačítkem; do té doby Z zvolit nejde a po něm se
     * potvrzuje znovu. Neplatné číslo účtenky volbu nezmění; opakované načtení použitá čísla neztratí.
     */
    @Test
    fun naIPhonuJdeZadatDrivejsiCisla() = testVm {
        val s = sestav()
        s.j.zarizeni.volba = VolbaZ(emptyList(), listOf(Neuplnost.TrezorMuzeBytStary), listOf(2, 5))
        s.nastav(rozhodnuti(DuvodRozhodnuti.OBNOVA))
        assertNull(assertNotNull(s.dialog).vybraneZ)
        s.vm.vyberZ(5)
        s.vm.potvrdNeuplnou(true)
        assertTrue(assertNotNull(s.dialog).lzeZvolit)
        s.vm.zmenPosledniCislo("27 4000 01")
        assertEquals("27400001", s.dialog?.posledniCislo)
        assertFalse(assertNotNull(s.dialog).lzeZvolit, "nepoužitá čísla by se zahodila")
        s.vm.pouzijUdaje()
        assertEquals(true, s.dialog?.posledniNeplatne)
        assertEquals(1, s.j.zarizeni.nactenoRucne.size, "neplatné číslo volbu nenačte")
        s.vm.zmenPosledniCislo("2740000123")
        s.vm.zmenDrivePouzitaZ("3x13")
        s.vm.pouzijUdaje()
        val ocekavane = RucniVylouceni(setOf(1, 3), "2740000123")
        assertEquals(ocekavane, s.j.zarizeni.nactenoRucne.last())
        val d = assertNotNull(s.dialog)
        assertFalse(d.posledniNeplatne)
        assertNull(d.vybraneZ)
        assertFalse(d.potvrzeniNeuplne, "nová volba = nové potvrzení")
        s.vm.nactiZnovu()
        assertEquals(ocekavane, s.j.zarizeni.nactenoRucne.last())
        s.vm.vyberZ(5)
        s.vm.potvrdNeuplnou(true)
        s.vm.zvolZ()
        assertEquals(5, s.j.zarizeni.zvolenoZ.single().z)
    }

    /** Android: vstup čísel dialog nenabízí a volba se čte vždy bez ručního vyloučení. */
    @Test
    fun bezStarsihoTrezoruSeCislaNezadavaji() = testVm {
        val s = sestav()
        s.nastav(rozhodnuti(DuvodRozhodnuti.OBNOVA))
        s.vm.zmenPosledniCislo("2740000123")
        s.vm.zmenDrivePouzitaZ("4")
        s.vm.pouzijUdaje()
        assertEquals(listOf(RucniVylouceni()), s.j.zarizeni.nactenoRucne)
        assertTrue(assertNotNull(s.dialog).lzeZvolit)
    }

    /** iPhone s načtenou volbou bez zadaných čísel (jen Z z [volna], potvrzuje se vždy). */
    private fun S.iPhone(vararg volna: Int, duvod: DuvodRozhodnuti = DuvodRozhodnuti.OBNOVA) {
        j.zarizeni.volba = VolbaZ(emptyList(), listOf(Neuplnost.TrezorMuzeBytStary), volna.toList())
        nastav(rozhodnuti(duvod))
    }

    /** Selhání načtení se zadanými čísly: Z zvolit nejde, čísla zůstanou a opakování je pošle znovu. */
    @Test
    fun selhaneNacteniSCislyJdeZopakovat() = testVm {
        val s = sestav()
        s.iPhone(2, 5)
        assertFalse(assertNotNull(s.dialog).nacteniSCislySelhalo, "načtená volba")
        val volba = s.j.zarizeni.volba
        s.vm.zmenDrivePouzitaZ("3")
        s.vm.zmenPosledniCislo("2740000123")
        s.j.zarizeni.volba = null
        s.vm.pouzijUdaje()
        val ocekavane = RucniVylouceni(setOf(3), "2740000123")
        repeat(2) { pokus ->
            val d = assertNotNull(s.dialog)
            assertTrue(d.nacteniSCislySelhalo, "pokus $pokus")
            assertFalse(d.lzeZvolit)
            assertEquals(HlaskaZarizeni.NEAKTUALNI, d.hlaska)
            assertEquals("3" to "2740000123", d.drivePouzitaZ to d.posledniCislo)
            assertEquals(ocekavane, s.j.zarizeni.nactenoRucne.last())
            if (pokus == 0) s.vm.nactiZnovu()
        }
        // bez volby se vstup nemění: opakování jde s ověřenými čísly
        s.vm.zmenPosledniCislo("1")
        s.vm.pouzijUdaje()
        assertEquals(3, s.j.zarizeni.nactenoRucne.size)
        s.j.zarizeni.volba = volba
        s.vm.nactiZnovu()
        assertEquals(ocekavane, s.j.zarizeni.nactenoRucne.last())
        val d = assertNotNull(s.dialog)
        assertFalse(d.nacteniSCislySelhalo)
        assertFalse(d.udajeNepouzite)
        assertFalse(d.potvrzeniNeuplne)
        s.vm.vyberZ(5)
        s.vm.potvrdNeuplnou(true)
        assertTrue(assertNotNull(s.dialog).lzeZvolit)
    }

    /** Použitá čísla jde vymazat: volba se načte znovu bez ručního vyloučení. */
    @Test
    fun vymazanaCislaSeNepouziji() = testVm {
        val s = sestav()
        s.iPhone(2, 5)
        s.vm.zmenDrivePouzitaZ("3")
        s.vm.pouzijUdaje()
        assertEquals(RucniVylouceni(setOf(3)), s.j.zarizeni.nactenoRucne.last())
        s.vm.zmenDrivePouzitaZ("")
        assertTrue(assertNotNull(s.dialog).udajeNepouzite, "volba ještě vylučuje 3")
        s.vm.pouzijUdaje()
        assertEquals(RucniVylouceni(), s.j.zarizeni.nactenoRucne.last())
        assertEquals(3, s.j.zarizeni.nactenoRucne.size)
        s.vm.pouzijUdaje() // nic nového: volba se znovu nenačítá
        assertEquals(3, s.j.zarizeni.nactenoRucne.size)
    }

    /** Vstup čísel během načítání a během zápisu volby se ignoruje. */
    @Test
    fun behemPraceSeCislaNemeni() = testVm {
        val s = sestav()
        s.iPhone(2, 5)
        s.vm.zmenDrivePouzitaZ("3")
        val nacti = CompletableDeferred<Unit>()
        s.j.zarizeni.branaNacti = nacti
        s.vm.pouzijUdaje()
        var d = assertNotNull(s.dialog)
        assertTrue(d.prace)
        assertFalse(d.nacteniSCislySelhalo, "načítání není selhání")
        s.vm.zmenDrivePouzitaZ("37")
        s.vm.zmenPosledniCislo("2740000123")
        s.vm.pouzijUdaje()
        assertEquals(2, s.j.zarizeni.nactenoRucne.size)
        nacti.complete(Unit)
        d = assertNotNull(s.dialog)
        assertFalse(d.prace)
        assertEquals("3" to "", d.drivePouzitaZ to d.posledniCislo)

        val zvol = CompletableDeferred<Unit>()
        s.j.zarizeni.branaZvol = zvol
        s.vm.vyberZ(5)
        s.vm.potvrdNeuplnou(true)
        s.vm.zvolZ()
        assertTrue(assertNotNull(s.dialog).prace)
        s.vm.zmenDrivePouzitaZ("5")
        s.vm.zmenPosledniCislo("2750000001")
        s.vm.pouzijUdaje()
        s.vm.zvolZ() // druhé klepnutí
        zvol.complete(Unit)
        d = assertNotNull(s.dialog)
        assertEquals("3" to "", d.drivePouzitaZ to d.posledniCislo)
        assertEquals(2, s.j.zarizeni.nactenoRucne.size)
        assertEquals(5, s.j.zarizeni.zvolenoZ.single().z)
    }

    /** Nové rozhodnutí začíná bez čísel; doběhlé načtení starého rozhodnutí do něj nezasáhne. */
    @Test
    fun noveRozhodnutiVymazeZadanaCisla() = testVm {
        val s = sestav()
        s.iPhone(2, 5)
        s.vm.zmenDrivePouzitaZ("3")
        s.vm.zmenPosledniCislo("2740000123")
        val stare = CompletableDeferred<Unit>()
        s.j.zarizeni.branaNacti = stare
        s.vm.pouzijUdaje()
        s.j.zarizeni.branaNacti = null
        s.iPhone(6, 7, duvod = DuvodRozhodnuti.RESTART_RADY)
        assertEquals(RucniVylouceni(), s.j.zarizeni.nactenoRucne.last())
        s.j.zarizeni.volba = VolbaZ(emptyList(), emptyList(), listOf(1))
        stare.complete(Unit)
        val d = assertNotNull(s.dialog)
        assertEquals(DuvodRozhodnuti.RESTART_RADY, d.duvod)
        assertEquals("" to "", d.drivePouzitaZ to d.posledniCislo)
        assertEquals("" to "", d.drivePouzitaZNactena to d.posledniCisloNactene)
        assertFalse(d.posledniNeplatne)
        assertEquals(listOf(6, 7), d.volba?.volnaZ)
    }

    /** `Neaktualni` po `zvolZ` načte volbu znovu se zadanými čísly a chce nový výběr i potvrzení. */
    @Test
    fun neaktualniVolbaSeNacteZnovuSCisly() = testVm {
        val s = sestav()
        s.iPhone(2, 5)
        s.vm.zmenDrivePouzitaZ("3")
        s.vm.pouzijUdaje()
        s.vm.vyberZ(5)
        s.vm.potvrdNeuplnou(true)
        s.j.zarizeni.zvolVysledek = ZmenaZVysledek.Neaktualni
        s.vm.zvolZ()
        assertEquals(3, s.j.zarizeni.nactenoRucne.size)
        assertEquals(RucniVylouceni(setOf(3)), s.j.zarizeni.nactenoRucne.last())
        val d = assertNotNull(s.dialog)
        assertNull(d.vybraneZ)
        assertFalse(d.potvrzeniNeuplne)
        assertEquals(HlaskaZarizeni.NEAKTUALNI, d.hlaska)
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
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, s.dialog?.duvod)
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
        // „Ne, nepřišla“ nejdřív potvrzovací dialog; bez potvrzení se nic neděje
        assertTrue(assertNotNull(s.dialog).potvrzeniNe)
        assertEquals(FazeDialogu.QR_OTAZKA, s.dialog?.faze)
        s.vm.zavriPotvrzeniNe()
        assertFalse(assertNotNull(s.dialog).potvrzeniNe)
        s.vm.qrNe()
        s.vm.potvrdQrNe()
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
        s.vm.potvrdQrNe()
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
        s.j.prodej.zaplaceno = ProdejVysledek.Chyba("x", plneUloziste = true)
        s.vm.qrAno()
        assertEquals(HlaskaZarizeni.QR_PLNE_ULOZISTE, s.dialog?.hlaska)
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
        assertEquals(FazeDialogu.CTENI_SELHALO, s.dialog?.faze)
        assertNull(s.dialog?.volba)
        s.vm.zvolZ()
        assertTrue(s.j.zarizeni.zvolenoZ.isEmpty())
        s.j.prodej.otevrenaVynucena = null
        s.vm.zkusZnovuCteni()
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    @Test
    fun selhaniCteniPokladnyJeChybovaFazeFailClosed() = testVm {
        val s = sestav()
        s.j.cteniPokladny = cz.ok3nko.pokladna.jadro.CtenaPokladna.Nedostupna
        s.nastav(rozhodnuti(DuvodRozhodnuti.NOVA_DB))
        assertEquals(FazeDialogu.CTENI_SELHALO, s.dialog?.faze)
        assertEquals("", s.dialog?.idPokl)
        assertNull(s.dialog?.volba)
        s.vm.zvolZ()
        assertTrue(s.j.zarizeni.zvolenoZ.isEmpty())
        s.j.cteniPokladny = cz.ok3nko.pokladna.jadro.CtenaPokladna.Existuje(
            cz.ok3nko.pokladna.core.UdajePokladny("CZ12345678", 1, "MOBIL-ABCD", 3_000),
        )
        s.vm.zkusZnovuCteni()
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
        assertEquals("MOBIL-ABCD", s.dialog?.idPokl)
    }

    @Test
    fun bezPokladnyDialogNevznikaOnboardingVoliSam() = testVm {
        val s = sestav()
        s.j.cteniPokladny = cz.ok3nko.pokladna.jadro.CtenaPokladna.Zadna
        s.nastav(rozhodnuti(DuvodRozhodnuti.NOVA_DB))
        assertNull(s.dialog)
        assertTrue(s.j.zarizeni.nactenoR.isEmpty())
    }

    @Test
    fun volbaSeNacitaSRozhodnutimVyslovne() = testVm {
        val s = sestav()
        val r = rozhodnuti(DuvodRozhodnuti.NOVA_DB)
        s.nastav(r)
        assertTrue(s.j.zarizeni.nactenoR.single() === r)
    }

    @Test
    fun k1UzVyrizenoZnovuNacteRezervaci() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.zaplaceno = ProdejVysledek.UzVyrizeno("2810000001")
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        val pred = s.j.prodej.pocetOtevrena
        s.j.prodej.rezervace = null // mezitím vyřízena jinde
        s.vm.qrAno()
        assertTrue(s.j.prodej.pocetOtevrena > pred) // rezervace se načetla znovu
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    @Test
    fun bezPokladnyJenUNovaDbMizi() = testVm {
        val s = sestav()
        s.j.cteniPokladny = cz.ok3nko.pokladna.jadro.CtenaPokladna.Zadna
        s.nastav(rozhodnuti(DuvodRozhodnuti.JINA_INSTALACE))
        assertEquals(FazeDialogu.CTENI_SELHALO, s.dialog?.faze) // nekonzistence → fail-closed
    }

    @Test
    fun novyRozhodnutiVynulujeStareVerdiktyCasuAOdpovedK1() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrNe() // potvrzení „Ne“ + kombinovaná → přes stisk; tady čistá QR: jen dialog
        s.vm.zavriPotvrzeniNe()
        s.vm.qrAno()
        assertTrue(assertNotNull(s.dialog).cas.lzePotvrdit)
        // rozhodnutí zanikne a vznikne nové: starý verdikt nesmí být potvrditelný
        s.nastav(null)
        s.j.prodej.blokaceCasu = null
        s.j.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        assertFalse(assertNotNull(s.dialog).cas.lzePotvrdit)
        s.vm.hodinySpravne() // bez verdiktu nevznikne dialog
        assertNull(s.dialog?.cas?.dialog)
        s.vm.casPotvrd()
        assertEquals(0, s.j.prodej.pocetPotvrdCas)
    }

    @Test
    fun k1NeverohodnyCasSTokenemNabidnePotvrzeniCasuAStiskSeZopakuje() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = true)
        s.j.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrAno()
        assertTrue(assertNotNull(s.dialog).cas.lzePotvrdit)
        // dialog z verdiktu bez `overCas` (za trvajícího rozhodnutí by ho `core` odmítl jako ZarizeniNeovereno)
        s.vm.hodinySpravne()
        val datum = assertNotNull(s.dialog?.cas?.dialog).datum
        s.vm.casVstup(datum)
        s.vm.casPotvrd()
        assertEquals(1, s.j.prodej.pocetPotvrdCas)
        assertEquals(2, s.j.prodej.pocetZaplaceno) // stisk se po potvrzení času zopakoval
        assertEquals(FazeDialogu.VOLBA, s.dialog?.faze)
    }

    @Test
    fun k1NeverohodnyCasBezTokenuJenHlaska() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.blokaceCasu = TestovaciTovarny.neverohodnyCas(potvrditLze = false)
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        s.vm.qrAno()
        assertEquals(HlaskaZarizeni.QR_NEZAPSANO, s.dialog?.hlaska)
        assertFalse(assertNotNull(s.dialog).cas.lzePotvrdit)
    }

    @Test
    fun zapsanyStiskAZvolZZvednouZmenuRezervace() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace()
        s.j.prodej.zaplaceno = ProdejVysledek.RestartRady
        s.nastav(rozhodnuti(DuvodRozhodnuti.RESTART_RADY))
        val pred = s.relace.zmenaRezervace.value
        s.vm.qrAno()
        val poStisku = s.relace.zmenaRezervace.value
        assertTrue(poStisku > pred)
        s.vm.zvolZ()
        assertTrue(s.relace.zmenaRezervace.value > poStisku)
    }

    @Test
    fun zvolZVyzadujePotvrzeniZapneZaskrtavatkoUUplneVolby() = testVm {
        val s = sestav()
        s.j.zarizeni.zvolVysledek = ZmenaZVysledek.VyzadujePotvrzeni
        s.nastav(rozhodnuti(DuvodRozhodnuti.NOVA_DB))
        assertFalse(assertNotNull(s.dialog).vyzadujePotvrzeni)
        s.vm.zvolZ()
        assertEquals(HlaskaZarizeni.VYZADUJE_POTVRZENI, s.dialog?.hlaska)
        assertTrue(assertNotNull(s.dialog).potvrzeniVyzadovano)
        assertFalse(assertNotNull(s.dialog).lzeZvolit) // bez zaškrtnutí nejde
        s.vm.potvrdNeuplnou(true)
        assertTrue(assertNotNull(s.dialog).lzeZvolit)
        s.j.zarizeni.zvolVysledek = ZmenaZVysledek.Zmeneno(true)
        s.vm.zvolZ()
        assertTrue(s.j.zarizeni.zvolenoZ.last().odpovedi.potvrzeniNeuplne)
    }

    /** docs/50 kap. 4.4: „originál prodává dál“ načte otevřenou rezervaci kvůli upozornění na hotovost. */
    @Test
    fun klonSOriginalemKteryProdavaNactiKombinovanouRezervaci() = testVm {
        val s = sestav()
        s.j.prodej.rezervace = rezervace(castkaQr = 6_000, celkem = 10_000)
        s.nastav(rozhodnuti(DuvodRozhodnuti.JINA_INSTALACE))
        assertNull(s.dialog?.qr)
        s.vm.odpovedPuvodniProdava(true)
        assertEquals(Halere(4_000), s.dialog?.qr?.castHotove)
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
