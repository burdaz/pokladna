package cz.ok3nko.pokladna.printing

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap

/**
 * Profil tiskárny v souboru mimo DB (docs/47 kap. 7.3), v `noBackupFilesDir`. Soubor sdílí pokladna se zkušebním
 * režimem: změny jdou pod zámkem v procesu i mezi procesy, čtení je díky atomickému přejmenování bez zámku.
 *
 * @param proces jméno procesu, odliší rozepsaný soubor
 */
internal class UlozisteTiskarnySoubor(
    private val adresar: File,
    proces: String,
    private val cekaniNaZamekMs: Long = CEKANI_NA_ZAMEK_MS,
    logger: Logger? = null,
) : UlozisteTiskarny {
    private val log = logger?.withTag(Tagy.TISK)
    private val soubor = File(adresar, SOUBOR)
    private val tmp = File(adresar, "$SOUBOR.${proces.replace(NEVHODNE, "_")}.tmp")
    private val zamekSouboru = File(adresar, ZAMEK)

    /** Jeden na soubor, ne na instanci; není reentrantní. */
    private val zamek = zamky.getOrPut(soubor.absolutePath) { Mutex() }

    override suspend fun nacti(): ProfilTiskarny? = withContext(Dispatchers.IO) { cti() }

    override suspend fun uloz(p: ProfilTiskarny): Boolean = withContext(Dispatchers.IO) {
        podZamkem { drzim -> drzim && zapis(p) }
    }

    override suspend fun uprav(zmena: (ProfilTiskarny) -> ProfilTiskarny?): Boolean = withContext(Dispatchers.IO) {
        podZamkem { drzim ->
            if (!drzim) {
                false
            } else {
                val novy = cti()?.let(zmena)
                novy == null || zapis(novy)
            }
        }
    }

    /** Smaže i bez zámku mezi procesy: zapomenutí nesmí tiše selhat jen proto, že zámek někdo drží. */
    override suspend fun zapomen() {
        withContext(Dispatchers.IO) {
            podZamkem {
                if (!soubor.delete() && soubor.exists()) log?.w { "Tisk: profil se nesmazal" }
            }
        }
    }

    /** [blok] dostane `false`, když zámek mezi procesy nešel do limitu získat. */
    private suspend fun <T> podZamkem(blok: (drzim: Boolean) -> T): T = zamek.withLock {
        val kanal = otevriZamek()
        try {
            blok(kanal != null && zamkni(kanal))
        } finally {
            // zavření kanálu zámek uvolní
            zavri(kanal)
        }
    }

    private fun otevriZamek(): FileChannel? = try {
        adresar.mkdirs()
        FileChannel.open(zamekSouboru.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
    } catch (e: IOException) {
        log?.w { "Tisk: zámek profilu ${e::class.simpleName}" }
        null
    }

    private suspend fun zamkni(kanal: FileChannel): Boolean {
        var zbyva = cekaniNaZamekMs
        while (true) {
            val zamceno = try {
                kanal.tryLock() != null
            } catch (@Suppress("SwallowedException") e: OverlappingFileLockException) {
                false
            } catch (e: IOException) {
                log?.w { "Tisk: zámek profilu ${e::class.simpleName}" }
                return false
            }
            if (zamceno || zbyva <= 0) return zamceno
            delay(KROK_MS)
            zbyva -= KROK_MS
        }
    }

    private fun zavri(kanal: FileChannel?) {
        try {
            kanal?.close()
        } catch (e: IOException) {
            log?.w { "Tisk: zámek profilu ${e::class.simpleName}" }
        }
    }

    /** Nikdy nehází: chybějící, příliš velký, poškozený nebo nečitelný soubor = `null`. */
    private fun cti(): ProfilTiskarny? = try {
        // větší než limit odmítne dekodování
        if (soubor.exists()) FormatProfilu.dekoduj(zacatekSouboru()) else null
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        log?.w { "Tisk: profil se nenačetl (${e::class.simpleName})" }
        null
    }

    /** Nejvýš `MAX_BAJTU + 1` bajtů souboru. */
    private fun zacatekSouboru(): ByteArray = FileInputStream(soubor).use { vstup ->
        val buf = ByteArray(FormatProfilu.MAX_BAJTU + 1)
        var n = 0
        while (n < buf.size) {
            val precteno = vstup.read(buf, n, buf.size - n)
            if (precteno < 0) break
            n += precteno
        }
        buf.copyOf(n)
    }

    private fun zapis(p: ProfilTiskarny): Boolean {
        if (!FormatProfilu.jePlatny(p)) return false
        return try {
            // plné jméno bez importu jako v `SouborTrezoru`: kontrola-sql povoluje jen přesný tvar volání
            java.io.FileOutputStream(tmp).use { vystup ->
                vystup.write(FormatProfilu.zakoduj(p))
                vystup.fd.sync()
            }
            tmp.renameTo(soubor)
        } catch (e: IOException) {
            log?.w { "Tisk: profil se nezapsal (${e::class.simpleName})" }
            false
        }
    }

    private companion object {
        const val SOUBOR = "tiskarna.cfg"
        const val ZAMEK = "tiskarna.lock"
        const val CEKANI_NA_ZAMEK_MS = 2_000L
        const val KROK_MS = 50L
        val NEVHODNE = Regex("[^A-Za-z0-9._-]")
        val zamky = ConcurrentHashMap<String, Mutex>()
    }
}
