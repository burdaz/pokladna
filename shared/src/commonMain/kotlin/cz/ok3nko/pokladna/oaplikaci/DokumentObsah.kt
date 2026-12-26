package cz.ok3nko.pokladna.oaplikaci

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.style.TextDecoration
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.doc_licenses_title
import cz.ok3nko.pokladna.resources.doc_load_failed
import cz.ok3nko.pokladna.resources.doc_privacy_title
import cz.ok3nko.pokladna.resources.doc_privacy_web
import cz.ok3nko.pokladna.resources.start_loading
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import kotlinx.serialization.Serializable
import org.jetbrains.compose.resources.MissingResourceException
import org.jetbrains.compose.resources.stringResource

/** Přibalený text čitelný i bez připojení. */
@Serializable
enum class DruhDokumentu { ZASADY, LICENCE }

internal sealed interface StavDokumentu {
    data object Nacitam : StavDokumentu
    data object Chyba : StavDokumentu
    data class Nacten(val bloky: List<Blok>) : StavDokumentu
}

private suspend fun nactiText(soubor: String) = Res.readBytes("files/$soubor").decodeToString()

private suspend fun nactiDokument(druh: DruhDokumentu): StavDokumentu = try {
    StavDokumentu.Nacten(
        when (druh) {
            DruhDokumentu.ZASADY -> blokyMarkdownu(nactiText("zasady.md"))

            DruhDokumentu.LICENCE ->
                blokyMarkdownu(nactiText("licence-knihoven.md")) + blokyProstehoTextu(nactiText("apache-2.0.txt")) +
                    blokyProstehoTextu(nactiText("licence-threetenbp.txt")) +
                    blokyProstehoTextu(nactiText("licence-ios.txt"))
        },
    )
} catch (@Suppress("SwallowedException") _: MissingResourceException) {
    StavDokumentu.Chyba
}

@Composable
fun DokumentRoute(druh: DruhDokumentu, onZpet: () -> Unit) {
    val stav by produceState<StavDokumentu>(StavDokumentu.Nacitam, druh) { value = nactiDokument(druh) }
    DokumentObsah(druh = druh, stav = stav, onZpet = onZpet)
}

@Composable
internal fun DokumentObsah(
    druh: DruhDokumentu,
    stav: StavDokumentu,
    onZpet: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    val odkazy = rememberOdkazy()
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        val titulek = when (druh) {
            DruhDokumentu.ZASADY -> Res.string.doc_privacy_title
            DruhDokumentu.LICENCE -> Res.string.doc_licenses_title
        }
        ObrazovkaHlavicka(titulek = stringResource(titulek), onZpet = onZpet)
        when (stav) {
            StavDokumentu.Nacitam -> Text(stringResource(Res.string.start_loading), modifier = Modifier.weight(1f))

            StavDokumentu.Chyba -> Text(stringResource(Res.string.doc_load_failed), modifier = Modifier.weight(1f))

            is StavDokumentu.Nacten -> SelectionContainer(modifier = Modifier.weight(1f)) {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
                    items(stav.bloky) { BlokText(it) }
                }
            }
        }
        if (druh == DruhDokumentu.ZASADY) {
            ChybaOdkazu(odkazy)
            SekundarniAkce(
                text = stringResource(Res.string.doc_privacy_web),
                onClick = { odkazy.otevri(URL_ZASAD) },
            )
        }
    }
}

@Composable
private fun BlokText(blok: Blok) {
    val typografie = MaterialTheme.typography
    val odkaz = SpanStyle(color = MaterialTheme.colorScheme.primary, textDecoration = TextDecoration.Underline)
    when (blok) {
        is Blok.Nadpis -> Text(
            text = blok.text,
            style = if (blok.uroven == 1) typografie.titleLarge else typografie.titleMedium,
            modifier = Modifier.semantics { heading() },
        )

        is Blok.Odstavec -> Text(formatovanyText(blok.text, odkaz), style = typografie.bodyLarge)

        is Blok.ProstyText -> Text(blok.text, style = typografie.bodyLarge)

        is Blok.Bod -> Row(horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
            Text("•", style = typografie.bodyLarge)
            Text(formatovanyText(blok.text, odkaz), style = typografie.bodyLarge)
        }

        Blok.Predel -> HorizontalDivider()
    }
}
