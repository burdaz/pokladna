@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.onboarding

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.konfigurace.InfoCertifikatu
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.VolbaZ
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavRelace
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Onboarding PRODUKCE (U10a, docs/36 kap. 2.5 a 6.6): zakládání DB, otázka „dříve“, volba Z, `zalozPokladnu`. */
class OnboardingProdukceTest {
    /** Fake relace: `Ok` nejde vyrobit bez `PokladnaCore`, proto `zalozEvidenci` přepne `FakeZdroj` na `Otevreno`. */
    private class FakeRelace(val zdroj: FakeZdroj, val jadro: FakeJadro?) : RelacePokladny {
        override val stav: StateFlow<StavRelace> = MutableStateFlow(StavRelace.ZadnaDb())
        override val prostredi: EetEnvironment = EetEnvironment.PRODUKCE
        val volani = mutableListOf<Zalozeni>()

        override suspend fun otevri(zalozeni: Zalozeni): OtevreniVysledek = OtevreniVysledek.NeocekavanaChyba("Test")

        override suspend fun zalozEvidenci(): Boolean {
            volani += Zalozeni.ZALOZIT
            if (jadro != null) zdroj.stavFlow.value = StavJadra.Otevreno(jadro)
            return jadro != null
        }
    }

    private class S(val vm: OnboardingViewModel, val j: FakeJadro, val relace: FakeRelace)

    private fun sestav(
        otevre: Boolean = true,
        certifikat: Boolean = true,
        odlozene: Boolean = false,
        iphone: Boolean = false,
    ): S {
        val j = FakeJadro().apply {
            cteniPokladny = CtenaPokladna.Zadna
            if (certifikat) certifikaty.aktivniInfo = InfoCertifikatu(1, "CZ99999999", 0, 1, "abcd", "CA")
        }
        val z = FakeZdroj(StavJadra.ZadnaDb(odlozene))
        val r = FakeRelace(z, j.takeIf { otevre })
        return S(OnboardingViewModel(z, Random(1), r, produkce = true, omezeneOdesilani = iphone), j, r)
    }

    /** Odpovědnost → údaje vyplněné → část Zařízení. */
    private fun S.kZarizeni() {
        vm.potvrdOdpovednost(true)
        vm.pokracujPoOdpovednosti()
        vm.nactiUdaje()
        vm.zmenIdJednotky("12")
        vm.uloz()
    }

    @Test
    fun dbSeZakladaAzPoPotvrzeniOdpovednostiAJenZalozit() = testVm {
        val s = sestav()
        // bez potvrzení odpovědnosti se nic neotevře
        s.vm.pokracujPoOdpovednosti()
        assertTrue(s.relace.volani.isEmpty())
        s.vm.potvrdOdpovednost(true)
        s.vm.pokracujPoOdpovednosti()
        assertEquals(listOf(Zalozeni.ZALOZIT), s.relace.volani)
        assertTrue(s.vm.stav.value.odpovednostHotova)
        assertFalse(s.vm.stav.value.evidenceNebezi)
        s.vm.odpovednostSpotrebovana()
        assertFalse(s.vm.stav.value.odpovednostHotova)
    }

    /** docs/54 Q11 A: bez obou potvrzení nejde dál a DB se nezaloží; žádné nemá výchozí hodnotu. */
    @Test
    fun naIphonuJePovinneIPotvrzeniOdesilani() = testVm {
        val s = sestav(iphone = true)
        assertTrue(s.vm.stav.value.potvrditOdesilani)
        assertFalse(s.vm.stav.value.odesilaniPotvrzeno)
        for ((odpovednost, odesilani) in listOf(false to false, true to false, false to true)) {
            s.vm.potvrdOdpovednost(odpovednost)
            s.vm.potvrdOdesilani(odesilani)
            assertFalse(s.vm.stav.value.lzePokracovat, "$odpovednost $odesilani")
            s.vm.pokracujPoOdpovednosti()
            assertTrue(s.relace.volani.isEmpty(), "$odpovednost $odesilani")
            assertFalse(s.vm.stav.value.odpovednostHotova)
        }
        s.vm.potvrdOdpovednost(true)
        assertTrue(s.vm.stav.value.lzePokracovat)
        s.vm.pokracujPoOdpovednosti()
        assertEquals(listOf(Zalozeni.ZALOZIT), s.relace.volani)
        assertTrue(s.vm.stav.value.odpovednostHotova)
    }

