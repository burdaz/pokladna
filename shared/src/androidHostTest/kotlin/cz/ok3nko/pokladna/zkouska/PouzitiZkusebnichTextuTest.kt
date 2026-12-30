package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.di.prepinacProProvoz
import cz.ok3nko.pokladna.prostredi.Provoz
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Obrazovky zkušební texty a podmínky opravdu používají (docs/45 kap. 3.3). `ZkusebniUiTest` ověřuje jen výčet
 * [MistoZkousky]; při slučování větví se ale ztrácela právě jeho použití. Kontroluje se zdroj, Compose se na hostiteli
 * nevykresluje.
 */
class PouzitiZkusebnichTextuTest {
    private val koren = File("src/commonMain/kotlin/cz/ok3nko/pokladna")

    private fun zdroj(cesta: String) = File(koren, cesta).readText()

    /** Původní text místa smí obrazovka číst přímo jen v ostré větvi; nové použití sem doplň až po kontrole zkoušky. */
    @Test
    fun puvodniTextySeMimoVycetCtouJenVOstreVetvi() {
        val puvodni = MistoZkousky.entries.map { it.puvodni.key }.toSet()
        val nalezy = koren.walkTopDown()
            .filter { it.extension == "kt" && it.name != "ZkusebniUi.kt" }
            .flatMap { f ->
                Regex("""Res\.string\.(\w+)""").findAll(f.readText())
                    .map { it.groupValues[1] }.filter { it in puvodni }.map { "${f.name} $it" }
            }
            .toSortedSet()
        assertEquals(OSTRE_VETVE.toSortedSet().joinToString("\n"), nalezy.joinToString("\n"))
    }

    @Test
    fun kazdeMistoSePouziva() {
        val vse = koren.walkTopDown().filter { it.extension == "kt" && it.name != "ZkusebniUi.kt" }
            .joinToString("\n") { it.readText() }
        val nepouzita = MistoZkousky.entries.filterNot { Regex("""MistoZkousky\.${it.name}\b""").containsMatchIn(vse) }
        assertEquals(emptyList(), nepouzita)
    }

    /** Skrytí a přepnutí bez vlastního textu: každé musí v kódu zůstat. */
    @Test
    fun podminkyZkouskyZustavaji() {
        val chybi = PODMINKY.filterNot { (soubor, podminka) ->
            podminka in zdroj(soubor).replace(Regex("""\s+"""), " ")
        }
        assertEquals(emptyList(), chybi)
    }

    @Test
    fun korenAplikaceNastavujeZkouskuZeSestaveni() {
        val app = zdroj("ui/PokladnaApp.kt")
        assertTrue("?.jeZkusebni == true" in app)
        assertTrue("LocalZkusebni provides zkusebni" in app && "PokladnaTheme(zkusebni = zkusebni)" in app)
        assertTrue("ZkusebniPruh(onUkoncit = konec::pozadej)" in app)
        // navigace jen v kořeni zkoušky (iPhone, docs/56 kap. 4.1) a za bránou návratu z ní (docs/45 kap. 3.5)
        val vyskyty = app.lines().map { it.trim() }.filter { "PokladnaNavHost()" in it }
        assertEquals(
            listOf(
                "ZkusebniKoren(beh, rizeni) { Vzhled { Pruhy(upozorneni) { PokladnaNavHost() } } }",
                "ostraCast = { PokladnaNavHost() },",
            ),
            vyskyty,
        )
        assertTrue("is StavStartu.Povoleno -> BranaNavratu(" in app)
    }

