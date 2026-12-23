@file:Suppress("MagicNumber", "TooManyFunctions") // sada @Preview Nastavení › Účtenka (docs/51 kap. 8.2), 360 × 800 dp

package cz.ok3nko.pokladna.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.nastaveni.uctenka.ChybaOdstavceUi
import cz.ok3nko.pokladna.nastaveni.uctenka.FazeEditoru
import cz.ok3nko.pokladna.nastaveni.uctenka.OdstavecEditoru
import cz.ok3nko.pokladna.nastaveni.uctenka.TextyVzoru
import cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyAkce
import cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyObsah
import cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyUiState
import cz.ok3nko.pokladna.nastaveni.uctenka.VysledekUlozeniTextu
import cz.ok3nko.pokladna.nastaveni.uctenka.VzorUctenky
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.FazeLogo
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoAkce
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoUiState
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

internal const val CAS_VZORU = 1_800_000_000L

internal val TEXTY_VZORU = TextyVzoru(
    texty = TextyUctenky(
        testovaciProstredi = "VZOR – NENÍ DOKLAD",
        kopie = "KOPIE",
        ico = "IČO",
        neplatceDph = "Neplátce DPH",
        stornoDokladu = "STORNO dokladu č.",
        stornoVraceni = "STORNO – vrácení",
        doklad = "Doklad č.",
        celkem = "CELKEM",
        zaplacenoHotove = "Zaplaceno hotově",
        zaplacenoQr = "Zaplaceno převodem (QR)",
        vracenoHotove = "Vráceno hotově",
        vracenoQr = "Vráceno převodem (QR)",
        platbaQrVs = "Platba QR, VS",
        eetPok = "EET POK",
        eetCeka = "EET: VZOR",
        ej = "EJ",
        pokladna = "pokladna",
        vraceniKDokladu = "Vrácení k dokladu č.",
        vraceni = "Vrácení",
        zbozi = "Zboží",
        mena = "Kč",
        pdfNazev = "Účtenka",
        pdfNazevTest = "Účtenka TEST",
    ),
    prodejce = "Název prodejce",
    adresa = "Adresa prodejce",
    polozka1 = "Ukázková položka A",
    polozka2 = "Ukázková položka B",
    cislo = "VZOR",
)

private val ZAPIS = OdstavecTextu("Zapsán v živnostenském rejstříku", VelikostTextu.S)
private val DEKUJEME = OdstavecTextu("Děkujeme za nákup!\nPřijďte zase.", VelikostTextu.L, tucne = true)
private val WEB = OdstavecTextu("www.stanek-u-lipy.cz", zarovnani = Zarovnani.VLEVO)

private fun editor(vararg o: OdstavecTextu): List<OdstavecEditoru> =
    o.mapIndexed { i, x -> OdstavecEditoru(i, x.text, x.velikost, x.tucne, x.zarovnani) }

/** Stav editoru s náhledem sestaveným stejnou cestou jako ve ViewModelu (bez prodejce = náhradní údaje). */
private fun stav(
    odstavce: List<OdstavecEditoru>,
    zmeneno: Boolean = false,
    radku: Int = 0,
    znaku: Int = 0,
    poskozeno: Boolean = false,
    chyby: Map<Int, List<ChybaOdstavceUi>> = emptyMap(),
    vysledek: VysledekUlozeniTextu? = null,
    dialog: Boolean = false,
): UctenkaTextyUiState {
    val konec = odstavce.map { OdstavecTextu(it.text, it.velikost, it.tucne, it.zarovnani) }
    return UctenkaTextyUiState(
        faze = FazeEditoru.EDITACE,
        odstavce = odstavce,
        poskozeno = poskozeno,
        chyby = chyby,
        radku = radku,
        znaku = znaku,
        zmeneno = zmeneno,
        vysledek = vysledek,
        nahled = VzorUctenky.sestav(null, konec.filter { it.text.isNotBlank() }, TEXTY_VZORU, CAS_VZORU),
        dialogOdchodu = dialog,
    )
}

