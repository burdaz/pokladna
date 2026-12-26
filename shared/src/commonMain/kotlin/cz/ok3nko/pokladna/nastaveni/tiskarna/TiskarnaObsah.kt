package cz.ok3nko.pokladna.nastaveni.tiskarna

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.printing.BluetoothStav
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.printer_back_to_raster
import cz.ok3nko.pokladna.resources.printer_back_to_raster_hint
import cz.ok3nko.pokladna.resources.printer_choose
import cz.ok3nko.pokladna.resources.printer_choose_cancel
import cz.ok3nko.pokladna.resources.printer_choose_other
import cz.ok3nko.pokladna.resources.printer_connection_ble
import cz.ok3nko.pokladna.resources.printer_connection_spp
import cz.ok3nko.pokladna.resources.printer_estimate
import cz.ok3nko.pokladna.resources.printer_estimate_min
import cz.ok3nko.pokladna.resources.printer_fast_text
import cz.ok3nko.pokladna.resources.printer_forget
import cz.ok3nko.pokladna.resources.printer_mode_raster
import cz.ok3nko.pokladna.resources.printer_mode_text
import cz.ok3nko.pokladna.resources.printer_none
import cz.ok3nko.pokladna.resources.printer_none_hint
import cz.ok3nko.pokladna.resources.printer_save_failed
import cz.ok3nko.pokladna.resources.printer_slow
import cz.ok3nko.pokladna.resources.printer_slow_speed_up
import cz.ok3nko.pokladna.resources.printer_speed
import cz.ok3nko.pokladna.resources.printer_speed_max
import cz.ok3nko.pokladna.resources.printer_speed_up
import cz.ok3nko.pokladna.resources.printer_speed_up_block_hint
import cz.ok3nko.pokladna.resources.printer_speed_up_hint
import cz.ok3nko.pokladna.resources.printer_test
import cz.ok3nko.pokladna.resources.printer_title
import cz.ok3nko.pokladna.resources.printer_unnamed
import cz.ok3nko.pokladna.resources.printer_verified_no
import cz.ok3nko.pokladna.resources.printer_verified_yes
import cz.ok3nko.pokladna.resources.printer_width
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Bezstavový obsah Nastavení › Tiskárna. Výběr tiskárny nahrazuje zbytek obrazovky (malé displeje). */
@Composable
internal fun TiskarnaObsah(
    uiState: TiskarnaUiState,
    bluetooth: BluetoothStav,
    onZpet: () -> Unit,
    akce: AkceTiskarny,
    modifier: Modifier = Modifier,
) {
    val rozmery = PokladnaTheme.rozmery
    val vyber = uiState.vyber.otevreny
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().imePadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(
            titulek = stringResource(Res.string.printer_title),
            onZpet = if (vyber) akce.onZavritVyber else onZpet,
        )
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            if (uiState.chybaUlozeni) {
                StavovyPruh(UrovenStavu.CHYBA, stringResource(Res.string.printer_save_failed))
            }
            when {
                !uiState.nacteno -> Unit

                vyber -> VyberTiskarny(uiState.vyber, bluetooth, akce)

                else -> {
                    Tiskarna(uiState, bluetooth, akce)
                    OdkazNavoduTiskarny()
                }
            }
        }
        // hlavní akce dole v zóně palce
        if (vyber) {
            SekundarniAkce(stringResource(Res.string.printer_choose_cancel), akce.onZavritVyber)
        } else if (uiState.nacteno && !uiState.tiskBezi && !uiState.cekaNaObsluhu) {
            DolniAkce(uiState.profil, akce)
        }
    }
    Dialogy(uiState, akce, bluetooth.ios)
}

@Composable
private fun DolniAkce(profil: ProfilTiskarny?, akce: AkceTiskarny) {
    if (profil == null) {
        PrimaryActionButton(stringResource(Res.string.printer_choose), akce.onOtevritVyber)
    } else {
        PrimaryActionButton(stringResource(Res.string.printer_test), akce.onZkusebniTisk)
    }
}

