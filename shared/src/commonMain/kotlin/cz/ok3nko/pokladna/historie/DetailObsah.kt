@file:Suppress("MatchingDeclarationName", "TooManyFunctions") // obrazovka = composable + pomocné části

package cz.ok3nko.pokladna.historie

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.PokusDetailu
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.oaplikaci.HlaseniALog
import cz.ok3nko.pokladna.potvrzeni.ocistiTextFs
import cz.ok3nko.pokladna.potvrzeni.textVarovaniFsRes
import cz.ok3nko.pokladna.prodej.textBlokaceSPoznamkou
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_cancel
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.common_understood
import cz.ok3nko.pokladna.resources.confirm_eet_not_found
import cz.ok3nko.pokladna.resources.confirm_eet_over_24h
import cz.ok3nko.pokladna.resources.confirm_eet_over_48h
import cz.ok3nko.pokladna.resources.confirm_eet_over_48h_stopped
import cz.ok3nko.pokladna.resources.confirm_eet_rejected_deadline
import cz.ok3nko.pokladna.resources.confirm_lhuta_24h
import cz.ok3nko.pokladna.resources.confirm_lhuta_48h
import cz.ok3nko.pokladna.resources.confirm_lhuta_ok
import cz.ok3nko.pokladna.resources.detail_action_retry
import cz.ok3nko.pokladna.resources.detail_action_storno
import cz.ok3nko.pokladna.resources.detail_action_storno_secondary
import cz.ok3nko.pokladna.resources.detail_attempt_aborted
import cz.ok3nko.pokladna.resources.detail_attempt_accepted
import cz.ok3nko.pokladna.resources.detail_attempt_artificial
import cz.ok3nko.pokladna.resources.detail_attempt_code
import cz.ok3nko.pokladna.resources.detail_attempt_first
import cz.ok3nko.pokladna.resources.detail_attempt_in_progress
import cz.ok3nko.pokladna.resources.detail_attempt_invalid_response
import cz.ok3nko.pokladna.resources.detail_attempt_local_error
import cz.ok3nko.pokladna.resources.detail_attempt_rejected
import cz.ok3nko.pokladna.resources.detail_attempt_repeat
import cz.ok3nko.pokladna.resources.detail_attempt_row
import cz.ok3nko.pokladna.resources.detail_attempt_temp_error
import cz.ok3nko.pokladna.resources.detail_attempt_tx
import cz.ok3nko.pokladna.resources.detail_attempt_undelivered
import cz.ok3nko.pokladna.resources.detail_attempts_none
import cz.ok3nko.pokladna.resources.detail_attempts_title
import cz.ok3nko.pokladna.resources.detail_date
import cz.ok3nko.pokladna.resources.detail_eet_accepted_test
import cz.ok3nko.pokladna.resources.detail_eet_confirmed
import cz.ok3nko.pokladna.resources.detail_eet_loading
import cz.ok3nko.pokladna.resources.detail_eet_rejected
import cz.ok3nko.pokladna.resources.detail_eet_rejected_code
import cz.ok3nko.pokladna.resources.detail_eet_rejected_no_code
import cz.ok3nko.pokladna.resources.detail_eet_sending
import cz.ok3nko.pokladna.resources.detail_eet_title
import cz.ok3nko.pokladna.resources.detail_eet_waiting
import cz.ok3nko.pokladna.resources.detail_eet_waiting_next
import cz.ok3nko.pokladna.resources.detail_error
import cz.ok3nko.pokladna.resources.detail_fs_warning
import cz.ok3nko.pokladna.resources.detail_fully_refunded
import cz.ok3nko.pokladna.resources.detail_item_line
import cz.ok3nko.pokladna.resources.detail_items_title
import cz.ok3nko.pokladna.resources.detail_link_original
import cz.ok3nko.pokladna.resources.detail_link_storna
import cz.ok3nko.pokladna.resources.detail_link_storna_row
import cz.ok3nko.pokladna.resources.detail_no_link_other_device
import cz.ok3nko.pokladna.resources.detail_no_link_unavailable
import cz.ok3nko.pokladna.resources.detail_not_found
import cz.ok3nko.pokladna.resources.detail_payment_cash
import cz.ok3nko.pokladna.resources.detail_payment_combined
import cz.ok3nko.pokladna.resources.detail_payment_transfer
import cz.ok3nko.pokladna.resources.detail_receipt_no
import cz.ok3nko.pokladna.resources.detail_refund_cash
import cz.ok3nko.pokladna.resources.detail_refund_combined
import cz.ok3nko.pokladna.resources.detail_refund_transfer
import cz.ok3nko.pokladna.resources.detail_remaining
import cz.ok3nko.pokladna.resources.detail_retry_block
import cz.ok3nko.pokladna.resources.detail_retry_closed
import cz.ok3nko.pokladna.resources.detail_retry_done
import cz.ok3nko.pokladna.resources.detail_retry_failed
import cz.ok3nko.pokladna.resources.detail_retry_none
import cz.ok3nko.pokladna.resources.detail_retry_text
import cz.ok3nko.pokladna.resources.detail_retry_title
import cz.ok3nko.pokladna.resources.detail_sale_by_amount
import cz.ok3nko.pokladna.resources.detail_storno_by_amount
import cz.ok3nko.pokladna.resources.detail_storno_label
import cz.ok3nko.pokladna.resources.detail_storno_rejected_warning
import cz.ok3nko.pokladna.resources.detail_time_future
import cz.ok3nko.pokladna.resources.detail_title
import cz.ok3nko.pokladna.resources.detail_transaction_id
import cz.ok3nko.pokladna.resources.detail_vratka_label
import cz.ok3nko.pokladna.resources.history_waiting_db
import cz.ok3nko.pokladna.resources.queue_blocked_note
import cz.ok3nko.pokladna.resources.repeated8_detail
import cz.ok3nko.pokladna.resources.storno_rejected_title
import cz.ok3nko.pokladna.ui.components.JedenRadek
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.components.VedleNeboPodSebou
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.KartaEetDetailu
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import cz.ok3nko.pokladna.zkouska.kartaEetDetailu
import org.jetbrains.compose.resources.stringResource

