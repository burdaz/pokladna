@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.crypto.toByteArray
import cz.ok3nko.eet.vzory.FsVzory
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile
import platform.posix.getenv
import kotlin.test.Test
import kotlin.test.fail

/**
 * S2/S3 na iOS simulátoru: import testovacích `.p12` přes SecPKCS12Import ([P12Loader]) a bajtová shoda podpisu se
 * vzory FS.
 *
 * Adresář s `.p12` předává Gradle v proměnné [PodpisTestovacimP12.P12_DIR_ENV] (jen když existuje);
 * bez adresáře Gradle test vynechá (viz eet/build.gradle.kts). Chybějící soubor = selhání.
 * Soubor `*TestovacimP12*` se nepřekládá pro `iosArm64` (binárka kontraktu na iPhonu, docs/54 kap. 3.1).
 */
class SignatureTestovacimP12IosTest {

    @Test
    fun podpisTestovacimP12JeShodnySeVzorem() {
        val dir = PodpisTestovacimP12.adresar(getenv(PodpisTestovacimP12.P12_DIR_ENV)?.toKString())
        val password = readFile("$dir/${PodpisTestovacimP12.PASSWORD_FILE}").decodeToString().trim()
        PodpisTestovacimP12.overVsechnyVzory { v ->
            P12Loader.load(readFile("$dir/${PodpisTestovacimP12.p12FileName(v.eic)}"), password)
        }
        println("OVĚŘENO: SecPKCS12Import + SecKeyCreateSignature, ${FsVzory.ALL.size} vzory FS bajtově shodné")
    }

    /** Soubor hostitele (simulátor vidí absolutní cesty Macu). Chybějící soubor = selhání, ne přeskočení. */
    private fun readFile(path: String): ByteArray =
        NSData.dataWithContentsOfFile(path)?.toByteArray() ?: fail("Chybí nebo nejde přečíst soubor $path")
}
