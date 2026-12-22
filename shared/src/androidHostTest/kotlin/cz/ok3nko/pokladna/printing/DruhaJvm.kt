package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.runBlocking
import java.io.BufferedReader
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import java.util.concurrent.TimeUnit
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Skutečný druhý proces: zámky souborů se uvnitř jedné JVM chovají jinak než mezi procesy. Dítě skončí se
 * zavřením vstupu, takže po pádu testu nic nezůstane.
 */
internal class DruhaJvm private constructor(private val proces: Process) : AutoCloseable {
    private val vystup: BufferedReader = proces.inputStream.bufferedReader()

    fun radek(): String? = vystup.readLine()

    /** Násilný konec jako u zabitého procesu aplikace: zámek musí uvolnit systém. */
    fun zabij() {
        proces.destroyForcibly()
        assertTrue(proces.waitFor(CEKANI_S, TimeUnit.SECONDS), "druhá JVM neskončila")
    }

    override fun close() = zabij()

    companion object {
        private const val CEKANI_S = 20L
        const val DRZI = "DRZI"
        const val VOLNO = "VOLNO"
        const val OBSAZENO = "OBSAZENO"
        const val HOTOVO = "HOTOVO"

        private fun spust(vararg argumenty: String): DruhaJvm {
            val java = File(System.getProperty("java.home"), "bin/java").path
            val prikaz = listOf(java, "-cp", System.getProperty("java.class.path"), HlavniDruheJvm::class.java.name)
            val proces = ProcessBuilder(prikaz + argumenty).redirectError(ProcessBuilder.Redirect.INHERIT).start()
            return DruhaJvm(proces)
        }

        /** Vrátí se, až když druhý proces zámek opravdu drží. */
        fun drziciZamek(soubor: File): DruhaJvm {
            val jvm = spust("drz", soubor.path)
            val radek = jvm.radek()
            if (radek != DRZI) jvm.zabij()
            assertEquals(DRZI, radek)
            return jvm
        }

        /** Jak zámek vidí jiný proces: [VOLNO] nebo [OBSAZENO]. */
        fun stavZamku(soubor: File): String? = spust("zkus", soubor.path).use { it.radek() }

        /** Druhý proces [pocet]krát zvýší `dotiskNavicMs` přes skutečné úložiště. */
        fun upravujici(adresar: File, pocet: Int): DruhaJvm = spust("uprav", adresar.path, pocet.toString())
    }
}

internal object HlavniDruheJvm {
    private const val CEKANI_NA_ZAMEK_MS = 30_000L

    @JvmStatic
    fun main(args: Array<String>) {
        when (args[0]) {
            "drz" -> kanal(args[1]).use {
                checkNotNull(it.tryLock())
                println(DruhaJvm.DRZI)
                System.`in`.read()
            }

            "zkus" -> kanal(args[1]).use {
                println(if (it.tryLock() != null) DruhaJvm.VOLNO else DruhaJvm.OBSAZENO)
            }

            "uprav" -> runBlocking {
                val u = UlozisteTiskarnySoubor(File(args[1]), "zkouska", CEKANI_NA_ZAMEK_MS)
                println(DruhaJvm.DRZI)
                repeat(args[2].toInt()) {
                    check(u.uprav { p -> p.copy(dotiskNavicMs = p.dotiskNavicMs + 1) })
                }
                println(DruhaJvm.HOTOVO)
            }
        }
    }

    private fun kanal(cesta: String) =
        FileChannel.open(File(cesta).toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
}
