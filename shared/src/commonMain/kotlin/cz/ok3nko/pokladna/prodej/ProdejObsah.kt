@file:Suppress("TooManyFunctions", "MatchingDeclarationName") // obrazovka = pomocné composable + třída akcí

package cz.ok3nko.pokladna.prodej

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.DialogPotvrzeniCasu
import cz.ok3nko.pokladna.cas.KartaCasu
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.KartaProdeje
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.oaplikaci.HlaseniALog
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.card_onboarding_action
import cz.ok3nko.pokladna.resources.common_app_name
import cz.ok3nko.pokladna.resources.common_understood
import cz.ok3nko.pokladna.resources.error_cannot_complete
import cz.ok3nko.pokladna.resources.error_db
import cz.ok3nko.pokladna.resources.error_device_waiting
import cz.ok3nko.pokladna.resources.error_environment_closed
import cz.ok3nko.pokladna.resources.error_generic
import cz.ok3nko.pokladna.resources.error_keystore
import cz.ok3nko.pokladna.resources.error_not_configured
import cz.ok3nko.pokladna.resources.error_paid_before_restart
import cz.ok3nko.pokladna.resources.error_program
import cz.ok3nko.pokladna.resources.error_restart_series
import cz.ok3nko.pokladna.resources.error_storage_full
import cz.ok3nko.pokladna.resources.error_time
import cz.ok3nko.pokladna.resources.history_open
import cz.ok3nko.pokladna.resources.komb_lost_storage_full
import cz.ok3nko.pokladna.resources.komb_res_storage_full
import cz.ok3nko.pokladna.resources.komb_unclear_text
import cz.ok3nko.pokladna.resources.komb_unclear_title
import cz.ok3nko.pokladna.resources.qr_card_link
import cz.ok3nko.pokladna.resources.qr_lost_storage_full
import cz.ok3nko.pokladna.resources.qr_unclear_text
import cz.ok3nko.pokladna.resources.sale_confirm_cash
import cz.ok3nko.pokladna.resources.sale_exact
import cz.ok3nko.pokladna.resources.sale_failed_title
import cz.ok3nko.pokladna.resources.sale_last_receipt
import cz.ok3nko.pokladna.resources.sale_loading_text
import cz.ok3nko.pokladna.resources.sale_loading_title
import cz.ok3nko.pokladna.resources.sale_presets_add
import cz.ok3nko.pokladna.resources.sale_presets_more
import cz.ok3nko.pokladna.resources.sale_presets_title
import cz.ok3nko.pokladna.resources.sale_received
import cz.ok3nko.pokladna.resources.sale_received_too_low
import cz.ok3nko.pokladna.resources.sale_remove_one
import cz.ok3nko.pokladna.resources.sale_return
import cz.ok3nko.pokladna.resources.sale_saved_open
import cz.ok3nko.pokladna.resources.sale_saving
import cz.ok3nko.pokladna.resources.sale_to_pay
import cz.ok3nko.pokladna.resources.sale_unclear_text
import cz.ok3nko.pokladna.resources.sale_unclear_title
import cz.ok3nko.pokladna.resources.sale_verify_again
import cz.ok3nko.pokladna.resources.storno_saved_text
import cz.ok3nko.pokladna.resources.storno_saved_title
import cz.ok3nko.pokladna.resources.storno_unclear_text
import cz.ok3nko.pokladna.resources.storno_unclear_title
import cz.ok3nko.pokladna.resources.tag_retry
import cz.ok3nko.pokladna.resources.tag_retry_failed
import cz.ok3nko.pokladna.resources.time_open_settings
import cz.ok3nko.pokladna.resources.vratka_saved_text
import cz.ok3nko.pokladna.resources.vratka_saved_title
import cz.ok3nko.pokladna.resources.vratka_unclear_text
import cz.ok3nko.pokladna.resources.vratka_unclear_title
import cz.ok3nko.pokladna.ui.components.CastkaText
import cz.ok3nko.pokladna.ui.components.FrontaChip
import cz.ok3nko.pokladna.ui.components.JedenRadek
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.PanelZdola
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Stav tlačítka „Zkusit zapsat značku“ na kartě `ZNACKA`. */
internal data class StavZnacky(val bezi: Boolean = false, val selhala: Boolean = false)

