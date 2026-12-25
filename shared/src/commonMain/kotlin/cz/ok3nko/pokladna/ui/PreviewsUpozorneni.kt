@file:Suppress("MagicNumber") // sada @Preview upozornění obsluze (docs/49): 360 dp, i velké písmo

package cz.ok3nko.pokladna.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.KonecCertifikatu
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.PruhProdeje
import cz.ok3nko.pokladna.prodej.ProdejPruhy
import cz.ok3nko.pokladna.staveet.StavEetAkce
import cz.ok3nko.pokladna.staveet.StavEetObsah
import cz.ok3nko.pokladna.staveet.StavEetUiState
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

private const val KONEC = 1_800_000_000L

@Composable
private fun Obal(pismo: Float, obsah: @Composable () -> Unit) {
    PokladnaTheme {
        val hustota = Density(LocalDensity.current.density, pismo)
        CompositionLocalProvider(LocalDensity provides hustota, content = obsah)
    }
}

/** Pruhy ťuknutelné celou plochou: certifikát, blokace, opakovaná chyba 8 a výzva k aktualizaci. */
@Composable
private fun PruhyProdej(pismo: Float) = Obal(pismo) {
    val prosly = KonecCertifikatu(PasmoCertifikatu.NEPOUZITELNY, KONEC)
    ProdejPruhy(
        listOf(
            PruhProdeje.Fronta(Blokace.CERT_NEPOUZITELNY, 0, 0, 0, 2, konecCertifikatu = prosly),
            PruhProdeje.Aktualizace,
            PruhProdeje.Certifikat(KonecCertifikatu(PasmoCertifikatu.VELMI_BRZY, KONEC)),
        ),
        onZavriUpozorneni = {},
    )
}

@Composable
private fun PruhStavEet(pismo: Float) = Obal(pismo) {
    val fronta = StavFronty(
        AktivitaFronty.Necinna, 2, 0, 2, 0, 0, 2, null, emptySet(), null, null, null,
        konecCertifikatu = KonecCertifikatu(PasmoCertifikatu.BRZY, KONEC),
        vyzvaAktualizace = true,
    )
    StavEetObsah(StavEetUiState(fronta = fronta, chip = ChipFronty.CekaPres24h(2)), StavEetAkce.Zadne)
}

@Preview(widthDp = 360)
@Composable
private fun UpozorneniProdejPreview() = PruhyProdej(1f)

@Preview(widthDp = 360)
@Composable
private fun UpozorneniProdejVetsiPismoPreview() = PruhyProdej(1.3f)

@Preview(widthDp = 360)
@Composable
private fun UpozorneniProdejNejvetsiPismoPreview() = PruhyProdej(2f)

@Preview(widthDp = 360)
@Composable
private fun UpozorneniStavEetPreview() = PruhStavEet(1f)

@Preview(widthDp = 360)
@Composable
private fun UpozorneniStavEetVetsiPismoPreview() = PruhStavEet(1.3f)

@Preview(widthDp = 360)
@Composable
private fun UpozorneniStavEetNejvetsiPismoPreview() = PruhStavEet(2f)
