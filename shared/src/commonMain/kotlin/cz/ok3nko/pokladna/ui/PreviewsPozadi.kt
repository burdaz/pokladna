@file:Suppress("MagicNumber") // sada @Preview práce na pozadí (docs/52 kap. 4.6): 360 dp, i velké písmo

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.onboarding.OdesilaniNaIphonu
import cz.ok3nko.pokladna.pozadi.PozadiNastaveni
import cz.ok3nko.pokladna.pozadi.PozadiUiState
import cz.ok3nko.pokladna.prodej.PruhPozadi
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

@Composable
private fun Obal(pismo: Float, obsah: @Composable () -> Unit) {
    PokladnaTheme {
        val hustota = Density(LocalDensity.current.density, pismo)
        CompositionLocalProvider(LocalDensity provides hustota) {
            Column(
                modifier = Modifier.padding(PokladnaTheme.rozmery.okraj),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
            ) {
                obsah()
            }
        }
    }
}

private val IOS = PozadiUiState(karta = true, nezhasinaniDostupne = true)

@Composable
private fun PozadiIos(pismo: Float) = Obal(pismo) { PozadiNastaveni(IOS, {}) }

@Composable
private fun PozadiOmezene(pismo: Float) = Obal(pismo) {
    PruhPozadi()
    PozadiNastaveni(IOS.copy(omezene = true, nezhasinaniZapnuto = true, chybaUlozeni = true), {})
}

@Preview(widthDp = 360)
@Composable
private fun PozadiIosPreview() = PozadiIos(1f)

@Preview(widthDp = 360)
@Composable
private fun PozadiOmezenePreview() = PozadiOmezene(1f)

@Preview(widthDp = 360)
@Composable
private fun PozadiOmezeneVelkePismoPreview() = PozadiOmezene(1.6f)

@Preview(widthDp = 360)
@Composable
private fun OdesilaniNaIphonuPreview() = Obal(1f) { OdesilaniNaIphonu(potvrzeno = true, omezene = false) {} }

@Preview(widthDp = 360)
@Composable
private fun OdesilaniNaIphonuVelkePismoPreview() = Obal(1.6f) {
    OdesilaniNaIphonu(potvrzeno = false, omezene = true) {}
}
