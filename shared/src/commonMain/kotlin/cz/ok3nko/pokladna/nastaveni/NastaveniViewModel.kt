package cz.ok3nko.pokladna.nastaveni

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.nastaveni.NastaveniVratky
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class NastaveniViewModel(
    sestaveni: SestaveniInfo,
    private val nastaveni: NastaveniProdeje,
    private val zdroj: ZdrojJadra,
) : ViewModel() {
    private val diagnostika = sestaveni.jeLadici
    private val editace = MutableStateFlow<EditaceLimitu?>(null)
    private val prehled = MutableStateFlow(PrehledNastaveni())
    private var cteniPrehledu: Job? = null

    val uiState: StateFlow<NastaveniUiState> =
        combine(nastaveni.limitVratkyBezDokladu, editace, prehled) { limit, e, p ->
            NastaveniUiState(diagnostikaDostupna = diagnostika, limitVratky = limit, editaceLimitu = e, prehled = p)
        }.stateIn(
            viewModelScope,
            SharingStarted.Eagerly,
            NastaveniUiState(diagnostika, nastaveni.limitVratkyBezDokladu.value),
        )

    /** Načte uložené údaje pokladny a platnost certifikátu; volá se při každém zobrazení obrazovky. */
    fun nactiPrehled() {
        cteniPrehledu?.cancel()
        cteniPrehledu = viewModelScope.launch {
            val jadro = (zdroj.stav.first { it is StavJadra.Otevreno } as StavJadra.Otevreno).jadro
            val udaje = (jadro.pokladna() as? CtenaPokladna.Existuje)?.udaje
            val certifikat = (jadro.certifikaty.aktivni() as? ProdejVysledek.Ok)?.hodnota
            prehled.value = PrehledNastaveni(
                udaje = udaje,
                certifikatDo = certifikat?.platnyDo,
                klicChybi = jadro.stavKlice() == StavKlice.CHYBI,
                certifikatPasmo = certifikat?.pasmo,
            )
        }
    }

    /** Otevře úpravu limitu s aktuální hodnotou v celých Kč. */
    fun zacniEditaciLimitu() {
        editace.value = EditaceLimitu((uiState.value.limitVratky.hodnota / HALERU_NA_KC).toString())
    }

    /**
     * Přijme číslice a oddělovač `,` / `.` (ten při uložení dává `NEPLATNE`, haléře ani tisíce se tiše nespojují);
     * mezery a ostatní znaky se zahodí.
     */
    fun zmenText(text: String) {
        val zadano = text.filter { it.isDigit() || it == ',' || it == '.' }.take(MAX_ZNAKU)
        editace.update { e -> if (e == null || e.uklada) e else e.copy(text = zadano, chyba = null) }
    }

    fun zrusEditaci() {
        if (editace.value?.uklada != true) editace.value = null
    }

    fun ulozLimit() {
        val e = editace.value?.takeIf { !it.uklada } ?: return
        // koncový oddělovač se ignoruje; oddělovač s číslicemi za ním je neplatný vstup
        val limit = e.text.trimEnd(',', '.').toLongOrNull()?.let { Halere(it * HALERU_NA_KC) }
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

                // jen ověřovací režim nebo nenakonfigurovaná pokladna: opakování nepomůže
                is ProdejVysledek.JenOvereni, is ProdejVysledek.Nenakonfigurovano ->
                    editace.value = e.copy(chyba = ChybaLimitu.NELZE_MENIT)

                else -> editace.value = e.copy(chyba = ChybaLimitu.ULOZENI)
            }
        }
    }

    private companion object {
        const val HALERU_NA_KC = 100L
        const val MAX_ZNAKU = 12
    }
}
