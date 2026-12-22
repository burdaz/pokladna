@file:OptIn(TestovaciApiEet::class)

package cz.ok3nko.pokladna.certifikat

import androidx.lifecycle.ViewModelStore
import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.TestovaciApiEet
import cz.ok3nko.eet.crypto.VysledekNacteni
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.InfoCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Výměna certifikátu z Nastavení (docs/44 kap. 2–5). */
@OptIn(ExperimentalCoroutinesApi::class)
class VymenaCertifikatuTest {
    private class S(val jadro: FakeJadro) {
        var zavrenych = 0
        lateinit var vm: CertifikatViewModel
        val stav get() = vm.stav.value
        val importu get() = jadro.certifikaty.importy.size

        fun nacti() = vm.nacti(byteArrayOf(9), "x".toCharArray())
    }

    private fun info(platnyDo: Long = TED + ROK, eic: String? = EIC, id: Long = 1) =
        InfoCertifikatu(id, eic, TED - 1, platnyDo, "0123456789abcdef", "CA")

    private fun InfoCertifikatu.sPasmem(pasmo: PasmoCertifikatu) =
        InfoCertifikatu(id, eic, platnyOd, platnyDo, otisk16, vydavatel, pasmo)

    private fun TestScope.sestav(
        aktivni: InfoCertifikatu? = info(),
        popis: PopisCertifikatu? = PopisCertifikatu(EIC, TED + 2 * ROK),
    ): S {
        val s = S(FakeJadro())
        s.jadro.certifikaty.aktivniInfo = aktivni
        s.vm = CertifikatViewModel(
            zdroj = FakeZdroj(s.jadro),
            jeLadici = false,
            nactiP12 = { _, _ -> VysledekNacteni.Ok(NactenyP12.testovaci(byteArrayOf(1), emptyList())) },
            posud = { _, _ -> PosudekP12(false, popis) },
            io = UnconfinedTestDispatcher(testScheduler),
            zavri = { s.zavrenych++ },
        )
        s.vm.nactiAktivni()
        return s
    }

    @Test
    fun aktivniCertifikatAPlatnost() = testVm {
        val s = sestav()
        assertEquals(
            AktivniCertifikat.Je(EIC, TED - 1, TED + ROK),
            s.vm.aktivni.value,
        )
        assertEquals(AktivniCertifikat.Zadny, sestav(aktivni = null).vm.aktivni.value)
        // pásmo určuje `core`, ViewModel ho jen převezme (docs/49)
        val brzy = sestav(aktivni = info().sPasmem(PasmoCertifikatu.BRZY)).vm.aktivni.value
        assertEquals(PasmoCertifikatu.BRZY, assertIs<AktivniCertifikat.Je>(brzy).pasmo)
        s.nacti()
        assertFalse(EIC in "${s.vm.aktivni.value} ${s.stav}", "toString bez EIČ")
    }

    @Test
    fun nedostupnaDbImportuNebrani() = testVm {
        val s = sestav()
        s.jadro.certifikaty.aktivniNedostupny = true
        s.vm.nactiAktivni()
        assertEquals(AktivniCertifikat.Nedostupny, s.vm.aktivni.value)
        s.nacti()
        s.vm.vymen()
        assertTrue(s.stav.vymena, "neznámý stav: raději potvrdit")
    }

    @Test
    fun vymenaAzPoPotvrzeni() = testVm {
        val s = sestav()
        s.nacti()
        s.vm.vymen()
        assertTrue(s.stav.vymena)
        assertEquals(0, s.importu)
        s.vm.zrusDialog()
        s.vm.potvrdVymenu() // bez otevřeného dialogu nic
        assertEquals(0, s.importu)
        assertTrue(s.vm.drziP12, "po Zrušit jde výměnu potvrdit bez nového načtení")
        s.vm.vymen()
        s.jadro.certifikaty.aktivniInfo = info(TED + 2 * ROK, id = 2)
        s.vm.potvrdVymenu()
        s.vm.potvrdVymenu() // dvojí ťuknutí
        assertEquals(1, s.importu)
        assertTrue(s.stav.aktivovano)
        assertEquals(TED + 2 * ROK, assertIs<AktivniCertifikat.Je>(s.vm.aktivni.value).platnyDo)
        assertEquals(1, s.zavrenych)
    }

