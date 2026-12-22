package cz.ok3nko.pokladna.mazani

import cz.ok3nko.pokladna.ui.navigation.SmazatRok
import cz.ok3nko.pokladna.ui.navigation.TRASY_BEZ_ZKOUSKY
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Texty a napojení obrazovky mazání (docs/48 kap. 9, 10, 11.1). Kontroluje se zdroj a `strings_mazani.xml`, Compose se
 * na hostiteli nevykresluje.
 */
class MazaniObrazovkaZdrojTest {
    private val koren = File("src/commonMain/kotlin/cz/ok3nko/pokladna")
    private val obsah = zdroj("mazani/MazaniObsah.kt")
    private val texty = Regex("""<string name="(\w+)">(.*?)</string>""")
        .findAll(File("src/commonMain/composeResources/values/strings_mazani.xml").readText())
        .associate { it.groupValues[1] to it.groupValues[2] }

    /** Bez komentářů a s jednou mezerou, ať test není křehký na formátování. */
    private fun zdroj(cesta: String) = File(koren, cesta).readText()
        .replace(Regex("""//[^\n]*"""), "")
        .replace(Regex("""\s+"""), " ")

    /** Větve `typ -> stringResource(…)` v části zdroje: typ → klíče textů. */
    private fun vetve(typ: String, cast: String): Map<String, List<String>> =
        Regex("""(?:is )?$typ\.(\w+) -> stringResource\((.*?)(?=(?:is )?$typ\.\w+ ->|$)""").findAll(cast)
            .associate { v ->
                v.groupValues[1] to
                    Regex("""Res\.string\.(\w+)""").findAll(v.groupValues[2]).map { it.groupValues[1] }.toList()
            }

    private fun typy(rozhrani: String): Set<String> =
        Regex("""data (?:object|class) (\w+)(?:\([^)]*\))? : $rozhrani\b""").findAll(zdroj("mazani/MazaniStav.kt"))
            .map { it.groupValues[1] }.toSet()

    @Test
    fun kazdyProblemMaVlastniText() {
        val cast = obsah.substringAfter("private fun textProblemu(").substringBefore("private fun rikaNicSeNesmazalo(")
        val ocekavane = mapOf(
            "NovyExport" to "delete_err_new_export",
            "Vyprsel" to "delete_err_expired",
            "Nesouhlasi" to "delete_err_mismatch",
            "Cas" to "delete_err_time",
            "MaloMista" to "delete_err_space",
            "JenOvereni" to "delete_err_verify_only",
            "Db" to "delete_err_db",
            "Selhalo" to "delete_err_failed",
            "RokNeopsan" to "delete_err_year",
            "StarsiExport" to "delete_block_older_export",
            "Prerusene" to "delete_err_interrupted",
            "Neovereno" to "delete_err_unknown",
            "Neulozeno" to "delete_err_not_saved",
        )
        assertEquals(ocekavane.mapValues { listOf(it.value) }, vetve("ProblemMazani", cast))
        // chyba uložení má texty exportu; jiný typ bez textu není
        assertTrue("is ProblemMazani.Ulozeni -> textChyby(p.chyba, DruhTextuExportu.ROCNI)" in cast)
        assertEquals(ocekavane.keys + "Ulozeni", typy("ProblemMazani"))
    }

    @Test
    fun kazdyDuvodMaVlastniText() {
        val cast = obsah.substringAfter("private fun Duvod(").substringBefore("Vysledek(UrovenStavu.VAROVANI, text)")
        val ocekavane = mapOf(
            "NeniVEvidenci" to listOf("delete_block_gone"),
            "Neukonceny" to listOf("delete_block_running"),
            "NejdrivStarsi" to listOf("delete_block_oldest"),
            "StarsiUvizl" to listOf("delete_block_oldest_stuck", "delete_block_oldest_stuck_refund"),
            "DalsiProdej" to listOf("delete_block_new_sale"),
            "CekajiciTrzby" to listOf("delete_block_waiting"),
            "OdmitnuteTrzby" to listOf("delete_block_rejected"),
            "OtevrenaQr" to listOf("delete_block_open_qr"),
            "NevyrizenaQr" to listOf("delete_block_unresolved_qr"),
            "QrVNovemRoce" to listOf("delete_block_new_year_qr"),
            "StornoPozdejsiho" to listOf("delete_block_refund"),
        )
        assertEquals(ocekavane, vetve("DuvodNelze", cast))
        assertEquals(ocekavane.keys, typy("DuvodNelze"))
        assertTrue("if (duvod.odmitnute) { Res.string.delete_block_oldest_stuck } else {" in cast)
        assertTrue("delete_block_new_year_qr, rok, rok + 1)" in cast)
    }