class DetailAkce(
    val onZpet: () -> Unit,
    val onZnovu: () -> Unit,
    val onPotvrditZnovu: () -> Unit,
    val onZavritZnovu: () -> Unit,
    val onStorno: () -> Unit,
    val onZavritStorno: () -> Unit,
    val onZkusitZnovu: () -> Unit,
    val onZavritZpravu: () -> Unit,
    /** Z varovného dialogu u odmítnuté tržby: „Přesto stornovat“ (obrazovka Storna). */
    val onPokracovatStorno: () -> Unit = {},
    /** Z varovného dialogu u odmítnuté tržby: primární „Zařadit znovu“. */
    val onZaraditMisto: () -> Unit = {},
    /** Odkaz na jinou tržbu (původní prodej storna, storna prodeje). */
    val onDetail: (Long) -> Unit = {},
    /** „Účtenka“: obrazovka účtenky na žádost. */
    val onUctenka: () -> Unit = {},
) {
    companion object {
        val Zadne = DetailAkce({}, {}, {}, {}, {}, {}, {}, {})
    }
}

/** Množství z tisícin (1 ks = 1000): „2“, „0,5“, „1,25“. */
internal fun formatMnozstvi(tisicin: Long): String {
    val celych = tisicin / TISIC
    val zbytek = (if (tisicin < 0) -tisicin else tisicin) % TISIC
    if (zbytek == 0L) return celych.toString()
    val znak = if (tisicin < 0 && celych == 0L) "-" else ""
    return "$znak$celych," + zbytek.toString().padStart(TRI, '0').trimEnd('0')
}

private const val TISIC = 1_000L
private const val TRI = 3

/** Bezstavový obsah Detailu tržby (docs/36 kap. 2.3, 4.1, 6.3). */
@Composable
fun DetailObsah(
    uiState: DetailUiState,
    akce: DetailAkce,
    modifier: Modifier = Modifier,
    /** Slot „Sdílet log“ u odmitnuté tržby (s vlastním ViewModelem; v preview prázdný). */
    sdiletLog: @Composable () -> Unit = { HlaseniALog() },
) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.detail_title), akce.onZpet)
        val d = uiState.detail
        val chyba = uiState.chyba
        when {
            uiState.nacitani -> Text(stringResource(Res.string.detail_eet_loading))

            d != null -> {
                // chyba obnovy nebo zavřená DB: ukázaný snímek je neaktuální, akce jsou zakázané
                if (chyba != null) {
                    StavovyPruh(
                        uroven = UrovenStavu.CHYBA,
                        text = stringResource(textChybyDetailu(chyba)),
                        akce = if (chyba == ChybaHistorie.CHYBA) stringResource(Res.string.common_try_again) else null,
                        onAkce = if (chyba == ChybaHistorie.CHYBA) akce.onZkusitZnovu else null,
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
                ) { Telo(d, uiState, akce, sdiletLog) }
                Akce(d, uiState, akce, povoleno = chyba == null)
            }

            chyba != null -> ChybaDetailu(chyba, akce.onZkusitZnovu)
        }
    }
    if (uiState.dialogZnovu) DialogZnovu(akce)
    if (uiState.dialogStorno) DialogStorno(akce)
}

