package cz.ok3nko.eet.crypto

import androidx.test.platform.app.InstrumentationRegistry
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.fail

/**
 * Reálné PG `.p12` přes [P12Import] a uložení do AndroidKeyStore přes [AndroidKlice] (docs/31 kap. 8.2):
 * na Androidu 12 vrací PKCS12 jiný typ klíče než JVM a vygenerované klíče kontraktu to nezachytí.
 * `.p12` a heslo předá Gradle v argumentech instrumentace (eet/build.gradle.kts); bez docs/zdroje se třída vynechá.
 */
internal class ImportTestovacimP12AndroidTest {

    private val argumenty = InstrumentationRegistry.getArguments()

    private fun argument(klic: String): ByteArray = Base64.decode(
        argumenty.getString(klic) ?: fail("Chybí argument instrumentace $klic – spouštět přes Gradle s docs/zdroje"),
    )

    @Test
    fun importAUlozeniDoAndroidKeyStore() {
        val heslo = argument("eetP12Heslo").decodeToString().trim()
        // typ klíče od PKCS12 poskytovatele (do logcatu, pro diagnostiku na dalších verzích Androidu)
        val nacteny = P12Import.nacti(argument("eetP12_CZ683555118"), heslo.toCharArray())
        (nacteny as? VysledekNacteni.Ok)?.p12?.use { p12 ->
            val k = (p12.klic as? JcaKlic)?.privatni
            println("PKCS12 klíč: ${k?.javaClass?.name} ${k?.javaClass?.interfaces?.map { it.name }}")
        }
        ImportTestovacimP12.overVsechny(heslo) { eic -> argument("eetP12_$eic") }
    }
}