    /**
     * Brána zjišťuje existenci ostré pokladny čerstvě při každém návratu (docs/45 kap. 3.5): `produceState` až za
     * větví bez značky (ostrý provoz ho nepočítá) a bez `StartViewModel`, jehož stav se po založení pokladny
     * nepřepočítá. Bez komentářů a bílých znaků, aby test nebyl křehký na formátování.
     */
    @Test
    fun branaZjistujeZalozeniPokladnyCerstve() {
        val kod = zdroj("zkouska/BranaNavratu.kt")
            .replace(Regex("""/\*.*?\*/""", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex("""//[^\n]*"""), "")
            .replace(Regex("""\s+"""), "")
        assertTrue("StartViewModel" !in kod && "koinViewModel" !in kod)
        val vetevBezZnacky = kod.indexOf("if(znacka==StavZnacky.NENI){")
        val konecVetve = kod.indexOf("return}", vetevBezZnacky)
        val produce = kod.indexOf("produceState<OstraPokladna?>(")
        assertTrue(vetevBezZnacky >= 0 && konecVetve > vetevBezZnacky, "větev bez značky")
        assertTrue(produce > konecVetve, "produceState až za návratem z větve bez značky")
        val volani = kod.indexOf("ostraPokladna(zdroj,soubory)")
        assertTrue(volani > produce && kod.indexOf("}", produce) > volani, "volání uvnitř produceState")
        assertEquals(1, Regex("""ostraPokladna\(zdroj,""").findAll(kod).count())
    }

    /** Přepínač podle provozu; ostrou platformu na hostiteli složit nejde, napojení se proto čte ze zdroje. */
    @Test
    fun prepinacZkouskyDostaneJenOstryProvoz() {
        val prepinace = Provoz.entries.associateWith { prepinacProProvoz(it) { FakeOperaceZkousky() } }
        assertTrue(prepinace.getValue(Provoz.OSTRY) is PrepinacZkouskyOstry)
        assertSame(PrepinacNedostupny, prepinace.getValue(Provoz.VYVOJ))
        assertSame(PrepinacNedostupny, prepinace.getValue(Provoz.ZKUSEBNI))
        // platforma bere přepínač právě odtud
        val di = File("src/androidMain/kotlin/cz/ok3nko/pokladna/di/PokladnaDi.android.kt").readText()
        assertTrue("prepinacZkousky = prepinacProProvoz(provoz) {" in di)
    }

    private companion object {
        val OSTRE_VETVE = listOf(
            "Komponenty.kt chip_idle",
            "UzaverkaSoucty.kt closure_eet_waiting",
            "PotvrzeniObsah.kt confirm_eet_queued",
            "DetailObsah.kt detail_eet_waiting",
            "StavEetObsah.kt eet_counts",
            "StartObsah.kt evidence_generic",
            "HistorieObsah.kt history_eet_pending",
        )

        val PODMINKY = listOf(
            "prodej/ProdejRoute.kt" to
                "if (!zkusebni) { PruhKlicCertifikatu(onImportovatCertifikat) ZaplaceneQrKarty() }",
            // každá cesta k prodeji jde přes připomínku „Tohle není ostrý provoz“ (docs/45 kap. 3.4)
            "prodej/ProdejRoute.kt" to "onHotove = { brana.pust(viewModel::hotove) }",
            "prodej/ProdejRoute.kt" to "onQr = { brana.pust(viewModel::qr) }",
            "prodej/ProdejRoute.kt" to "onQrSCasti = { hotove -> brana.pust { viewModel.qr(hotove) } }",
            "prodej/ProdejRoute.kt" to "onDokoncit = { cislo -> brana.pust { viewModel.dokonciQr(cislo) } }",
            "prodej/ProdejPruhy.kt" to "if (!LocalZkusebni.current) StavovyPruh(",
            // roční mazání zkouška nemá (docs/48 kap. 10)
            "jadro/Jadro.kt" to "mazaniProUi(zkusebni, core.mazani)",
            "export/ExportObsah.kt" to "vstupMazani(karta, nejstarsiRok, uvaznuti, LocalZkusebni.current)",
            // věta o připomenutí exportu jen v ostré pokladně
            "export/ExportObsah.kt" to "pripominkaPlati = !uiState.playground && !LocalZkusebni.current",
            "staveet/StavEetRoute.kt" to "if (zkusebni) null else rememberOznameni()",
            "staveet/StavEetRoute.kt" to "if (!zkusebni) PruhKlicCertifikatu(",
            "staveet/StavEetObsah.kt" to "if (LocalZkusebni.current) return@Column VysvetleniZkousky()",
            "nastaveni/NastaveniRoute.kt" to "if (LocalZkusebni.current) null else rememberOznameni()",
            "nastaveni/NastaveniObsah.kt" to "if (!zkusebni) RadkyPokladny(",
            "nastaveni/NastaveniObsah.kt" to "if (!zkusebni) TestSpojeniKarta(",
            "uzaverka/UzaverkaRoute.kt" to "if (!zkusebni) NabidkaZalohyBlok()",
            "uzaverka/UzaverkaSoucty.kt" to "if (LocalZkusebni.current) { // zkouška",
            "uzaverka/UzaverkaSoucty.kt" to "if (LocalZkusebni.current) return val r = radkyFronty(f)",
            "uzaverka/DetailUzaverkyObsah.kt" to "if (!LocalZkusebni.current) FrontaDetailu(u)",
            "historie/DetailObsah.kt" to "if (!LocalZkusebni.current) Pokusy(",
            // zkouška: prodejce „UKÁZKA“ IČO nemá, upozornění by mátlo (docs/51 kap. 8.3)
            "uctenka/UctenkaObsah.kt" to "if (uiState.chybiIco && !LocalZkusebni.current)",
            "historie/HistorieObsah.kt" to "if (LocalZkusebni.current) { ChipZkousky(modifier) return }",
            // ukázková data dostanou skutečný provoz procesu (bez nich by zkouška nezačala)
            "di/ModulyProstredi.kt" to "dokonciUkazkovaData( provoz = overene.provoz,",
        )
    }
}