/** Akce obrazovky Prodej (volá ViewModel, navigace přichází z NavHostu). */
class ProdejAkce(
    val onCislice: (Char) -> Unit,
    val onDveNuly: () -> Unit,
    val onSmazPosledni: () -> Unit,
    val onPridat: () -> Unit,
    val onPredvolba: (Predvolba) -> Unit,
    val onOdeberJednotku: (Int) -> Unit,
    val onHotove: () -> Unit,
    val onZavritHotove: () -> Unit,
    val onPrijato: (Halere?) -> Unit,
    val onPotvrditHotove: () -> Unit,
    val onOverZnovu: () -> Unit,
    val onZahodChybu: () -> Unit,
    val onZavriUpozorneni: (UpozorneniPriOtevreni) -> Unit,
    val onStavEet: () -> Unit,
    val onNastaveni: () -> Unit,
    val onPosledni: (Long) -> Unit,
    val onOnboarding: () -> Unit,
    val onNastavitCas: () -> Unit,
    val onDalsiPredvolby: () -> Unit,
    val onZavritPredvolby: () -> Unit,
    val onPridatPredvolby: () -> Unit,
    val qr: ProdejQrAkce = ProdejQrAkce.Zadne,
    /** Karta času a potvrzovací dialog bez PINu (docs/36 kap. 3.2). */
    val cas: AkceCasu = AkceCasu.Zadne,
    /** Karta `ZNACKA`: „Zkusit zapsat značku“. */
    val onZkusZnacku: () -> Unit = {},
    /** „Poslední tržba ›“ vede na Detail (Historie, U3); [onPosledni] zůstává pro nepřevzatý Hotovo. */
    val onDetailPosledni: (Long) -> Unit = {},
    val onHistorie: () -> Unit = {},
    /** Menu ☰ › Uzávěrka (docs/40 kap. 2). */
    val onUzaverka: () -> Unit = {},
    /** Menu ☰ › Export dat (docs/40 kap. 2); na iOS se řádek nezobrazí. */
    val onExport: () -> Unit = {},
    /** Pruh certifikátu: obrazovka Certifikát (docs/49). */
    val onCertifikat: () -> Unit = {},
) {
    companion object {
        val Zadne = ProdejAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/**
 * Bezstavový obsah obrazovky Prodej (preview, testy); pořadí shora: lišta, karty a pruhy, košík, předvolby,
 * „K zaplacení“, platby, číselník. Rozložení podle výšky a písma: [rozlozeniProdeje].
 */
@Composable
fun ProdejObsah(
    uiState: ProdejUiState,
    test: Boolean,
    akce: ProdejAkce,
    modifier: Modifier = Modifier,
    /** Karty QR plateb zaplacených před obnovou ze zálohy (docs/43); ve výchozím stavu prázdné. */
    zaplaceneQr: @Composable () -> Unit = {},
    /** Informační připomenutí ročního exportu (docs/40 kap. 5): pod pruhy a kartami, které chtějí zásah. */
    pripominka: @Composable () -> Unit = {},
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    // uvnitř okrajů: `maxHeight` je už bez pruhu prostředí a systémových lišt
    BoxWithConstraints(modifier = modifier.fillMaxSize().safeDrawingPadding()) {
        val hustota = LocalDensity.current
        val vysky = with(hustota) { vyskyProdeje(fontScale) { it.sp.toDp().value } }
        // se schovaným číselníkem je místa dost, rozložení zůstává pevné
        val rozlozeni = if (uiState.padVidet) {
            rozlozeniProdeje(maxHeight.value, vysky, hustota.fontScale)
        } else {
            Rozlozeni.PLNE
        }
        // v posuvném rozložení by posun k řádku odvezl klávesnici i platby: místo řádku blikne „K zaplacení“
        val posuvne = rozlozeni == Rozlozeni.POSUVNE
        val pridany = sledujPridane(uiState.pridano, posunout = !posuvne)
        val horni: @Composable (Modifier, Modifier) -> Unit = { karta, qr ->
            HorniCast(uiState, akce, zaplaceneQr, pripominka, karta, qr, pridany.takeUnless { posuvne })
        }
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE),
        ) {
            Lista(uiState, test, akce, rozlozeni, onMenu = { menu = true })
            if (posuvne) {
                PosuvnyObsah(uiState, akce, vysky, pridany, horni, Modifier.weight(1f))
            } else {
                PevnyObsah(uiState, akce, rozlozeni, horni)
            }
        }
    }
    DialogyProdeje(uiState, akce, menu, onZavritMenu = { menu = false })
}

/** Menu ☰, panely a dialogy nad obrazovkou. */
@Composable
private fun DialogyProdeje(uiState: ProdejUiState, akce: ProdejAkce, menu: Boolean, onZavritMenu: () -> Unit) {
    if (menu) {
        val zavri = onZavritMenu
        MenuProdeje(
            // Prodej běží jen nad DB v režimu PLNY (JEN_OVERENI není v kořenovém grafu, `OvereneProstredi`)
            jenOvereni = false,
            akce = MenuProdejeAkce(
                onZavrit = zavri,
                onHistorie = { zavri().also { akce.onHistorie() } },
                onUzaverka = { zavri().also { akce.onUzaverka() } },
                onExport = { zavri().also { akce.onExport() } },
                onNastaveni = { zavri().also { akce.onNastaveni() } },
            ),
        )
    }
    if (uiState.sheetOtevren) HotoveSheet(uiState, akce)
    if (uiState.predvolbyVse) PredvolbySheet(uiState, akce)
    uiState.cas.dialog?.let { DialogPotvrzeniCasu(it, akce.cas) }
    QrDialogy(uiState, akce.qr)
}

