@file:Suppress("TooManyFunctions", "MatchingDeclarationName") // obrazovka = pomocné composable + třída akcí

package cz.ok3nko.pokladna.qr

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.cas.AkceCasu
import cz.ok3nko.pokladna.cas.DialogPotvrzeniCasu
import cz.ok3nko.pokladna.cas.KartaCasu
import cz.ok3nko.pokladna.core.qr.QrMatice
import cz.ok3nko.pokladna.prodej.KombZruseniDialog
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_back
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.resources.error_cannot_complete
import cz.ok3nko.pokladna.resources.error_db
import cz.ok3nko.pokladna.resources.error_environment_closed
import cz.ok3nko.pokladna.resources.error_generic
import cz.ok3nko.pokladna.resources.error_not_configured
import cz.ok3nko.pokladna.resources.error_paid_before_restart
import cz.ok3nko.pokladna.resources.komb_paid_storage_full
import cz.ok3nko.pokladna.resources.komb_res_storage_full
import cz.ok3nko.pokladna.resources.komb_time_note
import cz.ok3nko.pokladna.resources.komb_unclear_text
import cz.ok3nko.pokladna.resources.komb_unclear_title
import cz.ok3nko.pokladna.resources.qr_back_to_sale
import cz.ok3nko.pokladna.resources.qr_cancel
import cz.ok3nko.pokladna.resources.qr_cancel_confirm
import cz.ok3nko.pokladna.resources.qr_cancel_confirm_title
import cz.ok3nko.pokladna.resources.qr_cancel_failed
import cz.ok3nko.pokladna.resources.qr_cancel_failed_storage_full
import cz.ok3nko.pokladna.resources.qr_err_account_invalid
import cz.ok3nko.pokladna.resources.qr_err_account_missing
import cz.ok3nko.pokladna.resources.qr_err_build
import cz.ok3nko.pokladna.resources.qr_err_not_open
import cz.ok3nko.pokladna.resources.qr_err_read
import cz.ok3nko.pokladna.resources.qr_err_title
import cz.ok3nko.pokladna.resources.qr_leave_text
import cz.ok3nko.pokladna.resources.qr_leave_title
import cz.ok3nko.pokladna.resources.qr_loading
import cz.ok3nko.pokladna.resources.qr_msg_title
import cz.ok3nko.pokladna.resources.qr_open_seller
import cz.ok3nko.pokladna.resources.qr_paid
import cz.ok3nko.pokladna.resources.qr_paid_confirm
import cz.ok3nko.pokladna.resources.qr_paid_confirm_title
import cz.ok3nko.pokladna.resources.qr_paid_not_yet
import cz.ok3nko.pokladna.resources.qr_res_busy
import cz.ok3nko.pokladna.resources.qr_res_device_unverified
import cz.ok3nko.pokladna.resources.qr_res_mismatch
import cz.ok3nko.pokladna.resources.qr_res_not_open
import cz.ok3nko.pokladna.resources.qr_res_restart
import cz.ok3nko.pokladna.resources.qr_res_storage_full
import cz.ok3nko.pokladna.resources.qr_res_title
import cz.ok3nko.pokladna.resources.qr_res_verify_only
import cz.ok3nko.pokladna.resources.qr_stay
import cz.ok3nko.pokladna.resources.qr_title
import cz.ok3nko.pokladna.resources.qr_unclear_text
import cz.ok3nko.pokladna.resources.qr_unclear_title
import cz.ok3nko.pokladna.resources.qr_verify_again
import cz.ok3nko.pokladna.resources.qr_vs
import cz.ok3nko.pokladna.resources.sale_saving
import cz.ok3nko.pokladna.resources.zk_qr_overlay
import cz.ok3nko.pokladna.ui.components.CastkaText
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/** Akce QR obrazovky (volá ViewModel, navigace přichází z NavHostu). */
class QrAkce(
    val onZpet: () -> Unit,
    val onZaplaceno: () -> Unit,
    val onPotvrdZaplaceno: () -> Unit,
    val onZeptejSeNaZruseni: () -> Unit,
    val onZrus: () -> Unit,
    val onZavriDialog: () -> Unit,
    val onZavriHlasku: () -> Unit,
    val onOverZnovu: () -> Unit,
    val onNacti: () -> Unit,
    val onZpetDoProdeje: () -> Unit,
    val onNastaveniProdejce: () -> Unit,
    /** Karta času po „Zaplaceno“ a potvrzovací dialog bez PINu (docs/36 kap. 3.2). */
    val cas: AkceCasu = AkceCasu.Zadne,
    /** „Prodat jen za X hotově“ v dialogu zrušení kombinace (docs/50 kap. 4.2). */
    val onProdatZaHotove: () -> Unit = {},
) {
    companion object {
        val Zadne = QrAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/**
 * Bezstavový obsah QR obrazovky (preview, testy; docs/36 kap. 6.2). Pořadí shora: hlavička, pruh „neplaťte“ (PG),
 * QR černé na bílém s tichou zónou, částka, VS a plné číslo účtu, výsledky, dole Zaplaceno (64 dp) a Zrušit
 * (56 dp). Na nízkém displeji je QR menší, aby byla vidět i částka ([stranaQr]).
 */
@Composable
fun QrObsah(stav: QrUiState, akce: QrAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    val posun = rememberScrollState()
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(horizontal = rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(stringResource(Res.string.qr_title), akce.onZpet)
        BoxWithConstraints(Modifier.weight(1f)) {
            val vyrez = maxHeight
            Column(
                modifier = Modifier.fillMaxSize().verticalScroll(posun),
                verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
            ) {
                Telo(stav, akce, vyrez)
                if (stav.maVysledek) Vysledek(stav, akce, posun)
            }
        }
        Akce(stav, akce)
    }
    stav.dialog?.let { Dialogy(it, stav, akce) }
    stav.cas.dialog?.let { DialogPotvrzeniCasu(it, akce.cas) }
}

/** Karty výsledku pod QR kódem; na malém displeji jsou mimo obrazovku, proto se obsah posune k jejich začátku. */
@Composable
private fun Vysledek(stav: QrUiState, akce: QrAkce, posun: ScrollState) {
    // poloha v posouvaném sloupci, známá až po rozložení
    var zacatek by remember { mutableStateOf<Int?>(null) }
    LaunchedEffect(stav.hlaska, stav.nejasny, stav.probiha) {
        if (stav.probiha) return@LaunchedEffect
        // Po operaci se rezervace načítá znovu a QR se na okamžik schová; jeho návrat kartu odsune, takže první
        // poloha nestačí. Posun ji sleduje při každé změně obsahu nad ní, dokud obsluha sama neposune prstem.
        val sledovani = launch {
            snapshotFlow { zacatek }.filterNotNull().collectLatest { posun.animateScrollTo(it) }
        }
        posun.interactionSource.interactions.first { it is DragInteraction.Start }
        sledovani.cancel()
    }
    Column(
        // výsledek přijde bez dotyku karty: čtečka obrazovky ho má přečíst sama
        modifier = Modifier
            .onPlaced { zacatek = it.positionInParent().y.roundToInt() }
            .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        stav.hlaska?.let { Hlaska(it, stav, akce) }
        if (stav.nejasny) {
            val hotovost = stav.nejasnaHotovost
            KartaBlokace(
                titulek = stringResource(if (hotovost) Res.string.komb_unclear_title else Res.string.qr_unclear_title),
                text = stringResource(if (hotovost) Res.string.komb_unclear_text else Res.string.qr_unclear_text),
            ) {
                PrimaryActionButton(stringResource(Res.string.qr_verify_again), akce.onOverZnovu)
            }
        }
    }
}

@Composable
private fun Telo(stav: QrUiState, akce: QrAkce, vyrez: Dp) {
    val qr = stav.qr?.takeIf { !stav.nacitam && stav.chyba == null }
    val pruh: (@Composable () -> Unit)? = if (stav.test) {
        { StavovyPruh(UrovenStavu.VAROVANI, MistoZkousky.QR_PRUH.text()) }
    } else {
        null
    }
    if (qr == null) pruh?.invoke()
    when {
        stav.nacitam -> Text(stringResource(Res.string.qr_loading), style = MaterialTheme.typography.bodyLarge)

        stav.chyba != null -> ChybaKarta(stav.chyba, akce)

        qr != null -> {
            QrSCastkou(
                vyrez = vyrez,
                mezera = PokladnaTheme.rozmery.mezera,
                modulu = qr.matice.velikost,
                pruh = pruh,
                kod = { QrObraz(qr.matice, ukazka = LocalZkusebni.current) },
                castka = { CastkaText(qr.castka, modifier = Modifier.fillMaxWidth(), velka = true) },
            )
            stav.castHotove?.let { hotove ->
                Text(
                    text = MistoZkousky.KOMB_POD_CASTKOU.text(
                        formatKc(hotove),
                        formatKc(stav.rezervace?.celkem ?: hotove),
                    ),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                text = stringResource(Res.string.qr_vs, qr.vs),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth(),
            )
            Text(
                text = MistoZkousky.QR_UCET.text(qr.ucet),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun ChybaKarta(chyba: ChybaQr, akce: QrAkce) {
    KartaBlokace(
        titulek = stringResource(Res.string.qr_err_title),
        text = stringResource(
            when (chyba) {
                ChybaQr.UCET_NENASTAVEN -> Res.string.qr_err_account_missing
                ChybaQr.UCET_NEPLATNY -> Res.string.qr_err_account_invalid
                ChybaQr.SESTAVENI -> Res.string.qr_err_build
                ChybaQr.CTENI -> Res.string.qr_err_read
                ChybaQr.NENI_OTEVRENA -> Res.string.qr_err_not_open
            },
        ),
    ) {
        when (chyba) {
            ChybaQr.UCET_NENASTAVEN, ChybaQr.UCET_NEPLATNY ->
                PrimaryActionButton(stringResource(Res.string.qr_open_seller), akce.onNastaveniProdejce)

            ChybaQr.CTENI -> PrimaryActionButton(stringResource(Res.string.common_try_again), akce.onNacti)

            ChybaQr.NENI_OTEVRENA -> PrimaryActionButton(
                stringResource(Res.string.qr_back_to_sale),
                akce.onZpetDoProdeje,
            )

            ChybaQr.SESTAVENI -> Unit
        }
    }
}

/**
 * QR černé na bílém s tichou zónou 4 moduly; čtverec, velikost určuje [QrSCastkou]. Světlý ani tmavý režim kód
 * nemění: čtečky bank potřebují tmavé moduly na světlém pozadí.
 */
@Composable
private fun QrObraz(matice: QrMatice, ukazka: Boolean) {
    val popis = MistoZkousky.QR_POPIS_KODU.text()
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .semantics { contentDescription = popis },
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val n = matice.velikost
            val bunka = size.width / (n + 2 * TICHA_ZONA)
            for (y in 0 until n) {
                for (x in 0 until n) {
                    if (matice[x, y]) {
                        drawRect(
                            color = Color.Black,
                            topLeft = Offset((x + TICHA_ZONA) * bunka, (y + TICHA_ZONA) * bunka),
                            // lehké přesahy proti mezerám mezi moduly při neceločíselné velikosti buňky
                            size = Size(bunka + PRESAH_PX, bunka + PRESAH_PX),
                        )
                    }
                }
            }
        }
        if (ukazka) NapisUkazka(Modifier.align(Alignment.Center))
    }
}

/** Nápis přes ukázkový kód ve zkoušce (docs/45 kap. 3.6): kód je jen pevný text a zaplatit ho nejde. */
@Composable
private fun NapisUkazka(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.zk_qr_overlay),
        modifier = modifier.fillMaxWidth().background(POZADI_NAPISU).padding(horizontal = 8.dp, vertical = 12.dp),
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        color = Color.White,
        textAlign = TextAlign.Center,
    )
}

private val POZADI_NAPISU = Color(0xE61A0F00)
private const val PRESAH_PX = 0.5f

@Composable
private fun Hlaska(h: HlaskaZaplaceno, stav: QrUiState, akce: QrAkce) {
    // `NeverohodnyCas` po Zaplaceno: karta času s údaji, „Nastavit čas“ a (s tokenem) „Hodiny jsou správné“
    if (h == HlaskaZaplaceno.NEVEROHODNY_CAS && stav.cas.karta != null) {
        KartaCasu(
            ui = stav.cas,
            nastaveni = stav.nastaveniCasu,
            akce = akce.cas,
            zakazProdeje = false,
            uvod = if (stav.hlaskaHotovosti) {
                stringResource(Res.string.komb_time_note)
            } else {
                MistoZkousky.CAS_QR_POZNAMKA.text()
            },
            onZpet = akce.onZavriHlasku,
        )
        return
    }
    val zkusebni = LocalZkusebni.current
    val hotovost = stav.hlaskaHotovosti
    val nadpisHotovosti = MistoZkousky.KOMB_NEULOZENO_NADPIS.klic(zkusebni)
    KartaBlokace(
        titulek = stringResource(if (hotovost) nadpisHotovosti else titulekHlasky(stav.hlaskaZruseni)),
        text = stringResource(textVysledku(h, hotovost, kombinace = stav.castHotove != null, zkusebni)),
    ) {
        SekundarniAkce(stringResource(Res.string.common_back), akce.onZavriHlasku)
    }
}

/** Titulek „Zaplaceno se nepodařilo“ nesmí být u neúspěšného zrušení. */
internal fun titulekHlasky(zruseni: Boolean): StringResource =
    if (zruseni) Res.string.qr_msg_title else Res.string.qr_res_title

/**
 * Text výsledku: [hotovost] = prodej převzaté hotovosti, [kombinace] = platba má hotovou část (při plném úložišti
 * u „Zaplaceno“ zákazník neplatí znovu ani převod, ani hotovost).
 */
internal fun textVysledku(h: HlaskaZaplaceno, hotovost: Boolean, kombinace: Boolean, zkusebni: Boolean) = when {
    hotovost -> textHlaskyHotovosti(h, zkusebni)
    kombinace && h == HlaskaZaplaceno.PLNE_ULOZISTE -> Res.string.komb_paid_storage_full
    else -> textHlasky(h, zkusebni)
}

/** Prodej hotovosti nic neříká o potvrzené platbě ani o „Zaplaceno“ (docs/50 kap. 5). */
private fun textHlaskyHotovosti(h: HlaskaZaplaceno, zkusebni: Boolean): StringResource = when (h) {
    HlaskaZaplaceno.PLNE_ULOZISTE -> Res.string.komb_res_storage_full
    HlaskaZaplaceno.RESTART_RADY -> MistoZkousky.KOMB_NEULOZENO_RESTART.klic(zkusebni)
    HlaskaZaplaceno.NEVEROHODNY_CAS -> Res.string.komb_time_note
    else -> textHlasky(h, zkusebni)
}

@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování enumu na texty
internal fun textHlasky(h: HlaskaZaplaceno, zkusebni: Boolean): StringResource = when (h) {
    HlaskaZaplaceno.NEVEROHODNY_CAS -> MistoZkousky.QR_POZDE.klic(zkusebni)
    HlaskaZaplaceno.RESTART_RADY -> Res.string.qr_res_restart
    HlaskaZaplaceno.UZ_VYRIZENO -> MistoZkousky.QR_UZ_VYRIZENO.klic(zkusebni)
    HlaskaZaplaceno.NESOULAD_CASTKY -> Res.string.qr_res_mismatch
    HlaskaZaplaceno.REZERVACE_NEPLATNA -> Res.string.qr_res_not_open
    HlaskaZaplaceno.ZARIZENI_NEOVERENO -> Res.string.qr_res_device_unverified
    HlaskaZaplaceno.JEN_OVERENI -> Res.string.qr_res_verify_only
    HlaskaZaplaceno.NENAKONFIGUROVANO -> Res.string.error_not_configured
    HlaskaZaplaceno.NELZE_DOKONCIT -> Res.string.error_cannot_complete
    HlaskaZaplaceno.DB_NEDOSTUPNA -> Res.string.error_db
    HlaskaZaplaceno.CHYBA -> Res.string.error_generic
    HlaskaZaplaceno.PLNE_ULOZISTE -> Res.string.qr_res_storage_full
    HlaskaZaplaceno.ZRUSENI_SELHALO -> Res.string.qr_cancel_failed
    HlaskaZaplaceno.ZRUSENI_PLNE_ULOZISTE -> Res.string.qr_cancel_failed_storage_full
    HlaskaZaplaceno.OBSAZENO -> Res.string.qr_res_busy
    HlaskaZaplaceno.PROSTREDI_NEPOVOLENO -> Res.string.error_environment_closed
    HlaskaZaplaceno.ZAPLACENO_PRED_RESTARTEM -> Res.string.error_paid_before_restart
}

@Composable
private fun Akce(stav: QrUiState, akce: QrAkce) {
    Column(
        modifier = Modifier.padding(bottom = PokladnaTheme.rozmery.mezera),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
    ) {
        // „QR už neplatí“: Zaplaceno ani Zrušit nemají co dělat, zbývá jen návrat (karta v chybě má tlačítko)
        if (stav.chyba == ChybaQr.NENI_OTEVRENA) return@Column
        // Zaplaceno: hlavní akce 64 dp; musí se stisknout hned, jak je platba vidět v telefonu zákazníka (R17)
        PrimaryActionButton(
            text = if (stav.ukladam) stringResource(Res.string.sale_saving) else stringResource(Res.string.qr_paid),
            onClick = akce.onZaplaceno,
            enabled = stav.lzeJednat,
        )
        if (!stav.zrusitSkryto) {
            SekundarniAkce(
                text = stringResource(Res.string.qr_cancel),
                onClick = akce.onZeptejSeNaZruseni,
                enabled = !stav.probiha && !stav.nejasny && stav.rezervace != null,
            )
        }
    }
}

@Composable
private fun DialogZaplaceno(stav: QrUiState, akce: QrAkce) {
    val hotove = stav.castHotove
    val rezervace = stav.rezervace
    val nadpis = if (hotove != null && rezervace != null) {
        MistoZkousky.KOMB_ZAPLACENO_NADPIS.text(formatKc(rezervace.castkaQr), formatKc(hotove))
    } else {
        stringResource(Res.string.qr_paid_confirm_title, rezervace?.celkem?.let { formatKc(it) }.orEmpty())
    }
    AlertDialog(
        onDismissRequest = akce.onZavriDialog,
        title = { Text(nadpis) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
            ) {
                Text(MistoZkousky.QR_ZAPLACENO.text())
                hotove?.let { Text(MistoZkousky.KOMB_RADA.text(formatKc(it))) }
            }
        },
        confirmButton = {
            TextButton(onClick = akce.onPotvrdZaplaceno) { Text(stringResource(Res.string.qr_paid_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = akce.onZavriDialog) { Text(stringResource(Res.string.qr_paid_not_yet)) }
        },
    )
}

@Composable
private fun DialogZruseni(stav: QrUiState, akce: QrAkce) {
    val hotove = stav.castHotove
    val rezervace = stav.rezervace
    if (hotove != null && rezervace != null) {
        KombZruseniDialog(
            castkaQr = rezervace.castkaQr,
            castHotove = hotove,
            karta = null,
            onZrusit = akce.onZrus,
            onProdat = akce.onProdatZaHotove,
            onZpet = akce.onZavriDialog,
        )
        return
    }
    AlertDialog(
        onDismissRequest = akce.onZavriDialog,
        title = { Text(stringResource(Res.string.qr_cancel_confirm_title)) },
        text = { Text(MistoZkousky.QR_ZRUSIT.text()) },
        confirmButton = {
            TextButton(onClick = akce.onZrus) { Text(stringResource(Res.string.qr_cancel_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = akce.onZavriDialog) { Text(stringResource(Res.string.qr_stay)) }
        },
    )
}

@Composable
private fun Dialogy(dialog: DialogQr, stav: QrUiState, akce: QrAkce) {
    val hotove = stav.castHotove
    when (dialog) {
        DialogQr.ZAPLACENO -> DialogZaplaceno(stav, akce)

        DialogQr.ZRUSIT -> DialogZruseni(stav, akce)

        // Zpět nezahodí rezervaci: Zaplaceno / Zrušit / Zůstat (docs/36 kap. 5.3)
        DialogQr.ZPET -> AlertDialog(
            onDismissRequest = akce.onZavriDialog,
            title = { Text(stringResource(Res.string.qr_leave_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                    Text(stringResource(Res.string.qr_leave_text), style = MaterialTheme.typography.bodyLarge)
                    hotove?.let {
                        Text(
                            text = MistoZkousky.KOMB_ODCHOD.text(formatKc(it)),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    PrimaryActionButton(
                        text = stringResource(Res.string.qr_paid),
                        onClick = akce.onZaplaceno,
                        enabled = stav.lzeJednat,
                    )
                    if (!stav.zrusitSkryto) {
                        SekundarniAkce(
                            text = stringResource(Res.string.qr_cancel),
                            onClick = akce.onZeptejSeNaZruseni,
                            enabled = stav.rezervace != null && !stav.probiha && !stav.nejasny,
                        )
                    }
                    // bez načtené rezervace (chyba čtení, zavřené jádro) by jinak nebyl východ; rezervace zůstane
                    // otevřená a převezme ji karta „Nedokončená QR“ v Prodeji
                    if (stav.lzeOdejit) {
                        SekundarniAkce(stringResource(Res.string.qr_back_to_sale), akce.onZpetDoProdeje)
                    }
                    SekundarniAkce(stringResource(Res.string.qr_stay), akce.onZavriDialog)
                }
            },
            confirmButton = {},
        )
    }
}