    @Test
    fun potvrzeniOdesilaniSeUkazeJenVProdukciNaIphonu() = testVm {
        assertFalse(sestav().vm.stav.value.potvrditOdesilani, "Android")
        val pg = OnboardingViewModel(FakeZdroj(FakeJadro()), Random(1), omezeneOdesilani = true)
        assertFalse(pg.stav.value.potvrditOdesilani, "playground na iPhonu")
        pg.potvrdOdpovednost(true)
        assertTrue(pg.stav.value.lzePokracovat)
    }

    @Test
    fun selhaniOtevreniJeEvidenceNebeziNikdyDalsiKrok() = testVm {
        val s = sestav(otevre = false)
        s.vm.potvrdOdpovednost(true)
        s.vm.pokracujPoOdpovednosti()
        assertTrue(s.vm.stav.value.evidenceNebezi)
        assertFalse(s.vm.stav.value.odpovednostHotova)
        assertFalse(s.vm.stav.value.prace)
    }

    @Test
    fun playgroundOdpovednostRovnoDalBezRelace() = testVm {
        val z = FakeZdroj(FakeJadro())
        val vm = OnboardingViewModel(z, Random(1))
        vm.potvrdOdpovednost(true)
        vm.pokracujPoOdpovednosti()
        assertTrue(vm.stav.value.odpovednostHotova)
        assertFalse(vm.stav.value.produkce)
    }

    @Test
    fun bezCertifikatuSeNeprejdeKZarizeni() = testVm {
        val s = sestav(certifikat = false)
        s.kZarizeni()
        assertEquals(false, s.vm.stav.value.certifikatAktivni)
        assertEquals(FazeUdaju.FORMULAR, s.vm.stav.value.faze)
    }

    @Test
    fun udajeVedouKZarizeniBezZapisuPokladny() = testVm {
        val s = sestav()
        s.kZarizeni()
        assertEquals("CZ99999999", s.vm.stav.value.formular.eic)
        assertEquals(FazeUdaju.ZARIZENI, s.vm.stav.value.faze)
        assertTrue(s.j.zarizeni.zalozeno.isEmpty())
        assertTrue(s.j.konfigurace.zalozeno.isEmpty())
        s.vm.zpetNaFormular()
        assertEquals(FazeUdaju.FORMULAR, s.vm.stav.value.faze)
    }

    @Test
    fun otazkaDriveNemaVychoziOdpovedAZakazujeNacteni() = testVm {
        val s = sestav()
        s.kZarizeni()
        assertNull(s.vm.stav.value.zarizeni.drivePouzivano)
        s.vm.nactiVolbu() // bez odpovědi se nic nenačte
        assertTrue(s.j.zarizeni.nactenoRucne.isEmpty())
        assertNull(s.vm.stav.value.zarizeni.volba)
    }