/**
 * Posun horní části: karta výsledku je nahoře, po volbě na kartě QR níž by byla mimo zobrazenou část. Totéž karta času
 * a karta QR, která zamkla košík: bez nich by nebylo vidět, proč číselník a platby nejdou.
 */
@Composable
private fun posunKVysledku(uiState: ProdejUiState): ScrollState {
    val posun = rememberScrollState()
    LaunchedEffect(uiState.stavProdeje) { if (uiState.maKartuVysledku) posun.animateScrollTo(0) }
    val zamykaKarta = uiState.rezervaceKosiku != null && !uiState.qrSeOtevira
    LaunchedEffect(zamykaKarta) { if (zamykaKarta) posun.animateScrollTo(0) }
    LaunchedEffect(uiState.cas.blokuje) { if (uiState.cas.blokuje) posun.animateScrollTo(0) }
    return posun
}

private val ProdejUiState.povoleno: Boolean get() = pripravenost?.prodejPovolen == true

/**
 * Karta času blokuje Hotově a QR: číselník a předvolby ustoupí, aby karta s tlačítky dostala místo i při velkém písmu
 * (částka a zakázané Hotově/QR zůstávají vidět); totéž připomínka převzaté hotovosti.
 */
private val ProdejUiState.padVidet: Boolean get() = povoleno && ciselnikVidet

/** Vše nad „K zaplacení“: karty, pruhy, poslední tržba a košík. [karta] a [qr] jsou cíle posunu. */
@Composable
private fun HorniCast(
    uiState: ProdejUiState,
    akce: ProdejAkce,
    zaplaceneQr: @Composable () -> Unit,
    pripominka: @Composable () -> Unit,
    karta: Modifier,
    qr: Modifier,
    pridany: PridanyRadek?,
) {
    // chybové karty (čas, výsledek prodeje, připravenost) jsou nad pruhy; čas je vždy první
    KartaCasu(uiState.cas, uiState.nastaveniCasu, akce.cas)
    // obal jen s kartou: prázdný by přidal mezeru
    if (uiState.maKartuVysledku) {
        Column(karta, verticalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE)) { StavovaKarta(uiState, akce) }
    } else {
        StavovaKarta(uiState, akce)
    }
    // karta QR nad pruhy: jde o peníze zákazníka a řeší se hned; pruhy trvají i dny, zásah hlásí i chip
    if (uiState.maCiziQr) {
        Column(qr, verticalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE)) { QrKarty(uiState, akce.qr) }
    } else {
        QrKarty(uiState, akce.qr)
    }
    Pruhy(uiState, akce)
    zaplaceneQr()
    pripominka()
    PosledniTrzba(uiState, akce)
    if (uiState.povoleno) Kosik(uiState, akce, ukazRozepsanou = !uiState.padVidet, pridany = pridany)
}

/**
 * Ukotvení ke spodku: předvolby, součet, platby a číselník jsou pevně dole (nehýbou se při změně košíku); pruhy, karty
 * a košík dostanou zbytek s vlastním posuvem.
 */
@Composable
private fun ColumnScope.PevnyObsah(
    uiState: ProdejUiState,
    akce: ProdejAkce,
    rozlozeni: Rozlozeni,
    horni: @Composable (Modifier, Modifier) -> Unit,
) {
    Column(
        modifier = Modifier.weight(1f).verticalScroll(posunKVysledku(uiState)),
        verticalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE),
    ) {
        horni(Modifier, Modifier)
    }
    if (uiState.povoleno) {
        if (uiState.padVidet && rozlozeni == Rozlozeni.PLNE) Predvolby(uiState, akce)
        KZaplaceni(uiState)
        Spodek(uiState, akce, uiState.padVidet)
    }
}

/** Platby a pod nimi číselník; bez číselníku jen spodní okraj. */
@Composable
private fun Spodek(uiState: ProdejUiState, akce: ProdejAkce, padVidet: Boolean) {
    Platby(uiState, akce)
    if (padVidet) {
        RadekZadani(uiState, akce)
        Klavesnice(uiState, akce)
    } else {
        Spacer(Modifier.height(OKRAJ_DOLE - MEZERA_PRODEJE))
    }
}

