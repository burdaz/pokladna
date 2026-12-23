@file:Suppress("MagicNumber", "TooManyFunctions") // sada @Preview sekce Logo a úpravy loga (docs/51 kap. 7, 8.2)

package cz.ok3nko.pokladna.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.nastaveni.uctenka.FazeEditoru
import cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyAkce
import cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyObsah
import cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyUiState
import cz.ok3nko.pokladna.nastaveni.uctenka.VzorUctenky
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.ChybaLoga
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.FazeLogo
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoAkce
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoUiState
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.LogoUpravaObsah
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.VysledekLoga
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import kotlin.math.sqrt

private const val SIRKA = 384
private const val VYSKA = 160

/** Ukázkový obrázek: světlé pozadí se stínem (jas klesá doprava), tmavý kruh a pruh (jako vizitka stánku). */
private fun ukazkovyJas(svetle: Int = 235, tmave: Int = 40): ByteArray = ByteArray(SIRKA * VYSKA) { i ->
    val x = i % SIRKA
    val y = i / SIRKA
    val dx = x - 110
    val dy = y - VYSKA / 2
    val r = sqrt((dx * dx + dy * dy).toDouble())
    val kruh = r in 38.0..58.0
    val pruh = y in 60..100 && x in 190..350
    val pozadi = svetle - x / 12
    (if (kruh || pruh) tmave else pozadi).toByte()
}

private fun logo(tmavost: Int = 0, jas: ByteArray = ukazkovyJas()): LogoUctenky =
    PrevodLoga.preved(jas, SIRKA, VYSKA, tmavost)

private val UKAZKOVE = logo()

private fun klid(ulozene: LogoUctenky? = null, podporovano: Boolean = true) =
    LogoUiState(faze = FazeLogo.NECINNY, podporovano = podporovano, ulozene = ulozene)

private fun uprava(tmavost: Int = 0, jas: ByteArray = ukazkovyJas(), faze: FazeLogo = FazeLogo.UPRAVA): LogoUiState {
    val nahled = logo(tmavost, jas)
    return LogoUiState(
        faze = faze,
        podporovano = true,
        nahled = nahled,
        tmavost = tmavost,
        prazdne = PrevodLoga.jePrazdne(nahled),
        prilisCerne = PrevodLoga.jePrilisCerne(nahled),
    )
}

private fun textStav(logo: LogoUctenky?): UctenkaTextyUiState {
    val konec = listOf(OdstavecTextu("Děkujeme za nákup!", VelikostTextu.L, tucne = true))
    return UctenkaTextyUiState(
        faze = FazeEditoru.EDITACE,
        odstavce = listOf(
            cz.ok3nko.pokladna.nastaveni.uctenka.OdstavecEditoru(0, "Děkujeme za nákup!", VelikostTextu.L, true),
        ),
        radku = 1,
        znaku = 18,
        nahled = VzorUctenky.sestav(null, konec, TEXTY_VZORU, CAS_VZORU, logo),
    )
}

@Composable
private fun Obal(tmave: Boolean = false, pismo: Float = 1f, obsah: @Composable () -> Unit) {
    PokladnaTheme(darkTheme = tmave) {
        CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, pismo)) { obsah() }
    }
}

@Composable
private fun Nastaveni(logo: LogoUiState, tmave: Boolean = false, pismo: Float = 1f) = Obal(tmave, pismo) {
    UctenkaTextyObsah(textStav(logo.logoProVzor), UctenkaTextyAkce.Zadne, logo, LogoAkce.Zadne)
}

@Composable
private fun Uprava(stav: LogoUiState, tmave: Boolean = false, pismo: Float = 1f) = Obal(tmave, pismo) {
    LogoUpravaObsah(stav, textStav(stav.nahled).nahled, LogoAkce.Zadne)
}

