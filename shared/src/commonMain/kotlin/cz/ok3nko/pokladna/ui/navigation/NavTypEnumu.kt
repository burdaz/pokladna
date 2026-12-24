package cz.ok3nko.pokladna.ui.navigation

import androidx.navigation.NavType
import androidx.savedstate.SavedState
import androidx.savedstate.read
import androidx.savedstate.write
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.oaplikaci.DruhDokumentu
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import kotlin.enums.EnumEntries
import kotlin.enums.enumEntries
import kotlin.reflect.KType
import kotlin.reflect.typeOf

/**
 * Enum v argumentu trasy, uložený názvem konstanty. Navigation ho umí odvodit jen na Androidu (reflexí), na iOS
 * bez něj aplikace spadne při sestavení grafu.
 *
 * Neznámá nebo chybějící hodnota (např. konstanta odstraněná v novější verzi) dá [vychozi], nikdy výjimku:
 * obnova zásobníku běží při startu a pád by se opakoval.
 */
internal class NavTypEnumu<E : Enum<E>>(private val hodnoty: EnumEntries<E>, private val vychozi: E) :
    NavType<E>(isNullableAllowed = false) {

    override val name: String = "enum"

    override fun put(bundle: SavedState, key: String, value: E) = bundle.write { putString(key, value.name) }

    override fun get(bundle: SavedState, key: String): E =
        zNazvu(bundle.read { getStringOrNull(key) } ?: nazevZeStarsiVerze(bundle, key))

    override fun parseValue(value: String): E = zNazvu(value)

    override fun serializeAsValue(value: E): String = value.name

    private fun zNazvu(nazev: String?): E = hodnoty.firstOrNull { it.name == nazev } ?: vychozi
}

/** Název konstanty uložené verzí do 0.3.0 (Android, enum jako `Serializable`); obnova po aktualizaci aplikace. */
internal expect fun nazevZeStarsiVerze(stav: SavedState, klic: String): String?

private inline fun <reified E : Enum<E>> enumTrasy(vychozi: E): Pair<KType, NavType<*>> =
    typeOf<E>() to NavTypEnumu(enumEntries<E>(), vychozi)

/**
 * Typy argumentů, které Navigation na iOS neodvodí: každý enum v `Trasy.kt` musí být tady a mít `@Serializable`
 * (hlídá `TypyTrasHostTest` a `GrafTrasIosTest`). Výchozí hodnoty nic neodesílají ani nemění:
 * první krok onboardingu, Historie bez filtru, zásady soukromí.
 */
internal val TYPY_TRAS: Map<KType, NavType<*>> = mapOf(
    enumTrasy(vychozi = KrokOnboardingu.ODPOVEDNOST),
    enumTrasy(vychozi = ChipHistorie.VSE),
    enumTrasy(vychozi = DruhDokumentu.ZASADY),
)
