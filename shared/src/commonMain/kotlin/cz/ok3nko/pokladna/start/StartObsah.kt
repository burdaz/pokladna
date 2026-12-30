package cz.ok3nko.pokladna.start

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.oaplikaci.HlaseniALog
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.card_db_text
import cz.ok3nko.pokladna.resources.card_db_title
import cz.ok3nko.pokladna.resources.evidence_damaged
import cz.ok3nko.pokladna.resources.evidence_generic
import cz.ok3nko.pokladna.resources.evidence_io
import cz.ok3nko.pokladna.resources.evidence_locked
import cz.ok3nko.pokladna.resources.evidence_migration
import cz.ok3nko.pokladna.resources.evidence_newer
import cz.ok3nko.pokladna.resources.evidence_production_closed
import cz.ok3nko.pokladna.resources.sale_loading_text
import cz.ok3nko.pokladna.resources.start_loading
import cz.ok3nko.pokladna.resources.zk_cross_try
import cz.ok3nko.pokladna.resources.zk_only_try_title
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.stringResource

/**
 * Obsah Startu pro stavy, které nevedou dál (skeleton, karty chyb evidence). [onZkusit] = vstup do zkoušky; nabízí se
 * jen tam, kde tato verze ostrý provoz nemá (docs/56 kap. 6.1).
 */
@Composable
fun StartObsah(stav: StartStav, modifier: Modifier = Modifier, onZkusit: (() -> Unit)? = null) {
    val zkusebni = LocalZkusebni.current
    Column(
        modifier = modifier
            .fillMaxSize()
            .safeDrawingPadding()
            .verticalScroll(rememberScrollState())
            .padding(PokladnaTheme.rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        if (stav == StartStav.Onboarding && zkusebni) {
            // zkouška: pokladnu založí ukázková data při otevření; první nastavení v ní není, nečekat donekonečna
            KartaBlokace(MistoZkousky.START_NADPIS.text(), MistoZkousky.START_CHYBA.text()) { HlaseniALog() }
            return@Column
        }
        when (stav) {
            StartStav.Nacitam, StartStav.Onboarding, StartStav.Prodej -> KartaBlokace(
                titulek = stringResource(Res.string.start_loading),
                text = stringResource(Res.string.sale_loading_text),
                uroven = UrovenStavu.INFO,
            )

            StartStav.BlokaceDb -> KartaBlokace(
                titulek = if (zkusebni) MistoZkousky.START_NADPIS.text() else stringResource(Res.string.card_db_title),
                text = if (zkusebni) MistoZkousky.START_CHYBA.text() else stringResource(Res.string.card_db_text),
            ) { HlaseniALog() }

            is StartStav.Evidence -> if (stav.druh == DruhChybyEvidence.OSTRY_PROVOZ_NEDOSTUPNY && onZkusit != null) {
                JenZkouska(onZkusit)
            } else {
                KartaBlokace(
                    titulek = MistoZkousky.START_NADPIS.text(),
                    text = if (zkusebni) {
                        MistoZkousky.START_CHYBA.text()
                    } else {
                        stringResource(textEvidence(stav.druh)) + (stav.kod?.let { " ($it)" } ?: "")
                    },
                ) { HlaseniALog() }
            }
        }
    }
}

/** První obrazovka verze bez ostrého provozu: není to porucha, pokladnu jde vyzkoušet. */
@Composable
private fun JenZkouska(onZkusit: () -> Unit) {
    KartaBlokace(
        titulek = stringResource(Res.string.zk_only_try_title),
        text = stringResource(textEvidence(DruhChybyEvidence.OSTRY_PROVOZ_NEDOSTUPNY)),
        uroven = UrovenStavu.INFO,
    ) { PlnaAkce(stringResource(Res.string.zk_cross_try), onZkusit) }
    HlaseniALog()
}

private fun textEvidence(d: DruhChybyEvidence) = when (d) {
    DruhChybyEvidence.NEDOSTUPNA_DO_ODEMCENI -> Res.string.evidence_locked
    DruhChybyEvidence.POSKOZENA -> Res.string.evidence_damaged
    DruhChybyEvidence.CHYBA_IO -> Res.string.evidence_io
    DruhChybyEvidence.NOVEJSI_SCHEMA -> Res.string.evidence_newer
    DruhChybyEvidence.MIGRACE_SELHALA -> Res.string.evidence_migration
    DruhChybyEvidence.OBECNA -> Res.string.evidence_generic
    DruhChybyEvidence.OSTRY_PROVOZ_NEDOSTUPNY -> Res.string.evidence_production_closed
}
