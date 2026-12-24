package cz.ok3nko.pokladna.ui.navigation

import kotlinx.serialization.Serializable
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.descriptors.SerialKind
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.serializer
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

    /** Enumy v argumentu i uvnitř kolekce; `Typ?` má v názvu otazník, a do [TYPY_TRAS] proto nepatří (jiný `KType`). */
    private fun SerialDescriptor.enumy(): List<String> =
        elementDescriptors.flatMap { if (it.kind == SerialKind.ENUM) listOf(it.serialName) else it.enumy() }

    /** Trasa → názvy typů enumů v jejích argumentech. */
    private val trasySEnumem: Map<String, List<String>> =
        Regex("""(?m)^(?:\w+ )*(?:class|object) (\w+)""").findAll(trasy)
            .map { it.groupValues[1] }
            .associateWith { serializer(Class.forName("cz.ok3nko.pokladna.ui.navigation.$it")).descriptor.enumy() }
            .filterValues { it.isNotEmpty() }

    @Test
    fun kazdyEnumVTraseMaTyp() {
        assertEquals(setOf("Onboarding", "Dokument", "Historie"), trasySEnumem.keys)
        val typy = TYPY_TRAS.keys.map { (it.classifier as KClass<*>).java }
        assertEquals(trasySEnumem.values.flatten().toSet(), typy.map { it.name }.toSet())
        typy.forEach { assertTrue(it.isAnnotationPresent(Serializable::class.java), "$it bez @Serializable") }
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
