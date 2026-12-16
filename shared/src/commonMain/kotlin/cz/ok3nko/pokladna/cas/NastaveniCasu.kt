package cz.ok3nko.pokladna.cas

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Který textový návod ukázat, když se systémové nastavení času nedá otevřít přímo. */
enum class NavodCasu { ANDROID, IOS }

/**
 * Otevření systémového nastavení data a času (docs/36 kap. 2.1). Rozhraní v Koinu registruje jen platformní modul
 * (Android drží `Context`); bez registrace UI ukáže jen textový návod.
 */
interface SpousteciNastaveni {
    /** `true` = platforma umí nastavení otevřít (Android); iOS jen textový návod, bez tlačítka. */
    val lzeOtevrit: Boolean

    val navod: NavodCasu

    /** `false` = nepodařilo se otevřít (UI ukáže návod). Nikdy nevyhazuje. */
    fun otevriNastaveniCasu(): Boolean
}

/** Co UI ukáže u času: tlačítko „Nastavit čas“ a/nebo textový návod (`null` = bez návodu). */
data class NastaveniCasuUi(val tlacitko: Boolean = false, val navod: NavodCasu? = null) {
    companion object {
        val Zadne = NastaveniCasuUi()
    }
}

/** Stav a akce „Nastavit čas“ společné pro Prodej a Stav EET; doménu nerozhoduje. */
class OvladaniNastaveniCasu(private val spoustec: SpousteciNastaveni?) {
    private val _ui = MutableStateFlow(vypocti(selhalo = false))
    val ui: StateFlow<NastaveniCasuUi> = _ui.asStateFlow()

    private fun vypocti(selhalo: Boolean): NastaveniCasuUi {
        val tlacitko = spoustec?.lzeOtevrit == true
        val navod = if (!tlacitko || selhalo) spoustec?.navod ?: NavodCasu.ANDROID else null
        return NastaveniCasuUi(tlacitko, navod)
    }

    /** Tlačítko „Nastavit čas“: při neúspěchu (nebo bez launcheru) se ukáže návod. */
    fun otevri() {
        val ok = spoustec?.otevriNastaveniCasu() == true
        _ui.value = vypocti(selhalo = !ok)
    }
}