/**
 * Nízký displej nebo velké písmo (docs/57): pod lištou se posouvá vše. Klidová poloha drží nahoře „K zaplacení“
 * a platby, klávesnice se vytáhne posunem; na kartu neúspěchu obrazovka odjede a po „Rozumím“ se vrátí.
 */
@Composable
private fun PosuvnyObsah(
    uiState: ProdejUiState,
    akce: ProdejAkce,
    vysky: VyskyProdeje,
    pridany: PridanyRadek,
    horni: @Composable (Modifier, Modifier) -> Unit,
    modifier: Modifier = Modifier,
) {
    val posun = remember { ScrollState(0) }
    val karta = remember { BringIntoViewRequester() }
    val qr = remember { BringIntoViewRequester() }
    val rozsah = rememberCoroutineScope()
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        // skutečný výřez pod lištou, ne spočítaný
        val vyrez = maxHeight.value
        val spodek = vysky.spodek + if (uiState.maCiziQr) VYSKA_RADKU_QR.value + MEZERA_PRODEJE.value else 0f
        val klid = with(LocalDensity.current) { klidovyPosun(vyrez, spodek).dp.roundToPx() }
        // i po vyřízení cizí QR: kvůli její kartě je obrazovka odjetá a platby by zůstaly mimo výřez
        LaunchedEffect(klid, uiState.maKartuVysledku, uiState.maCiziQr) {
            withFrameNanos {}
            if (uiState.maKartuVysledku) karta.bringIntoView() else posun.scrollTo(klid)
        }
        Column(
            modifier = Modifier.fillMaxSize().verticalScroll(posun, reverseScrolling = true),
            verticalArrangement = Arrangement.spacedBy(MEZERA_PRODEJE, Alignment.Bottom),
        ) {
            horni(Modifier.bringIntoViewRequester(karta), Modifier.bringIntoViewRequester(qr))
            KZaplaceni(uiState, zvyrazneni = { pridany.sila })
            // karta QR je nad klidovou polohou a QR šedé: řádek říká proč a vede na ni
            if (uiState.maCiziQr) RadekNevyrizenaQr { rozsah.launch { qr.bringIntoView() } }
            Spodek(uiState, akce, padVidet = true)
        }
    }
}

