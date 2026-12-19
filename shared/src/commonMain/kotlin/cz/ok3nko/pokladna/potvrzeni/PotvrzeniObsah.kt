@file:Suppress("MatchingDeclarationName") // obrazovka = composable + pomocná třída akcí

package cz.ok3nko.pokladna.potvrzeni

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.prodej.textBlokaceSPoznamkou
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_send_now
import cz.ok3nko.pokladna.resources.confirm_back_closure
import cz.ok3nko.pokladna.resources.confirm_back_closure_timer
import cz.ok3nko.pokladna.resources.confirm_eet_accepted_test
import cz.ok3nko.pokladna.resources.confirm_eet_confirmed
import cz.ok3nko.pokladna.resources.confirm_eet_loading
import cz.ok3nko.pokladna.resources.confirm_eet_not_found
import cz.ok3nko.pokladna.resources.confirm_eet_over_24h
import cz.ok3nko.pokladna.resources.confirm_eet_over_48h
import cz.ok3nko.pokladna.resources.confirm_eet_over_48h_stopped
import cz.ok3nko.pokladna.resources.confirm_eet_queued
import cz.ok3nko.pokladna.resources.confirm_eet_queued_next
import cz.ok3nko.pokladna.resources.confirm_eet_rejected
import cz.ok3nko.pokladna.resources.confirm_eet_rejected_deadline
import cz.ok3nko.pokladna.resources.confirm_eet_rejected_no_code
import cz.ok3nko.pokladna.resources.confirm_eet_sending
import cz.ok3nko.pokladna.resources.confirm_eet_title
import cz.ok3nko.pokladna.resources.confirm_lhuta_24h
import cz.ok3nko.pokladna.resources.confirm_lhuta_48h
import cz.ok3nko.pokladna.resources.confirm_lhuta_ok
import cz.ok3nko.pokladna.resources.confirm_new_sale
import cz.ok3nko.pokladna.resources.confirm_new_sale_timer
import cz.ok3nko.pokladna.resources.confirm_open_original
import cz.ok3nko.pokladna.resources.confirm_receipt_no
import cz.ok3nko.pokladna.resources.confirm_rejected_no_retry
import cz.ok3nko.pokladna.resources.confirm_storno_title
import cz.ok3nko.pokladna.resources.confirm_vratka_reason_other_device
import cz.ok3nko.pokladna.resources.confirm_vratka_reason_unavailable
import cz.ok3nko.pokladna.resources.confirm_vratka_title
import cz.ok3nko.pokladna.resources.confirm_warnings_unavailable
import cz.ok3nko.pokladna.resources.eet_status_title
import cz.ok3nko.pokladna.resources.receipt_action_open
import cz.ok3nko.pokladna.resources.warn_before_min_date
import cz.ok3nko.pokladna.resources.warn_before_min_date_playground
import cz.ok3nko.pokladna.resources.warn_far_year
import cz.ok3nko.pokladna.resources.warn_finished_late
import cz.ok3nko.pokladna.resources.warn_fs_ahead
import cz.ok3nko.pokladna.resources.warn_fs_date
import cz.ok3nko.pokladna.resources.warn_fs_eic_cert
import cz.ok3nko.pokladna.resources.warn_fs_eic_delegating
import cz.ok3nko.pokladna.resources.warn_fs_eic_same
import cz.ok3nko.pokladna.resources.warn_fs_other
import cz.ok3nko.pokladna.resources.warn_fs_unit
import cz.ok3nko.pokladna.resources.warn_original_rejected
import cz.ok3nko.pokladna.resources.warn_time_deviation
import cz.ok3nko.pokladna.staveet.AkceBlokaceSada
import cz.ok3nko.pokladna.ui.components.CastkaText
import cz.ok3nko.pokladna.ui.components.KartaBlokace
import cz.ok3nko.pokladna.ui.components.PrimaryActionButton
import cz.ok3nko.pokladna.ui.components.SdiletLogTlacitko
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import cz.ok3nko.pokladna.zkouska.LocalZkusebni
import cz.ok3nko.pokladna.zkouska.MistoZkousky
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

class PotvrzeniAkce(
    val onNovyProdej: () -> Unit,
    val onOdeslatNyni: () -> Unit,
    val onUvolnit: (Blokace) -> Unit,
    val onStavEet: () -> Unit,
    val onImportovatCertifikat: () -> Unit = {},
    /** Storno odmítnuté tržby: odkaz do Detailu původní tržby (varování `PuvodniOdmitnuta`); `null` = bez odkazu. */
    val onOtevritPuvodni: (() -> Unit)? = null,
    /** „Účtenka“: otevře obrazovku účtenky na žádost; odpočet „Nový prodej“ se zastaví. */
    val onUctenka: () -> Unit = {},
    /** Přišlo se z Uzávěrky (QR platba, storno): hlavní tlačítko se tam vrací, ne na nový prodej. */
    val zUzaverky: Boolean = false,
) {
    companion object {
        val Zadne = PotvrzeniAkce({}, {}, {}, {})
    }
}

