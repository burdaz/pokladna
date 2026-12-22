package cz.ok3nko.pokladna.mazani

import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import kotlinx.coroutines.flow.MutableStateFlow

/** Jak skončilo mazání. */
sealed interface KonecMazani {
    data class Vysledek(val vysledek: MazaniVysledek<SmazanyRok>) : KonecMazani

    /** Výsledek není znám (chyba bez přečteného dokladu, zrušená korutina): rozhodne až čtení evidence. */
    data object Neovereny : KonecMazani
}

/**
 * Držitel běžícího mazání: jeden na proces (Koin `single`), mimo ViewModely. Mazání běží v aplikačním scope a jeho
 * výsledek převezme i ViewModel vzniklý po zániku obrazovky; druhé mazání téhož roku během prvního nevznikne.
 * Hodnota `null` = běží. Volá se jen na hlavním vlákně.
 */
class BeziciMazani {
    private val behy = mutableMapOf<Int, MutableStateFlow<KonecMazani?>>()

    fun najdi(rok: Int): MutableStateFlow<KonecMazani?>? = behy[rok]

    /** `null`, když mazání téhož roku ještě běží. */
    fun zaregistruj(rok: Int): MutableStateFlow<KonecMazani?>? {
        val stare = behy[rok]
        if (stare != null && stare.value == null) return null
        return MutableStateFlow<KonecMazani?>(null).also { behy[rok] = it }
    }

    /** Odstraní skončené mazání (výsledek byl převzat). */
    fun odeber(rok: Int) {
        if (behy[rok]?.value != null) behy.remove(rok)
    }
}