@Composable
private fun Obal(
    stav: UctenkaTextyUiState,
    tmave: Boolean = false,
    pismo: Float = 1f,
    logo: LogoUiState = LogoUiState(faze = FazeLogo.NECINNY, podporovano = true),
) {
    PokladnaTheme(darkTheme = tmave) {
        val hustota = Density(LocalDensity.current.density, pismo)
        CompositionLocalProvider(LocalDensity provides hustota) {
            UctenkaTextyObsah(stav, UctenkaTextyAkce.Zadne, logo, LogoAkce.Zadne)
        }
    }
}

/** Prázdný konec: výzva přidat odstavec a vzor bez vlastního textu; Uložit je vypnuté (není co ukládat). */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyPrazdnePreview() = Obal(stav(emptyList()))

/** Dva uložené odstavce (S na střed, L tučně dvouřádkový); nic nezměněno, Uložit vypnuté. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyUlozenePreview() = Obal(stav(editor(ZAPIS, DEKUJEME), radku = 3, znaku = 62))

/** Rozpracovaná změna: třetí odstavec vlevo, Uložit zapnuté, v počítadle 4 řádky. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyRozpracovanePreview() =
    Obal(stav(editor(ZAPIS, DEKUJEME, WEB), zmeneno = true, radku = 4, znaku = 83), tmave = true)

/** Chyby: znak mimo sadu (emoji), rozložená diakritika, odstavec přes limit; Uložit vypnuté, počítadlo červeně. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyChybyPreview() {
    val odstavce = editor(
        OdstavecTextu("Děkujeme \uD83D\uDE00"),
        OdstavecTextu("Cafe\u0301 u Lípy", VelikostTextu.L),
        OdstavecTextu("x".repeat(210)),
    )
    Obal(
        stav(
            odstavce = odstavce,
            zmeneno = true,
            radku = 19,
            znaku = 520,
            chyby = mapOf(
                0 to listOf(ChybaOdstavceUi.ZnakMimoSadu(10, "\uD83D\uDE00")),
                1 to listOf(ChybaOdstavceUi.KombinujiciZnak(5)),
                2 to listOf(ChybaOdstavceUi.Dlouhy),
            ),
        ).copy(chybaZnaku = true),
    )
}

/** Poškozený uložený text: upozornění nahoře, prázdný editor; po uložení pruh „Uloženo“. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyPoskozenoPreview() = Obal(stav(emptyList(), poskozeno = true))

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyUlozenoPreview() =
    Obal(stav(editor(ZAPIS), radku = 1, znaku = 32, vysledek = VysledekUlozeniTextu.ULOZENO))

/** Playground v režimu jen pro ověření: nic se neuložilo (žlutý pruh nad tlačítkem). */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyJenOvereniPreview() = Obal(
    stav(editor(ZAPIS), zmeneno = true, radku = 1, znaku = 32, vysledek = VysledekUlozeniTextu.JEN_OVERENI),
)

/** Databáze nedostupná při ukládání: červený pruh, text zůstává v editoru. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyDbNedostupnaPreview() = Obal(
    stav(editor(ZAPIS), zmeneno = true, radku = 1, znaku = 32, vysledek = VysledekUlozeniTextu.DB_NEDOSTUPNA),
)

/** Zpět s neuloženými změnami: dialog „Zahodit změny?“. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyDialogPreview() =
    Obal(stav(editor(ZAPIS, DEKUJEME), zmeneno = true, radku = 3, znaku = 62, dialog = true))

/** Čtení uloženého textu selhalo: bez editoru, jen Zkusit znovu. */
@Preview(widthDp = 360, heightDp = 400)
@Composable
private fun UctenkaTextyNacteniSelhaloPreview() = Obal(UctenkaTextyUiState(faze = FazeEditoru.NACTENI_SELHALO))

@Preview(widthDp = 360, heightDp = 300)
@Composable
private fun UctenkaTextyNacitaniPreview() = Obal(UctenkaTextyUiState())

/** Největší písmo systému (200 %): karty i tlačítka rostou, nic se neřeže. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun UctenkaTextyNejvetsiPismoPreview() =
    Obal(stav(editor(ZAPIS, DEKUJEME), zmeneno = true, radku = 3, znaku = 62), tmave = true, pismo = 2f)