private fun UrovenRadku.naStav() = when (this) {
    UrovenRadku.NEUTRALNI -> UrovenStavu.INFO
    UrovenRadku.ZELENA -> UrovenStavu.OK
    UrovenRadku.ZLUTA -> UrovenStavu.VAROVANI
    UrovenRadku.CERVENA -> UrovenStavu.CHYBA
}

/** Bezstavový obsah Potvrzení: Prodáno, doklad, řádek EET, varování, Nový prodej (docs/33 kap. 5.2). */
@Composable
fun PotvrzeniObsah(uiState: PotvrzeniUiState, akce: PotvrzeniAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Column(
            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
        ) {
            Text(
                text = "✔ " + stringResource(nadpis(uiState, LocalZkusebni.current)),
                style = MaterialTheme.typography.headlineMedium,
            )
            uiState.duvodVratky?.let {
                Text(
                    stringResource(
                        if (it == DuvodBezVazby.JINE_ZARIZENI) {
                            Res.string.confirm_vratka_reason_other_device
                        } else {
                            Res.string.confirm_vratka_reason_unavailable
                        },
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            uiState.celkem?.let { CastkaText(it, modifier = Modifier.fillMaxWidth()) }
            uiState.trzba?.let {
                Text(
                    text = stringResource(Res.string.confirm_receipt_no, it.poradCis, formatCas(it.datTrzby)),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            RadekEetKarta(uiState, akce)
            uiState.trzba?.varovani.orEmpty().forEach {
                if (it == VarovaniProdeje.PuvodniOdmitnuta) {
                    // původní tržba NENÍ zaevidovaná: nejdřív ji zařadit do fronty (odkaz do jejího Detailu)
                    StavovyPruh(UrovenStavu.VAROVANI, textVarovaniProdeje(it, uiState.test))
                    akce.onOtevritPuvodni?.let { otevrit ->
                        SekundarniAkce(stringResource(Res.string.confirm_open_original), otevrit)
                    }
                } else {
                    StavovyPruh(UrovenStavu.INFO, textVarovaniProdeje(it, uiState.test))
                }
            }
            if (uiState.dohledana) {
                StavovyPruh(UrovenStavu.INFO, stringResource(Res.string.confirm_warnings_unavailable))
            }
            uiState.varovaniFs.forEach { StavovyPruh(UrovenStavu.INFO, textVarovaniFs(it.kod, it.text)) }
            SekundarniAkce(stringResource(Res.string.receipt_action_open), akce.onUctenka)
        }
        PrimaryActionButton(
            text = textZavreni(uiState.zbyvaS, akce.zUzaverky),
            onClick = akce.onNovyProdej,
        )
    }
}

/** „NOVÝ PRODEJ“, nebo „ZPĚT NA UZÁVĚRKU“, když se přišlo z ní; s odpočtem automatického zavření [zbyvaS]. */
@Composable
private fun textZavreni(zbyvaS: Int?, zUzaverky: Boolean): String = if (zbyvaS == null) {
    stringResource(if (zUzaverky) Res.string.confirm_back_closure else Res.string.confirm_new_sale)
} else {
    stringResource(
        if (zUzaverky) Res.string.confirm_back_closure_timer else Res.string.confirm_new_sale_timer,
        zbyvaS,
    )
}

private fun nadpis(s: PotvrzeniUiState, zkusebni: Boolean) = when {
    s.duvodVratky != null -> Res.string.confirm_vratka_title
    s.storno -> Res.string.confirm_storno_title
    else -> MistoZkousky.POTVRZENI_NADPIS.klic(zkusebni)
}

@Composable
private fun RadekEetKarta(uiState: PotvrzeniUiState, akce: PotvrzeniAkce) {
    val r = uiState.eet
    val text = textRadku(r)
    KartaBlokace(titulek = stringResource(Res.string.confirm_eet_title), text = text, uroven = r.uroven.naStav()) {
        if (r is RadekEet.Odmitnuta && r.znovuNeprojde) {
            // zásah „Zařadit znovu“ v 4c-1 neexistuje: jen nahlásit chybu a log (K3)
            Text(stringResource(Res.string.confirm_rejected_no_retry), style = MaterialTheme.typography.bodyMedium)
            SdiletLogTlacitko()
        }
        if (r is RadekEet.ZablokovanoFrontou) {
            AkceBlokaceSada(
                blokace = r.blokace,
                onImportovatCertifikat = akce.onImportovatCertifikat,
                onUvolnit = akce.onUvolnit,
                enabled = !uiState.akce.bezi,
            )
        }
        if (uiState.odeslatNyniDostupne) {
            SekundarniAkce(text = stringResource(Res.string.common_send_now), onClick = akce.onOdeslatNyni)
        }
        if (r.uroven == UrovenRadku.CERVENA || r.uroven == UrovenRadku.ZLUTA) {
            SekundarniAkce(text = stringResource(Res.string.eet_status_title), onClick = akce.onStavEet)
        }
    }
}

@Composable
@Suppress("CyclomaticComplexMethod") // vyčerpávající mapování řádků EET na texty
private fun textRadku(r: RadekEet): String = when (r) {
    RadekEet.Nacitam -> stringResource(Res.string.confirm_eet_loading)

    RadekEet.ZkusebniProdej -> stringResource(MistoZkousky.POTVRZENI_EET.klic(true))

    is RadekEet.ZablokovanoFrontou -> textBlokaceSPoznamkou(r.blokace, r.podpisAutomatPo)

    RadekEet.Neodeslano48h -> stringResource(Res.string.confirm_eet_over_48h)

    RadekEet.Neodeslano48hStoji -> stringResource(Res.string.confirm_eet_over_48h_stopped)

    RadekEet.Neodeslano24h -> stringResource(Res.string.confirm_eet_over_24h)

    RadekEet.OdesilaSe -> stringResource(Res.string.confirm_eet_sending)

    RadekEet.CekaBezPokusu -> stringResource(Res.string.confirm_eet_queued)

    is RadekEet.Ceka -> r.dalsiPokusPo?.let { stringResource(Res.string.confirm_eet_queued_next, formatCas(it)) }
        ?: stringResource(Res.string.confirm_eet_queued)

    is RadekEet.Potvrzena ->
        if (r.test) {
            stringResource(Res.string.confirm_eet_accepted_test)
        } else {
            stringResource(Res.string.confirm_eet_confirmed, r.pok.take(POK_ZNAKU))
        }

    is RadekEet.Odmitnuta -> {
        val zaklad = r.kod?.let { stringResource(Res.string.confirm_eet_rejected, it) }
            ?: stringResource(Res.string.confirm_eet_rejected_no_code)
        val lhuta = stringResource(
            when (r.lhuta) {
                Lhuta.OK -> Res.string.confirm_lhuta_ok
                Lhuta.VAROVANI_24H -> Res.string.confirm_lhuta_24h
                Lhuta.KRITICKE_48H -> Res.string.confirm_lhuta_48h
            },
        )
        "$zaklad $lhuta " + stringResource(Res.string.confirm_eet_rejected_deadline)
    }

    RadekEet.Neexistuje -> stringResource(Res.string.confirm_eet_not_found)
}

@Composable
private fun textVarovaniProdeje(v: VarovaniProdeje, test: Boolean): String = when (v) {
    is VarovaniProdeje.OdlehlyRokVTrezoru -> stringResource(Res.string.warn_far_year, v.rok)

    VarovaniProdeje.PredMinimalnimDatem ->
        stringResource(if (test) Res.string.warn_before_min_date_playground else Res.string.warn_before_min_date)

    is VarovaniProdeje.DokoncenoPozde -> stringResource(Res.string.warn_finished_late)

    VarovaniProdeje.PuvodniOdmitnuta -> stringResource(Res.string.warn_original_rejected)

    is VarovaniProdeje.OdchylkaCasu -> stringResource(Res.string.warn_time_deviation)
}

/**
 * Vlastní česká hláška ke známému kódu varování FS (`docs/01` kap. 5.1; `docs/17`: v UI vlastní hláška podle kódu).
 * Kód 4 = čas tržby napřed (signál hodin), kód 5 není chyba hodin (D8). Kód 3 FS ve v4 nepoužívá. `null` = neznámý kód
 * (rezervované 8–999 i 3): pak obecná hláška s číslem a očištěný prostý text FS.
 */
internal fun textVarovaniFsRes(kod: Int): StringResource? = when (kod) {
    FS_EIC_CERTIFIKAT -> Res.string.warn_fs_eic_cert
    FS_EIC_POVERUJICI -> Res.string.warn_fs_eic_delegating
    FS_CAS_NAPRED -> Res.string.warn_fs_ahead
    FS_DATUM -> Res.string.warn_fs_date
    FS_ID_JEDNOTKY -> Res.string.warn_fs_unit
    FS_EIC_SHODNE -> Res.string.warn_fs_eic_same
    else -> null
}

/**
 * Varování FS: u známého kódu jen naše věta (surový text FS je bez diakritiky a pro obsluhu nesrozumitelný); u
 * neznámého „FS vrátila varování č. X“ + prostý text FS očištěný [ocistiTextFs] (bez řídicích a formátovacích znaků,
 * nejvýš 200 znaků). Varování nebrání přijetí.
 */
@Composable
private fun textVarovaniFs(kod: Int, text: String): String {
    textVarovaniFsRes(kod)?.let { return stringResource(it) }
    val fs = ocistiTextFs(text)
    return listOfNotNull(stringResource(Res.string.warn_fs_other, kod), fs.takeIf { it.isNotEmpty() }).joinToString(" ")
}

private const val POK_ZNAKU = 4
private const val FS_EIC_CERTIFIKAT = 1
private const val FS_EIC_POVERUJICI = 2
private const val FS_CAS_NAPRED = 4
private const val FS_DATUM = 5
private const val FS_ID_JEDNOTKY = 6
private const val FS_EIC_SHODNE = 7
