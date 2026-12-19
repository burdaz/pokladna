package cz.ok3nko.pokladna.oaplikaci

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.log.platformaExportu
import cz.ok3nko.pokladna.nastaveni.RadekNastaveni
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.about_not_fs
import cz.ok3nko.pokladna.resources.about_personal_hint
import cz.ok3nko.pokladna.resources.about_personal_title
import cz.ok3nko.pokladna.resources.about_source_hint
import cz.ok3nko.pokladna.resources.about_source_title
import cz.ok3nko.pokladna.resources.about_title
import cz.ok3nko.pokladna.resources.about_version
import cz.ok3nko.pokladna.resources.about_warranty
import cz.ok3nko.pokladna.resources.common_app_name
import cz.ok3nko.pokladna.resources.doc_licenses_hint
import cz.ok3nko.pokladna.resources.doc_licenses_title
import cz.ok3nko.pokladna.resources.doc_privacy_hint
import cz.ok3nko.pokladna.resources.doc_privacy_title
import cz.ok3nko.pokladna.resources.report_hint
import cz.ok3nko.pokladna.resources.report_title
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Napojení Nastavení › O aplikaci; verze je stejná jako v hlavičce sdíleného logu. */
@Composable
fun OAplikaciRoute(onZpet: () -> Unit, onDokument: (DruhDokumentu) -> Unit) {
    val verze = remember { platformaExportu().hlavicka().verzeAplikace }
    OAplikaciObsah(verze = verze, onZpet = onZpet, onDokument = onDokument)
}

@Composable
internal fun OAplikaciObsah(
    verze: String,
    onZpet: () -> Unit,
    onDokument: (DruhDokumentu) -> Unit,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    val odkazy = rememberOdkazy()
    var dialog by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(titulek = stringResource(Res.string.about_title), onZpet = onZpet)
        ChybaOdkazu(odkazy)
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Text(stringResource(Res.string.common_app_name), style = MaterialTheme.typography.titleLarge)
            Text(stringResource(Res.string.about_version, verze), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(Res.string.about_not_fs), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(Res.string.about_warranty), style = MaterialTheme.typography.bodyLarge)
            RadekNastaveni(
                titulek = stringResource(Res.string.report_title),
                popis = stringResource(Res.string.report_hint),
                onClick = { dialog = true },
            )
            RadekNastaveni(
                titulek = stringResource(Res.string.doc_privacy_title),
                popis = stringResource(Res.string.doc_privacy_hint),
                onClick = { onDokument(DruhDokumentu.ZASADY) },
            )
            RadekNastaveni(
                titulek = stringResource(Res.string.about_personal_title),
                popis = stringResource(Res.string.about_personal_hint, EMAIL_OSOBNI_UDAJE),
                onClick = { odkazy.otevri("mailto:$EMAIL_OSOBNI_UDAJE") },
            )
            RadekNastaveni(
                titulek = stringResource(Res.string.about_source_title),
                popis = stringResource(Res.string.about_source_hint),
                onClick = { odkazy.otevri(URL_KODU) },
            )
            RadekNastaveni(
                titulek = stringResource(Res.string.doc_licenses_title),
                popis = stringResource(Res.string.doc_licenses_hint),
                onClick = { onDokument(DruhDokumentu.LICENCE) },
            )
        }
    }
    if (dialog) {
        DialogHlaseni(
            onOtevrit = {
                dialog = false
                odkazy.otevri(URL_HLASENI)
            },
            onZrusit = { dialog = false },
        )
    }
}
