package cz.ok3nko.pokladna.core.db

import java.io.File
import java.nio.file.Files

internal actual fun testovaciPlatforma(): TestPlatforma = object : TestPlatforma {
    override val nazev = "JVM"
    override fun novyAdresar(): String = Files.createTempDirectory("core-test-").toFile().absolutePath
    override fun tovarna(adresar: String): DriverFactory = JvmDriverFactory(File(adresar))
    override fun existuje(cesta: String) = File(cesta).exists()
    override fun cti(cesta: String): ByteArray = File(cesta).readBytes()
    override fun zapis(cesta: String, data: ByteArray) = File(cesta).writeBytes(data)
    override fun vypis(adresar: String): Set<String> = File(adresar).list()!!.toSet()
    override fun smaz(adresar: String) {
        File(adresar).deleteRecursively()
    }
}
