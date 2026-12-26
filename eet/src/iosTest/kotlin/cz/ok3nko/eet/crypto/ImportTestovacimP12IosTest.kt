@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.PodpisTestovacimP12
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import platform.Foundation.NSData
import platform.Foundation.dataWithContentsOfFile
import platform.posix.getenv
import kotlin.test.Test
import kotlin.test.fail

/**
 * [P12Import] (`SecPKCS12Import`, `kSecImportItemCertChain`) nad třemi testovacími `.p12` playgroundu
 * + uložení klíče do Keychainu simulátoru a podpis vzoru FS (docs/31 kap. 8.2). Cestu předá Gradle
 * (`SIMCTL_CHILD_EET_P12_DIR`); bez adresáře test vynechá filtrem `*TestovacimP12*`.
 * Soubor se nepřekládá pro `iosArm64` (binárka kontraktu na iPhonu, docs/54 kap. 3.1).
 */
class ImportTestovacimP12IosTest {

    @Test
    fun importTestovacimP12() {
        val dir = PodpisTestovacimP12.adresar(getenv(PodpisTestovacimP12.P12_DIR_ENV)?.toKString())
        val heslo = soubor("$dir/${PodpisTestovacimP12.PASSWORD_FILE}").decodeToString().trim()
        ImportTestovacimP12.overVsechny(heslo) { eic -> soubor("$dir/${PodpisTestovacimP12.p12FileName(eic)}") }
        println("OVĚŘENO: SecPKCS12Import + kSecImportItemCertChain (SubCA i root) + Keychain, 3 testovací .p12")
    }

    private fun soubor(cesta: String): ByteArray =
        NSData.dataWithContentsOfFile(cesta)?.toByteArray() ?: fail("Chybí nebo nejde přečíst soubor")
}
