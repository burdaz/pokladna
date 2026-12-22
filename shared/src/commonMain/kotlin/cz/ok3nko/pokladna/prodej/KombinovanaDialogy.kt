@file:Suppress("MatchingDeclarationName") // soubor = dialogy a karty kombinované platby

package cz.ok3nko.pokladna.prodej

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.zaokrouhlenaHotovost
import cz.ok3nko.pokladna.jadro.PripominkaHotovosti
import cz.ok3nko.pokladna.obnova.datumACas
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_back
import cz.ok3nko.pokladna.resources.common_understood
import cz.ok3nko.pokladna.resources.komb_assigned
import cz.ok3nko.pokladna.resources.komb_cancel_only
import cz.ok3nko.pokladna.resources.komb_cancel_title
import cz.ok3nko.pokladna.resources.komb_lost_decline
import cz.ok3nko.pokladna.resources.komb_reminder_title
import cz.ok3nko.pokladna.resources.komb_sell_cash
import cz.ok3nko.pokladna.resources.komb_today_time
import cz.ok3nko.pokladna.resources.qr_lost_decline_title
import cz.ok3nko.pokladna.resources.qr_lost_warning_other_copy
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/** Celý nákup po „Jen zrušit QR“ za hotové: stejná částka jako na tlačítku Hotově (250,50 → 251 Kč). */
internal fun celyNakupHotove(castkaQr: Halere, castHotove: Halere): Halere =
    zaokrouhlenaHotovost(Halere(castkaQr.hodnota + castHotove.hodnota))

/** Doplatek k převzaté hotovosti; `null` = nic (250 z 250,49 Kč: haléře zmizí zaokrouhlením). */
internal fun doplatek(p: PripominkaHotovosti): Halere? =
    Halere(zaokrouhlenaHotovost(p.celkem).hodnota - p.castHotove.hodnota).takeIf { it.hodnota > 0 }

/** Čas přidělení čísla; není-li z dneška, i s datem (samotný čas by vypadal jako dnešní). */
internal fun casPrideleni(pridelen: Long, nyni: Long = epochSecondsNow()): String =
    if (formatDatum(pridelen) == formatDatum(nyni)) formatCas(pridelen) else datumACas(pridelen)

/**
 * Zrušení kombinované QR (docs/50 kap. 4.2) na QR obrazovce i u karty. [pridelen] jen u karty: přibude čas přidělení
 * čísla a věta, že se tržba zapíše s dnešním časem.
 */
@Composable
internal fun KombZruseniDialog(
    castkaQr: Halere,
    castHotove: Halere,
    karta: Pair<String, Long>?,
    onZrusit: () -> Unit,
    onProdat: () -> Unit,
    onZpet: () -> Unit,
) {
    KombDialog(stringResource(Res.string.komb_cancel_title, formatKc(castkaQr)), onZpet) {
        // z karty vede k Zaplaceno cesta přes „Dokončit“
        val zruseni = if (karta == null) MistoZkousky.KOMB_ZRUSENI else MistoZkousky.KOMB_ZRUSENI_KARTA
        Text(zruseni.text())
        Text(MistoZkousky.KOMB_RADA.text(formatKc(castHotove)))
        karta?.let { (poradCis, pridelen) ->
            Text(stringResource(Res.string.komb_assigned, poradCis, casPrideleni(pridelen)))
            Text(stringResource(Res.string.komb_today_time))
        }
        SekundarniAkce(stringResource(Res.string.komb_cancel_only), onZrusit)
        Poznamka(MistoZkousky.KOMB_JEN_ZRUSIT.text(formatKc(celyNakupHotove(castkaQr, castHotove))))
        SekundarniAkce(stringResource(Res.string.komb_sell_cash, formatKc(castHotove)), onProdat)
        Poznamka(MistoZkousky.KOMB_PRODAT.text(formatKc(castkaQr)))
        SekundarniAkce(stringResource(Res.string.common_back), onZpet)
    }
}

/** „Platba nepřišla“ u propadlé kombinované QR (docs/50 kap. 4.3): nic se neruší, jen odmítá. */
@Composable
internal fun KombNeprislaDialog(k: PropadlaQrKarta, onOdmitnout: () -> Unit, onProdat: () -> Unit, onZpet: () -> Unit) {
    val hotove = k.castHotove
    KombDialog(stringResource(Res.string.qr_lost_decline_title), onZpet) {
        Text(
            MistoZkousky.KOMB_PROPADLA.text(k.poradCis, formatKc(k.castkaQr), formatKc(hotove), formatKc(k.celkem)),
        )
        Text(stringResource(Res.string.qr_lost_warning_other_copy))
        Text(stringResource(Res.string.komb_assigned, k.poradCis, casPrideleni(k.pridelen)))
        Text(stringResource(Res.string.komb_today_time))
        SekundarniAkce(stringResource(Res.string.komb_lost_decline), onOdmitnout)
        SekundarniAkce(stringResource(Res.string.komb_sell_cash, formatKc(hotove)), onProdat)
        SekundarniAkce(stringResource(Res.string.common_back), onZpet)
    }
}

@Composable
private fun KombDialog(titulek: String, onZavrit: () -> Unit, obsah: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onZavrit,
        title = { Text(titulek) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2),
            ) { obsah() }
        },
        confirmButton = {},
    )
}

@Composable
private fun Poznamka(text: String) = Text(text, style = MaterialTheme.typography.bodySmall)

/** Karta po „Jen zrušit QR“: hotovost vrátit, nebo doplatit tlačítkem Hotově. */
@Composable
internal fun KartaPripominky(p: PripominkaHotovosti, onRozumim: () -> Unit) {
    val hotove = formatKc(p.castHotove)
    val celkem = formatKc(zaokrouhlenaHotovost(p.celkem))
    val zbytek = doplatek(p)
    KartaBlokace(
        titulek = stringResource(Res.string.komb_reminder_title),
        text = if (zbytek != null) {
            MistoZkousky.KOMB_PRIPOMINKA.text(hotove, celkem, formatKc(zbytek))
        } else {
            MistoZkousky.KOMB_PRIPOMINKA_BEZ_DOPLATKU.text(hotove, celkem)
        },
        uroven = UrovenStavu.VAROVANI,
    ) {
        SekundarniAkce(stringResource(Res.string.common_understood), onRozumim)
    }
}

/** Selhání prodeje převzaté hotovosti v Prodeji: vlastní nadpis, po restartu řady nic o potvrzené platbě. */
@Composable
internal fun KartaSelhaniHotovosti(vysledek: ProdejVysledek<Any?>, text: StringResource, onRozumim: () -> Unit) {
    KartaBlokace(
        titulek = MistoZkousky.KOMB_NEULOZENO_NADPIS.text(),
        text = if (vysledek is ProdejVysledek.RestartRady) {
            MistoZkousky.KOMB_NEULOZENO_RESTART.text()
        } else {
            stringResource(text)
        },
    ) {
        PrimaryActionButton(stringResource(Res.string.common_understood), onRozumim)
    }
}
