@file:Suppress("MagicNumber") // sada @Preview upozornění obsluze (docs/49), i velké písmo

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
private fun Obal(pismo: Float = 1f, obsah: @Composable () -> Unit) {
    PokladnaTheme {
        CompositionLocalProvider(LocalDensity provides Density(2.75f, pismo), content = obsah)
    }
}

@Preview
@Composable
private fun UpozorneniProdejPreview() = Obal {
    ProdejPruhy(
        listOf(
            PruhProdeje.Fronta(null, 0, 0, 0, 2),
            PruhProdeje.Certifikat(KonecCertifikatu(PasmoCertifikatu.VELMI_BRZY, KONEC)),
        ),
        onZavriUpozorneni = {},
    )
}

@Preview
@Composable
private fun UpozorneniProslyCertifikatPreview() = Obal(pismo = 1.5f) {
    val konec = KonecCertifikatu(PasmoCertifikatu.NEPOUZITELNY, KONEC)
    ProdejPruhy(
        listOf(PruhProdeje.Fronta(Blokace.CERT_NEPOUZITELNY, 0, 0, 0, 0, konecCertifikatu = konec)),
        onZavriUpozorneni = {},
    )
}

@Preview
@Composable
private fun UpozorneniStavEetPreview() = Obal {
    val fronta = StavFronty(
        AktivitaFronty.Necinna, 2, 0, 2, 0, 0, 2, null, emptySet(), null, null, null,
        konecCertifikatu = KonecCertifikatu(PasmoCertifikatu.BRZY, KONEC),
    )
    StavEetObsah(StavEetUiState(fronta = fronta, chip = ChipFronty.CekaPres24h(2)), StavEetAkce.Zadne)
}
