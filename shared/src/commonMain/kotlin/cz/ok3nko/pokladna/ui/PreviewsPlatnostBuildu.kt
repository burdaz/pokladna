@file:Suppress("MagicNumber") // sada @Preview pruhu platnosti buildu z TestFlightu (docs/54 kap. 5.4)

package cz.ok3nko.pokladna.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.ui.components.PlatnostBuilduPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

private const val KONEC_PLATNOSTI = 1_800_000_000L

@Composable
private fun PruhPlatnosti(pismo: Float, poKonci: Boolean) {
    PokladnaTheme {
        val hustota = Density(LocalDensity.current.density, pismo)
        CompositionLocalProvider(LocalDensity provides hustota) {
            PlatnostBuilduPruh(konecS = KONEC_PLATNOSTI, poKonci = poKonci)
        }
    }
}

@Preview(widthDp = 360)
@Composable
private fun PlatnostBuilduPredKoncemPreview() = PruhPlatnosti(1f, poKonci = false)

@Preview(widthDp = 360)
@Composable
private fun PlatnostBuilduPoKonciNejvetsiPismoPreview() = PruhPlatnosti(2f, poKonci = true)
