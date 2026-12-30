package cz.ok3nko.pokladna.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import cz.ok3nko.pokladna.pozadi.PozadiKarta
import cz.ok3nko.pokladna.pozadi.PozadiUiState
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.bg_card_restricted
import cz.ok3nko.pokladna.resources.onb_send_text
import cz.ok3nko.pokladna.resources.onb_send_title
import cz.ok3nko.pokladna.resources.onb_send_understand
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import org.jetbrains.compose.resources.stringResource

/** Karta kroku Odpovědnost: PRODUKCE na iPhonu má místo karty z Nastavení vlastní znění s povinným potvrzením. */
@Composable
internal fun KartaOdesilani(stav: OnboardingUiState, pozadi: PozadiUiState, onPotvrzeni: (Boolean) -> Unit) {
    if (stav.potvrditOdesilani) {
        OdesilaniNaIphonu(stav.odesilaniPotvrzeno, pozadi.omezene, onPotvrzeni)
    } else {
        PozadiKarta(pozadi)
    }
}

/**
 * PRODUKCE na iPhonu, krok Odpovědnost (docs/54 kap. 6.2, Q11 A): omezení práce na pozadí, povinnost tržbu doslat
 * a povinné „Rozumím“. [omezene] = aktualizace na pozadí je teď vypnutá nebo je zapnutý úsporný režim.
 */
@Composable
internal fun OdesilaniNaIphonu(potvrzeno: Boolean, omezene: Boolean, onPotvrzeni: (Boolean) -> Unit) {
    val rozmery = PokladnaTheme.rozmery
    val stavy = PokladnaTheme.stavy
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = stavy.varovaniKontejner,
        contentColor = stavy.naVarovaniKontejner,
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier.padding(rozmery.okraj),
            verticalArrangement = Arrangement.spacedBy(rozmery.mezera / 2),
        ) {
            Text(stringResource(Res.string.onb_send_title), style = MaterialTheme.typography.titleMedium)
            Text(stringResource(Res.string.onb_send_text), style = MaterialTheme.typography.bodyMedium)
            if (omezene) {
                Text(stringResource(Res.string.bg_card_restricted), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    // mimo kartu, stejně jako potvrzení odpovědnosti pod ní
    RadekPotvrzeni(stringResource(Res.string.onb_send_understand), potvrzeno, onPotvrzeni)
}
