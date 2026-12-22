package cz.ok3nko.pokladna.printing

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.channels.FileChannel
import java.nio.channels.OverlappingFileLockException
import java.nio.file.StandardOpenOption
import java.util.concurrent.ConcurrentHashMap

/** Zámek tisku mezi procesy (docs/47 D13): `FileLock` na `tisk.lock` po dobu bloku. */
internal class ZamekTiskuSoubor(private val adresar: File) : ZamekTisku {
    private val soubor = File(adresar, "tisk.lock")

    /**
     * Uvnitř procesu se soubor nesmí otevřít podruhé: zavření druhého kanálu by (POSIX zámky) pustilo i zámek
     * toho prvního.
     */
    private val vProcesu = zamky.getOrPut(soubor.absolutePath) { Mutex() }

    override suspend fun <T> pod(blok: suspend () -> T): T? {
        if (!vProcesu.tryLock()) return null
        var kanal: FileChannel? = null
        try {
            val drzim = withContext(Dispatchers.IO) {
                adresar.mkdirs()
                val k = FileChannel.open(soubor.toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE)
                // přiřazení uvnitř bloku: zrušení při návratu z `withContext` by kanál jinak ztratilo
                kanal = k
                try {
                    k.tryLock() != null
                } catch (@Suppress("SwallowedException") e: OverlappingFileLockException) {
                    false
                }
            }
            return if (drzim) blok() else null
        } finally {
            try {
                // zavření kanálu zámek uvolní
                withContext(NonCancellable + Dispatchers.IO) { kanal?.close() }
            } finally {
                vProcesu.unlock()
            }
        }
    }

    private companion object {
        val zamky = ConcurrentHashMap<String, Mutex>()
    }
}
