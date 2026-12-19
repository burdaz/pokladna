package cz.ok3nko.pokladna.core.db

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions

internal actual fun testovaciPlatforma(): TestPlatforma = object : TestPlatforma {
    override val nazev = "JVM"
    override val mereni = System.getenv("POKLADNA_MERENI") == "1"
    override fun novyAdresar(): String = Files.createTempDirectory("core-test-").toFile().absolutePath
    override fun tovarna(adresar: String): DriverFactory = JvmDriverFactory(File(adresar))
    override fun uloziste(adresar: String, upravy: (UpravySouboruDb) -> UpravySouboruDb) =
        ulozisteDbVAdresari(File(adresar), upravy = upravy(UpravySouboruFile(File(adresar), ::fsyncAdresareJvm)))
    override fun jeSoubor(cesta: String) = File(cesta).isFile
    override fun existuje(cesta: String) = File(cesta).exists()
    override fun cti(cesta: String): ByteArray = File(cesta).readBytes()
    override fun zapis(cesta: String, data: ByteArray) = File(cesta).writeBytes(data)
    override fun vypis(adresar: String): Set<String> = File(adresar).list()!!.toSet()
    override fun smaz(adresar: String) {
        File(adresar).walkTopDown().forEach {
            it.setReadable(true)
            it.setWritable(true)
            it.setExecutable(true)
        }
        File(adresar).deleteRecursively()
    }
    override fun mkdir(cesta: String) {
        check(File(cesta).mkdirs())
    }
    override fun symlink(cesta: String, cil: String) {
        Files.createSymbolicLink(File(cesta).toPath(), File(cil).toPath())
    }
    override fun chmod(cesta: String, prava: Int) {
        Files.setPosixFilePermissions(File(cesta).toPath(), PosixFilePermissions.fromString(rwx(prava)))
    }

    // xerial: cizí klíče jsou na novém spojení bez vlastností vypnuté
    override fun porusCiziKlic(cestaDb: String): Boolean {
        java.sql.DriverManager.getConnection("jdbc:sqlite:$cestaDb").use { c ->
            c.createStatement().use {
                it.execute(
                    "INSERT INTO polozka (trzba_id, poradi, nazev, mnozstvi_tisicin, cena_jednotkova, cena_celkem) " +
                        "VALUES (9999, 1, 'Sirotek', 1000, 1, 1)",
                )
                // jako VACUUM INTO: výstup není ve WAL (jen pro čtení otevřitelný bez -wal a -shm)
                it.execute("PRAGMA journal_mode = DELETE")
            }
        }
        return true
    }

    override fun naNeWal(cestaDb: String) {
        java.sql.DriverManager.getConnection("jdbc:sqlite:$cestaDb").use { c ->
            c.createStatement().use { it.execute("PRAGMA journal_mode = DELETE") }
        }
    }

    override fun porusCheck(cestaDb: String): Boolean {
        java.sql.DriverManager.getConnection("jdbc:sqlite:$cestaDb").use { c ->
            c.createStatement().use {
                it.execute("PRAGMA ignore_check_constraints = ON")
                it.execute("UPDATE prodejce SET iban = 'CZ' || '1234567890123456789012345'")
                it.execute("PRAGMA ignore_check_constraints = OFF")
                it.execute("PRAGMA journal_mode = DELETE")
            }
        }
        return true
    }
}

/** Oktalová práva (např. 0x1C0 = 0700) jako `rwx------`. */
internal fun rwx(prava: Int): String =
    (8 downTo 0).joinToString("") { i -> if (prava and (1 shl i) != 0) "rwx"[(8 - i) % 3].toString() else "-" }
