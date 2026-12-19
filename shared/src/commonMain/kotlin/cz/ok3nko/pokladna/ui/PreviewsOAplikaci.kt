@file:Suppress("MagicNumber") // sada @Preview O aplikaci (světlý/tmavý režim, velké písmo)

package cz.ok3nko.pokladna.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.oaplikaci.DialogHlaseni
import cz.ok3nko.pokladna.oaplikaci.DokumentObsah
import cz.ok3nko.pokladna.oaplikaci.DruhDokumentu
import cz.ok3nko.pokladna.oaplikaci.OAplikaciObsah
import cz.ok3nko.pokladna.oaplikaci.StavDokumentu
import cz.ok3nko.pokladna.oaplikaci.blokyMarkdownu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

@Composable
private fun Obal(tmave: Boolean = false, pismo: Float = 1f, obsah: @Composable () -> Unit) {
    PokladnaTheme(darkTheme = tmave) {
        CompositionLocalProvider(LocalDensity provides Density(2.75f, pismo)) { obsah() }
    }
}

@Preview
@Composable
private fun OAplikaciPreview() = Obal { OAplikaciObsah("0.2.0 (200)", onZpet = {}, onDokument = {}) }

@Preview
@Composable
private fun OAplikaciTmavyVelkePismoPreview() =
    Obal(tmave = true, pismo = 1.5f) { OAplikaciObsah("0.2.0 (200)", onZpet = {}, onDokument = {}) }

@Preview
@Composable
private fun DialogHlaseniPreview() = Obal(pismo = 1.3f) { DialogHlaseni(onOtevrit = {}, onZrusit = {}) }

@Preview
@Composable
private fun DokumentPreview() = Obal {
    DokumentObsah(
        druh = DruhDokumentu.ZASADY,
        stav = StavDokumentu.Nacten(
            blokyMarkdownu("# Zásady\n\nText **tučně** a [odkaz](https://ok3nko.cz).\n\n- první\n- druhý"),
        ),
        onZpet = {},
    )
}
