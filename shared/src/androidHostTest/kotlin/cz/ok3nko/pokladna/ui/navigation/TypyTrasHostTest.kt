package cz.ok3nko.pokladna.ui.navigation

import kotlinx.serialization.Serializable
import java.io.File
import kotlin.reflect.KClass
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Enum v trase bez [TYPY_TRAS] nebo bez `@Serializable` projde na Androidu, ale na iOS shodí aplikaci při startu.
 * iOS testy v CI běžně neběží, proto se to hlídá i na hostiteli.
 */
class TypyTrasHostTest {
    private val slozka = File("src/commonMain/kotlin/cz/ok3nko/pokladna/ui/navigation")

    private val trasy = File(slozka, "Trasy.kt").readText()

    /** Trasa → typy enumů v jejích argumentech. */
    private val trasySEnumem: Map<String, List<Class<*>>> =
        Regex("""(?m)^data (?:class|object) (\w+)""").findAll(trasy)
            .map { it.groupValues[1] }
            .associateWith { nazev ->
                Class.forName("cz.ok3nko.pokladna.ui.navigation.$nazev").declaredFields.map { it.type }
                    .filter { it.isEnum }
            }
            .filterValues { it.isNotEmpty() }

    @Test
    fun kazdyEnumVTraseMaTyp() {
        assertEquals(setOf("Onboarding", "Dokument", "Historie"), trasySEnumem.keys)
        val enumy = trasySEnumem.values.flatten().toSet()
        assertEquals(enumy, TYPY_TRAS.keys.map { (it.classifier as KClass<*>).java }.toSet())
        enumy.forEach { assertTrue(it.isAnnotationPresent(Serializable::class.java), "$it bez @Serializable") }
    }

    @Test
    fun trasySEnumemDostavajiTypy() {
        val graf = File(slozka, "PokladnaNavHost.kt").readText()
        assertTrue("composable<T>(typeMap = TYPY_TRAS," in trasy, "trasa<…> předává TYPY_TRAS")
        trasySEnumem.keys.forEach {
            assertTrue("trasa<$it>(" in graf || "composable<$it>(typeMap = TYPY_TRAS)" in graf, "$it bez TYPY_TRAS")
        }
    }
}
