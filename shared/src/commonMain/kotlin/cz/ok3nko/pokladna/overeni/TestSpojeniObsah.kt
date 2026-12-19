@file:Suppress("MatchingDeclarationName") // soubor = karta, krok a třída akcí

package cz.ok3nko.pokladna.overeni

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.test_again
import cz.ok3nko.pokladna.resources.test_also_warnings
import cz.ok3nko.pokladna.resources.test_button
import cz.ok3nko.pokladna.resources.test_err_cert_key
import cz.ok3nko.pokladna.resources.test_err_cert_unusable
import cz.ok3nko.pokladna.resources.test_err_closed
import cz.ok3nko.pokladna.resources.test_err_db
import cz.ok3nko.pokladna.resources.test_err_eic
import cz.ok3nko.pokladna.resources.test_err_eic_rejected
import cz.ok3nko.pokladna.resources.test_err_eic_unit
import cz.ok3nko.pokladna.resources.test_err_environment
import cz.ok3nko.pokladna.resources.test_err_generic
import cz.ok3nko.pokladna.resources.test_err_invalid_response
import cz.ok3nko.pokladna.resources.test_err_local
import cz.ok3nko.pokladna.resources.test_err_network
import cz.ok3nko.pokladna.resources.test_err_no_cert
import cz.ok3nko.pokladna.resources.test_err_not_allowed
import cz.ok3nko.pokladna.resources.test_err_not_configured
import cz.ok3nko.pokladna.resources.test_err_rejected
import cz.ok3nko.pokladna.resources.test_err_rejected_no_code
import cz.ok3nko.pokladna.resources.test_err_sender
import cz.ok3nko.pokladna.resources.test_err_temporary
import cz.ok3nko.pokladna.resources.test_err_timeout
import cz.ok3nko.pokladna.resources.test_err_undelivered
import cz.ok3nko.pokladna.resources.test_err_unit
import cz.ok3nko.pokladna.resources.test_finish
import cz.ok3nko.pokladna.resources.test_hint
import cz.ok3nko.pokladna.resources.test_link_cert
import cz.ok3nko.pokladna.resources.test_link_data
import cz.ok3nko.pokladna.resources.test_ok
import cz.ok3nko.pokladna.resources.test_ok_warning
import cz.ok3nko.pokladna.resources.test_prod_note
import cz.ok3nko.pokladna.resources.test_running
import cz.ok3nko.pokladna.resources.test_title
import cz.ok3nko.pokladna.resources.test_warn_time
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Akce karty testu spojení. */
class AkceTestu(val onTestovat: () -> Unit, val onUdajePokladny: () -> Unit, val onCertifikat: () -> Unit) {
    companion object {
        val Zadne = AkceTestu({}, {}, {})
    }
}

/**
 * Karta testu spojení ověřovacím módem (docs/36 kap. 2.5): popis, výsledek a tlačítko, které je během běhu zakázané.
 * Používá ji krok onboardingu i řádek v Nastavení.
 */
@Composable
fun TestSpojeniKarta(stav: StavTestu, akce: AkceTestu, modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        Text(stringResource(Res.string.test_title), style = MaterialTheme.typography.headlineSmall)
        Text(stringResource(Res.string.test_hint), style = MaterialTheme.typography.bodyLarge)
        when (stav) {
            StavTestu.Nespusteno -> Unit
            StavTestu.Bezi -> StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.test_running))
            is StavTestu.Hotovo -> VysledekTestuObsah(stav.vysledek, akce)
        }
        val behem = stav == StavTestu.Bezi
        SekundarniAkce(
            text = stringResource(if (stav is StavTestu.Hotovo) Res.string.test_again else Res.string.test_button),
            onClick = akce.onTestovat,
            enabled = !behem,
        )
    }
}

@Composable
private fun VysledekTestuObsah(v: VysledekTestu, akce: AkceTestu) {
    StavovyPruh(uroven(v), textVysledku(v))
    // další kódy varování u chyby nastavení se neztrácejí (u výsledků, které je uvádějí už v hlavním textu, ne)
    if (v.kody.isNotEmpty() && !v.kodyVTextu) {
        StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.test_also_warnings, v.kody.joinToString(", ")))
    }
    if (v.odkazUdaje) SekundarniAkce(stringResource(Res.string.test_link_data), akce.onUdajePokladny)
    if (v.odkazCertifikat) SekundarniAkce(stringResource(Res.string.test_link_cert), akce.onCertifikat)
}

