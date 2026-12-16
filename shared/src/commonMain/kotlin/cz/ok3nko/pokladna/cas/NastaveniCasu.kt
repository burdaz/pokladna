package cz.ok3nko.pokladna.cas

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Který textový návod ukázat, když se systémové nastavení času nedá otevřít přímo. */
enum class NavodCasu { ANDROID, IOS }

/**
 * Otevření systémového nastavení data a času (docs/36 kap. 2.1). Rozhraní v Koinu registruje jen platformní modul;
 * bez registrace UI nepředstírá žádnou cestu (jen texty pruhů). Implementace nedrží `Context`: platformní kontext
 * (na Androidu Activity) předává Composable při každém volání ([platformniKontext]).
 */
interface SpousteciNastaveni {
    /** `true` = platforma umí nastavení otevřít (Android); iOS jen textový návod, bez tlačítka. */
    val lzeOtevrit: Boolean

    val navod: NavodCasu

    /** `false` = nepodařilo se otevřít (UI ukáže návod). Chyby systému neprosakují ven (vrací `false`). */
    fun otevriNastaveniCasu(kontext: Any?): Boolean
}

/** Co UI ukáže u času: tlačítko „Nastavit čas“ a/nebo textový návod (`null` = bez návodu). */
data class NastaveniCasuUi(val tlacitko: Boolean = false, val navod: NavodCasu? = null) {
    companion object {
        val Zadne = NastaveniCasuUi()
    }
}

/** Stav a akce „Nastavit čas“ společné pro Prodej a Stav EET; doménu nerozhoduje a nedrží kontext. */
class OvladaniNastaveniCasu(private val spoustec: SpousteciNastaveni?) {
    private val _ui = MutableStateFlow(vypocti(selhalo = false))
    val ui: StateFlow<NastaveniCasuUi> = _ui.asStateFlow()

    private fun vypocti(selhalo: Boolean): NastaveniCasuUi {
        val tlacitko = spoustec?.lzeOtevrit == true
        // bez spouštěče žádný návod (nesmí se ukázat cesta cizí platformy)
        val navod = if (!tlacitko || selhalo) spoustec?.navod else null
        return NastaveniCasuUi(tlacitko, navod)
    }

    /** Tlačítko „Nastavit čas“: při neúspěchu se ukáže návod. [kontext] se jen předá, nikam se neukládá. */
    fun otevri(kontext: Any?) {
        val ok = spoustec?.otevriNastaveniCasu(kontext) == true
        _ui.value = vypocti(selhalo = !ok)
    }
}
