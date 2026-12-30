@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // obrazovka = composable + pomocné části

package cz.ok3nko.pokladna.historie

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.historie.RadekHistorie
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.prodej.textBlokaceSPoznamkou
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.common_understood
import cz.ok3nko.pokladna.resources.history_block_card_title
import cz.ok3nko.pokladna.resources.history_block_release_failed
import cz.ok3nko.pokladna.resources.history_block_released
import cz.ok3nko.pokladna.resources.history_eet_accepted
import cz.ok3nko.pokladna.resources.history_eet_accepted_test
import cz.ok3nko.pokladna.resources.history_eet_pending
import cz.ok3nko.pokladna.resources.history_eet_pending_24h
import cz.ok3nko.pokladna.resources.history_eet_pending_48h
import cz.ok3nko.pokladna.resources.history_eet_pending_future
import cz.ok3nko.pokladna.resources.history_eet_rejected
import cz.ok3nko.pokladna.resources.history_empty
import cz.ok3nko.pokladna.resources.history_empty_filtered
import cz.ok3nko.pokladna.resources.history_error
import cz.ok3nko.pokladna.resources.history_filter_accepted
import cz.ok3nko.pokladna.resources.history_filter_all
import cz.ok3nko.pokladna.resources.history_filter_pending
import cz.ok3nko.pokladna.resources.history_filter_rejected
import cz.ok3nko.pokladna.resources.history_filter_storno
import cz.ok3nko.pokladna.resources.history_load_more
import cz.ok3nko.pokladna.resources.history_loading
import cz.ok3nko.pokladna.resources.history_open_eet_status
import cz.ok3nko.pokladna.resources.history_retry_all
import cz.ok3nko.pokladna.resources.history_retry_all_confirm
import cz.ok3nko.pokladna.resources.history_retry_all_done
import cz.ok3nko.pokladna.resources.history_retry_all_eic
import cz.ok3nko.pokladna.resources.history_retry_all_failed
import cz.ok3nko.pokladna.resources.history_retry_all_none
import cz.ok3nko.pokladna.resources.history_retry_all_partial
import cz.ok3nko.pokladna.resources.history_retry_all_release
import cz.ok3nko.pokladna.resources.history_retry_all_text
import cz.ok3nko.pokladna.resources.history_retry_all_title
import cz.ok3nko.pokladna.resources.history_row_storno
import cz.ok3nko.pokladna.resources.history_row_time
import cz.ok3nko.pokladna.resources.history_row_vratka
import cz.ok3nko.pokladna.resources.history_waiting_db
import cz.ok3nko.pokladna.resources.queue_blocked_note
import cz.ok3nko.pokladna.resources.vratka_open
import cz.ok3nko.pokladna.staveet.AkceBlokaceSada
import cz.ok3nko.pokladna.ui.components.JedenRadek
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.components.VedleNeboPodSebou
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import cz.ok3nko.pokladna.zkouska.chipyHistorie
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