    @Test
    fun bezAktivnihoSeNepta() = testVm {
        val s = sestav(aktivni = null)
        s.nacti()
        s.vm.vymen()
        assertFalse(s.stav.vymena)
        assertEquals(1, s.importu)
    }

    @Test
    fun vyprseniZavreOtevrenyDialog() = testVm {
        val s = sestav()
        s.nacti()
        s.vm.vymen()
        testScheduler.advanceTimeBy(CertifikatViewModel.PLATNOST_P12_MS + 1)
        assertFalse(s.stav.vymena)
        assertEquals(ChybaCertifikatu.VYPRSELO, s.stav.chyba)
        assertFalse(s.vm.drziP12)
    }

    @Test
    fun necitelnyCertifikatBezDialogu() = testVm {
        val s = sestav(popis = null)
        s.nacti()
        s.vm.vymen()
        assertFalse(s.stav.vymena)
        assertEquals(ChybaCertifikatu.VADNY_CERTIFIKAT, s.stav.chyba)
        assertEquals(0, s.importu)
        assertFalse(s.vm.drziP12)
    }

    /** Po změně EIČ pokladny jde dosavadní certifikát nahrát znovu (ztracený klíč), dokud poplatník nemá nový. */
    @Test
    fun eicShodneSAktivnimJdePotvrdit() = testVm {
        val s = sestav(popis = PopisCertifikatu(EIC, TED + ROK))
        val jine = setOf(VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA)
        s.jadro.certifikaty.vysledky += ImportVysledek.VyzadujePotvrzeni(jine)
        s.jadro.certifikaty.vysledky += ImportVysledek.Aktivovan(1, ZmenaCertifikatu.KLIC_OBNOVEN, emptySet())
        s.nacti()
        s.vm.vymen()
        s.vm.potvrdVymenu()
        assertEquals(jine, s.stav.dialog?.varovani)
        s.vm.potvrdVarovani()
        assertEquals(ZmenaCertifikatu.KLIC_OBNOVEN, s.stav.zmena)
    }

    /** Během ukládání nic dalšího nezačne a nic se nezahodí; po dokončení je vidět nový certifikát. */
    @Test
    fun behemUkladaniNejdeNicSpustit() = testVm {
        val s = sestav()
        val brana = CompletableDeferred<Unit>()
        s.jadro.certifikaty.brana = brana
        s.nacti()
        s.vm.vymen()
        s.vm.potvrdVymenu()
        assertTrue(s.stav.uklada)
        s.vm.vymen()
        s.vm.potvrdVymenu()
        s.vm.aktivuj()
        s.vm.zahod()
        val heslo = "y".toCharArray()
        s.vm.nacti(byteArrayOf(8), heslo)
        assertEquals('\u0000', heslo.single())
        s.vm.nactiAktivni() // návrat na obrazovku stav ukládání nemění
        testScheduler.advanceTimeBy(CertifikatViewModel.PLATNOST_P12_MS + 1)
        assertTrue(s.stav.uklada)
        assertEquals(1, s.importu)
        assertEquals(0, s.zavrenych)
        s.jadro.certifikaty.aktivniInfo = info(TED + 2 * ROK, id = 2)
        brana.complete(Unit)
        assertTrue(s.stav.aktivovano)
        assertEquals(1, s.zavrenych)
        assertEquals(TED + 2 * ROK, assertIs<AktivniCertifikat.Je>(s.vm.aktivni.value).platnyDo)
    }

