package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.PodpisTestovacimP12
import java.io.File
import kotlin.test.Test
import kotlin.test.fail

/**
 * [P12Import] nad třemi testovacími `.p12` playgroundu (docs/31 kap. 8.2). Cestu předá Gradle v `EET_P12_DIR`;
 * bez adresáře (CI) test vynechá filtrem `*TestovacimP12*` (eet/build.gradle.kts).
 */
class P12ImportJvmTest {

    @Test
    fun importTestovacimP12() {
        val dir = File(PodpisTestovacimP12.adresar(System.getenv(PodpisTestovacimP12.P12_DIR_ENV)))
        val heslo = soubor(File(dir, PodpisTestovacimP12.PASSWORD_FILE)).decodeToString().trim()
        ImportTestovacimP12.overVsechny(heslo) { eic -> soubor(File(dir, PodpisTestovacimP12.p12FileName(eic))) }
        println("OVĚŘENO: P12Import (JDK PKCS12) + N-4 + KlicoveUloziste (JVM), 3 testovací .p12 playgroundu")
    }

    /** Chybějící soubor = selhání, ne přeskočení. */
    private fun soubor(f: File): ByteArray {
        if (!f.isFile) fail("Chybí soubor ${f.name}")
        return f.readBytes()
    }
}