private fun uroven(v: VysledekTestu): UrovenStavu = when {
    v.uspech -> UrovenStavu.OK

    v.druh == DruhTestu.CAS_VAROVANI -> UrovenStavu.VAROVANI

    // zavřená brána B-2 není chyba uživatele, jen stav verze
    v.druh == DruhTestu.ZAVRENO -> UrovenStavu.INFO

    v.druh == DruhTestu.DOCASNA_CHYBA || v.druh == DruhTestu.SIT || v.druh == DruhTestu.TIMEOUT -> UrovenStavu.VAROVANI

    else -> UrovenStavu.CHYBA
}

@Composable
@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování výsledku testu na text
private fun textVysledku(v: VysledekTestu): String = when (v.druh) {
    DruhTestu.SPOJENI_NAVAZANO -> stringResource(Res.string.test_ok)
    DruhTestu.SPOJENI_S_VAROVANIM -> stringResource(Res.string.test_ok_warning, v.kody.joinToString(", "))
    DruhTestu.NASTAVENI_EIC -> stringResource(Res.string.test_err_eic)
    DruhTestu.NASTAVENI_JEDNOTKA -> stringResource(Res.string.test_err_unit)
    DruhTestu.NASTAVENI_EIC_A_JEDNOTKA -> stringResource(Res.string.test_err_eic_unit)
    DruhTestu.CAS_VAROVANI -> stringResource(Res.string.test_warn_time, v.kody.joinToString(", "))
    DruhTestu.ODMITNUTO_EIC -> stringResource(Res.string.test_err_eic_rejected)
    DruhTestu.CERTIFIKAT_KLIC -> stringResource(Res.string.test_err_cert_key)
    DruhTestu.ODMITNUTO -> stringResource(Res.string.test_err_rejected, v.kod ?: 0)
    DruhTestu.ODMITNUTO_BEZ_KODU -> stringResource(Res.string.test_err_rejected_no_code)
    DruhTestu.DOCASNA_CHYBA -> stringResource(Res.string.test_err_temporary)
    DruhTestu.SIT -> stringResource(Res.string.test_err_network)
    DruhTestu.TIMEOUT -> stringResource(Res.string.test_err_timeout)
    DruhTestu.NEDORUCENO -> stringResource(Res.string.test_err_undelivered)
    DruhTestu.ZAVRENO -> stringResource(Res.string.test_err_closed)
    DruhTestu.NEPOVOLENO -> stringResource(Res.string.test_err_not_allowed)
    DruhTestu.ODESILAC_NEDOSTUPNY -> stringResource(Res.string.test_err_sender)
    DruhTestu.NENAKONFIGUROVANO -> stringResource(Res.string.test_err_not_configured)
    DruhTestu.CERTIFIKAT_CHYBI -> stringResource(Res.string.test_err_no_cert)
    DruhTestu.CERTIFIKAT_NEPOUZITELNY -> stringResource(Res.string.test_err_cert_unusable)
    DruhTestu.LOKALNI_CHYBA -> stringResource(Res.string.test_err_local)
    DruhTestu.NEPLATNA_ODPOVED -> stringResource(Res.string.test_err_invalid_response)
    DruhTestu.PROSTREDI_NESEDI -> stringResource(Res.string.test_err_environment)
    DruhTestu.DB_NEDOSTUPNA -> stringResource(Res.string.test_err_db)
    DruhTestu.CHYBA -> stringResource(Res.string.test_err_generic)
}

/**
 * Krok „Test spojení“ onboardingu (PRODUKCE i PG): test nic neblokuje – „Dokončit“ vede do Prodeje i po chybě nebo
 * po `Zavreno` (PRODUKCE se zavřenou bránou B-2).
 */
@Composable
fun TestSpojeniKrokObsah(
    stav: StavTestu,
    produkce: Boolean,
    titulek: String,
    akce: AkceTestu,
    onZpet: (() -> Unit)?,
    onDokoncit: () -> Unit,
    modifier: Modifier = Modifier,
    oznameni: @Composable () -> Unit = {},
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(titulek, onZpet)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            TestSpojeniKarta(stav, akce)
            if (produkce) StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.test_prod_note))
            oznameni()
        }
        PrimaryActionButton(stringResource(Res.string.test_finish), onDokoncit)
    }
}