    /**
     * Odchod během ukládání: import se dokončí a `.p12` se zavře až po něm, právě jednou – i u výsledků, po kterých
     * by ho na otevřené obrazovce držel časovač (dialog, dočasná chyba).
     */
    @Test
    fun odchodBehemUkladaniImportDokonci() = testVm {
        for (
        vysledek in listOf(
            ImportVysledek.Aktivovan(1, ZmenaCertifikatu.NOVY, emptySet()),
            ImportVysledek.VyzadujePotvrzeni(setOf(VarovaniCertifikatu.OID_NEZNAME)),
            ImportVysledek.KlicNedostupny(5),
        )
        ) {
            val s = sestav()
            val brana = CompletableDeferred<Unit>()
            s.jadro.certifikaty.brana = brana
            s.jadro.certifikaty.vysledky += vysledek
            s.nacti()
            s.vm.vymen()
            s.vm.potvrdVymenu()
            ViewModelStore().apply { put("vm", s.vm) }.clear()
            assertEquals(0, s.zavrenych, "import .p12 ještě potřebuje: $vysledek")
            assertEquals(0, s.jadro.certifikaty.dokoncenych)
            brana.complete(Unit)
            assertEquals(1, s.jadro.certifikaty.dokoncenych, "$vysledek")
            assertEquals(1, s.zavrenych, "$vysledek")
            assertFalse(s.vm.drziP12)
        }
    }

    /** Obnova procesu: obrazovka se otevře dřív než DB. */
    @Test
    fun cekaNaOtevreniDb() = testVm {
        val jadro = FakeJadro()
        jadro.certifikaty.aktivniInfo = info()
        val zdroj = FakeZdroj(StavJadra.Neotevreno)
        val vm = CertifikatViewModel(
            zdroj = zdroj,
            jeLadici = false,
            nactiP12 = { _, _ -> error("nenačítá se") },
            posud = { _, _ -> error("neposuzuje se") },
            io = UnconfinedTestDispatcher(testScheduler),
        )
        vm.nactiAktivni()
        zdroj.stavFlow.value = StavJadra.Otevira
        assertEquals(AktivniCertifikat.Nacita, vm.aktivni.value)
        zdroj.stavFlow.value = StavJadra.Otevreno(jadro)
        assertIs<AktivniCertifikat.Je>(vm.aktivni.value)
        zdroj.stavFlow.value = StavJadra.ZadnaDb()
        vm.nactiAktivni()
        assertEquals(AktivniCertifikat.Nedostupny, vm.aktivni.value)
    }

    /** Nový výběr souboru zahodí dříve načtený `.p12` (volá `rememberVyberP12`), jinak by se uložil jiný soubor. */
    @Test
    fun novyVyberSouboruZahodiNacteny() = testVm {
        val s = sestav()
        s.nacti()
        s.vm.zahod()
        s.vm.vymen()
        assertFalse(s.stav.vymena)
        assertNull(s.stav.nacteny)
        assertEquals(1, s.zavrenych)
    }