@Composable
private fun RadekNevyrizenaQr(onClick: () -> Unit) {
    val stavy = PokladnaTheme.stavy
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(VYSKA_RADKU_QR),
        color = stavy.varovaniKontejner,
        contentColor = stavy.naVarovaniKontejner,
        shape = MaterialTheme.shapes.medium,
    ) {
        Box(Modifier.padding(horizontal = 12.dp), contentAlignment = Alignment.CenterStart) {
            JedenRadek(stringResource(Res.string.qr_card_link), MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun Pruhy(uiState: ProdejUiState, akce: ProdejAkce) {
    val pripravenost = uiState.pripravenost ?: return
    ProdejPruhy(
        pripravenost.pruhy,
        akce.onZavriUpozorneni,
        nastaveniCasu = uiState.nastaveniCasu,
        onNastavitCas = akce.onNastavitCas,
        onCertifikat = akce.onCertifikat,
        onStavEet = akce.onStavEet,
    )
    // nejnižší priorita: pruhy EET (zásah, blokace, lhůty) mají přednost, tento je poslední
    if (uiState.pruhPozadi && !LocalZkusebni.current) {
        PruhPozadi()
    }
}

@Composable
private fun Lista(uiState: ProdejUiState, test: Boolean, akce: ProdejAkce, rozlozeni: Rozlozeni, onMenu: () -> Unit) {
    val mezera = PokladnaTheme.rozmery.mezera / 2
    val predvolbyVListe = uiState.padVidet && rozlozeni != Rozlozeni.PLNE && uiState.predvolbyNactene
    // posuvné rozložení má lištu vždy na jeden řádek, chip se případně zkrátí
    val jedenRadek = rozlozeni == Rozlozeni.POSUVNE || LocalDensity.current.fontScale <= FONT_JEDNORADKOVA_LISTA
    val vlevo: @Composable () -> Unit = {
        if (predvolbyVListe) {
            PredvolbyVListe(uiState, akce)
        } else {
            Text(
                text = stringResource(Res.string.common_app_name),
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
    if (jedenRadek) {
        // 100 %: plný název vždy celý, chip dostane zbytek a případně se zkrátí
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = LISTA_NAHORE)) {
            // ☰ a aspoň ikona bubliny mají místo vždy, levý prvek nejvýš zbytek
            val dotyk = PokladnaTheme.rozmery.dotykMin
            val nejvysVlevo = maxWidth - dotyk - MIN_SIRKA_BUBLINY - mezera * 2
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(mezera),
            ) {
                Box(Modifier.widthIn(max = nejvysVlevo)) { vlevo() }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    FrontaChip(uiState.chip, test, akce.onStavEet)
                }
                MenuTlacitko(onMenu)
            }
        }
    } else {
        // velké písmo: název s ellipsis (nebo „Předvolby“) nahoře, chip pod ním
        Column(modifier = Modifier.fillMaxWidth().padding(top = LISTA_NAHORE)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(modifier = Modifier.weight(1f)) { vlevo() }
                MenuTlacitko(onMenu)
            }
            FrontaChip(uiState.chip, test, akce.onStavEet)
        }
    }
}

/** Nahrazuje řadu předvoleb na nízkém displeji; bez předvoleb odkaz na jejich přidání. */
@Composable
private fun PredvolbyVListe(uiState: ProdejUiState, akce: ProdejAkce) {
    val bez = uiState.predvolby.isEmpty()
    // pevná výška: s ní počítá výška lišty i při velkém písmu
    OutlinedButton(
        onClick = if (bez) akce.onPridatPredvolby else akce.onDalsiPredvolby,
        enabled = bez || uiState.lzeMenitKosik,
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier.height(PokladnaTheme.rozmery.dotykMin),
    ) {
        JedenRadek(
            stringResource(if (bez) Res.string.sale_presets_add else Res.string.sale_presets_title),
            MaterialTheme.typography.labelLarge,
        )
    }
}

private val MIN_SIRKA_BUBLINY = 48.dp

/** Karty, které nahrazují číselník, a karty výsledku prodeje (`Selhal`, `Nejasny`). */
@Composable
private fun StavovaKarta(uiState: ProdejUiState, akce: ProdejAkce) {
    val p = uiState.pripravenost
    val karta = p?.karta
    when {
        p == null -> KartaBlokace(
            titulek = stringResource(Res.string.sale_loading_title),
            text = stringResource(Res.string.sale_loading_text),
            uroven = UrovenStavu.INFO,
        )

        // karta času z `overCas` (s údaji a potvrzením) nahrazuje obecnou kartu „Zkontrolujte datum a čas“
        karta != null && !(karta == KartaProdeje.CAS_BLOKUJE && uiState.cas.blokuje) ->
            KartaPripravenosti(
                karta,
                akce,
                uiState.nastaveniCasu,
                akce.onNastavitCas,
                StavZnacky(uiState.znackaBezi, uiState.znackaSelhala),
            )
    }
    when (val s = uiState.stavProdeje) {
        is StavProdeje.Nejasny -> KartaBlokace(
            titulek = stringResource(titulekNejasneho(s.typ)),
            // rezervace a zrušení QR nejsou „prodej“: text bez tvrzení, že se prodej uložil
            text = stringResource(textNejasneho(s.typ)),
        ) {
            PrimaryActionButton(text = stringResource(Res.string.sale_verify_again), onClick = akce.onOverZnovu)
        }

        // nepřevzatý Hotovo (Potvrzení se neotevřelo, např. po obnovení obrazovky): jinak by Prodej zůstal zamrzlý
        is StavProdeje.Hotovo -> KartaBlokace(
            titulek = stringResource(titulekUlozeneho(s.typ, LocalZkusebni.current)),
            text = stringResource(textUlozeneho(s.typ, LocalZkusebni.current)),
            // zkouška: bez zelené, nic se nezaevidovalo (docs/45 kap. 3.3)
            uroven = if (LocalZkusebni.current) UrovenStavu.INFO else UrovenStavu.OK,
        ) {
            PrimaryActionButton(
                text = stringResource(Res.string.sale_saved_open),
                onClick = { akce.onPosledni(s.trzba.id.hodnota) },
            )
        }

        is StavProdeje.Selhal -> if (s.typ == TypOperace.QR_PRODEJ_HOTOVE) {
            KartaSelhaniHotovosti(s.vysledek, textSelhani(uiState, s), akce.onZahodChybu)
        } else {
            KartaBlokace(
                titulek = stringResource(Res.string.sale_failed_title),
                text = stringResource(textSelhani(uiState, s)),
            ) {
                SekundarniAkce(text = stringResource(Res.string.common_understood), onClick = akce.onZahodChybu)
                if (s.vysledek is ProdejVysledek.DbNedostupna) HlaseniALog()
            }
        }

        else -> Unit
    }
}

private fun titulekNejasneho(typ: TypOperace) = when (typ) {
    TypOperace.STORNO -> Res.string.storno_unclear_title
    TypOperace.VRATKA -> Res.string.vratka_unclear_title
    TypOperace.QR_PRODEJ_HOTOVE -> Res.string.komb_unclear_title
    else -> Res.string.sale_unclear_title
}

private fun titulekUlozeneho(typ: TypOperace, zkusebni: Boolean) = when (typ) {
    TypOperace.STORNO -> Res.string.storno_saved_title
    TypOperace.VRATKA -> Res.string.vratka_saved_title
    else -> MistoZkousky.PRODEJ_ULOZENO_NADPIS.klic(zkusebni)
}

private fun textUlozeneho(typ: TypOperace, zkusebni: Boolean) = when (typ) {
    TypOperace.STORNO -> Res.string.storno_saved_text
    TypOperace.VRATKA -> Res.string.vratka_saved_text
    else -> MistoZkousky.PRODEJ_ULOZENO.klic(zkusebni)
}

private fun textNejasneho(typ: TypOperace) = when (typ) {
    TypOperace.PRODEJ_HOTOVE -> Res.string.sale_unclear_text
    TypOperace.STORNO -> Res.string.storno_unclear_text
    TypOperace.VRATKA -> Res.string.vratka_unclear_text
    TypOperace.QR_PRODEJ_HOTOVE -> Res.string.komb_unclear_text
    else -> Res.string.qr_unclear_text
}

@Composable
private fun KartaPripravenosti(
    karta: KartaProdeje,
    akce: ProdejAkce,
    nastaveniCasu: NastaveniCasuUi,
    onNastavitCas: () -> Unit,
    znacka: StavZnacky = StavZnacky(),
) {
    val (titulek, text) = textyKarty(karta)
    KartaBlokace(titulek = stringResource(titulek), text = stringResource(text)) {
        when (karta) {
            KartaProdeje.DB_NEDOSTUPNA, KartaProdeje.PROSTREDI_NEPOVOLENO -> HlaseniALog()

            KartaProdeje.ONBOARDING -> PrimaryActionButton(
                text = stringResource(Res.string.card_onboarding_action),
                onClick = akce.onOnboarding,
            )

            KartaProdeje.CAS_BLOKUJE -> AkceNastaveniCasu(nastaveniCasu, onNastavitCas)

            KartaProdeje.ZNACKA -> {
                if (znacka.selhala) Text(stringResource(Res.string.tag_retry_failed))
                SekundarniAkce(
                    text = stringResource(Res.string.tag_retry),
                    onClick = akce.onZkusZnacku,
                    enabled = !znacka.bezi,
                )
            }

            KartaProdeje.ZARIZENI_CEKA, KartaProdeje.TREZOR -> Unit
        }
    }
}

/** Tlačítko „Nastavit čas“ (Android) a/nebo textový návod (iOS, selhání otevření); sdílí karta času i Stav EET. */
@Composable
internal fun AkceNastaveniCasu(nastaveni: NastaveniCasuUi, onNastavit: () -> Unit) {
    nastaveni.navod?.let { Text(text = stringResource(textNavoduCasu(it)), style = MaterialTheme.typography.bodyLarge) }
    if (nastaveni.tlacitko) {
        PrimaryActionButton(text = stringResource(Res.string.time_open_settings), onClick = onNastavit)
    }
}

@Composable
private fun PosledniTrzba(uiState: ProdejUiState, akce: ProdejAkce) {
    // s košíkem ustoupí položkám; naťukaná částka ji neskryje
    val t = uiState.posledni?.takeIf { uiState.kosik.isEmpty() } ?: return
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = PokladnaTheme.rozmery.dotykMin)
                .clickable { akce.onDetailPosledni(t.id.hodnota) },
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                text = stringResource(Res.string.sale_last_receipt, t.poradCis, formatCas(t.datTrzby)),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        TextButton(
            onClick = akce.onHistorie,
            modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.dotykMin),
        ) { Text(stringResource(Res.string.history_open), style = MaterialTheme.typography.labelLarge) }
    }
}

