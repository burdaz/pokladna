package cz.ok3nko.pokladna.obnova

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.export.VybraneUmisteni
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Stav obrazovky obnovy: stav z [SpravceObnovy] a zaškrtnutí „Údaje a číslo účtu jsou správné“. */
class ObnovaUi(val stav: StavObnovy, val udajeSpravne: Boolean = false) {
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
class ObnovaViewModel(private val spravce: SpravceObnovy) : ViewModel() {
    private val udajeSpravne = MutableStateFlow(false)

    val stav: StateFlow<ObnovaUi> = combine(spravce.stav, udajeSpravne) { s, u -> ObnovaUi(s, u) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ObnovaUi(spravce.stav.value))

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