    /** Q1 A: jiné EIČ se nepotvrzuje; po opravě údajů pokladny projde tentýž postup bez restartu. */
    @Test
    fun jineEicZakazanoPoOpraveUdajuProjde() = testVm {
        val s = sestav(popis = PopisCertifikatu("CZ87654321", TED + 2 * ROK))
        val jine = setOf(VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA, VarovaniCertifikatu.EIC_FRONTA_JINY)
        s.jadro.certifikaty.vysledky += ImportVysledek.VyzadujePotvrzeni(jine, 2)
        s.nacti()
        s.vm.vymen()
        s.vm.potvrdVymenu()
        assertEquals(ChybaCertifikatu.JINE_EIC, s.stav.chyba)
        assertNull(s.stav.dialog)
        assertFalse(s.vm.drziP12)
        s.vm.potvrdVarovani()
        s.vm.aktivuj()
        assertEquals(1, s.importu, "bez nového načtení se už nic neimportuje")
        assertIs<AktivniCertifikat.Je>(s.vm.aktivni.value) // starý zůstává

        s.vm.nactiAktivni() // zhasnutí displeje nebo přepnutí aplikace hlášku nesmaže
        assertEquals(ChybaCertifikatu.JINE_EIC, s.stav.chyba)
        s.vm.zapomenJineEic()
        assertNull(s.stav.chyba)
        // čekající tržby se starým EIČ dál jdou potvrdit
        val fronta = setOf(VarovaniCertifikatu.EIC_FRONTA_JINY)
        s.jadro.certifikaty.vysledky += ImportVysledek.VyzadujePotvrzeni(fronta, 2)
        s.nacti()
        s.vm.vymen()
        s.vm.potvrdVymenu()
        assertEquals(2, s.stav.dialog?.neodeslanychJinyEic)
        s.vm.potvrdVarovani()
        assertTrue(s.stav.aktivovano)
        assertEquals(listOf(emptySet(), emptySet(), fronta), s.jadro.certifikaty.importy)
    }

    @Test
    fun certifikatBezEicJdePotvrdit() = testVm {
        val s = sestav(popis = PopisCertifikatu(null, TED + ROK))
        val jine = setOf(VarovaniCertifikatu.EIC_JINY_NEZ_POKLADNA)
        s.jadro.certifikaty.vysledky += ImportVysledek.VyzadujePotvrzeni(jine)
        s.nacti()
        s.vm.vymen()
        s.vm.potvrdVymenu()
        assertEquals(jine, s.stav.dialog?.varovani)
        s.vm.potvrdVarovani()
        assertTrue(s.stav.aktivovano)
    }

    /** Nejistý commit: chyba se ukáže, ale aktivní certifikát se načte znovu z DB. */
    @Test
    fun poChyběSeNacteSkutecnyStav() = testVm {
        val s = sestav()
        s.nacti()
        s.vm.vymen()
        s.jadro.certifikaty.vysledky += ImportVysledek.Chyba("X")
        s.jadro.certifikaty.aktivniInfo = info(TED + 2 * ROK, id = 2)
        s.vm.potvrdVymenu()
        assertEquals(ChybaCertifikatu.CHYBA, s.stav.chyba)
        assertEquals(TED + 2 * ROK, assertIs<AktivniCertifikat.Je>(s.vm.aktivni.value).platnyDo)
        assertTrue(s.vm.drziP12)
    }

    @Test
    fun zmenaSePredaDoVysledku() = testVm {
        for (zmena in ZmenaCertifikatu.entries) {
            val s = sestav()
            s.jadro.certifikaty.vysledky += ImportVysledek.Aktivovan(1, zmena, emptySet())
            s.nacti()
            s.vm.vymen()
            s.vm.potvrdVymenu()
            assertEquals(zmena, s.stav.zmena)
        }
    }

    /** 1 800 000 000 = 15. 1. 2027 9:00 v Praze. */
    @Test
    fun konciDrivPorovnavaDny() {
        assertFalse(konciDriv(TED - 3_600, TED), "týž den, jiná hodina")
        assertTrue(konciDriv(TED - 86_400, TED))
        assertFalse(konciDriv(TED + 86_400, TED))
        assertFalse(konciDriv(TED, TED))
    }

    @Test
    fun ukladaJenBehemImportu() {
        val popis = PopisCertifikatu(EIC, TED)
        assertFalse(CertifikatUiState(prace = true).uklada, "načítání .p12 jde opustit")
        assertFalse(CertifikatUiState(nacteny = popis).uklada)
        assertTrue(CertifikatUiState(prace = true, nacteny = popis).uklada)
    }

    private companion object {
        const val EIC = "CZ12345678"
        const val TED = 1_800_000_000L
        const val ROK = 366L * 86_400
    }
}
