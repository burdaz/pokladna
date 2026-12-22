@file:Suppress("TooManyFunctions", "MagicNumber") // sada @Preview vratky bez dokladu (světlý/tmavý režim, velké písmo)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniAkce
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniObsah
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniUiState
import cz.ok3nko.pokladna.potvrzeni.RadekEet
import cz.ok3nko.pokladna.storno.ChybaStorna
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.vratka.ChybaCastky
import cz.ok3nko.pokladna.vratka.DialogVratky
import cz.ok3nko.pokladna.vratka.VratkaAkce
import cz.ok3nko.pokladna.vratka.VratkaObsah
import cz.ok3nko.pokladna.vratka.VratkaUiState
import cz.ok3nko.pokladna.vratka.VyjimkaVratky

@Composable
private fun Obal(tmave: Boolean = false, pismo: Float = 1f, obsah: @Composable () -> Unit) {
    PokladnaTheme(darkTheme = tmave) {
        CompositionLocalProvider(LocalDensity provides Density(2.75f, pismo)) {
            Column {
                PlaygroundPruh()
                obsah()
            }
        }
    }
}

private fun vychozi() = VratkaUiState(
    vstup = "250",
    castka = Halere(25_000),
    test = true,
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaPreview() = Obal { VratkaObsah(vychozi(), VratkaAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaTmavaPreview() = Obal(tmave = true) { VratkaObsah(vychozi(), VratkaAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaVelkePismoPreview() = Obal(pismo = 1.3f) { VratkaObsah(vychozi(), VratkaAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaCisloChybaPreview() = Obal {
    VratkaObsah(
        vychozi().copy(duvod = DuvodBezVazby.PRODEJ_NEDOSTUPNY, cislo = "123", chybaCisla = true),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaHaleroveHotovePreview() = Obal {
    VratkaObsah(
        vychozi().copy(vstup = "24,50", castka = null, chybaCastky = ChybaCastky.HALERE_HOTOVE),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaDialogPodLimitemPreview() = Obal {
    VratkaObsah(
        vychozi().copy(
            dialog = DialogVratky(Halere(25_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, null, false),
        ),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaDialogNadLimitemPreview() = Obal(pismo = 1.3f) {
    VratkaObsah(
        vychozi().copy(
            vstup = "2500",
            castka = Halere(250_000),
            zpusob = ZpusobVraceni.PREVOD,
            dialog = DialogVratky(Halere(250_000), ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI, null, true),
        ),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaDialogNadLimitemTmavyPreview() = Obal(tmave = true) {
    VratkaObsah(
        vychozi().copy(
            dialog = DialogVratky(
                castka = Halere(250_000),
                zpusob = ZpusobVraceni.HOTOVE,
                duvod = DuvodBezVazby.PRODEJ_NEDOSTUPNY,
                cislo = "2610000123",
                nadLimit = true,
            ),
        ),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaProdejVPokladneDetailPreview() = Obal {
    VratkaObsah(
        vychozi().copy(
            cislo = "2610000123",
            vyjimka = VyjimkaVratky.PRODEJ_V_POKLADNE,
            prodejKDetailu = 42L,
        ),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaProdejVPokladnePreview() = Obal {
    VratkaObsah(
        vychozi().copy(cislo = "2610000123", vyjimka = VyjimkaVratky.PRODEJ_V_POKLADNE),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaCisloTetoPokladnyTmavaPreview() = Obal(tmave = true, pismo = 1.3f) {
    VratkaObsah(
        vychozi().copy(cislo = "2610000124", vyjimka = VyjimkaVratky.CISLO_TETO_POKLADNY),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaHlaskaPreview() = Obal {
    VratkaObsah(vychozi().copy(chyba = ChybaStorna.OBSAZENO), VratkaAkce.Zadne)
}

@Preview(widthDp = 320, heightDp = 568)
@Composable
private fun VratkaPlneUlozisteMalyDisplejPreview() = Obal(pismo = 1.3f) {
    VratkaObsah(
        vychozi().copy(zpusob = ZpusobVraceni.PREVOD, chyba = ChybaStorna.PLNE_ULOZISTE_PREVOD),
        VratkaAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaNejasnaPreview() = Obal { VratkaObsah(vychozi().copy(nejasny = true), VratkaAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun VratkaUlozenaJindePreview() = Obal { VratkaObsah(vychozi().copy(ulozeno = 24), VratkaAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PotvrzeniVratkaPreview() = Obal(pismo = 1.3f) {
    PotvrzeniObsah(
        PotvrzeniUiState(
            trzba = HotovaTrzba(
                id = TrzbaId(25),
                poradCis = "2610000125",
                datTrzby = 1_797_341_520L,
                celkem = Halere(-25_000),
                typ = TypTrzby.STORNO,
            ),
            celkem = Halere(-25_000),
            eet = RadekEet.CekaBezPokusu,
            zbyvaS = 8,
            test = true,
            duvodVratky = DuvodBezVazby.JINE_ZARIZENI,
        ),
        PotvrzeniAkce.Zadne,
    )
}
