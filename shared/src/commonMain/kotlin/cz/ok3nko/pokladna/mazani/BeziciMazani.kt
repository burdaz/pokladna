package cz.ok3nko.pokladna.mazani

import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Držitel běžícího mazání: jeden na proces (Koin `single`), mimo ViewModely. Mazání běží v aplikačním scope a jeho
 * výsledek převezme i ViewModel vzniklý po zániku obrazovky; druhé mazání téhož roku během prvního nevznikne.
 * Hodnota `null` = běží. Volá se jen na hlavním vlákně.
 */
class BeziciMazani {
    private val behy = mutableMapOf<Int, MutableStateFlow<MazaniVysledek<SmazanyRok>?>>()

    fun najdi(rok: Int): MutableStateFlow<MazaniVysledek<SmazanyRok>?>? = behy[rok]

    /** `null`, když mazání téhož roku ještě běží. */
    fun zaregistruj(rok: Int): MutableStateFlow<MazaniVysledek<SmazanyRok>?>? {
        val stare = behy[rok]
        if (stare != null && stare.value == null) return null
        return MutableStateFlow<MazaniVysledek<SmazanyRok>?>(null).also { behy[rok] = it }
    }

    /** Odstraní skončené mazání (výsledek byl převzat). */
    fun odeber(rok: Int) {
        if (behy[rok]?.value != null) behy.remove(rok)
    }
}