    @Test
    fun neVolbaZRuzneNavrhujeZ() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        val z = s.vm.stav.value.zarizeni
        val volba = assertNotNull(z.volba)
        val navrh = assertNotNull(z.vybraneZ)
        assertTrue(navrh in volba.volnaZ)
        assertEquals(1, s.j.zarizeni.nactenoRucne.size)
        assertTrue(s.j.zarizeni.nactenoRucne.single().drivePouzitaZ.isEmpty())
        assertTrue(z.lzeZalozit)
    }

    @Test
    fun ruceVyloucenaPredajiSeDoCore() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.odpovedDrive(true)
        s.vm.zmenDrivePouzitaZ("3x1,3")
        s.vm.zmenPosledniCislo("2713000001")
        s.vm.nactiVolbu()
        val r = s.j.zarizeni.nactenoRucne.single()
        assertEquals(setOf(1, 3), r.drivePouzitaZ)
        assertEquals("2713000001", r.posledniCislo)
    }

    @Test
    fun neplatneCisloUctenkySeNepredaCore() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.odpovedDrive(true)
        s.vm.zmenPosledniCislo("123")
        s.vm.nactiVolbu()
        assertTrue(s.vm.stav.value.zarizeni.posledniNeplatne)
        assertTrue(s.j.zarizeni.nactenoRucne.isEmpty())
    }

    @Test
    fun neaktualniVolbaJeHlaska() = testVm {
        val s = sestav()
        s.j.zarizeni.volba = null
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        assertEquals(VysledekUdaju.NEAKTUALNI, s.vm.stav.value.vysledek)
        assertNull(s.vm.stav.value.zarizeni.volba)
    }

    @Test
    fun neuplnaVolbaNenavrhneZAVyzadujePotvrzeni() = testVm {
        val s = sestav()
        s.j.zarizeni.volba = VolbaZ(emptyList(), listOf(Neuplnost.HodinyNeverohodne), listOf(2, 4))
        s.kZarizeni()
        s.vm.odpovedDrive(true)
        s.vm.nactiVolbu()
        val z = s.vm.stav.value.zarizeni
        assertNull(z.vybraneZ)
        assertFalse(z.lzeZalozit)
        s.vm.vyberZ(4)
        assertFalse(s.vm.stav.value.zarizeni.lzeZalozit) // bez potvrzení neúplné volby
        s.vm.potvrdNeuplnou(true)
        assertTrue(s.vm.stav.value.zarizeni.lzeZalozit)
        s.vm.vyberZ(9) // mimo volná Z se ignoruje
        assertEquals(4, s.vm.stav.value.zarizeni.vybraneZ)
        s.vm.zaloz()
        val v = s.j.zarizeni.zalozeno.single()
        assertEquals(4, v.z)
        assertTrue(v.onboarding.potvrzeniNeuplne)
        assertTrue(v.onboarding.drivePouzivano)
    }

    /** iPhone (docs/54 R-Z1): i po odpovědi „Ne, poprvé“ se Z nenavrhne a založí se až s výslovným potvrzením. */
    @Test
    fun naIPhonuSePotvrzujeIPrvniPouziti() = testVm {
        val s = sestav()
        val volba = VolbaZ(emptyList(), listOf(Neuplnost.TrezorMuzeBytStary), listOf(2, 4))
        assertTrue(volba.trezorMuzeBytStary)
        assertFalse(volba.neuplnaJinak)
        s.j.zarizeni.volba = volba
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        assertNull(s.vm.stav.value.zarizeni.vybraneZ)
        s.vm.vyberZ(4)
        s.vm.zaloz()
        assertTrue(s.j.zarizeni.zalozeno.isEmpty(), "bez potvrzení se nezakládá")
        s.vm.potvrdNeuplnou(true)
        s.vm.zaloz()
        val v = s.j.zarizeni.zalozeno.single()
        assertEquals(4, v.z)
        assertTrue(v.onboarding.potvrzeniNeuplne)
        assertFalse(v.onboarding.drivePouzivano)
    }

    @Test
    fun vycerpanaZNelzeZalozit() = testVm {
        val s = sestav()
        s.j.zarizeni.volba = VolbaZ(emptyList(), emptyList(), emptyList())
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        assertNull(s.vm.stav.value.zarizeni.vybraneZ)
        assertFalse(s.vm.stav.value.zarizeni.lzeZalozit)
        s.vm.zaloz()
        assertTrue(s.j.zarizeni.zalozeno.isEmpty())
    }

    @Test
    fun zalozeniPredaUdajeZOdpovediAHotovo() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.zmenIdPokl("MOBIL-ABCD")
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        val navrh = assertNotNull(s.vm.stav.value.zarizeni.vybraneZ)
        s.vm.zaloz()
        val v = s.j.zarizeni.zalozeno.single()
        assertEquals(UdajePokladny("CZ99999999", 12, "MOBIL-ABCD", 3_000), v.udaje)
        assertEquals(navrh, v.z)
        assertFalse(v.onboarding.drivePouzivano)
        assertTrue(v.onboarding.rucne.drivePouzitaZ.isEmpty())
        assertTrue(s.vm.stav.value.hotovo)
        assertTrue(s.vm.stav.value.uprava)
        // PG cesta (`konfigurace`) se v PRODUKCI nepoužije
        assertTrue(s.j.konfigurace.zalozeno.isEmpty())
    }

    /** Zpět po založení: jen formulář uložených údajů, volba čísla zařízení už založené pokladny se neukáže. */
    @Test
    fun zpetPoZalozeniNeukazeVolbuZ() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        s.vm.zaloz()
        s.vm.hotovoSpotrebovano()
        val udaje = s.j.zarizeni.zalozeno.single().udaje
        s.j.cteniPokladny = CtenaPokladna.Existuje(udaje)
        s.vm.nactiUdaje()
        val stav = s.vm.stav.value
        assertEquals(FazeUdaju.FORMULAR, stav.faze)
        assertEquals(ZarizeniUiState(), stav.zarizeni)
        assertTrue(stav.uprava)
        assertEquals(udaje.idPokl, stav.formular.idPokl)
        assertEquals(1, s.j.zarizeni.zalozeno.size)
    }

    @Test
    fun zmenaOdpovediZahodiVolbu() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        assertNotNull(s.vm.stav.value.zarizeni.volba)
        s.vm.zmenOdpoved()
        assertNull(s.vm.stav.value.zarizeni.volba)
        s.vm.odpovedDrive(true)
        assertNull(s.vm.stav.value.zarizeni.volba)
    }

    @Test
    fun vsechnyVetveZmenaZVysledekMajiHlasku() = testVm {
        val ocekavano = mapOf(
            ZmenaZVysledek.Neaktualni to VysledekUdaju.NEAKTUALNI,
            ZmenaZVysledek.ZNeniVolne to VysledekUdaju.Z_NENI_VOLNE,
            ZmenaZVysledek.VyzadujePotvrzeni to VysledekUdaju.VYZADUJE_POTVRZENI,
            ZmenaZVysledek.ZVycerpano to VysledekUdaju.Z_VYCERPANO,
            ZmenaZVysledek.IdPoklMusiBytNove to VysledekUdaju.ID_POKL_MUSI_BYT_NOVE,
            ZmenaZVysledek.ZnackaNezapsana to VysledekUdaju.ZNACKA_NEZAPSANA,
            ZmenaZVysledek.NeverohodnyCas(
                cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH,
            ) to VysledekUdaju.NEVEROHODNY_CAS,
            ZmenaZVysledek.Nepovoleno to VysledekUdaju.NEPOVOLENO,
            ZmenaZVysledek.Zavreno to VysledekUdaju.ZAVRENO,
            ZmenaZVysledek.Chyba("X") to VysledekUdaju.CHYBA,
            ZmenaZVysledek.Zmeneno(false) to VysledekUdaju.ZNACKA_ZAPISUJE_SE,
        )
        ocekavano.forEach { (vysledek, hlaska) ->
            val s = sestav()
            s.j.zarizeni.zalozVysledek = vysledek
            s.kZarizeni()
            s.vm.odpovedDrive(false)
            s.vm.nactiVolbu()
            s.vm.zaloz()
            assertEquals(hlaska, s.vm.stav.value.vysledek, vysledek.toString())
            assertFalse(s.vm.stav.value.hotovo, vysledek.toString())
            // `Neaktualni` navíc vyžaduje znovu načíst volbu
            if (vysledek == ZmenaZVysledek.Neaktualni) assertNull(s.vm.stav.value.zarizeni.volba)
        }
    }

    @Test
    fun neplatnaPoleAVarovaniVProdukci() = testVm {
        val s = sestav()
        s.j.zarizeni.zalozVysledek = ZmenaZVysledek.NeplatneUdaje(listOf("idPokl"))
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        s.vm.zaloz()
        assertEquals(setOf(PoleUdaju.ID_POKL), s.vm.stav.value.chybnaPole)

        s.j.zarizeni.zalozVysledek =
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT))
        s.vm.zaloz()
        assertNotNull(s.vm.stav.value.dialog)
        s.j.zarizeni.zalozVysledek = ZmenaZVysledek.Zmeneno(true)
        s.vm.potvrdVarovani() // v PRODUKCI znovu `zalozPokladnu`, ne `uloz()` (to by se vrátilo na formulář)
        assertEquals(
            listOf(emptySet(), emptySet(), setOf(VarovaniUdaju.EIC_JINY_NEZ_CERTIFIKAT)),
            s.j.zarizeni.zalozeno.map { it.potvrzena },
        )
        assertTrue(s.vm.stav.value.hotovo)
    }

    // --- opravy po review ---

    @Test
    fun anoDriveBezUdajuJeNeuplnaVolbaBezNavrhuZASPotvrzenim() = testVm {
        val s = sestav() // volba z core je úplná, ale „Ano, dříve“ bez údajů kolizi nevyloučí
        s.kZarizeni()
        s.vm.odpovedDrive(true)
        s.vm.nactiVolbu()
        val z = s.vm.stav.value.zarizeni
        assertTrue(assertNotNull(z.volba).uplne)
        assertTrue(z.neuplnaBezUdaju)
        assertNull(z.vybraneZ) // Z se nenavrhuje
        assertTrue(z.vyzadujePotvrzeni)
        s.vm.vyberZ(5)
        assertFalse(s.vm.stav.value.zarizeni.lzeZalozit)
        s.vm.potvrdNeuplnou(true)
        assertTrue(s.vm.stav.value.zarizeni.lzeZalozit)
        s.vm.zaloz()
        assertTrue(s.j.zarizeni.zalozeno.single().onboarding.potvrzeniNeuplne)
    }

    @Test
    fun anoDriveSUdajiNeniNeuplna() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.odpovedDrive(true)
        s.vm.zmenDrivePouzitaZ("2")
        s.vm.nactiVolbu()
        val z = s.vm.stav.value.zarizeni
        assertFalse(z.neuplnaBezUdaju)
        assertNotNull(z.vybraneZ)
        assertTrue(z.lzeZalozit)
    }

    @Test
    fun vyzadujePotvrzeniUUplneVolbyZapneZaskrtavatko() = testVm {
        val s = sestav()
        s.j.zarizeni.zalozVysledek = ZmenaZVysledek.VyzadujePotvrzeni
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        s.vm.zaloz()
        var z = s.vm.stav.value.zarizeni
        assertTrue(z.potvrzeniVyzadovano)
        assertEquals(VysledekUdaju.VYZADUJE_POTVRZENI, s.vm.stav.value.vysledek)
        // bez zaškrtnutí se znovu nezakládá; po zaškrtnutí ano
        assertFalse(z.lzeZalozit)
        s.vm.potvrdNeuplnou(true)
        z = s.vm.stav.value.zarizeni
        assertTrue(z.lzeZalozit)
        s.j.zarizeni.zalozVysledek = ZmenaZVysledek.Zmeneno(true)
        s.vm.zaloz()
        assertTrue(s.j.zarizeni.zalozeno.last().onboarding.potvrzeniNeuplne)
        assertTrue(s.vm.stav.value.hotovo)
    }

    @Test
    fun behemPraceSeVstupyIgnorujiAVysledekSeZahodiPoZmeneSnimku() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.odpovedDrive(true)
        s.vm.zmenDrivePouzitaZ("3")
        val brana = kotlinx.coroutines.CompletableDeferred<Unit>()
        s.j.zarizeni.branaNacti = brana
        s.vm.nactiVolbu()
        assertTrue(s.vm.stav.value.prace)
        // vstupy během práce nic nezmění
        s.vm.odpovedDrive(false)
        s.vm.zmenDrivePouzitaZ("9")
        s.vm.zmenPosledniCislo("2713000001")
        val z = s.vm.stav.value.zarizeni
        assertEquals(true, z.drivePouzivano)
        assertEquals("3", z.drivePouzitaZ)
        assertEquals("", z.posledniCislo)
        // obsluha odejde na formulář (mění snímek) → výsledek načtení se zahodí
        s.vm.zpetNaFormular()
        brana.complete(Unit)
        assertNull(s.vm.stav.value.zarizeni.volba)
        assertFalse(s.vm.stav.value.prace)
    }

    @Test
    fun zmenaPoleVynulujePotvrzenaVarovani() = testVm {
        val j = FakeJadro().apply { cteniPokladny = CtenaPokladna.Zadna }
        j.konfigurace.zalozVysledek =
            ZmenaZVysledek.VyzadujePotvrzeniUdaju(setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA))
        val vm = OnboardingViewModel(FakeZdroj(j), Random(1))
        vm.zmenEic("cz12345678")
        vm.zmenIdJednotky("12")
        vm.zmenIdPokl("MOBIL-ABCD")
        vm.uloz()
        vm.potvrdVarovani() // varování potvrzena pro tento EIČ (core ho vrací znovu)
        assertEquals(setOf(VarovaniUdaju.ID_JEDNOTKY_NEPRIDELENA), j.konfigurace.zalozeno.last().second)
        vm.zmenEic("CZ87654321") // jiná hodnota = nová potvrzení
        j.konfigurace.zalozVysledek = ZmenaZVysledek.Zmeneno(true)
        vm.uloz()
        assertEquals(emptySet(), j.konfigurace.zalozeno.last().second)
    }

    private fun S.kZnacce(vysledek: ZmenaZVysledek) {
        j.zarizeni.zalozVysledek = vysledek
        kZarizeni()
        vm.odpovedDrive(false)
        vm.nactiVolbu()
        vm.zaloz()
    }

    @Test
    fun zkusitZapsatZnackuTrueUPoZalozeniPokracuje() = testVm {
        val s = sestav()
        s.kZnacce(ZmenaZVysledek.Zmeneno(znackaZapsana = false))
        assertEquals(VysledekUdaju.ZNACKA_ZAPISUJE_SE, s.vm.stav.value.vysledek)
        assertFalse(s.vm.stav.value.hotovo)
        s.vm.zkusZapsatZnacku()
        assertEquals(1, s.j.zarizeni.pocetZnacka)
        assertTrue(s.vm.stav.value.hotovo)
        assertNull(s.vm.stav.value.vysledek)
    }

    @Test
    fun zkusitZapsatZnackuFalseJeHlaskaAJdeZopakovat() = testVm {
        val s = sestav()
        s.kZnacce(ZmenaZVysledek.Zmeneno(znackaZapsana = false))
        s.j.zarizeni.znackaVysledek = false
        s.vm.zkusZapsatZnacku()
        assertEquals(VysledekUdaju.ZNACKA_ZATIM_NE, s.vm.stav.value.vysledek)
        assertFalse(s.vm.stav.value.hotovo)
        assertFalse(s.vm.stav.value.prace)
        s.j.zarizeni.znackaVysledek = true
        s.vm.zkusZapsatZnacku()
        assertTrue(s.vm.stav.value.hotovo)
    }

    @Test
    fun zkusitZapsatZnackuJeBehemBehuZakazane() = testVm {
        val s = sestav()
        s.kZnacce(ZmenaZVysledek.Zmeneno(znackaZapsana = false))
        val brana = kotlinx.coroutines.CompletableDeferred<Unit>()
        s.j.zarizeni.branaZnacka = brana
        s.vm.zkusZapsatZnacku()
        assertTrue(s.vm.stav.value.prace) // tlačítko je zakázané podle `prace`
        s.vm.zkusZapsatZnacku()
        assertEquals(1, s.j.zarizeni.pocetZnacka)
        brana.complete(Unit)
        assertFalse(s.vm.stav.value.prace)
    }

    @Test
    fun znackaNezapsanaPredZalozenimPoZapisuUmoziZalozit() = testVm {
        val s = sestav()
        s.kZnacce(ZmenaZVysledek.ZnackaNezapsana)
        assertEquals(VysledekUdaju.ZNACKA_NEZAPSANA, s.vm.stav.value.vysledek)
        s.vm.zkusZapsatZnacku()
        assertNull(s.vm.stav.value.vysledek)
        assertFalse(s.vm.stav.value.hotovo) // pokladna se teprve zakládá (znovu Založit)
        assertFalse(s.vm.stav.value.uprava)
    }

    @Test
    fun odlozenaPredchoziDbMaPriznakNaKrokuOdpovednosti() = testVm {
        assertTrue(sestav(odlozene = true).vm.stav.value.predchoziOdlozena)
        assertFalse(sestav(odlozene = false).vm.stav.value.predchoziOdlozena)
    }

    @Test
    fun volbaSePredavaRozhodnutiVyslovne() = testVm {
        val s = sestav()
        s.kZarizeni()
        s.vm.odpovedDrive(false)
        s.vm.nactiVolbu()
        // bez rozhodnutí se předává `null`; s trvajícím `NOVA_DB` jde `nactiVolbuZ(r, …)` výslovně
        assertNull(s.j.zarizeni.nactenoR.single())
        val r = TestovaciTovarny.rozhodnutiZarizeni()
        s.j.rozhodnutiFlow.value = r
        s.vm.zmenOdpoved()
        s.vm.nactiVolbu()
        assertTrue(s.j.zarizeni.nactenoR.last() === r)
    }
}
