@file:Suppress("MatchingDeclarationName") // soubor = akce, karty a dialogy QR v Prodeji

package cz.ok3nko.pokladna.prodej

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontWeight
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_back
import cz.ok3nko.pokladna.resources.common_understood
import cz.ok3nko.pokladna.resources.komb_assigned
import cz.ok3nko.pokladna.resources.komb_cancel_unknown
import cz.ok3nko.pokladna.resources.qr_amount_unknown
import cz.ok3nko.pokladna.resources.qr_cancel_confirm
import cz.ok3nko.pokladna.resources.qr_cancel_confirm_title
import cz.ok3nko.pokladna.resources.qr_cancel_failed
import cz.ok3nko.pokladna.resources.qr_cancel_failed_storage_full
import cz.ok3nko.pokladna.resources.qr_card_cancel
import cz.ok3nko.pokladna.resources.qr_card_cart_locked
import cz.ok3nko.pokladna.resources.qr_card_finish
import cz.ok3nko.pokladna.resources.qr_card_title
import cz.ok3nko.pokladna.resources.qr_lost_arrived
import cz.ok3nko.pokladna.resources.qr_lost_cart_locked
import cz.ok3nko.pokladna.resources.qr_lost_decline_confirm
import cz.ok3nko.pokladna.resources.qr_lost_decline_storage_full
import cz.ok3nko.pokladna.resources.qr_lost_decline_text
import cz.ok3nko.pokladna.resources.qr_lost_decline_title
import cz.ok3nko.pokladna.resources.qr_lost_not_arrived
import cz.ok3nko.pokladna.resources.qr_lost_text
import cz.ok3nko.pokladna.resources.qr_lost_title
import cz.ok3nko.pokladna.resources.qr_lost_warning_confirm
import cz.ok3nko.pokladna.resources.qr_lost_warning_other_copy
import cz.ok3nko.pokladna.resources.qr_lost_warning_time
import cz.ok3nko.pokladna.resources.qr_msg_amount
import cz.ok3nko.pokladna.resources.qr_msg_build
import cz.ok3nko.pokladna.resources.qr_msg_build_open
import cz.ok3nko.pokladna.resources.qr_msg_busy
import cz.ok3nko.pokladna.resources.qr_msg_exists
import cz.ok3nko.pokladna.resources.qr_msg_invalid_account
import cz.ok3nko.pokladna.resources.qr_msg_no_account
import cz.ok3nko.pokladna.resources.qr_msg_title
import cz.ok3nko.pokladna.resources.qr_open_seller
import cz.ok3nko.pokladna.resources.qr_production_unavailable
import cz.ok3nko.pokladna.resources.qr_stay
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Akce QR v Prodeji (tlačítko, karty „Nedokončená QR“ a „Propadlá QR“, dialogy). */
class ProdejQrAkce(
    val onQr: () -> Unit,
    val onZavriHlasku: () -> Unit,
    val onNastaveniProdejce: () -> Unit,
    val onDokoncit: (String) -> Unit,
    val onZrusit: (NedokoncenaQrKarta) -> Unit,
    val onPotvrditZruseni: () -> Unit,
    val onZavritZruseni: () -> Unit,
    val onPropadlaPrisla: (PropadlaQrKarta) -> Unit,
    val onPotvrditPropadlou: () -> Unit,
    val onZavritPropadlou: () -> Unit,
    val onPropadlaNeprisla: (PropadlaQrKarta) -> Unit,
    val onPotvrditNeprislou: () -> Unit,
    val onZavritNeprislou: () -> Unit,
    /** „Část hotově“: QR na zbytek po zadané hotové části (docs/50 kap. 3). */
    val onQrSCasti: (Halere) -> Unit = {},
    /** „Prodat jen za X hotově“ v dialogu zrušení karty (docs/50 kap. 4.2). */
    val onProdatZaHotove: () -> Unit = {},
    /** Totéž v dialogu „Platba nepřišla“ propadlé QR (kap. 4.3). */
    val onProdatPropadlouZaHotove: () -> Unit = {},
    val onZavritPripominku: () -> Unit = {},
) {
    companion object {
        val Zadne = ProdejQrAkce({}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {}, {})
    }
}

