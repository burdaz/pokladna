package cz.ok3nko.pokladna.pozadi

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Stav karty „Odesílání tržeb na iPhonu“ a přepínače „Nezhasínat displej“ (docs/52 kap. 4.6, 4.6a, Q8 A, Q22 A).
 * Na Androidu je vše skryté.
 */
data class PozadiUiState(
    /** Karta o dosílání na iPhonu (Nastavení, první nastavení); jen iOS. */
    val karta: Boolean = false,
    /** Aktualizace na pozadí je vypnutá nebo je úsporný režim: karta se zvýrazní. */
    val omezene: Boolean = false,
    /** Přepínač displeje se ukazuje jen tam, kde ho platforma má (iOS). */
    val nezhasinaniDostupne: Boolean = false,
    val nezhasinaniZapnuto: Boolean = false,
    /** Uložení volby selhalo: krátké hlášení, volba zůstala beze změny. */
    val chybaUlozeni: Boolean = false,
)

/**
 * Jen zobrazuje [StavPozadiPlatformy] a [NezhasinaniDispleje] a ukládá volbu přepínače; kdy se displej skutečně
 * nezhasíná, řeší `DrzakDispleje` (iOS), UI do něj nesahá. „Jen iOS“ se pozná podle [NezhasinaniDispleje.dostupne]
 * (Android a zkouška mají `false`) nebo podle omezeného pozadí (to je jen iOS). Karta i přepínač jsou vidět **jen
 * s otevřenou evidencí** (docs/54 Q13 A): bez ní není co odesílat ani kam volbu uložit.
 */
class PozadiViewModel internal constructor(
    stavPozadi: StavPozadiPlatformy,
    private val nezhasinani: NezhasinaniDispleje,
    zdroj: ZdrojJadra,
) : ViewModel() {
    private val chyba = MutableStateFlow(false)

    val uiState: StateFlow<PozadiUiState> = combine(
        stavPozadi.stav,
        nezhasinani.zapnuto,
        chyba,
        zdroj.stav,
    ) { s, zapnuto, ch, jadro ->
        val omezene = s == StavPozadi.OMEZENE
        val evidence = jadro is StavJadra.Otevreno
        PozadiUiState(
            karta = evidence && (nezhasinani.dostupne || omezene),
            omezene = omezene,
            nezhasinaniDostupne = evidence && nezhasinani.dostupne,
            nezhasinaniZapnuto = zapnuto,
            chybaUlozeni = ch,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PozadiUiState())

    /** Uloží volbu; při nezdaru zůstane stará hodnota ([NezhasinaniDispleje.zapnuto]) a ukáže se hlášení. */
    fun nastavNezhasinani(zapnuto: Boolean) {
        if (!nezhasinani.dostupne) return
        chyba.update { false }
        viewModelScope.launch { chyba.value = !nezhasinani.nastav(zapnuto) }
    }
}
