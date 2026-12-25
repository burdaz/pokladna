package cz.ok3nko.pokladna.ui.navigation

import androidx.navigation.NavType
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.oaplikaci.DruhDokumentu
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import kotlin.enums.enumEntries
import kotlin.reflect.typeOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/** Převod enumu v trase na text a zpět; uložení do `SavedState` testuje `GrafTrasIosTest` a test na zařízení. */
class NavTypEnumuTest {
    private inline fun <reified E : Enum<E>> over(vychozi: E) {
        @Suppress("UNCHECKED_CAST")
        val typ = TYPY_TRAS.getValue(typeOf<E>()) as NavType<E>
        assertFalse(typ.isNullableAllowed)
        for (hodnota in enumEntries<E>()) {
            // v trase je název konstanty, stejně jako dosud na Androidu
            assertEquals(hodnota.name, typ.serializeAsValue(hodnota))
            assertEquals(hodnota, typ.parseValue(hodnota.name))
        }
        for (neznama in listOf("", "NEEXISTUJE", "0", "null")) assertEquals(vychozi, typ.parseValue(neznama))
    }

    @Test
    fun krokOnboardingu() = over(vychozi = KrokOnboardingu.ODPOVEDNOST)

    @Test
    fun chipHistorie() = over(vychozi = ChipHistorie.VSE)

    @Test
    fun druhDokumentu() = over(vychozi = DruhDokumentu.ZASADY)
}
