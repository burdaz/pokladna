package cz.ok3nko.pokladna.core.db

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.AccessDeniedException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.attribute.BasicFileAttributes

/**
 * [SouboryDb] nad `java.nio.file` (jen čtení), společné pro JVM a Android (`src/jvmCommon`).
 * Atributy přes lstat (`NOFOLLOW_LINKS`): symbolický odkaz místo souboru DB = [ChybaSouboruException],
 * nikdy „neexistuje“. Chyba přístupu je výjimka, ne „neexistuje“ / 0 B.
 */
internal class SouboryDbFile(private val adresar: File) : SouboryDb {
    override fun velikost(nazev: String): Long? = souborovaOperace { lstat(cesta(nazev))?.size() }

    override fun ctiZacatek(nazev: String, n: Int): ByteArray = souborovaOperace {
        Files.newInputStream(cesta(nazev), LinkOption.NOFOLLOW_LINKS).use { ctiNejvys(it, n) }
    }

    private fun cesta(nazev: String): Path = File(adresar, nazev).toPath()
}

/** Nejvýš [n] bajtů ze začátku proudu (`readNBytes` je na Androidu až od API 33). */
internal fun ctiNejvys(vstup: InputStream, n: Int): ByteArray {
    val b = ByteArray(n)
    var precteno = 0
    while (precteno < n) {
        val r = vstup.read(b, precteno, n - precteno)
        if (r < 0) break
        precteno += r
    }
    return b.copyOf(precteno)
}

/** Atributy bez následování odkazu; `null` = neexistuje (ENOENT); odkaz = výjimka. */
internal fun lstat(p: Path): BasicFileAttributes? {
    val a = try {
        Files.readAttributes(p, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
    } catch (@Suppress("SwallowedException") _: NoSuchFileException) {
        // neexistuje = null (viz KDoc)
        return null
    }
    if (a.isSymbolicLink) throw ChybaSouboruException.symlink()
    return a
}

/**
 * Převede chyby `java.nio` na [ChybaSouboruException] (bez `cause`: zpráva `NoSuchFileException`
 * a spol. obsahuje cestu – B7, docs/22 kap. 1 nález 2). Kódy jsou errno (doména `POSIX`).
 */
internal inline fun <T> souborovaOperace(blok: () -> T): T = try {
    blok()
} catch (e: ChybaSouboruException) {
    throw e
} catch (@Suppress("SwallowedException") _: AccessDeniedException) {
    // bez cause: zpráva NIO výjimky obsahuje cestu (B7, viz KDoc); typ → errno
    throw ChybaSouboruException(ChybaSouboruException.EACCES, ChybaSouboruException.POSIX, pristup = true)
} catch (@Suppress("SwallowedException") _: FileAlreadyExistsException) {
    throw ChybaSouboruException(ChybaSouboruException.EEXIST, ChybaSouboruException.POSIX, pristup = false)
} catch (@Suppress("SwallowedException") _: NoSuchFileException) {
    throw ChybaSouboruException(ChybaSouboruException.ENOENT, ChybaSouboruException.POSIX, pristup = false)
} catch (@Suppress("SwallowedException") _: IOException) {
    throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, pristup = false)
}
