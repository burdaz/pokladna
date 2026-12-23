package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.printing.PrikazRastru
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.printing.testProfilBle
import cz.ok3nko.pokladna.printing.textNaPapire
import cz.ok3nko.pokladna.uctenka.EvidenceVPameti
import cz.ok3nko.pokladna.uctenka.PrubehUctenky
import cz.ok3nko.pokladna.uctenka.StanekTisku
import cz.ok3nko.pokladna.uctenka.nactiTextyUctenky
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Bajty, které po „Vytisknout“ opravdu odejdou tiskárně (text i rastr), zpětně přečtené dekodérem ESC/POS. Celá cesta
 * od obrazovky: skutečné texty ze `strings_*.xml`, `UctenkyService`, `TiskovaSluzba`, rozvržení a `EscPos`; jen písmo
 * nahrazuje čitelný kód. Obsah samotné účtenky má [ZkusebniVytiskTest].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class BajtyVytiskuTest {
    private val retezce: Map<String, String> = listOf("strings_uctenka.xml", "strings_zkouska.xml")
        .map { File("src/commonMain/composeResources/values/$it").readText() }
        .flatMap { Regex("""<string name="(\w+)">(.*?)</string>""").findAll(it) }
        .associate { it.groupValues[1] to it.groupValues[2] }

    private val profily = listOf(
        testProfilBle().copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY),
        testProfilBle().copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY, znakuNaRadek = ProfilTiskarny.ZNAKU_80),
        testProfilBle(),
        testProfilBle().copy(sirkaBodu = ProfilTiskarny.SIRKA_80, preskakovatPrazdne = true),
        testProfilBle().copy(prikazRastru = PrikazRastru.ESC_HVEZDICKA_24),
    )

    /** Tři výtisky po sobě: originál, nouzová KOPIE bez záznamu a KOPIE; texty po řádcích papíru. */
    private fun TestScope.vytisky(zkusebni: Boolean, storno: Boolean, profil: ProfilTiskarny): List<List<String>> {
        val evidence = EvidenceVPameti(
            prostredi = if (zkusebni) EetEnvironment.PLAYGROUND else EetEnvironment.PRODUKCE,
            prodejce = ProdejceUctenky(UKAZKA_PRODEJCE, null, UKAZKA_ADRESA, null, "Děkujeme"),
            storno = storno,
        )
        val s = StanekTisku(
            test = this,
            evidence = evidence,
            profil = profil,
            texty = { nactiTextyUctenky(zkusebni) { checkNotNull(retezce[it.key]) { "chybí ${it.key}" } } },
        )
        val vm = s.vm()
        for (nouzove in listOf(false, true, false)) {
            evidence.zapisSelze = nouzove
            vm.vytiskni()
            advanceUntilIdle()
            val h = vm.uiState.value.tisk.prubeh
            assertEquals(PrubehUctenky.Hotovo(kopie = s.vytisky.size > 1, nouzove = nouzove), h)
        }
        return s.vytisky.map { textNaPapire(it, profil) }.also { assertEquals(3, it.size) }
    }

    private fun kazdyVytisk(zkusebni: Boolean, over: (text: String, kopie: Boolean, ascii: Boolean) -> Unit) {
        for (profil in profily) {
            for (storno in listOf(false, true)) {
                testVm {
                    vytisky(zkusebni, storno, profil).forEachIndexed { i, radky ->
                        val obsah = radky.map { it.trim() }.filter { r -> r.any { it != '=' && it != '-' } }
                        over(obsah.joinToString(" "), i > 0, profil.rezim != RezimTisku.RASTR)
                    }
                }
            }
        }
    }

    /** Ani popisek, ani hodnota; hodnota se hledá i rozdělená zalomením. */
    private fun overBezEic(text: String) {
        val bezMezer = text.replace(" ", "")
        for (t in listOf("EIČ", "EIC", EvidenceVPameti.EIC, EvidenceVPameti.EIC.drop(2))) {
            assertFalse(t in bezMezer, "$t na papíře:\n$text")
        }
    }

    @Test
    fun zkusebniVytiskMaUpozorneniNahoreIDole() = kazdyVytisk(zkusebni = true) { text, kopie, ascii ->
        val upozorneni = if (ascii) UPOZORNENI_ASCII else UPOZORNENI
        assertTrue(text.startsWith(upozorneni), "nahoře:\n$text")
        assertTrue(text.endsWith(upozorneni), "dole:\n$text")
        assertEquals(3, text.split(upozorneni).size, text)
        assertEquals(kopie, text.removePrefix(upozorneni).trim().startsWith("KOPIE"), text)
        assertTrue((if (ascii) "Trzba nebyla zaevidovana" else "Tržba nebyla zaevidována") in text, text)
        for (t in listOf("Doklad č", "Doklad c", "POK", EvidenceVPameti.POK)) assertFalse(t in text, "$t:\n$text")
        overBezEic(text)
    }

    @Test
    fun ostraUctenkaMaPokANikdyEic() = kazdyVytisk(zkusebni = false) { text, kopie, ascii ->
        assertEquals(kopie, text.startsWith("KOPIE"), text)
        assertEquals(kopie, "KOPIE" in text, text)
        assertTrue((if (ascii) "Doklad c." else "Doklad č.") + " 2710000001" in text, text)
        assertTrue(EvidenceVPameti.POK in text, text)
        assertFalse("ZKU" in text || "zkou" in text, text)
        overBezEic(text)
    }

    private companion object {
        const val UPOZORNENI = "ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ"
        const val UPOZORNENI_ASCII = "ZKUSEBNI VYTISK - NENI UCTENKA ANI DOKLAD O PLATBE"
    }
}