private fun textChybyDetailu(chyba: ChybaHistorie) = when (chyba) {
    ChybaHistorie.CEKA_NA_DB -> Res.string.history_waiting_db
    ChybaHistorie.NENALEZENO -> Res.string.detail_not_found
    ChybaHistorie.CHYBA -> Res.string.detail_error
}

@Composable
private fun ChybaDetailu(chyba: ChybaHistorie, onZkusitZnovu: () -> Unit) {
    Text(
        text = stringResource(textChybyDetailu(chyba)),
        style = MaterialTheme.typography.bodyLarge,
    )
    if (chyba == ChybaHistorie.CHYBA) SekundarniAkce(stringResource(Res.string.common_try_again), onZkusitZnovu)
}

@Composable
private fun Telo(d: DetailTrzby, uiState: DetailUiState, akce: DetailAkce, sdiletLog: @Composable () -> Unit) {
    val r = d.radek
    val storno = r.typ == TypTrzby.STORNO
    Text(
        text = (if (storno) stringResource(nadpisZaporne(r.bezVazby)) + " " else "") +
            stringResource(Res.string.detail_receipt_no, r.poradCis),
        style = MaterialTheme.typography.headlineSmall,
    )
    Text(
        stringResource(Res.string.detail_date, formatDatum(r.cas), formatCas(r.cas)),
        style = MaterialTheme.typography.bodyLarge,
    )
    // dlouhá částka se s velkým písmem zmenší, číslo se nesmí zalomit
    JedenRadek(
        text = formatKc(r.celkem),
        styl = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
        zarovnani = TextAlign.End,
        modifier = Modifier.fillMaxWidth(),
    )
    Text(textPlatby(d), style = MaterialTheme.typography.bodyLarge)
    Polozky(d)
    if (!storno) {
        d.zbytekKStornu?.let {
            Text(
                text = if (it.hodnota == 0L) {
                    stringResource(Res.string.detail_fully_refunded)
                } else {
                    stringResource(Res.string.detail_remaining, formatKc(it))
                },
                style = MaterialTheme.typography.titleMedium,
            )
        }
    }
    Vazby(d, akce.onDetail)
    HorizontalDivider()
    EetKarta(uiState, d.radek.vBudoucnosti, sdiletLog)
    // zkouška se neodesílá: sekce pokusů by jen tvrdila, že žádný nebyl (docs/45 kap. 3.3)
    if (!LocalZkusebni.current) Pokusy(d.pokusy)
}

private fun nadpisZaporne(bezVazby: Boolean) =
    if (bezVazby) Res.string.detail_vratka_label else Res.string.detail_storno_label

@Composable
private fun textPlatby(d: DetailTrzby): String {
    val p = d.radek
    val storno = d.radek.typ == TypTrzby.STORNO
    return when (p.zpusob) {
        ZpusobPlatby.HOTOVE ->
            stringResource(if (storno) Res.string.detail_refund_cash else Res.string.detail_payment_cash)

        ZpusobPlatby.BEZHOTOVOSTNE ->
            stringResource(if (storno) Res.string.detail_refund_transfer else Res.string.detail_payment_transfer)

        ZpusobPlatby.KOMBINOVANA -> stringResource(
            if (storno) Res.string.detail_refund_combined else Res.string.detail_payment_combined,
            formatKc(p.hotove),
            formatKc(p.bezhotovostne),
        )
    }
}

