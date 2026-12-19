package cz.ok3nko.pokladna.obnova

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.export.VybraneUmisteni
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/**
 * Stav obrazovky obnovy: stav z [SpravceObnovy], zaškrtnutí „Údaje a číslo účtu jsou správné“ a [soucasnyIban] = IBAN
 * uložený v tomto telefonu (jen pro varování o změně účtu; jen na obrazovku, `toString` ho nevypíše).
 */
class ObnovaUi(
    val stav: StavObnovy,
    val udajeSpravne: Boolean = false,
    val soucasnyIban: String? = null,
    /** Otevřené jádro je, ale IBAN v telefonu se nepodařilo načíst: varování „zkontrolujte ho“. */
    val ibanNenacten: Boolean = false,
) {
    /** Čte se nebo běží výměna: nelze nic spustit ani odejít. */
    val bezi: Boolean get() = stav is StavObnovy.Cte || stav is StavObnovy.Obnovuje

    /** [Obnovit] jde, jen když je zaškrtnuto a u náhledu s pochybným časem obsluha potvrdila, že čas je správný. */
    val lzeObnovit: Boolean
        get() {
            val s = stav as? StavObnovy.Nahled ?: return false
            return udajeSpravne && (!s.nahled.casTelefonuDoUvahy || s.cas == OdpovedCasu.ANO)
        }

    override fun toString(): String = "ObnovaUi($stav)"
}

/**
 * ViewModel obrazovky obnovy. Neřídí obnovu: stav i operace jsou v [SpravceObnovy] (aplikační scope), takže přežijí
 * otočení i zánik obrazovky. Náhled (IBAN, EIČ) se nikam neukládá: žádný `SavedStateHandle`, žádný log. Po zániku
 * ViewModelu (obrazovka opuštěna) se nedokončená obnova zruší a dočasná kopie smaže; za běhu výměny to nejde.
 */
class ObnovaViewModel(private val spravce: SpravceObnovy, private val zdroj: ZdrojJadra? = null) : ViewModel() {
    private val udajeSpravne = MutableStateFlow(false)
    private val soucasnyIban = MutableStateFlow(IbanTelefonu())

    /** IBAN v telefonu: [iban] (může chybět), [nenacten] = jádro je, ale čtení selhalo. */
    private data class IbanTelefonu(val iban: String? = null, val nenacten: Boolean = false)

    val stav: StateFlow<ObnovaUi> =
        combine(spravce.stav, udajeSpravne, soucasnyIban) { s, u, i -> ObnovaUi(s, u, i.iban, i.nenacten) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, ObnovaUi(spravce.stav.value))

    init {
        // IBAN uložený v telefonu se čte jen při náhledu (otevřené jádro), jinak se zahazuje
        viewModelScope.launch {
            spravce.stav.collect { s -> soucasnyIban.value = if (s is StavObnovy.Nahled) cteIban() else IbanTelefonu() }
        }
    }

    private suspend fun cteIban(): IbanTelefonu {
        val j = (zdroj?.stav?.value as? StavJadra.Otevreno)?.jadro ?: return IbanTelefonu()
        return try {
            when (val v = j.nastaveni.prodejce()) {
                is ProdejVysledek.Ok -> IbanTelefonu(iban = v.hodnota?.iban)
                else -> IbanTelefonu(nenacten = true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            IbanTelefonu(nenacten = true)
        }
    }

    /** Výsledek systémového výběru souboru (`null` = zrušeno). */
    fun vybrano(umisteni: VybraneUmisteni?) {
        if (umisteni == null) return
        udajeSpravne.value = false
        spravce.vybrano(umisteni)
    }

    fun zmenUdajeSpravne(zaskrtnuto: Boolean) = udajeSpravne.update { zaskrtnuto }

    fun odpovezCas(ano: Boolean) = spravce.odpovezCas(ano)

    fun obnov() = spravce.obnov(udajeSpravne.value)

    /** [Zvolit číslo zařízení]: výsledek je potvrzen, dialog volby Z se smí ukázat a po něm krok s certifikátem. */
    fun potvrdVysledek() = spravce.potvrdVysledek()

    /** Zrušit, Vybrat znovu, Zpět; `false` = nejde (běží výměna). */
    fun zrusit(): Boolean {
        udajeSpravne.value = false
        return spravce.zrusit()
    }

    override fun onCleared() = uvolni()

    /** Obrazovka zanikla: nedokončená obnova se zruší a kopie smaže (za běhu výměny to nejde a výměna běží dál). */
    internal fun uvolni() {
        spravce.zrusit()
    }
}
