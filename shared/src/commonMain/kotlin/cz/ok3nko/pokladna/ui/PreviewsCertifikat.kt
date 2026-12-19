@file:Suppress("MagicNumber") // sada @Preview výměny certifikátu (světlý/tmavý režim, velké písmo)

package cz.ok3nko.pokladna.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import cz.ok3nko.pokladna.certifikat.AktivniCertifikat
import cz.ok3nko.pokladna.certifikat.CertifikatAkce
import cz.ok3nko.pokladna.certifikat.CertifikatObsah
import cz.ok3nko.pokladna.certifikat.CertifikatUiState
import cz.ok3nko.pokladna.certifikat.ChybaCertifikatu
import cz.ok3nko.pokladna.certifikat.PlatnostCertifikatu
import cz.ok3nko.pokladna.certifikat.PopisCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu
import cz.ok3nko.pokladna.ui.components.PlaygroundPruh
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme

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

private const val EIC = "CZ12345678"
private val AKTIVNI = AktivniCertifikat.Je(EIC, 1_797_000_000, 1_828_600_000, PlatnostCertifikatu.PLATI)
private val NOVY = PopisCertifikatu(EIC, 1_860_200_000)

@Preview
@Composable
private fun CertifikatNactenyPreview() = Obal {
    CertifikatObsah(CertifikatUiState(nacteny = NOVY), AKTIVNI, "novy.p12", null, CertifikatAkce.Zadne)
}

@Preview
@Composable
private fun CertifikatDialogPreview() = Obal {
    // nový končí dřív než dosavadní → varování v dialogu
    val stav = CertifikatUiState(nacteny = PopisCertifikatu(EIC, 1_800_000_000), vymena = true)
    CertifikatObsah(stav, AKTIVNI, "stary.p12", null, CertifikatAkce.Zadne)
}

@Preview
@Composable
private fun CertifikatJineEicPreview() = Obal(tmave = true) {
    val stav = CertifikatUiState(chyba = ChybaCertifikatu.JINE_EIC)
    val aktivni = AKTIVNI.copy(platnost = PlatnostCertifikatu.BRZY_VYPRSI)
    CertifikatObsah(stav, aktivni, null, null, CertifikatAkce.Zadne)
}

@Preview
@Composable
private fun CertifikatVymenenPreview() = Obal(pismo = 1.5f) {
    val stav = CertifikatUiState(aktivovano = true, zmena = ZmenaCertifikatu.NOVY)
    CertifikatObsah(stav, AKTIVNI, null, null, CertifikatAkce.Zadne)
}