@Composable
private fun Polozky(d: DetailTrzby) {
    Text(stringResource(Res.string.detail_items_title), style = MaterialTheme.typography.titleMedium)
    if (d.polozky.isEmpty()) {
        Text(
            stringResource(
                if (d.radek.typ ==
                    TypTrzby.STORNO
                ) {
                    Res.string.detail_storno_by_amount
                } else {
                    Res.string.detail_sale_by_amount
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
    } else {
        d.polozky.forEach {
            VedleNeboPodSebou(
                mezera = PokladnaTheme.rozmery.mezera,
                svisle = Alignment.Top,
                leva = {
                    Column {
                        Text(it.nazev, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            stringResource(
                                Res.string.detail_item_line,
                                formatMnozstvi(it.mnozstviTisicin),
                                formatKc(it.cenaJednotkova),
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                },
                prava = { Text(formatKc(it.cenaCelkem), style = MaterialTheme.typography.bodyLarge) },
            )
        }
    }
}

@Composable
private fun Vazby(d: DetailTrzby, onDetail: (Long) -> Unit) {
    d.puvodni?.let {
        Odkaz(stringResource(Res.string.detail_link_original, it.poradCis)) { onDetail(it.id.hodnota) }
    } ?: d.puvodniPoradCis?.let {
        Text(stringResource(Res.string.detail_link_original, it), style = MaterialTheme.typography.bodyLarge)
    }
    d.duvodBezVazby?.let {
        Text(
            stringResource(
                if (it == DuvodBezVazby.JINE_ZARIZENI) {
                    Res.string.detail_no_link_other_device
                } else {
                    Res.string.detail_no_link_unavailable
                },
            ),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    if (d.storna.isNotEmpty()) {
        Text(stringResource(Res.string.detail_link_storna), style = MaterialTheme.typography.titleMedium)
        d.storna.forEach {
            Odkaz(stringResource(Res.string.detail_link_storna_row, it.poradCis, formatKc(it.celkem))) {
                onDetail(it.id.hodnota)
            }
        }
    }
}

/** Klikací odkaz na jiný Detail (dotyková plocha ≥ 48 dp, podtržený text jako příznak odkazu). */
@Composable
private fun Odkaz(text: String, onClick: () -> Unit) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = PokladnaTheme.rozmery.dotykMin)
            .clickable(role = Role.Button, onClick = onClick)
            .wrapContentHeight(Alignment.CenterVertically),
    )
}

@Composable
private fun EetKarta(uiState: DetailUiState, vBudoucnosti: Boolean, sdiletLog: @Composable () -> Unit) {
    val s = uiState.eet
    val titulek = stringResource(Res.string.detail_eet_title)
    if (kartaEetDetailu(LocalZkusebni.current) == KartaEetDetailu.ZKUSEBNI) {
        // stejná věta jako na Potvrzení, žádný stav fronty ani kód FS
        KartaBlokace(titulek, MistoZkousky.DETAIL_EET.text(), uroven = UrovenStavu.INFO)
        return
    }
    when (s) {
        null -> KartaBlokace(titulek, stringResource(Res.string.detail_eet_loading), uroven = UrovenStavu.INFO)

        StavEetTrzby.Neexistuje ->
            KartaBlokace(titulek, stringResource(Res.string.confirm_eet_not_found), uroven = UrovenStavu.CHYBA)

        is StavEetTrzby.Potvrzena -> {
            KartaBlokace(
                titulek,
                stringResource(
                    if (uiState.test) Res.string.detail_eet_accepted_test else Res.string.detail_eet_confirmed,
                    s.pok,
                ),
                uroven = UrovenStavu.OK,
            )
            // vlastní česká hláška ke známému kódu (jako na Potvrzení); surový text FS jen u neznámého kódu
            s.varovani.forEach { StavovyPruh(UrovenStavu.INFO, textVarovaniFs(it.kod, it.text)) }
        }

        is StavEetTrzby.Ceka -> CekaKarta(titulek, s, uiState, vBudoucnosti)

        is StavEetTrzby.Odmitnuta -> OdmitnutaKarta(titulek, s, uiState.transactionId, vBudoucnosti, sdiletLog)
    }
}

@Composable
private fun textVarovaniFs(kod: Int, text: String): String = textVarovaniFsRes(kod)?.let { stringResource(it) }
    ?: stringResource(Res.string.detail_fs_warning, kod, ocistiTextFs(text))

/** Čekající tržba: blokace fronty přebíjí lhůty, pak odesílání, jinak čekání (stejná priorita jako Potvrzení). */
@Composable
private fun CekaKarta(titulek: String, s: StavEetTrzby.Ceka, uiState: DetailUiState, vBudoucnosti: Boolean) {
    val blokace = uiState.blokace
    val (uroven, text) = when {
        blokace != null -> UrovenStavu.CHYBA to textBlokaceSPoznamkou(blokace)

        // čas tržby v budoucnosti (core pro ni vrací lhůtu 24 h): důvod jsou hodiny, ne zpoždění odeslání
        vBudoucnosti -> UrovenStavu.VAROVANI to stringResource(Res.string.detail_time_future)

        s.lhuta == Lhuta.KRITICKE_48H -> UrovenStavu.CHYBA to stringResource(
            if (uiState.odesilaniStoji) {
                Res.string.confirm_eet_over_48h_stopped
            } else {
                Res.string.confirm_eet_over_48h
            },
        )

        s.lhuta == Lhuta.VAROVANI_24H -> UrovenStavu.VAROVANI to stringResource(Res.string.confirm_eet_over_24h)

        s.odesilaSe -> UrovenStavu.INFO to stringResource(Res.string.detail_eet_sending)

        else -> UrovenStavu.INFO to (
            s.dalsiPokusPo?.let { stringResource(Res.string.detail_eet_waiting_next, formatCas(it)) }
                ?: stringResource(Res.string.detail_eet_waiting)
            )
    }
    KartaBlokace(titulek, text, uroven = uroven) {
        // odkaz na pokus s kódem 8 níže; kód a ID posledního pokusu patří jinam (docs/49 kap. 3.2)
        if (s.opakovana8 && uiState.odesilaniBezi) {
            Text(stringResource(Res.string.repeated8_detail), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun OdmitnutaKarta(
    titulek: String,
    s: StavEetTrzby.Odmitnuta,
    transactionId: String?,
    vBudoucnosti: Boolean,
    sdiletLog: @Composable () -> Unit,
) {
    KartaBlokace(titulek, stringResource(Res.string.detail_eet_rejected), uroven = UrovenStavu.CHYBA) {
        Text(
            text = s.kod?.let { stringResource(Res.string.detail_eet_rejected_code, it) }
                ?: stringResource(Res.string.detail_eet_rejected_no_code),
            style = MaterialTheme.typography.titleMedium,
        )
        transactionId?.let {
            Text(stringResource(Res.string.detail_transaction_id, it), style = MaterialTheme.typography.bodyMedium)
        }
        // lhůty jsou jen upozornění, u odmítnuté neplatí ochrana 48 h
        Text(
            text = if (vBudoucnosti) {
                // čas v budoucnosti nahradí jen lhůtu; věta o chybějící ochraně 48 h u odmítnuté zůstává
                stringResource(Res.string.detail_time_future) + " " +
                    stringResource(Res.string.confirm_eet_rejected_deadline)
            } else {
                stringResource(
                    when (s.lhuta) {
                        Lhuta.OK -> Res.string.confirm_lhuta_ok
                        Lhuta.VAROVANI_24H -> Res.string.confirm_lhuta_24h
                        Lhuta.KRITICKE_48H -> Res.string.confirm_lhuta_48h
                    },
                ) + " " + stringResource(Res.string.confirm_eet_rejected_deadline)
            },
            style = MaterialTheme.typography.bodyMedium,
        )
        sdiletLog()
    }
}

@Composable
private fun Pokusy(pokusy: List<PokusDetailu>) {
    Text(stringResource(Res.string.detail_attempts_title), style = MaterialTheme.typography.titleMedium)
    if (pokusy.isEmpty()) {
        Text(stringResource(Res.string.detail_attempts_none), style = MaterialTheme.typography.bodyMedium)
    }
    pokusy.forEach { p ->
        Column {
            Text(
                text = stringResource(
                    Res.string.detail_attempt_row,
                    formatDatum(p.datOdesl) + " " + formatCas(p.datOdesl),
                    stringResource(p.stav.popisek()),
                ),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
            )
            if (p.umely) {
                // pokus doplněný obnovou nic neodeslal (docs/43 kap. 2.5): bez kódu a bez „první zaslání“
                Text(stringResource(Res.string.detail_attempt_artificial), style = MaterialTheme.typography.bodyMedium)
            } else {
                val dalsi = listOfNotNull(
                    p.kod?.let { stringResource(Res.string.detail_attempt_code, it) },
                    p.transactionId?.let { stringResource(Res.string.detail_attempt_tx, it) },
                    stringResource(
                        if (p.prvniZaslani) Res.string.detail_attempt_first else Res.string.detail_attempt_repeat,
                    ),
                ).joinToString(" · ")
                Text(dalsi, style = MaterialTheme.typography.bodyMedium)
            }
            p.zpravaFs?.let { ocistiTextFs(it) }?.takeIf { it.isNotEmpty() }?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

private fun StavPokusu.popisek() = when (this) {
    StavPokusu.PROBIHA -> Res.string.detail_attempt_in_progress
    StavPokusu.PRIJATO -> Res.string.detail_attempt_accepted
    StavPokusu.DOCASNA_CHYBA -> Res.string.detail_attempt_temp_error
    StavPokusu.NEDORUCENO -> Res.string.detail_attempt_undelivered
    StavPokusu.NEPLATNA_ODPOVED -> Res.string.detail_attempt_invalid_response
    StavPokusu.ODMITNUTO -> Res.string.detail_attempt_rejected
    StavPokusu.PRERUSENO -> Res.string.detail_attempt_aborted
    StavPokusu.LOKALNI_CHYBA -> Res.string.detail_attempt_local_error
}

@Composable
private fun Akce(d: DetailTrzby, uiState: DetailUiState, akce: DetailAkce, povoleno: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        uiState.zprava?.let {
            val zablokovano = uiState.blokace != null && it == ZpravaDetailu.ZARAZENO
            StavovyPruh(
                uroven = if (it == ZpravaDetailu.ZARAZENO) UrovenStavu.OK else UrovenStavu.INFO,
                text = stringResource(
                    when (it) {
                        ZpravaDetailu.ZARAZENO -> Res.string.detail_retry_done
                        ZpravaDetailu.NENI_ODMITNUTA -> Res.string.detail_retry_none
                        ZpravaDetailu.ZAVRENO -> Res.string.detail_retry_closed
                        ZpravaDetailu.SELHALO -> Res.string.detail_retry_failed
                    },
                ) + if (zablokovano) " " + stringResource(Res.string.queue_blocked_note) else "",
                akce = stringResource(Res.string.common_understood),
                onAkce = akce.onZavritZpravu,
            )
        }
        val storno = d.lzeStornovat
        if (uiState.odmitnuta) {
            // primárně Zařadit znovu; Storno jen sekundárně a s varováním (docs/36 kap. 0 bod 7)
            PrimaryActionButton(
                stringResource(Res.string.detail_action_retry),
                akce.onZnovu,
                enabled = povoleno && !uiState.bezi,
            )
            if (storno) {
                SekundarniAkce(
                    stringResource(Res.string.detail_action_storno_secondary),
                    akce.onStorno,
                    enabled = povoleno,
                )
            }
            SekundarniAkce(MistoZkousky.UCTENKA_OTEVRIT.text(), akce.onUctenka)
        } else {
            SekundarniAkce(MistoZkousky.UCTENKA_OTEVRIT.text(), akce.onUctenka)
            if (storno) {
                SekundarniAkce(stringResource(Res.string.detail_action_storno), akce.onStorno, enabled = povoleno)
            }
        }
    }
}

@Composable
private fun DialogZnovu(akce: DetailAkce) {
    AlertDialog(
        onDismissRequest = akce.onZavritZnovu,
        title = { Text(stringResource(Res.string.detail_retry_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
                Text(stringResource(Res.string.detail_retry_text))
                Text(stringResource(Res.string.detail_retry_block))
            }
        },
        confirmButton = {
            TextButton(
                onClick = akce.onPotvrditZnovu,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.detail_action_retry)) }
        },
        dismissButton = {
            TextButton(
                onClick = akce.onZavritZnovu,
                modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
            ) { Text(stringResource(Res.string.common_cancel)) }
        },
    )
}

/** Varování u odmítnuté tržby (docs/36 kap. 0 bod 7): primární „Zařadit znovu“, storno jen „přesto“. */
@Composable
private fun DialogStorno(akce: DetailAkce) {
    AlertDialog(
        onDismissRequest = akce.onZavritStorno,
        title = { Text(stringResource(Res.string.storno_rejected_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
            ) { Text(stringResource(Res.string.detail_storno_rejected_warning)) }
        },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                PlnaAkce(stringResource(Res.string.detail_action_retry), akce.onZaraditMisto)
                SekundarniAkce(stringResource(Res.string.detail_action_storno_secondary), akce.onPokracovatStorno)
                TextButton(
                    onClick = akce.onZavritStorno,
                    modifier = Modifier.fillMaxWidth().heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
                ) { Text(stringResource(Res.string.common_cancel)) }
            }
        },
    )
}
