package cz.ok3nko.pokladna.core.db

import java.io.File
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.nio.file.attribute.BasicFileAttributes

/**
 * [UpravySouboruDb] nad `java.nio.file` pro JVM a Android (`src/jvmCommon`). Jediný produkční soubor
 * JVM/Android, kde smí být mazání ([smaz]) a přepis ([nahradPriznak]) – kontrola SQL Z12.
 *
 * @param fsyncAdresare platformní fsync adresáře (Android `Os.fsync`, JVM `FileChannel.force`)
 */
internal class UpravySouboruFile(private val adresar: File, private val fsyncAdresare: (File) -> Unit) :
    UpravySouboruDb {
    private fun cesta(n: NazevSouboru): Path = File(adresar, n.nazev).toPath()

    override fun stavAdresare(): StavAdresare = try {
        val a = lstat(adresar.toPath())
        when {
            a == null -> StavAdresare.Neexistuje
            !a.isDirectory -> StavAdresare.Necitelny(ENOTDIR, ChybaSouboruException.POSIX, pristup = false)
            else -> souborovaOperace { Files.newDirectoryStream(adresar.toPath()).close() }.let { StavAdresare.Citelny }
        }
    } catch (e: ChybaSouboruException) {
        StavAdresare.Necitelny(e.kod, e.domena, e.pristup)
    }

    override fun zalozAdresar() = souborovaOperace {
        Files.createDirectories(adresar.toPath())
        Unit
    }

    override fun vypis(): List<String> = souborovaOperace {
        Files.newDirectoryStream(adresar.toPath()).use { d -> d.map { it.fileName.toString() } }
    }

    override fun existuje(n: NazevSouboru): Boolean = souborovaOperace { lstat(cesta(n)) != null }

    override fun ctiSmazatelny(n: NazevSouboru.Smazatelny.Cteny): ByteArray? = souborovaOperace {
        // lstat před open: FIFO/zařízení by `open` zablokoval; neregulární soubor = typovaná chyba.
        // Zbývá okno mezi lstat a open (JVM/Android): záměna za FIFO by blokovala čtení; vyžaduje zápis do sandboxu
        // aplikace (akceptováno review). iOS to řeší `O_NONBLOCK` + `fstat`.
        val a = lstat(cesta(n)) ?: return null
        if (!a.isRegularFile) throw ChybaSouboruException.neniSoubor()
        Files.newInputStream(cesta(n), LinkOption.NOFOLLOW_LINKS).use { ctiNejvys(it, UpravySouboruDb.MAX_CTENI) }
    }

    override fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray) = souborovaOperace {
        FileChannel.open(
            cesta(n),
            StandardOpenOption.CREATE_NEW,
            StandardOpenOption.WRITE,
            LinkOption.NOFOLLOW_LINKS,
        ).use { k ->
            val b = ByteBuffer.wrap(obsah)
            while (b.hasRemaining()) k.write(b)
            k.force(true)
        }
    }

    override fun <T> zapisProudove(n: NazevSouboru.Smazatelny.ObnovaTmp, blok: (ProudovyZapis) -> T): T =
        souborovaOperace {
            FileChannel.open(
                cesta(n),
                StandardOpenOption.CREATE_NEW,
                StandardOpenOption.WRITE,
                LinkOption.NOFOLLOW_LINKS,
            ).use { k ->
                val v = blok { b, od, delka ->
                    val buf = ByteBuffer.wrap(b, od, delka)
                    while (buf.hasRemaining()) k.write(buf)
                }
                k.force(true)
                v
            }
        }

    // rename(2): atomická náhrada cíle; jen přechod ZJISTENO → ODKLADANI (Odkladani.zapisAtomicky)
    override fun nahradPriznak(tmp: NazevSouboru.Smazatelny.PriznakTmp, cil: NazevSouboru.Smazatelny.Priznak) =
        souborovaOperace {
            Files.move(cesta(tmp), cesta(cil), StandardCopyOption.ATOMIC_MOVE)
            Unit
        }

    override fun smaz(n: NazevSouboru.Smazatelny) = souborovaOperace {
        Files.deleteIfExists(cesta(n))
        Unit
    }

    override fun presun(z: NazevSouboru, na: NazevSouboru): Boolean = souborovaOperace {
        if (lstat(cesta(z)) == null) return false
        if (lstat(cesta(na)) != null) {
            throw ChybaSouboruException(ChybaSouboruException.EEXIST, ChybaSouboruException.POSIX, false)
        }
        Files.move(cesta(z), cesta(na)) // bez REPLACE_EXISTING i ATOMIC_MOVE: existující cíl = výjimka
        true
    }

    override fun fsyncSouboru(n: NazevSouboru) = souborovaOperace {
        FileChannel.open(cesta(n), StandardOpenOption.READ, LinkOption.NOFOLLOW_LINKS).use { it.force(true) }
    }

    override fun fsyncAdresare() = souborovaOperace { fsyncAdresare(adresar) }

    // File.usableSpace (statvfs): Android zakazuje Files.getFileStore (SecurityException); 0 = chyba → málo místa
    override fun volneMisto(): Long = adresar.usableSpace

    override fun ochranSnimek(n: NazevSouboru.Smazatelny.CilVacuum) =
        Unit // Android: úložiště aplikace, bez tříd ochrany

    override fun cestaProSqlite(n: NazevSouboru.Smazatelny.CilVacuum): String = File(adresar, n.nazev).absolutePath

    override fun velikostRegularniho(n: NazevSouboru): Long? = souborovaOperace {
        val a = try {
            Files.readAttributes(cesta(n), BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
        } catch (@Suppress("SwallowedException") _: NoSuchFileException) {
            // neexistuje = null
            return null
        }
        if (a.isRegularFile) a.size() else UpravySouboruDb.NENI_REGULARNI
    }

    private companion object {
        const val ENOTDIR = 20
    }
}
