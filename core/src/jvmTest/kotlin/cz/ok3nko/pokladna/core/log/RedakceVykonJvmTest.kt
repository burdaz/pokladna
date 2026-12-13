package cz.ok3nko.pokladna.core.log

import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** ReDoS na JVM: každé pravidlo s nepřátelským vstupem maximální délky pod 200 ms (po zahřátí JIT). */
class RedakceVykonJvmTest {
    @Test
    fun kazdePravidloPod200ms() {
        val vstupy = nepratelskeVstupy()
        repeat(3) { vstupy.values.forEach { nejdelsiRedakce(it.take(2_000)) } } // zahřátí
        val pomale = vstupy.mapValues { (_, v) -> nejdelsiRedakce(v) }.filterValues { it >= 200.milliseconds }
        assertTrue(pomale.isEmpty(), "pomalé: $pomale")
    }
}
