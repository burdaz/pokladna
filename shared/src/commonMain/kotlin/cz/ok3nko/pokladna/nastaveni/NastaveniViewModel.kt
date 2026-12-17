package cz.ok3nko.pokladna.nastaveni

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.nastaveni.NastaveniVratky
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NastaveniViewModel(sestaveni: SestaveniInfo, private val nastaveni: NastaveniProdeje) : ViewModel() {
    private val diagnostika = sestaveni.jeLadici
    private val editace = MutableStateFlow<EditaceLimitu?>(null)

    val uiState: StateFlow<NastaveniUiState> =
        combine(nastaveni.limitVratkyBezDokladu, editace) { limit, e ->
            NastaveniUiState(diagnostikaDostupna = diagnostika, limitVratky = limit, editaceLimitu = e)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            NastaveniUiState(diagnostika, nastaveni.limitVratkyBezDokladu.value),
        )

    /** Otevře úpravu limitu s aktuální hodnotou v celých Kč. */
    fun zacniEditaciLimitu() {
        editace.value = EditaceLimitu((uiState.value.limitVratky.hodnota / HALERU_NA_KC).toString())
    }

    /** Přijme jen číslice (nejvýše 7); cokoli jiného se zahodí. */
    fun zmenText(text: String) {
        val cisla = text.filter(Char::isDigit).take(MAX_CIFER)
        editace.update { e -> if (e == null || e.uklada) e else e.copy(text = cisla, chyba = null) }
    }

    fun zrusEditaci() {
        if (editace.value?.uklada != true) editace.value = null
    }

    fun ulozLimit() {
        val e = editace.value?.takeIf { !it.uklada } ?: return
        val limit = e.text.toLongOrNull()?.let { Halere(it * HALERU_NA_KC) }
        val chyba = when {
            limit == null -> ChybaLimitu.NEPLATNE
            !NastaveniVratky.platny(limit) -> ChybaLimitu.MIMO_ROZSAH
            else -> null
        }
        if (limit == null || chyba != null) {
            editace.value = e.copy(chyba = chyba)
            return
        }
        editace.value = e.copy(uklada = true, chyba = null)
        viewModelScope.launch {
            when (val v = nastaveni.nastavLimitVratkyBezDokladu(limit)) {
                is ProdejVysledek.Ok -> editace.value = null

                is ProdejVysledek.NeplatnyVstup -> {
                    val mimo = v.chyba == ChybaVstupu.CastkaMimoRozsah
                    editace.value = e.copy(chyba = if (mimo) ChybaLimitu.MIMO_ROZSAH else ChybaLimitu.ULOZENI)
                }

                else -> editace.value = e.copy(chyba = ChybaLimitu.ULOZENI)
            }
        }
    }

    private companion object {
        const val HALERU_NA_KC = 100L
        const val MAX_CIFER = 7
    }
}