@Composable
private fun Tiskarna(uiState: TiskarnaUiState, bluetooth: BluetoothStav, akce: AkceTiskarny) {
    val profil = uiState.profil
    // tisk a otázka nahoře: na malém displeji musí být vidět bez posouvání
    PrubehTisku(uiState.tisk, bluetooth, akce)
    uiState.zprava?.let { Zprava(it, profil) }
    if (uiState.zprava == ZpravaTiskarny.NicNepomuze) NapovedaSystemovehoTisku()
    val volno = !uiState.tiskBezi && !uiState.maOtazku
    // nabídky nad kartou: bez posouvání musí být vidět i na malém displeji (docs/47 kap. 13.7)
    if (volno && profil != null) Nabidky(uiState, profil, akce)
    StavTiskarny(profil)
    if (profil == null) return
    if (volno) {
        SekundarniAkce(stringResource(Res.string.printer_choose_other), akce.onOtevritVyber)
    }
    Pokrocile(uiState.pokrocile, profil, povoleno = !uiState.tiskBezi, akce = akce.pokrocile)
    SekundarniAkce(
        text = stringResource(Res.string.printer_forget),
        onClick = akce.onZapomenout,
        enabled = !uiState.tiskBezi,
    )
}

@Composable
private fun Nabidky(uiState: TiskarnaUiState, profil: ProfilTiskarny, akce: AkceTiskarny) {
    val zrychlit = uiState.nabidnoutZrychleni
    val pomaly = profil.overeno && PruvodceTisku.jePomaly(profil)
    val nepomohlo = uiState.zprava == ZpravaTiskarny.NicNepomuze && profil.rezim == RezimTisku.RASTR
    if (pomaly) {
        val text = if (zrychlit) Res.string.printer_slow_speed_up else Res.string.printer_slow
        StavovyPruh(UrovenStavu.VAROVANI, stringResource(text))
    }
    if (zrychlit) {
        val napoveda = if (NabidkaZrychleni.jeKrokBloku(profil) && !uiState.blokNedostupny) {
            Res.string.printer_speed_up_block_hint
        } else {
            Res.string.printer_speed_up_hint
        }
        Text(stringResource(napoveda), style = MaterialTheme.typography.bodyMedium)
        PlnaAkce(stringResource(Res.string.printer_speed_up), akce.onZrychlit)
    }
    if (pomaly || nepomohlo) {
        SekundarniAkce(stringResource(Res.string.printer_fast_text), akce.onRychlyText)
    }
    if (profil.rezim == RezimTisku.TEXT_BEZ_DIAKRITIKY) {
        if (uiState.zpetSVetsimBlokem) {
            Text(stringResource(Res.string.printer_back_to_raster_hint), style = MaterialTheme.typography.bodyMedium)
        }
        SekundarniAkce(stringResource(Res.string.printer_back_to_raster), akce.onSDiakritikou)
    }
}

@Composable
private fun StavTiskarny(profil: ProfilTiskarny?) {
    val rozmery = PokladnaTheme.rozmery
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(modifier = Modifier.padding(rozmery.okraj)) {
            if (profil == null) {
                Text(stringResource(Res.string.printer_none), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(Res.string.printer_none_hint), style = MaterialTheme.typography.bodyLarge)
            } else {
                Text(
                    profil.nazev.ifBlank { stringResource(Res.string.printer_unnamed) },
                    style = MaterialTheme.typography.titleLarge,
                )
                radkyProfilu(profil).forEach { Text(it, style = MaterialTheme.typography.bodyLarge) }
            }
        }
    }
}

@Composable
private fun radkyProfilu(p: ProfilTiskarny): List<String> {
    val spp = p.druh == DruhPripojeni.SPP
    val rychlost = p.zmerenoBps?.let {
        stringResource(if (spp) Res.string.printer_speed_max else Res.string.printer_speed, it)
    }
    val odhad = PruvodceTisku.odhadSekund(p)?.let {
        stringResource(if (spp) Res.string.printer_estimate_min else Res.string.printer_estimate, it)
    }
    return listOfNotNull(
        stringResource(if (spp) Res.string.printer_connection_spp else Res.string.printer_connection_ble),
        stringResource(Res.string.printer_width, p.sirkaBodu),
        stringResource(
            if (p.rezim == RezimTisku.RASTR) Res.string.printer_mode_raster else Res.string.printer_mode_text,
        ),
        stringResource(if (p.overeno) Res.string.printer_verified_yes else Res.string.printer_verified_no),
        rychlost,
        odhad,
    )
}