@Composable
private fun Kosik(uiState: ProdejUiState, akce: ProdejAkce, ukazRozepsanou: Boolean, pridany: PridanyRadek?) {
    // žije v posuvné horní oblasti (weight 1): přibývání položek nehýbe předvolbami, číselníkem ani akcemi dole
    Column(modifier = Modifier.fillMaxWidth()) {
        uiState.kosik.forEachIndexed { i, r ->
            val zvyraznit = pridany?.takeIf { uiState.pridano?.index == i }
            RadekKosikuUi(r, Modifier.zvyrazni(zvyraznit, MaterialTheme.colorScheme.primaryContainer)) {
                val popis = stringResource(Res.string.sale_remove_one, r.nazev)
                TextButton(
                    onClick = { akce.onOdeberJednotku(i) },
                    enabled = uiState.lzeMenitKosik,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.size(PokladnaTheme.rozmery.dotykMin).semantics { contentDescription = popis },
                ) {
                    Text(text = "−", style = MaterialTheme.typography.headlineSmall)
                }
            }
        }
        // schovaný číselník: řádek „Zadáváte“ není vidět a součet by seznamu neodpovídal
        if (ukazRozepsanou) uiState.rozepsana?.let { RadekKosikuUi(it) }
    }
}

/** Cíl posunu a podbarvení naposledy přidaného řádku; síla se čte až při kreslení. */
private fun Modifier.zvyrazni(radek: PridanyRadek?, barva: Color): Modifier = if (radek == null) {
    this
} else {
    bringIntoViewRequester(radek.pozice).drawBehind { drawRect(barva, alpha = radek.sila) }
}

