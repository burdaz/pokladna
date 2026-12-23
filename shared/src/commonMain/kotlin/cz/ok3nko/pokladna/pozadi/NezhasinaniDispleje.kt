package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Volba „Nezhasínat displej, dokud čekají tržby“ (docs/52 kap. 4.6a, Q22 A). Je to jen **uložená volba**; kdy se
 * displej skutečně nezhasíná, rozhoduje `DrzakDispleje` (jen iOS). UI (přepínač v Nastavení s varováním „Telefon se
 * mezitím sám nezamkne. Nenechávejte ho bez dozoru.“) zobrazí přepínač jen při [dostupne].
 */
internal interface NezhasinaniDispleje {
    /** `false` = platforma volbu nemá (Android): přepínač se neukazuje. */
    val dostupne: Boolean

    /** Uložená volba; výchozí `false`. Před otevřením DB `false`. */
    val zapnuto: StateFlow<Boolean>

    /** Uloží volbu; `true` = uloženo (a [zapnuto] se změnilo), `false` = nepovedlo se (DB nedostupná, zkouška). */
    suspend fun nastav(zapnuto: Boolean): Boolean
}

/** Android a zkouška: volba neexistuje. */
internal object NezhasinaniNedostupne : NezhasinaniDispleje {
    override val dostupne: Boolean = false
    override val zapnuto: StateFlow<Boolean> = MutableStateFlow(false)

    override suspend fun nastav(zapnuto: Boolean): Boolean = false
}