/** Karty QR nad košíkem: nedokončená QR (z `otevrenaRezervace()`) a propadlá QR po restartu řady. */
@Composable
internal fun QrKarty(uiState: ProdejUiState, akce: ProdejQrAkce) {
    // po „Jen zrušit QR“ (až karta QR zmizí): převzatá hotovost se vrátí, nebo doplatí tlačítkem Hotově
    if (uiState.nedokoncenaQr == null) {
        uiState.pripominkaHotovosti?.let { KartaPripominky(it, akce.onZavritPripominku) }
    }
    uiState.kartaNedokoncene?.let { k ->
        KartaBlokace(
            titulek = stringResource(Res.string.qr_card_title),
            text = textNedokoncene(k),
            uroven = UrovenStavu.VAROVANI,
        ) {
            if (k.poradCis == uiState.rezervaceKosiku) DuvodZamceni(Res.string.qr_card_cart_locked)
            PrimaryActionButton(
                text = stringResource(Res.string.qr_card_finish),
                onClick = { akce.onDokoncit(k.poradCis) },
                enabled = uiState.prodejDostupny,
            )
            SekundarniAkce(
                text = stringResource(Res.string.qr_card_cancel),
                onClick = { akce.onZrusit(k) },
                enabled = uiState.prodejDostupny,
            )
        }
    }
    uiState.propadleQr.forEach { k ->
        KartaBlokace(
            titulek = stringResource(Res.string.qr_lost_title),
            text = if (k.castHotove.hodnota > 0) {
                MistoZkousky.KOMB_KARTA_PROPADLA.text(
                    k.poradCis,
                    formatKc(k.castkaQr),
                    formatKc(k.castHotove),
                    formatKc(k.celkem),
                )
            } else {
                stringResource(Res.string.qr_lost_text, k.poradCis, formatKc(k.celkem))
            },
            uroven = UrovenStavu.VAROVANI,
        ) {
            if (k.poradCis == uiState.rezervaceKosiku) DuvodZamceni(Res.string.qr_lost_cart_locked)
            PrimaryActionButton(
                text = stringResource(Res.string.qr_lost_arrived),
                onClick = { akce.onPropadlaPrisla(k) },
                enabled = uiState.prodejDostupny,
            )
            SekundarniAkce(
                text = stringResource(Res.string.qr_lost_not_arrived),
                onClick = { akce.onPropadlaNeprisla(k) },
                enabled = uiState.prodejDostupny,
            )
        }
    }
}

/** Proč nejde měnit košík ani platit; jen u karty QR, která vznikla z právě zobrazeného košíku. */
@Composable
private fun DuvodZamceni(text: StringResource) {
    Text(text = stringResource(text), style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Bold)
}

@Composable
private fun textNedokoncene(k: NedokoncenaQrKarta): String {
    val r = k.rozpad
    return if (r != null) {
        MistoZkousky.KOMB_KARTA.text(
            k.poradCis,
            formatKc(r.qr),
            formatKc(r.hotove),
            formatKc(r.celkem),
            casPrideleni(k.pridelen),
        )
    } else {
        MistoZkousky.QR_KARTA.text(
            k.poradCis,
            k.celkem?.let { formatKc(it) } ?: stringResource(Res.string.qr_amount_unknown),
            formatCas(k.pridelen),
        )
    }
}

