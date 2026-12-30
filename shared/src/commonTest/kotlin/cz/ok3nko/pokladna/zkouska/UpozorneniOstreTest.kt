package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.KonecCertifikatu
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.pozadi.StavPozadi
import cz.ok3nko.pokladna.pozadi.StavPozadiPlatformy
import cz.ok3nko.pokladna.pozadi.StavPozadiVzdyDostupne
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** docs/56 kap. 5.2 (K-V2): co z ostré evidence musí být vidět i během zkoušky. */
@OptIn(ExperimentalCoroutinesApi::class, JenProTesty::class)
class UpozorneniOstreTest {
    private class Pripad(
        val nazev: String,
        val ocekavano: DruhUpozorneni?,
        val pocet: Int = 0,
        val priprav: FakeJadro.() -> Unit,
    )

    private fun FakeJadro.fronta(zmen: StavFronty.() -> StavFronty) {
        fronta.stavFlow.value = fronta.stavFlow.value.zmen()
    }

    private suspend fun posud(omezene: Boolean = false, priprav: FakeJadro.() -> Unit): UpozorneniOstre? =
        posudOstrou(FakeJadro().apply(priprav).podkladyOstre(), omezene)

    private fun certifikat(p: PasmoCertifikatu): FakeJadro.() -> Unit =
        { fronta { copy(konecCertifikatu = KonecCertifikatu(p, 1)) } }

    private val evidence = DruhUpozorneni.EVIDENCE_NEBEZI