    /** Každý neúspěch řekne právě jednou, že se nic nesmazalo; jen neověřený výsledek to netvrdí. */
    @Test
    fun neuspechRikaZeSeNicNesmazalo() {
        val cast = obsah.substringAfter("private fun textProblemu(").substringBefore("private fun rikaNicSeNesmazalo(")
        val seznam = obsah.substringAfter("private fun rikaNicSeNesmazalo(").substringBefore("-> true")
        val rikaji = Regex("""ProblemMazani\.(\w+)""").findAll(seznam).map { it.groupValues[1] }.toSet()
        val podleTextu = vetve("ProblemMazani", cast)
            .filterValues { klice ->
                val text = texty.getValue(klice.single())
                "Nic se nesmazalo." in text || "nic nemaže" in text
            }.keys
        assertEquals(podleTextu + "Neovereno", rikaji)
        assertTrue("Neovereno" !in podleTextu)
        assertTrue(podleTextu.size >= 4, "$podleTextu")
        assertEquals("Nic se nesmazalo.", texty["delete_err_nothing"])
        assertTrue(
            "if (rikaNicSeNesmazalo(p)) text else text + \" \" + stringResource(Res.string.delete_err_nothing)" in
                obsah,
        )
    }

    /** Zbytky dat v telefonu mohou zůstat, aplikace tedy netvrdí opak (docs/48 kap. 11.1). */
    @Test
    fun textyNetvrdiSmazaniZTelefonu() {
        assertTrue(texty.size > 40)
        val nalezy = texty.filterValues { Regex("smaz\\w* (?:rok )?z telefonu", RegexOption.IGNORE_CASE) in it }
        assertEquals(emptyMap(), nalezy)
        assertTrue("Zbytky smazaných údajů" in texty.getValue("delete_traces"))
        assertEquals(2, Regex("""Res\.string\.delete_traces\)""").findAll(obsah).count(), "souhrn i výsledek")
    }

    @Test
    fun pojistkyObrazovkyZustavaji() {
        val chybi = PODMINKY.filterNot { (soubor, kod) -> kod in zdroj(soubor) }
        assertEquals(emptyList(), chybi)
    }

    /** Podmíněná trasa mimo výčet by v grafu zkoušky byla. */
    @Test
    fun trasaMazaniVeZkousceNeni() {
        assertTrue(SmazatRok::class in TRASY_BEZ_ZKOUSKY)
        val podminene = Regex("""trasa<(\w+)>\(zkusebni\)""").findAll(zdroj("ui/navigation/PokladnaNavHost.kt"))
            .map { it.groupValues[1] }.toSet()
        // Diagnostika má vlastní podmínku `jeLadici`, kterou zkouška nesplní
        assertEquals(TRASY_BEZ_ZKOUSKY.mapNotNull { it.simpleName }.toSet(), podminene + "Diagnostika")
    }

    private companion object {
        val PODMINKY = listOf(
            // potvrzení: „Smazat“ až po shodě, výchozí fokus „Zrušit“
            "mazani/MazaniObsah.kt" to "onClick = akce.onSmazat, enabled = uiState.rokOpsan,",
            "mazani/MazaniObsah.kt" to "dismissButton = { LaunchedEffect(Unit) { fokusZrusit.requestFocus() }",
            "mazani/MazaniObsah.kt" to "onClick = akce.onZavritDialog, modifier = Modifier.focusRequester(fokusZrusit)",
            // během mazání není Zpět; po návratu se překážky zjistí znovu
            "../../../../../androidMain/kotlin/cz/ok3nko/pokladna/mazani/BlokujZpet.android.kt" to
                "BackHandler(enabled = blokovat) {}",
            "mazani/MazaniRoute.kt" to "BlokujZpet(uiState.faze == FazeMazani.Maze)",
            "mazani/MazaniRoute.kt" to
                "faze is FazeMazani.Nelze || faze == FazeMazani.Nenacteno) { viewModel.nactiZnovu() }",
            // po návratu z mazání se Export i Uzávěrka načtou znovu a smazaný rok má doklad
            "export/ExportRoute.kt" to "if (prvni) prvni = false else viewModel.obnov()",
            "export/ExportObsah.kt" to "kartyRoku(uiState, bezi, akce) smazaneRoky(uiState)",
            "uzaverka/UzaverkaRoute.kt" to
                "if (prvniZobrazeni) prvniZobrazeni = false else viewModel.priNavratu()",
            // tlačítko jen u stavu z `vstupMazani` (tabulku má VstupMazaniTest)
            "export/ExportObsah.kt" to "vstupMazani(karta, nejstarsiRok, uvaznuti, LocalZkusebni.current)",
            "export/ExportObsah.kt" to
                "VstupMazaniRoku.Tlacitko -> { SekundarniAkce( " +
                "stringResource(Res.string.delete_year_action, karta.rok), { akce.onSmazat(karta.rok) },",
            // iOS: obě cesty na Export (a z něj na mazání) jen s implementací souborů
            "prodej/MenuProdeje.kt" to "if (!jenOvereni && exportDostupny) RadekMenu(MistoZkousky.EXPORT_MENU",
            "prodej/ProdejRoute.kt" to "if (pripominkaNabizena(zkusebni, exportDatDostupny()))",
            // zkouška mazání nemá: ani jádro, ani trasu
            "jadro/Jadro.kt" to "override val mazani: MazaniPristup = mazaniProUi(zkusebni, core.mazani)",
            "ui/navigation/PokladnaNavHost.kt" to "trasa<SmazatRok>(zkusebni)",
            "ui/navigation/PokladnaNavHost.kt" to "navController.naTrasu(SmazatRok(rok), zkusebni)",
        )
    }
}