class HistorieAkce(
    val onZpet: () -> Unit,
    val onChip: (ChipHistorie) -> Unit,
    val onDetail: (Long) -> Unit,
    val onDalsi: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    val onRetryVse: () -> Unit,
    val onPotvrditVse: () -> Unit,
    val onZavritVse: () -> Unit,
    val onUvolnit: (Blokace) -> Unit,
    val onStavEet: () -> Unit,
    val onZavritZpravu: () -> Unit,
    /** Odkaz „Prodej tu není? Vrátit peníze“ (C3-REQ23). */
    val onVratka: () -> Unit = {},
) {
    companion object {
        val Zadne = HistorieAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/** Bezstavový obsah Historie (docs/36 kap. 2.3, 6.3). */
@Composable
fun HistorieObsah(uiState: HistorieUiState, akce: HistorieAkce, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxSize().safeDrawingPadding().padding(PokladnaTheme.rozmery.okraj)) {
        val pismo = with(LocalDensity.current) { MaterialTheme.typography.titleMedium.fontSize.toDp() }
        Sloupec(uiState, akce, tesno = maxHeight < pismo * MIN_VYSKA_V_PISMU)
    }
    if (uiState.dialogVse) DialogVse(uiState.odmitnute, akce)
}

/**
 * Nejmenší výška obrazovky v násobcích velikosti písma, při které se nad „Zařadit znovu všechny“ vejde celý řádek
 * seznamu. 360×640 dp a iPhone SE: běžné písmo asi 25, 130 % asi 20, největší asi 15. Měří se velikostí písma:
 * výška řádku převedená na dp vychází při nelineárním zvětšení Androidu menší, než se vykreslí.
 */
private const val MIN_VYSKA_V_PISMU = 17

/** [tesno] = velké písmo na malém displeji: „Zařadit znovu všechny“ je na začátku seznamu a odjede s ním. */
@Composable
private fun Sloupec(uiState: HistorieUiState, akce: HistorieAkce, tesno: Boolean) {
    val rozmery = PokladnaTheme.rozmery
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(rozmery.mezera)) {
        ObrazovkaHlavicka(MistoZkousky.HISTORIE_NADPIS.text(), akce.onZpet)
        Chipy(uiState.chip, akce.onChip)
        // blokace, kterou může způsobit „Zařadit znovu“ (kód 2, 3, 7 → SYSTEMOVA, kód 6 → EIC): uvolnění přímo tady
        val blokace = when {
            uiState.blokaceSystemova -> Blokace.SYSTEMOVA
            uiState.blokaceEic -> Blokace.EIC
            else -> null
        }
        if (blokace != null) {
            KartaBlokace(
                titulek = stringResource(Res.string.history_block_card_title),
                text = textBlokaceSPoznamkou(blokace),
            ) {
                AkceBlokaceSada(blokace, {}, akce.onUvolnit, enabled = !uiState.bezi)
                SekundarniAkce(stringResource(Res.string.history_open_eet_status), akce.onStavEet)
            }
        }
        uiState.zprava?.let {
            StavovyPruh(
                uroven = if (it.jeChyba()) UrovenStavu.CHYBA else UrovenStavu.INFO,
                text = textZpravy(it) +
                    if (uiState.zablokovano &&
                        (it is ZpravaHistorie.VseZarazeno || it is ZpravaHistorie.ZarazeniCastecne)
                    ) {
                        " " + stringResource(Res.string.queue_blocked_note)
                    } else {
                        ""
                    },
                akce = stringResource(Res.string.common_understood),
                onAkce = akce.onZavritZpravu,
            )
        }
        val vseVSeznamu = tesno && uiState.odmitnute > 0 && uiState.radky.isNotEmpty()
        Column(modifier = Modifier.weight(1f)) { Telo(uiState, akce, vseVSeznamu) }
        if (uiState.odmitnute > 0 && !vseVSeznamu) ZaraditVse(uiState, akce)
        // prodej z jiné pokladny nebo ze smazaného roku; jen nenápadný odkaz, aby nesváděl k použití místo storna
        TextButton(
            onClick = akce.onVratka,
            modifier = Modifier.align(Alignment.CenterHorizontally).heightIn(min = rozmery.dotykMin),
        ) {
            Text(
                text = stringResource(Res.string.vratka_open),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ZaraditVse(uiState: HistorieUiState, akce: HistorieAkce) {
    PlnaAkce(
        text = stringResource(Res.string.history_retry_all, uiState.odmitnute),
        onClick = akce.onRetryVse,
        enabled = !uiState.bezi,
    )
}

private fun ZpravaHistorie.jeChyba() = when (this) {
    ZpravaHistorie.ZarazeniSelhalo, ZpravaHistorie.UvolneniSelhalo, is ZpravaHistorie.ZarazeniCastecne -> true
    is ZpravaHistorie.VseZarazeno, ZpravaHistorie.NicKZarazeni, ZpravaHistorie.BlokaceUvolnena -> false
}

@Composable
private fun textCastecne(pocet: Int) = pluralStringResource(Res.plurals.history_retry_all_partial, pocet, pocet)

@Composable
private fun textZpravy(z: ZpravaHistorie): String = when (z) {
    is ZpravaHistorie.VseZarazeno -> pluralStringResource(Res.plurals.history_retry_all_done, z.pocet, z.pocet)
    ZpravaHistorie.NicKZarazeni -> stringResource(Res.string.history_retry_all_none)
    ZpravaHistorie.ZarazeniSelhalo -> stringResource(Res.string.history_retry_all_failed)
    is ZpravaHistorie.ZarazeniCastecne -> textCastecne(z.pocet)
    ZpravaHistorie.BlokaceUvolnena -> stringResource(Res.string.history_block_released)
    ZpravaHistorie.UvolneniSelhalo -> stringResource(Res.string.history_block_release_failed)
}

@Composable
private fun Chipy(vybrany: ChipHistorie, onChip: (ChipHistorie) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
    ) {
        // zkouška: filtry podle stavu EET (Čeká, Odmítnuto, Přijato) nemají smysl a jsou skryté (docs/45 kap. 3.3)
        chipyHistorie(LocalZkusebni.current).forEach { c ->
            FilterChip(
                selected = c == vybrany,
                onClick = { onChip(c) },
                label = { Text(stringResource(c.popisek()), style = MaterialTheme.typography.labelLarge) },
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.dotykMin),
            )
        }
    }
}

private fun ChipHistorie.popisek() = when (this) {
    ChipHistorie.VSE -> Res.string.history_filter_all
    ChipHistorie.CEKA -> Res.string.history_filter_pending
    ChipHistorie.ODMITNUTO -> Res.string.history_filter_rejected
    ChipHistorie.PRIJATO -> Res.string.history_filter_accepted
    ChipHistorie.STORNA -> Res.string.history_filter_storno
}

@Composable
private fun Telo(uiState: HistorieUiState, akce: HistorieAkce, vseVSeznamu: Boolean) {
    val chyba = uiState.chyba
    when {
        uiState.nacitani -> Text(stringResource(Res.string.history_loading), style = MaterialTheme.typography.bodyLarge)

        chyba != null -> ChybaBlok(chyba, akce.onZkusitZnovu)

        uiState.radky.isEmpty() -> Text(
            text = stringResource(
                if (uiState.chip == ChipHistorie.VSE) Res.string.history_empty else Res.string.history_empty_filtered,
            ),
            style = MaterialTheme.typography.bodyLarge,
        )

        else -> Seznam(uiState, akce, vseVSeznamu)
    }
}

@Composable
private fun ChybaBlok(chyba: ChybaHistorie, onZkusitZnovu: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        Text(
            text = stringResource(
                when (chyba) {
                    ChybaHistorie.CEKA_NA_DB -> Res.string.history_waiting_db
                    ChybaHistorie.CHYBA, ChybaHistorie.NENALEZENO -> Res.string.history_error
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        // opakování pomůže jen u chyby čtení (ne při čekání na znovuotevření DB)
        if (chyba == ChybaHistorie.CHYBA) {
            SekundarniAkce(stringResource(Res.string.common_try_again), onZkusitZnovu)
        }
    }
}

@Composable
private fun Seznam(uiState: HistorieUiState, akce: HistorieAkce, vseVSeznamu: Boolean) {
    val posun = rememberLazyListState()
    // seznam drží první viditelný řádek: tlačítko vložené před něj by na začátku seznamu zůstalo nad obrazovkou
    LaunchedEffect(vseVSeznamu) {
        val naZacatku = posun.firstVisibleItemIndex <= 1 && posun.firstVisibleItemScrollOffset == 0
        if (vseVSeznamu && naZacatku) posun.requestScrollToItem(0)
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), state = posun) {
        if (vseVSeznamu) item(key = "vse") { ZaraditVse(uiState, akce) }
        items(uiState.radky, key = { it.id.hodnota }) { r ->
            RadekSeznamu(r, uiState.test) { akce.onDetail(r.id.hodnota) }
            HorizontalDivider()
        }
        if (uiState.maDalsi) {
            item(key = "dalsi") {
                // konec seznamu se dostal na obrazovku: načíst další stránku (tlačítko je záloha)
                LaunchedEffect(uiState.radky.size) { akce.onDalsi() }
                TextButton(
                    onClick = akce.onDalsi,
                    enabled = !uiState.nacitaniDalsi,
                    modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
                ) {
                    Text(
                        stringResource(
                            if (uiState.nacitaniDalsi) Res.string.history_loading else Res.string.history_load_more,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun RadekSeznamu(r: RadekHistorie, test: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) {
        VedleNeboPodSebou(
            mezera = PokladnaTheme.rozmery.mezera,
            modifier = Modifier.padding(vertical = 8.dp),
            leva = {
                Column {
                    Text(
                        text = stringResource(Res.string.history_row_time, formatDatum(r.cas), formatCas(r.cas)),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(
                        text = (if (r.typ == TypTrzby.STORNO) stringResource(stornoPopisek(r.bezVazby)) + " " else "") +
                            r.poradCis,
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            },
            prava = {
                Column(horizontalAlignment = Alignment.End) {
                    JedenRadek(
                        text = formatKc(r.celkem),
                        styl = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    )
                    ChipStavuEet(r.stavEet, r.lhuta, test, vBudoucnosti = r.vBudoucnosti)
                }
            },
        )
    }
}

/** Záporná tržba bez vazby na prodej v této pokladně je „Vratka“, s vazbou „Storno“. */
internal fun stornoPopisek(bezVazby: Boolean) =
    if (bezVazby) Res.string.history_row_vratka else Res.string.history_row_storno

/** Druh chipu řádku: čekající s časem v budoucnosti má před lhůtami přednost (core pro ni vrací `VAROVANI_24H`). */
internal enum class DruhChipu { POTVRZENO, ODMITNUTO, CEKA, CEKA_24H, CEKA_48H, CEKA_BUDOUCNOST }

internal fun druhChipu(stav: StavEet, lhuta: Lhuta?, vBudoucnosti: Boolean): DruhChipu = when {
    stav == StavEet.POTVRZENA -> DruhChipu.POTVRZENO
    stav == StavEet.ODMITNUTA -> DruhChipu.ODMITNUTO
    vBudoucnosti -> DruhChipu.CEKA_BUDOUCNOST
    lhuta == Lhuta.KRITICKE_48H -> DruhChipu.CEKA_48H
    lhuta == Lhuta.VAROVANI_24H -> DruhChipu.CEKA_24H
    else -> DruhChipu.CEKA
}

/**
 * Chip vlastního stavu EET řádku: ikona + text, barva jen doplněk. Lhůta R7 [F5] jako v Prodeji; čekající tržba s časem
 * v budoucnosti ([vBudoucnosti]) není „přes 24 h“, má vlastní text (core pro ni vrací `VAROVANI_24H`).
 */
@Composable
internal fun ChipStavuEet(
    stav: StavEet,
    lhuta: Lhuta?,
    test: Boolean,
    modifier: Modifier = Modifier,
    vBudoucnosti: Boolean = false,
) {
    if (LocalZkusebni.current) {
        ChipZkousky(modifier)
        return
    }
    val s = PokladnaTheme.stavy
    val m = MaterialTheme.colorScheme
    val druh = druhChipu(stav, lhuta, vBudoucnosti)
    val (pozadi, text) = when (druh) {
        DruhChipu.POTVRZENO -> s.okKontejner to s.naOkKontejner
        DruhChipu.ODMITNUTO, DruhChipu.CEKA_48H -> m.errorContainer to m.onErrorContainer
        DruhChipu.CEKA_24H, DruhChipu.CEKA_BUDOUCNOST -> s.varovaniKontejner to s.naVarovaniKontejner
        DruhChipu.CEKA -> m.surfaceVariant to m.onSurfaceVariant
    }
    val popis = stringResource(
        when (druh) {
            DruhChipu.POTVRZENO -> if (test) Res.string.history_eet_accepted_test else Res.string.history_eet_accepted
            DruhChipu.ODMITNUTO -> Res.string.history_eet_rejected
            DruhChipu.CEKA_BUDOUCNOST -> Res.string.history_eet_pending_future
            DruhChipu.CEKA_48H -> Res.string.history_eet_pending_48h
            DruhChipu.CEKA_24H -> Res.string.history_eet_pending_24h
            DruhChipu.CEKA -> Res.string.history_eet_pending
        },
    )
    Surface(color = pozadi, contentColor = text, shape = MaterialTheme.shapes.extraLarge, modifier = modifier) {
        Text(
            text = popis,
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun DialogVse(pocet: Int, akce: HistorieAkce) {
    AlertDialog(
        onDismissRequest = akce.onZavritVse,
        title = { Text(pluralStringResource(Res.plurals.history_retry_all_title, pocet, pocet)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
            ) {
                Text(stringResource(Res.string.history_retry_all_text))
                Text(stringResource(Res.string.history_retry_all_eic))
                Text(stringResource(Res.string.history_retry_all_release))
            }
        },
        confirmButton = {
            TextButton(
                onClick = akce.onPotvrditVse,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.history_retry_all_confirm)) }
        },
        dismissButton = {
            TextButton(
                onClick = akce.onZavritVse,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

/** Chip řádku Historie ve zkoušce (docs/45 kap. 3.3): jen „Zkouška“, žádný stav EET, nic zeleného ani červeného. */
@Composable
private fun ChipZkousky(modifier: Modifier = Modifier) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        shape = MaterialTheme.shapes.extraLarge,
        modifier = modifier,
    ) {
        Text(
            text = MistoZkousky.HISTORIE_CHIP_EET.text(),
            style = MaterialTheme.typography.labelMedium,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}
