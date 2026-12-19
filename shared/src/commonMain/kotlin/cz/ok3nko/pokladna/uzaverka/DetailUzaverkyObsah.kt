@file:Suppress("MatchingDeclarationName") // obrazovka = akce + composable

package cz.ok3nko.pokladna.uzaverka

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.prodej.textBlokace
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.closure_detail_block
import cz.ok3nko.pokladna.resources.closure_detail_block_none
import cz.ok3nko.pokladna.resources.closure_detail_cash_end
import cz.ok3nko.pokladna.resources.closure_detail_cash_expected
import cz.ok3nko.pokladna.resources.closure_detail_cash_none
import cz.ok3nko.pokladna.resources.closure_detail_cash_start
import cz.ok3nko.pokladna.resources.closure_detail_cash_title
import cz.ok3nko.pokladna.resources.closure_detail_current
import cz.ok3nko.pokladna.resources.closure_detail_loading
import cz.ok3nko.pokladna.resources.closure_detail_not_found
import cz.ok3nko.pokladna.resources.closure_detail_over
import cz.ok3nko.pokladna.resources.closure_detail_queue
import cz.ok3nko.pokladna.resources.closure_detail_saved
import cz.ok3nko.pokladna.resources.closure_detail_state_title
import cz.ok3nko.pokladna.resources.closure_detail_title
import cz.ok3nko.pokladna.resources.closure_empty
import cz.ok3nko.pokladna.resources.closure_footer
import cz.ok3nko.pokladna.resources.closure_list_error
import cz.ok3nko.pokladna.resources.closure_open_eet_status
import cz.ok3nko.pokladna.resources.closure_range
import cz.ok3nko.pokladna.resources.closure_title
import cz.ok3nko.pokladna.resources.closure_waiting_db
import cz.ok3nko.pokladna.resources.common_try_again
import cz.ok3nko.pokladna.ui.components.ObrazovkaHlavicka
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

class DetailUzaverkyAkce(val onZpet: () -> Unit, val onStavEet: () -> Unit, val onZkusitZnovu: () -> Unit) {
    companion object {
        val Zadne = DetailUzaverkyAkce({}, {}, {})
    }
}

/** Detail uzávěrky (docs/40 kap. 3.5, 7.2); [nova] = pruh „Uzávěrka uložena“ hned po uložení. */
@Composable
fun DetailUzaverkyObsah(
    uiState: DetailUzaverkyUiState,
    nova: Boolean,
    akce: DetailUzaverkyAkce,
    modifier: Modifier = Modifier,
    nabidka: @Composable () -> Unit = {},
) {
    val rozmery = PokladnaTheme.rozmery
    val u = uiState.uzaverka
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        ObrazovkaHlavicka(
            titulek = if (u != null) {
                stringResource(Res.string.closure_detail_title, formatDatum(u.vytvoreno) + " " + formatCas(u.vytvoreno))
            } else {
                stringResource(Res.string.closure_title)
            },
            onZpet = akce.onZpet,
        )
        when {
            uiState.nacita ->
                Text(stringResource(Res.string.closure_detail_loading), style = MaterialTheme.typography.bodyLarge)

            u != null -> TeloDetailu(u, nova, akce, nabidka)

            else -> ChybaDetailu(uiState.chyba, akce.onZkusitZnovu)
        }
    }
}

@Composable
private fun ChybaDetailu(chyba: ChybaUzaverek?, onZkusitZnovu: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        Text(
            text = stringResource(
                when (chyba) {
                    ChybaUzaverek.NENALEZENO -> Res.string.closure_detail_not_found
                    ChybaUzaverek.CEKA_NA_DB -> Res.string.closure_waiting_db
                    ChybaUzaverek.CHYBA, null -> Res.string.closure_list_error
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (chyba == ChybaUzaverek.CHYBA || chyba == null) {
            SekundarniAkce(stringResource(Res.string.common_try_again), onZkusitZnovu)
        }
    }
}

@Composable
private fun TeloDetailu(u: Uzaverka, nova: Boolean, akce: DetailUzaverkyAkce, nabidka: @Composable () -> Unit) {
    val s = u.souhrn
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        if (nova) StavovyPruh(UrovenStavu.OK, stringResource(Res.string.closure_detail_saved))
        // nabídka „Zálohovat teď?“ (docs/41 kap. 6.1): jen u právě uložené uzávěrky, nic neblokuje
        if (nova) nabidka()
        val od = s.casOd
        val doCasu = s.casDo
        if (od != null && doCasu != null) {
            val (zacatek, konec) = okrajeRozsahu(od, doCasu, den = u.vytvoreno)
            Text(
                text = stringResource(Res.string.closure_range, zacatek, konec),
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (s.jePrazdny()) {
            Text(stringResource(Res.string.closure_empty), style = MaterialTheme.typography.bodyLarge)
            PropadlaCisla(s)
        } else {
            SouhrnBlok(s)
        }
        HotovostDetailu(u)
        Text(stringResource(Res.string.closure_detail_state_title), style = MaterialTheme.typography.titleSmall)
        EetRadek(s)
        FrontaDetailu(u)
        Text(stringResource(Res.string.closure_detail_current), style = MaterialTheme.typography.bodyMedium)
        SekundarniAkce(stringResource(Res.string.closure_open_eet_status), akce.onStavEet)
        Text(stringResource(Res.string.closure_footer), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun HotovostDetailu(u: Uzaverka) {
    Text(stringResource(Res.string.closure_detail_cash_title), style = MaterialTheme.typography.titleSmall)
    val pocatek = u.hotovostPocatek
    val konec = u.hotovostKonec
    if (pocatek == null && konec == null) {
        Text(stringResource(Res.string.closure_detail_cash_none), style = MaterialTheme.typography.bodyLarge)
        return
    }
    val casti = buildList {
        if (pocatek != null) {
            add(stringResource(Res.string.closure_detail_cash_start, formatKc(pocatek)))
            add(stringResource(Res.string.closure_detail_cash_expected, formatKc(u.souhrn.ocekavanaHotovost(pocatek))))
        }
        if (konec != null) add(stringResource(Res.string.closure_detail_cash_end, formatKc(konec)))
    }
    Text(casti.joinToString(" · "), style = MaterialTheme.typography.bodyLarge)
    u.rozdilHotovosti?.let { RozdilHotovosti(it) }
}

@Composable
private fun FrontaDetailu(u: Uzaverka) {
    Text(
        text = stringResource(
            Res.string.closure_detail_queue,
            u.frontaCeka,
            u.frontaOdmitnuto,
        ),
        style = MaterialTheme.typography.bodyLarge,
    )
    Text(
        text = stringResource(Res.string.closure_detail_over, u.frontaPo24h, u.frontaPo48h),
        style = MaterialTheme.typography.bodyLarge,
    )
    if (u.blokace.isEmpty()) {
        Text(stringResource(Res.string.closure_detail_block_none), style = MaterialTheme.typography.bodyLarge)
    } else {
        u.blokace.sortedBy { it.priorita }.forEach { b ->
            Text(
                text = stringResource(Res.string.closure_detail_block, textBlokace(b)),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}
