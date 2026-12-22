@file:Suppress("TooManyFunctions", "MagicNumber") // sada @Preview Storna (světlý/tmavý režim, velké písmo)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.RadekHistorie
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.historie.DetailAkce
import cz.ok3nko.pokladna.historie.DetailObsah
import cz.ok3nko.pokladna.historie.DetailUiState
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniAkce
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniObsah
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniUiState
import cz.ok3nko.pokladna.potvrzeni.RadekEet
import cz.ok3nko.pokladna.storno.ChybaStorna
import cz.ok3nko.pokladna.storno.ChybaZadani
import cz.ok3nko.pokladna.storno.DialogStorna
import cz.ok3nko.pokladna.storno.KombinovaneStorno
import cz.ok3nko.pokladna.storno.StornoAkce
import cz.ok3nko.pokladna.storno.StornoObsah
import cz.ok3nko.pokladna.storno.StornoUiState
import cz.ok3nko.pokladna.storno.Stornovatelnost
import cz.ok3nko.pokladna.storno.Zadani
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

private const val T0 = 1_797_341_520L // 15. 12. 2026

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

private fun hotove() = StornoUiState(
    nacitani = false,
    poradCis = "2610000123",
    zbytek = Halere(25_000),
    vstup = "250",
    zpusob = ZpusobVraceni.HOTOVE,
    zadani = Zadani(Halere(25_000), null),
    test = true,
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoHotovePreview() = Obal { StornoObsah(hotove(), StornoAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoHotoveTmavyPreview() = Obal(tmave = true) { StornoObsah(hotove(), StornoAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoHotoveVelkePismoPreview() = Obal(pismo = 1.3f) { StornoObsah(hotove(), StornoAkce.Zadne) }

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoQrHalereHotovePreview() = Obal {
    // QR 24,50 → hotově zadáno 24,50: odmítnuto, vede na převod
    StornoObsah(
        hotove().copy(
            zbytek = Halere(2_450),
            vstup = "24,50",
            zadani = Zadani(null, ChybaZadani.HALERE_HOTOVE),
        ),
        StornoAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoQrPrevodPreview() = Obal {
    StornoObsah(
        hotove().copy(
            zbytek = Halere(2_450),
            vstup = "24,50",
            zpusob = ZpusobVraceni.PREVOD,
            zadani = Zadani(Halere(2_450), null),
        ),
        StornoAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoKombinovanaPreview() = Obal {
    StornoObsah(
        hotove().copy(
            kombinovana = KombinovaneStorno(Halere(10_000), Halere(15_000)),
            vstup = "100",
            zadani = Zadani(Halere(10_000), null),
        ),
        StornoAkce.Zadne,
    )
}

@Preview(widthDp = 320, heightDp = 568)
@Composable
private fun StornoPlneUlozisteMalyDisplejPreview() = Obal(pismo = 1.3f) {
    StornoObsah(
        hotove().copy(zpusob = ZpusobVraceni.PREVOD, chyba = ChybaStorna.PLNE_ULOZISTE_PREVOD),
        StornoAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoDialogPrevodPreview() = Obal(pismo = 1.3f) {
    StornoObsah(
        hotove().copy(
            zpusob = ZpusobVraceni.PREVOD,
            dialog = DialogStorna(Halere(25_000), ZpusobVraceni.PREVOD),
        ),
        StornoAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoOdmitnutaTmavyPreview() = Obal(tmave = true) {
    StornoObsah(hotove().copy(odmitnuta = true), StornoAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoHlaskaPreview() = Obal {
    StornoObsah(hotove().copy(chyba = ChybaStorna.PREVYSUJE_ZBYTEK), StornoAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoObsazenoPreview() = Obal(pismo = 1.3f) {
    StornoObsah(hotove().copy(chyba = ChybaStorna.OBSAZENO), StornoAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoNejasnyPreview() = Obal {
    StornoObsah(hotove().copy(nejasny = true), StornoAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoUkladamPreview() = Obal {
    StornoObsah(hotove().copy(ukladam = true), StornoAkce.Zadne)
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoPlneVracenoPreview() = Obal {
    StornoObsah(
        hotove().copy(zbytek = Halere(0), stornovatelnost = Stornovatelnost.PLNE_VRACENO),
        StornoAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun StornoNacitaniPreview() = Obal { StornoObsah(StornoUiState(), StornoAkce.Zadne) }

private fun trzbaStorno(varovani: List<VarovaniProdeje> = emptyList()) = HotovaTrzba(
    id = TrzbaId(24),
    poradCis = "2610000124",
    datTrzby = T0,
    varovani = varovani,
    celkem = Halere(-25_000),
    typ = TypTrzby.STORNO,
)

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PotvrzeniStornoPreview() = Obal {
    PotvrzeniObsah(
        PotvrzeniUiState(
            trzba = trzbaStorno(),
            celkem = Halere(-25_000),
            eet = RadekEet.CekaBezPokusu,
            zbyvaS = 8,
            test = true,
        ),
        PotvrzeniAkce.Zadne,
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun PotvrzeniStornoPuvodniOdmitnutaPreview() = Obal(tmave = true, pismo = 1.3f) {
    PotvrzeniObsah(
        PotvrzeniUiState(
            trzba = trzbaStorno(listOf(VarovaniProdeje.PuvodniOdmitnuta)),
            celkem = Halere(-25_000),
            eet = RadekEet.CekaBezPokusu,
            test = true,
        ),
        PotvrzeniAkce({}, {}, {}, {}, onOtevritPuvodni = {}),
    )
}

private fun odmitnutyDetail(): DetailTrzby {
    val r = RadekHistorie(
        id = TrzbaId(21),
        poradCis = "2610000121",
        cas = T0 - 3_600,
        celkem = Halere(5_000),
        typ = TypTrzby.PRODEJ,
        hotove = Halere(5_000),
        bezhotovostne = Halere(0),
        zpusob = ZpusobPlatby.HOTOVE,
        stavEet = StavEet.ODMITNUTA,
        bezVazby = false,
        lhuta = Lhuta.OK,
        vBudoucnosti = false,
    )
    return DetailTrzby(
        radek = r,
        prostredi = EetEnvironment.PLAYGROUND,
        polozky = emptyList(),
        zbytekKStornu = Halere(5_000),
        storna = emptyList(),
        puvodni = null,
        duvodBezVazby = null,
        puvodniPoradCis = null,
        stavEet = StavEetTrzby.Odmitnuta(7, null, Lhuta.OK),
        pokusy = emptyList(),
    )
}

@Preview(widthDp = 360, heightDp = 800)
@Composable
private fun DetailOdmitnutaStornoDialogPreview() = Obal(pismo = 1.3f) {
    val d = odmitnutyDetail()
    DetailObsah(
        DetailUiState(nacitani = false, detail = d, eet = d.stavEet, dialogStorno = true, test = true),
        DetailAkce.Zadne,
        sdiletLog = {},
    )
}