/** Bez loga: „Žádné logo“, Vybrat obrázek; Odebrat se nezobrazí. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekcePrazdnaPreview() = Nastaveni(klid())

/** Uložené logo (přesné bity na bílém papíru), Vybrat obrázek a Odebrat. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceUlozenePreview() = Nastaveni(klid(UKAZKOVE))

/** Tmavý režim: papír s logem zůstává bílý, náhled VZOR taky. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceUlozeneTmavePreview() = Nastaveni(klid(UKAZKOVE), tmave = true)

/** iOS bez dekodéru: výběr se nezobrazí, uložené logo (např. z obnovy) jde odebrat. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceBezPodporyPreview() = Nastaveni(klid(UKAZKOVE, podporovano = false))

/** Čtení nebo dekódování: průběh a text, tlačítka vypnutá. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceDekodovaniPreview() = Nastaveni(klid(UKAZKOVE).copy(faze = FazeLogo.DEKODOVANI))

/** Soubor nejde použít: červený pruh s OK, po OK zpět do klidu. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceChybaPreview() =
    Nastaveni(klid(UKAZKOVE).copy(faze = FazeLogo.CHYBA, chyba = ChybaLoga.NEPODPOROVANY_FORMAT))

/** Obrázek přes 10 MB. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceVelkySouborPreview() =
    Nastaveni(klid().copy(faze = FazeLogo.CHYBA, chyba = ChybaLoga.PRILIS_VELKY_SOUBOR), tmave = true)

/** Po uložení: zelený pruh „Logo je uložené“. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceUlozenoPreview() = Nastaveni(klid(UKAZKOVE).copy(vysledek = VysledekLoga.ULOZENO))

/** Odebrání: potvrzovací dialog. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceOdebratDialogPreview() = Nastaveni(klid(UKAZKOVE).copy(dialogOdebrat = true))

/** Čtení uloženého loga selhalo: Zkusit znovu. */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekceNactenoSelhaloPreview() = Nastaveni(LogoUiState(faze = FazeLogo.NACTENI_SELHALO))

/** Úprava, výchozí tmavost 0 (automatický práh): náhled bitů, posuvník, Uložit, pod tím VZOR s logem. */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaVychoziPreview() = Uprava(uprava())

/** Tmavost +30 v tmavém režimu: víc černé, hodnota „+30“ i číslem. */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaTmavsiPreview() = Uprava(uprava(tmavost = 30), tmave = true)

/** Tmavost −40: světlejší logo. */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaSvetlejsiPreview() = Uprava(uprava(tmavost = -40))

/** Prázdné logo (bílý obrázek): žluté varování, Uložit jde. */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaPrazdnePreview() = Uprava(uprava(jas = ByteArray(SIRKA * VYSKA) { 0xFF.toByte() }))

/** Téměř celé černé logo: žluté varování, Uložit jde. */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaCernePreview() = Uprava(uprava(jas = ByteArray(SIRKA * VYSKA) { 0x10 }))

/** Uložení selhalo: zůstává Úprava, červený pruh. */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaChybaUlozeniPreview() = Uprava(uprava().copy(vysledek = VysledekLoga.DB_NEDOSTUPNA))

/** Zpět v úpravě: „Zahodit úpravy?“. */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaZahoditPreview() = Uprava(uprava().copy(dialogZahodit = true))

/** Ukládání: tlačítko „Ukládám logo…“ vypnuté, posuvník vypnutý. */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaUkladaniPreview() = Uprava(uprava(faze = FazeLogo.UKLADANI), tmave = true)

/** Největší písmo systému (200 %). */
@Preview(widthDp = 360, heightDp = 1000)
@Composable
private fun LogoUpravaNejvetsiPismoPreview() = Uprava(uprava(tmavost = 10), pismo = 2f)

/** Uložená hodnota loga se nedala přečíst: upozornění a Odebrat (i na iOS bez výběru). */
@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun LogoSekcePoskozenePreview() = Nastaveni(klid(podporovano = false).copy(poskozeneLogo = true))
