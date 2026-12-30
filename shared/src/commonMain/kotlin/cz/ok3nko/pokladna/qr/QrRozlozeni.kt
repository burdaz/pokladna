package cz.ok3nko.pokladna.qr

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Tichá zóna z každé strany kódu v modulech. */
internal const val TICHA_ZONA = 4

/** Nejmenší modul zmenšeného kódu: na telefonu asi 0,4 mm, menší by čtečky bank nemusely přečíst. */
internal val MIN_MODUL = 2.6f.dp

/**
 * Strana QR kódu i s tichou zónou (vše v px): celá [sirka], na nízkém displeji jen tolik, aby se do [vyrez]u vešlo
 * i [ostatni] (pruh, částka a mezery). Kdyby modul klesl pod [minModul], nezmenšuje se vůbec: částka by se stejně
 * nevešla celá a obsah se posouvá. [modulu] = velikost matice bez tiché zóny.
 */
internal fun stranaQr(sirka: Int, vyrez: Int, ostatni: Int, modulu: Int, minModul: Float): Int {
    val zbyva = vyrez - ostatni
    return when {
        zbyva >= sirka -> sirka
        zbyva < minModul * (modulu + 2 * TICHA_ZONA) -> sirka
        else -> zbyva
    }
}

/** [pruh] (nepovinný), QR kód uprostřed a pod ním [castka]; kód se zmenší podle [stranaQr], ostatní má svou výšku. */
@Composable
internal fun QrSCastkou(
    vyrez: Dp,
    mezera: Dp,
    modulu: Int,
    pruh: (@Composable () -> Unit)?,
    kod: @Composable () -> Unit,
    castka: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(
        content = {
            Box { kod() }
            Box { castka() }
            pruh?.let { Box { it() } }
        },
        modifier = modifier,
    ) { deti, omezeni ->
        val sirka = omezeni.maxWidth
        val volne = Constraints(minWidth = sirka, maxWidth = sirka)
        val c = deti[1].measure(volne)
        val p = deti.getOrNull(2)?.measure(volne)
        val m = mezera.roundToPx()
        val nadKodem = p?.let { it.height + m } ?: 0
        val strana = stranaQr(sirka, vyrez.roundToPx(), nadKodem + m + c.height, modulu, MIN_MODUL.toPx())
        val k = deti[0].measure(Constraints.fixed(strana, strana))
        layout(sirka, nadKodem + strana + m + c.height) {
            p?.placeRelative(0, 0)
            k.placeRelative((sirka - strana) / 2, nadKodem)
            c.placeRelative(0, nadKodem + strana + m)
        }
    }
}