    /** Vše, co vstupu do zkoušky brání nebo před čím varuje (`VstupZkouskyTest`), a tři druhy navíc. */
    private val pripady = listOf(
        Pripad("poškozená", evidence) { zdraviFlow.value = ZdraviDb.POSKOZENA },
        Pripad("zavřená", evidence) { zdraviFlow.value = ZdraviDb.ZAVRENA },
        Pripad("nečitelná pokladna", evidence) { cteniPokladny = CtenaPokladna.Nedostupna },
        Pripad("rozhodnutí o zařízení", evidence) { rozhodnutiFlow.value = TestovaciTovarny.rozhodnutiZarizeni() },
        Pripad("značka zařízení", evidence) {
            upozorneniFlow.value = listOf(UpozorneniPriOtevreni.ZnackaNezapsana(blokuje = true))
        },
        Pripad("nepovolené prostředí", evidence) {
            fronta { copy(blokace = setOf(Blokace.PROSTREDI_NEPOVOLENO)) }
        },
        Pripad("trezor", DruhUpozorneni.TREZOR) {
            upozorneniFlow.value = listOf(UpozorneniPriOtevreni.TrezorNedostupny(1, blokuje = true))
        },
        Pripad("čas", DruhUpozorneni.CAS_BLOKUJE) {
            casFlow.value = StavCasu(PasmoCasu.KRITICKE, 900, 1, true, true, false, null, emptySet())
        },
        Pripad("odmítnuté", DruhUpozorneni.ODMITNUTE, 2) { fronta { copy(cekajici = 3, odmitnute = 2) } },
        Pripad("24 h", DruhUpozorneni.PRES_24H, 2) { fronta { copy(cekajici = 3, po24h = 2) } },
        // opakovaná 8 čeká vždy přes 24 h: jsou to tytéž tržby
        Pripad("opakovaná 8", DruhUpozorneni.OPAKOVANA_8) { fronta { copy(cekajici = 3, po24h = 2, opakovana8 = 2) } },
        Pripad("budoucnost", DruhUpozorneni.V_BUDOUCNOSTI, 2) {
            fronta { copy(cekajici = 3, vBudoucnosti = 2, po24h = 2) }
        },
        Pripad("aktualizace", DruhUpozorneni.AKTUALIZACE) { fronta { copy(vyzvaAktualizace = true) } },
        Pripad("odložená DB", DruhUpozorneni.ODLOZENA_DB) {
            prostredi = EetEnvironment.PRODUKCE
            upozorneniFlow.value = listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf("x")))
        },
        Pripad("odložená DB bez pokladny", DruhUpozorneni.ODLOZENA_DB) {
            prostredi = EetEnvironment.PRODUKCE
            cteniPokladny = CtenaPokladna.Zadna
            upozorneniFlow.value = listOf(UpozorneniPriOtevreni.OdlozeneDb(listOf("x")))
        },
        Pripad("certifikát do 7 dnů", DruhUpozorneni.CERTIFIKAT_KONCI, 0, certifikat(PasmoCertifikatu.VELMI_BRZY)),
        // bez problému
        Pripad("nic", null) {},
        Pripad("čekající", null) { fronta { copy(cekajici = 3) } },
        Pripad("certifikát do 30 dnů", null, 0, certifikat(PasmoCertifikatu.BRZY)),
        Pripad("bez pokladny", null) { cteniPokladny = CtenaPokladna.Zadna },
        Pripad("před prvním přepočtem", null) {
            prostredi = EetEnvironment.PRODUKCE
            fronta { StavFronty.POCATECNI }
        },
    ) + DuvodNeaktivity.entries.map { d ->
        Pripad("fronta $d", evidence) { fronta { copy(aktivni = AktivitaFronty.Neaktivni(d)) } }
    } + (Blokace.entries - Blokace.PROSTREDI_NEPOVOLENO).map { b ->
        val certifikat = b == Blokace.CERT_NEPOUZITELNY || b == Blokace.CERTIFIKAT_ODMITNUT
        val druh = if (certifikat) DruhUpozorneni.CERTIFIKAT_BLOKUJE else DruhUpozorneni.ODESILANI_STOJI
        Pripad("blokace $b", druh) { fronta { copy(cekajici = 3, blokace = setOf(b)) } }
    }

    /** Trvalý závažnější problém nesmí skrýt, že přibyl jiný (ostrý Prodej ukazuje všechny pruhy najednou). */
    @Test
    fun soubehProblemuJePoznat() = runTest {
        val trezor = listOf(UpozorneniPriOtevreni.TrezorNedostupny(1, blokuje = true))
        val soubehy = listOf<Pair<DruhUpozorneni, FakeJadro.() -> Unit>>(
            DruhUpozorneni.ODMITNUTE to { fronta { copy(cekajici = 1, odmitnute = 2, po24h = 1) } },
            DruhUpozorneni.TREZOR to {
                upozorneniFlow.value = trezor
                fronta { copy(cekajici = 1, blokace = setOf(Blokace.CERTIFIKAT_ODMITNUT)) }
            },
            DruhUpozorneni.CERTIFIKAT_BLOKUJE to {
                fronta { copy(blokace = setOf(Blokace.CERTIFIKAT_ODMITNUT, Blokace.SYSTEMOVA)) }
            },
            // jen část čekajících je opakovaná 8
            DruhUpozorneni.PRES_24H to { fronta { copy(cekajici = 3, po24h = 3, opakovana8 = 1) } },
        )
        for ((druh, priprav) in soubehy) {
            val u = posud(priprav = priprav)
            assertEquals(druh to true, u?.druh to u?.dalsi)
        }
        // stojící odesílání s omezeným pozadím je jeden problém
        val stoji = posud(omezene = true) { fronta { copy(cekajici = 1, blokace = setOf(Blokace.EIC)) } }
        assertEquals(UpozorneniOstre(DruhUpozorneni.ODESILANI_STOJI), stoji)
    }

    @Test
    fun kazdyProblemMaSvujDruh() = runTest {
        for (p in pripady) {
            assertEquals(p.ocekavano?.let { UpozorneniOstre(it, p.pocet) }, posud(priprav = p.priprav), p.nazev)
        }
    }

    /** Před čím vstup varuje nebo kvůli čemu zkoušku nepustí, to musí ukázat i pruh. */
    @Test
    fun coVidiVstupVidiIPruh() = runTest {
        for (p in pripady) {
            val ostra = FakeJadro().apply(p.priprav).podkladyOstre()
            val vstup = posudVstup(PodkladyVstupu(ostra, StavProdeje.Volny, otevrenaQr = ""))
            val problem = vstup is PosudekVstupu.Zakazano || (vstup as? PosudekVstupu.Povoleno)?.varovat == true
            if (problem) assertNotNull(posudOstrou(ostra, false), p.nazev)
        }
    }

    @Test
    fun kazdyDruhMaPraveJedenText() {
        for (d in DruhUpozorneni.entries) assertEquals(1, listOfNotNull(d.text, d.mnozne).size, "$d")
        val klice = DruhUpozorneni.entries.map { it.text?.key ?: it.mnozne?.key }
        assertEquals(klice.size, klice.toSet().size)
    }

    @Test
    fun omezenePozadiJenSCekajicimi() = runTest {
        assertNull(posud(omezene = true) {})
        val u = posud(omezene = true) { fronta { copy(cekajici = 1) } }
        assertEquals(UpozorneniOstre(DruhUpozorneni.POZADI_OMEZENE), u)
        // závažnější problém má přednost
        val odmitnute = posud(omezene = true) { fronta { copy(cekajici = 1, odmitnute = 1) } }
        assertEquals(DruhUpozorneni.ODMITNUTE, odmitnute?.druh)
    }

    // --- zdroj v ostrém grafu ---

    private class RizenePozadi : StavPozadiPlatformy {
        override val stav = MutableStateFlow(StavPozadi.DOSTUPNE)
    }

    @Test
    fun zdrojSledujeZmenyOstreEvidence() = runTest {
        val jadro = FakeJadro()
        val zdroj = FakeZdroj()
        val pozadi = RizenePozadi()
        val u = ZdrojUpozorneniOstre(zdroj, pozadi, { false }, backgroundScope)
        backgroundScope.launch { u.stav.collect { } }
        fun over(ocekavano: DruhUpozorneni?) {
            runCurrent()
            assertEquals(ocekavano, u.stav.value?.druh)
        }
        over(null)
        zdroj.stavFlow.value = StavJadra.Otevreno(jadro)
        over(null)
        jadro.fronta { copy(cekajici = 2) }
        pozadi.stav.value = StavPozadi.OMEZENE
        over(DruhUpozorneni.POZADI_OMEZENE)
        jadro.fronta { copy(blokace = setOf(Blokace.CERTIFIKAT_ODMITNUT)) }
        over(DruhUpozorneni.CERTIFIKAT_BLOKUJE)
        jadro.fronta { copy(blokace = emptySet(), cekajici = 0) }
        over(null)
        zdroj.stavFlow.value = StavJadra.Chyba(OtevreniVysledek.Poskozena("x", true))
        over(evidence)
        zdroj.stavFlow.value = StavJadra.ZadnaDb(odlozene = true)
        over(DruhUpozorneni.ODLOZENA_DB)
        zdroj.stavFlow.value = StavJadra.ZadnaDb()
        over(null)
    }

    /** Mezi zkouškami se problém mohl vyřešit: nová nesmí začít hodnotou z minulé. */
    @Test
    fun dalsiZkouskaNezacneStarymProblemem() = runTest {
        val jadro = FakeJadro().apply { fronta { copy(odmitnute = 1) } }
        val u = ZdrojUpozorneniOstre(
            FakeZdroj(StavJadra.Otevreno(jadro)),
            StavPozadiVzdyDostupne,
            { false },
            backgroundScope,
        )
        val prvni = backgroundScope.launch { u.stav.collect { } }
        runCurrent()
        assertEquals(DruhUpozorneni.ODMITNUTE, u.stav.value?.druh)
        prvni.cancel()
        runCurrent()
        assertNull(u.stav.value)
    }

    /** iPhone bez ostrého provozu nemá nač upozornit; zbylé produkční soubory a nejistota ano. */
    @Test
    fun nepovolenaDbJenBezSouboruNeniProblem() = runTest {
        val nepovolena = StavJadra.Chyba(OtevreniVysledek.NeocekavanaChyba("NepovolenaDb"))
        for ((soubory, ocekavano) in listOf(false to null, true to evidence, null to evidence)) {
            val u = ZdrojUpozorneniOstre(FakeZdroj(nepovolena), StavPozadiVzdyDostupne, { soubory }, backgroundScope)
            backgroundScope.launch { u.stav.collect { } }
            runCurrent()
            assertEquals(ocekavano, u.stav.value?.druh, "$soubory")
        }
    }
}