/** Dialogy QR v Prodeji: hláška, zrušení nedokončené QR a povinné varování před `zaevidujPropadlouQr`. */
@Composable
@Suppress("LongMethod") // čtyři dialogy jednoho toku na jednom místě
internal fun QrDialogy(uiState: ProdejUiState, akce: ProdejQrAkce) {
    uiState.qrHlaska?.let { h ->
        val bezUctu = h == HlaskaQr.BezUctu || h == HlaskaQr.UcetNeplatny
        AlertDialog(
            onDismissRequest = akce.onZavriHlasku,
            title = { Text(stringResource(Res.string.qr_msg_title)) },
            text = { Text(stringResource(textHlasky(h))) },
            confirmButton = {
                if (bezUctu) {
                    TextButton(onClick = {
                        akce.onZavriHlasku()
                        akce.onNastaveniProdejce()
                    }) { Text(stringResource(Res.string.qr_open_seller)) }
                } else {
                    TextButton(onClick = akce.onZavriHlasku) { Text(stringResource(Res.string.common_understood)) }
                }
            },
            dismissButton = if (bezUctu) {
                { TextButton(onClick = akce.onZavriHlasku) { Text(stringResource(Res.string.common_back)) } }
            } else {
                null
            },
        )
    }
    uiState.dialogZrusitQr?.let { DialogZruseniKarty(it, akce) }
    uiState.dialogNeprisla?.takeIf { it.castHotove.hodnota > 0 }?.let { k ->
        KombNeprislaDialog(k, akce.onPotvrditNeprislou, akce.onProdatPropadlouZaHotove, akce.onZavritNeprislou)
    }
    uiState.dialogNeprisla?.takeIf { it.castHotove.hodnota <= 0 }?.let { k ->
        // odmítnutí je nevratné (smaže položky rezervace): potvrzení s číslem a částkou
        AlertDialog(
            onDismissRequest = akce.onZavritNeprislou,
            title = { Text(stringResource(Res.string.qr_lost_decline_title)) },
            text = { Text(stringResource(Res.string.qr_lost_decline_text, k.poradCis, formatKc(k.celkem))) },
            confirmButton = {
                TextButton(onClick = akce.onPotvrditNeprislou) {
                    Text(stringResource(Res.string.qr_lost_decline_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = akce.onZavritNeprislou) { Text(stringResource(Res.string.qr_stay)) }
            },
        )
    }
    uiState.dialogPropadla?.let { k ->
        // povinné varování (KDoc ProdejService.zaevidujPropadlouQr): čas přidělení + jiná kopie / jiné zařízení
        AlertDialog(
            onDismissRequest = akce.onZavritPropadlou,
            title = { Text(MistoZkousky.QR_ULOZIT.text()) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                    if (k.castHotove.hodnota > 0) {
                        Text(MistoZkousky.KOMB_PRISLA.text(formatKc(k.castkaQr), formatKc(k.castHotove)))
                        Text(stringResource(Res.string.komb_assigned, k.poradCis, casPrideleni(k.pridelen)))
                    } else {
                        Text(stringResource(Res.string.qr_lost_warning_time, k.poradCis, formatCas(k.pridelen)))
                    }
                    Text(stringResource(Res.string.qr_lost_warning_other_copy))
                }
            },
            confirmButton = {
                TextButton(onClick = akce.onPotvrditPropadlou) {
                    Text(stringResource(Res.string.qr_lost_warning_confirm))
                }
            },
            dismissButton = {
                TextButton(onClick = akce.onZavritPropadlou) { Text(stringResource(Res.string.qr_stay)) }
            },
        )
    }
}

/**
 * Zrušení nedokončené QR z karty: čistá QR jedním potvrzením, kombinace nabídne i prodej převzaté hotovosti
 * (docs/50 kap. 4.2). U neznámých částek zbývá jen zrušení s obecnou radou.
 */
@Composable
private fun DialogZruseniKarty(k: NedokoncenaQrKarta, akce: ProdejQrAkce) {
    val r = k.rozpad
    if (r != null) {
        KombZruseniDialog(
            castkaQr = r.qr,
            castHotove = r.hotove,
            karta = k.poradCis to k.pridelen,
            onZrusit = akce.onPotvrditZruseni,
            onProdat = akce.onProdatZaHotove,
            onZpet = akce.onZavritZruseni,
        )
        return
    }
    AlertDialog(
        onDismissRequest = akce.onZavritZruseni,
        title = { Text(stringResource(Res.string.qr_cancel_confirm_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                Text(MistoZkousky.QR_KARTA_ZRUSIT.text())
                if (k.castHotove == null) Text(stringResource(Res.string.komb_cancel_unknown))
            }
        },
        confirmButton = {
            TextButton(onClick = akce.onPotvrditZruseni) { Text(stringResource(Res.string.qr_cancel_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = akce.onZavritZruseni) { Text(stringResource(Res.string.qr_stay)) }
        },
    )
}

internal fun textHlasky(h: HlaskaQr): StringResource = when (h) {
    HlaskaQr.BezUctu -> Res.string.qr_msg_no_account
    HlaskaQr.UcetNeplatny -> Res.string.qr_msg_invalid_account
    HlaskaQr.CastkaMimoRozsah -> Res.string.qr_msg_amount
    HlaskaQr.SestaveniSelhalo -> Res.string.qr_msg_build
    HlaskaQr.SestaveniSelhaloOtevrena -> Res.string.qr_msg_build_open
    HlaskaQr.RezervaceExistuje -> Res.string.qr_msg_exists
    HlaskaQr.Obsazeno -> Res.string.qr_msg_busy
    HlaskaQr.NedostupnaVProdukci -> Res.string.qr_production_unavailable
    is HlaskaQr.ZruseniSelhalo -> textZruseni(h.plneUloziste)
    HlaskaQr.OdmitnutiPlneUloziste -> Res.string.qr_lost_decline_storage_full
    is HlaskaQr.Chyba -> textChybyRes(h.chyba)
}

private fun textZruseni(plneUloziste: Boolean): StringResource =
    if (plneUloziste) Res.string.qr_cancel_failed_storage_full else Res.string.qr_cancel_failed