@Composable
private fun RadekKosikuUi(r: RadekKosiku, modifier: Modifier = Modifier, odebrat: @Composable () -> Unit = {}) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = r.nazev, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = "${r.mnozstvi} × ${formatKc(r.cenaKs)}",
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        Text(text = formatKc(r.celkem), style = MaterialTheme.typography.titleMedium)
        odebrat()
    }
}

/** Jedna řada předvoleb; zbytek za tlačítkem „Další“ (sheet se všemi). */
@Composable
private fun Predvolby(uiState: ProdejUiState, akce: ProdejAkce) {
    val vyska = with(LocalDensity.current) { vyskaPredvolby { it.sp.toDp().value }.dp }
    if (uiState.predvolby.isEmpty()) {
        // prázdný seznam: odkaz do Nastavení (ne u ještě nenačtených předvoleb – nesmí problikávat)
        if (uiState.predvolbyNactene) {
            TextButton(onClick = akce.onPridatPredvolby, modifier = Modifier.height(vyska)) {
                Text(text = stringResource(Res.string.sale_presets_add), style = MaterialTheme.typography.labelLarge)
            }
        }
        return
    }
    // vlastní rozložení (PredvolbyRozlozeni.kt): předvolby, poslední dítě je „Další“ (vidět jen při přetečení)
    RadaPredvoleb(MEZERA_PRODEJE, vyska, Modifier.fillMaxWidth()) {
        uiState.predvolby.forEach { p -> PredvolbaVRade(p, uiState.lzePridatRadek, akce) }
        OutlinedButton(
            onClick = akce.onDalsiPredvolby,
            enabled = uiState.lzeMenitKosik,
            contentPadding = ODSAZENI_PREDVOLBY_V_RADE,
        ) {
            Text(
                text = stringResource(Res.string.sale_presets_more),
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun PredvolbaVRade(p: Predvolba, povoleno: Boolean, akce: ProdejAkce) {
    OutlinedButton(
        onClick = { akce.onPredvolba(p) },
        enabled = povoleno,
        shape = MaterialTheme.shapes.large,
        contentPadding = ODSAZENI_PREDVOLBY_V_RADE,
    ) {
        NazevACena(p)
    }
}

/** Název a pod ním cena: dlouhý název se zkrátí, cena zůstane vždy celá. */
@Composable
private fun NazevACena(p: Predvolba) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = p.nazev,
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(text = formatKc(p.cena), style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

private val ODSAZENI_PREDVOLBY_V_RADE = PaddingValues(5.dp)
private val ODSAZENI_PREDVOLBY_V_PANELU = PaddingValues(horizontal = 24.dp, vertical = 5.dp)

@Composable
private fun TlacitkoPredvolby(p: Predvolba, povoleno: Boolean, akce: ProdejAkce) {
    OutlinedButton(
        onClick = { akce.onPredvolba(p) },
        enabled = povoleno,
        contentPadding = ODSAZENI_PREDVOLBY_V_PANELU,
        modifier = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska),
    ) {
        NazevACena(p)
    }
}

/** Sheet se všemi předvolbami; ťuk přidá položku a sheet zavře (VM). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PredvolbySheet(uiState: ProdejUiState, akce: ProdejAkce) {
    PanelZdola(onZavrit = akce.onZavritPredvolby) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) {
            Text(text = stringResource(Res.string.sale_presets_title), style = MaterialTheme.typography.titleMedium)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
            ) {
                uiState.predvolby.forEach { p -> TlacitkoPredvolby(p, uiState.lzePridatRadek, akce) }
            }
        }
    }
}

private val PRIJATO_PREDVOLBY = listOf(100L, 200L, 500L, 1_000L)
private const val HALERU_NA_KC = 100L

/** Sheet „Hotově“: K zaplacení, volitelné Přijato (100/200/500/1000/přesně), Vrátit, Potvrdit. */
@Composable
private fun HotoveSheet(uiState: ProdejUiState, akce: ProdejAkce) {
    PanelZdola(onZavrit = akce.onZavritHotove) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(PokladnaTheme.rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
        ) {
            Text(text = stringResource(Res.string.sale_to_pay), style = MaterialTheme.typography.titleMedium)
            CastkaText(uiState.celkemHotove, modifier = Modifier.fillMaxWidth())
            Text(text = stringResource(Res.string.sale_received), style = MaterialTheme.typography.titleMedium)
            PrijatoVolby(uiState, akce)
            val vratit = uiState.vratit
            if (vratit != null) {
                Text(
                    text = stringResource(Res.string.sale_return, formatKc(vratit)),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = TextAlign.End,
                )
            }
            if (uiState.prijato != null && !uiState.lzePotvrditHotove) {
                Text(
                    text = stringResource(Res.string.sale_received_too_low),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            PrimaryActionButton(
                text = stringResource(Res.string.sale_confirm_cash),
                onClick = akce.onPotvrditHotove,
                enabled = uiState.lzePotvrditHotove,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PrijatoVolby(uiState: ProdejUiState, akce: ProdejAkce) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
    ) {
        // jen částky, které pokryjí cenu (menší by nešlo potvrdit)
        PRIJATO_PREDVOLBY.filter { it * HALERU_NA_KC >= uiState.celkemHotove.hodnota }.forEach { kc ->
            val h = Halere(kc * HALERU_NA_KC)
            VolbaPrijato(formatKc(h), uiState.prijato == h) { akce.onPrijato(h) }
        }
        VolbaPrijato(stringResource(Res.string.sale_exact), uiState.prijato == null) { akce.onPrijato(null) }
    }
}

@Composable
private fun VolbaPrijato(text: String, vybrano: Boolean, onClick: () -> Unit) {
    val obsah: @Composable () -> Unit = {
        Text(text = if (vybrano) "✔ $text" else text, style = MaterialTheme.typography.labelMedium)
    }
    val mod = Modifier.heightIn(min = PokladnaTheme.rozmery.tlacitkoVyska)
    if (vybrano) {
        Button(onClick = onClick, modifier = mod) { obsah() }
    } else {
        OutlinedButton(onClick = onClick, modifier = mod) { obsah() }
    }
}

/**
 * Text neúspěšné operace v Prodeji. Při plném úložišti se u už zaplacené QR a u převzaté hotovosti musí zopakovat
 * tatáž volba na kartě (ne nový prodej) a zákazník znovu neplatí. Cestu k prodeji hotovosti text jmenuje podle karty:
 * [propadla] = „Platba nepřišla“, jinak „Zrušit“ na kartě Nedokončená QR.
 */
internal fun textSelhani(typ: TypOperace, c: ChybaProdeje, propadla: Boolean): StringResource = when {
    c != ChybaProdeje.PLNE_ULOZISTE -> textChybyRes(c)
    typ == TypOperace.QR_PRODEJ_HOTOVE && propadla -> Res.string.komb_lost_storage_full
    typ == TypOperace.QR_PRODEJ_HOTOVE -> Res.string.komb_res_storage_full
    typ == TypOperace.PROPADLA_ZAEVIDOVANA -> Res.string.qr_lost_storage_full
    else -> textChybyRes(c)
}

/** Neúspěch [s] v Prodeji; propadlou QR pozná podle čísla mezi jejími kartami (po neúspěchu zůstávají). */
internal fun textSelhani(uiState: ProdejUiState, s: StavProdeje.Selhal): StringResource = textSelhani(
    typ = s.typ,
    c = uiState.chyba ?: ChybaProdeje.CHYBA,
    propadla = uiState.propadleQr.any { it.poradCis == s.hotovost?.poradCis },
)

internal fun textChybyRes(c: ChybaProdeje): StringResource = when (c) {
    ChybaProdeje.ZARIZENI_CEKA -> Res.string.error_device_waiting
    ChybaProdeje.TREZOR -> Res.string.error_keystore
    ChybaProdeje.CAS -> Res.string.error_time
    ChybaProdeje.RESTART_RADY -> Res.string.error_restart_series
    ChybaProdeje.NENAKONFIGUROVANO -> Res.string.error_not_configured
    ChybaProdeje.NELZE_DOKONCIT -> Res.string.error_cannot_complete
    ChybaProdeje.DB_NEDOSTUPNA -> Res.string.error_db
    ChybaProdeje.CHYBA -> Res.string.error_generic
    ChybaProdeje.PLNE_ULOZISTE -> Res.string.error_storage_full
    ChybaProdeje.CHYBA_PROGRAMU -> Res.string.error_program
    ChybaProdeje.PROSTREDI_NEPOVOLENO -> Res.string.error_environment_closed
    ChybaProdeje.ZAPLACENO_PRED_RESTARTEM -> Res.string.error_paid_before_restart
}
