package cz.ok3nko.pokladna.start

import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.card_db_text
import cz.ok3nko.pokladna.resources.card_db_title
import cz.ok3nko.pokladna.resources.evidence_damaged
import cz.ok3nko.pokladna.resources.evidence_generic
import cz.ok3nko.pokladna.resources.evidence_io
import cz.ok3nko.pokladna.resources.evidence_locked
import cz.ok3nko.pokladna.resources.evidence_migration
import cz.ok3nko.pokladna.resources.evidence_newer
import cz.ok3nko.pokladna.resources.evidence_title
import cz.ok3nko.pokladna.resources.sale_loading_text
import cz.ok3nko.pokladna.resources.start_loading
import cz.ok3nko.pokladna.resources.start_production_text
import cz.ok3nko.pokladna.resources.start_production_title

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.SdiletLogTlacitko
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Obsah Startu pro stavy, které nevedou dál (skeleton, karty chyb evidence). */
@Composable
fun StartObsah(stav: StartStav, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(PokladnaTheme.rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        when (stav) {
            StartStav.Nacitam, StartStav.Onboarding, StartStav.Prodej -> KartaBlokace(
                titulek = stringResource(Res.string.start_loading),
                text = stringResource(Res.string.sale_loading_text),
                uroven = UrovenStavu.INFO,
            )

            StartStav.ProdukceNedostupna -> KartaBlokace(
                titulek = stringResource(Res.string.start_production_title),
                text = stringResource(Res.string.start_production_text),
                uroven = UrovenStavu.VAROVANI,
            )

            StartStav.BlokaceDb -> KartaBlokace(
                titulek = stringResource(Res.string.card_db_title),
                text = stringResource(Res.string.card_db_text),
            ) { SdiletLogTlacitko() }

            is StartStav.Evidence -> KartaBlokace(
                titulek = stringResource(Res.string.evidence_title),
                text = stringResource(textEvidence(stav.druh)) + (stav.kod?.let { " ($it)" } ?: ""),
            ) { SdiletLogTlacitko() }
        }
    }
}

private fun textEvidence(d: DruhChybyEvidence) = when (d) {
    DruhChybyEvidence.NEDOSTUPNA_DO_ODEMCENI -> Res.string.evidence_locked
    DruhChybyEvidence.POSKOZENA -> Res.string.evidence_damaged
    DruhChybyEvidence.CHYBA_IO -> Res.string.evidence_io
    DruhChybyEvidence.NOVEJSI_SCHEMA -> Res.string.evidence_newer
    DruhChybyEvidence.MIGRACE_SELHALA -> Res.string.evidence_migration
    DruhChybyEvidence.OBECNA -> Res.string.evidence_generic
}
