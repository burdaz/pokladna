package cz.ok3nko.pokladna.export

import android.content.Context
import android.net.Uri
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.export.NazvyExportu
import io.github.vinceglb.filekit.AndroidFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.coroutines.cancellation.CancellationException

/** Otevírání proudů nad `content://` (jediný zdroj I/O mimo vlastní cache; v testech nahraditelné). */
interface OtevirakObsahu {
    fun vystup(uri: Uri, rezim: String): OutputStream?

    fun vstup(uri: Uri): InputStream?
}

/** Skutečný `ContentResolver`. */
class ResolverOtevirak(private val kontext: Context) : OtevirakObsahu {
    override fun vystup(uri: Uri, rezim: String): OutputStream? = kontext.contentResolver.openOutputStream(uri, rezim)

    override fun vstup(uri: Uri): InputStream? = kontext.contentResolver.openInputStream(uri)
}

/**
 * Soubory exportu na Androidu (docs/40 kap. 6.3; jediný soubor s výjimkou Z12/Z12b).
 *
 * - Cíl a zdroj jsou jen `content://` s cizí authority (ne [vlastniAuthority] ani `<vlastniAuthority>.*`): `file://`
 *   a vlastní FileProvider se odmítnou bez I/O ([VysledekSouboru.NeplatnyCil]).
 * - Zápis `"wt"`; odmítne-li ho provider výjimkou, ústup na `"w"` se zalogovaným typem `ZapisBezZkraceni`
 *   (zbytek starého obsahu pak odhalí povinné zpětné ověření).
 * - Čtení po blocích s vlastním počítadlem (`available()` ani velikost z providera se nepoužijí).
 * - Kopie pro sdílení jen v [adresar] (`cacheDir/export-csv`): `.tmp` → atomický přesun; úklid bez rekurze.
 * - Do logu jen `simpleName` výjimky, nikdy zpráva (může obsahovat URI s účtem).
 */
class SouboryExportuAndroid(
    private val otevirak: OtevirakObsahu,
    private val adresar: File,
    private val vlastniAuthority: String,
    private val logger: Logger? = null,
    private val ted: () -> Long = { System.currentTimeMillis() / MS_NA_S },
) : SouboryExportu {
    companion object {
        const val ADRESAR = "export-csv"
        const val MAX_STARI_S = 24L * 3600
        private const val PRIPONA_TMP = ".tmp"
        private const val MS_NA_S = 1000L
        private const val BLOK = 64 * 1024

        /** Adresář `export-csv` v cache aplikace; authority = `packageName` (= `applicationId`). */
        fun pro(kontext: Context, logger: Logger? = null): SouboryExportuAndroid = SouboryExportuAndroid(
            ResolverOtevirak(kontext.applicationContext),
            File(kontext.applicationContext.cacheDir, ADRESAR),
            kontext.applicationContext.packageName,
            logger,
        )

        /** Jeden zámek na proces: chrání i při více instancích. */
        private val kopieMutex = Mutex()
    }

    private fun uriNebo(umisteni: VybraneUmisteni): Uri? {
        val soubor = (umisteni as? UmisteniFileKit)?.soubor
        val uri = (soubor?.androidFile as? AndroidFile.UriWrapper)?.uri ?: return null
        // authority bez uživatele (`0@host`, pracovní profil): rozhoduje host; prázdný se odmítne
        return uri.takeIf { it.scheme == "content" && jeCiziAuthority(it.authority, vlastniAuthority) }
    }

    private fun typ(e: Throwable): String = e::class.simpleName ?: "Throwable"

    override suspend fun zapis(cil: VybraneUmisteni, bajty: ByteArray): VysledekSouboru {
        val uri = uriNebo(cil) ?: return VysledekSouboru.NeplatnyCil
        return withContext(Dispatchers.IO) {
            try {
                otevriVystup(uri).use { it.write(bajty) }
                VysledekSouboru.Ok()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w { "export zapis vyjimka=${typ(e)}" }
                VysledekSouboru.Chyba(typ(e))
            }
        }
    }

    /** `"wt"`; při odmítnutí režimu ústup na `"w"` (nikdy tichý, zbytek odhalí ověření). */
    private fun otevriVystup(uri: Uri): OutputStream = try {
        otevirak.vystup(uri, "wt")
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: RuntimeException) {
        logger?.w { "export ZapisBezZkraceni vyjimka=${typ(e)}" }
        otevirak.vystup(uri, "w")
    } catch (@Suppress("SwallowedException") e: IOException) {
        logger?.w { "export ZapisBezZkraceni vyjimka=${typ(e)}" }
        otevirak.vystup(uri, "w")
    } ?: throw IOException("OutputStreamNull")

    override suspend fun precti(zdroj: VybraneUmisteni, limit: Int): CteniSouboru {
        val uri = uriNebo(zdroj) ?: return CteniSouboru.NeplatnyCil
        return withContext(Dispatchers.IO) {
            try {
                val vstup = otevirak.vstup(uri) ?: throw IOException("InputStreamNull")
                // zrušení se kontroluje po každém bloku: opuštěné (po limitu) čtení se ukončí samo
                vstup.use { cti(it, limit) { ensureActive() } }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("SwallowedException") e: OutOfMemoryError) {
                logger?.w { "export cteni vyjimka=OutOfMemoryError" }
                CteniSouboru.PrilisVelky
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w { "export cteni vyjimka=${typ(e)}" }
                CteniSouboru.Chyba(typ(e))
            }
        }
    }

    private fun cti(vstup: InputStream, limit: Int, kontrolaZruseni: () -> Unit): CteniSouboru {
        val vystup = ByteArrayOutputStream()
        val blok = ByteArray(BLOK)
        var celkem = 0L
        while (true) {
            kontrolaZruseni()
            // čte se nejvýš do limit + 1 B: delší soubor se pozná, ale nečte se celý
            val zbyva = (limit.toLong() + 1 - celkem).coerceAtMost(BLOK.toLong()).toInt()
            val n = vstup.read(blok, 0, zbyva)
            if (n < 0) break
            celkem += n
            if (celkem > limit) return CteniSouboru.PrilisVelky
            vystup.write(blok, 0, n)
        }
        return CteniSouboru.Ok(vystup.toByteArray())
    }

    override suspend fun kopieProSdileni(nazev: String, bajty: ByteArray): VysledekSouboru {
        if (!NazvyExportu.jePlatny(nazev)) return VysledekSouboru.NeplatnyNazev
        return withContext(Dispatchers.IO) {
            kopieMutex.withLock {
                val tmp = File(adresar, "$nazev$PRIPONA_TMP")
                try {
                    uklidSync()
                    adresar.mkdirs()
                    val cil = File(adresar, nazev)
                    tmp.outputStream().use { it.write(bajty) }
                    Files.move(
                        tmp.toPath(),
                        cil.toPath(),
                        StandardCopyOption.ATOMIC_MOVE,
                        StandardCopyOption.REPLACE_EXISTING,
                    )
                    VysledekSouboru.Ok(cil.path)
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    logger?.w { "export kopie vyjimka=${typ(e)}" }
                    VysledekSouboru.Chyba(typ(e))
                } finally {
                    // po úspěšném přesunu `.tmp` neexistuje; po chybě nebo zrušení nezůstane rozepsaný soubor
                    tmp.delete()
                }
            }
        }
    }

    override suspend fun uklid() {
        withContext(Dispatchers.IO) { uklidSync() }
    }

    /** Jen `isFile` s platným názvem (i `.tmp`) a `lastModified` starším 24 h; `listFiles()` bez rekurze. */
    private fun uklidSync() {
        val soubory = adresar.listFiles() ?: return
        val hranice = (ted() - MAX_STARI_S) * MS_NA_S
        for (f in soubory) {
            val platny = NazvyExportu.jePlatny(f.name) || NazvyExportu.jePlatny(f.name.removeSuffix(PRIPONA_TMP))
            if (f.isFile && platny && f.lastModified() < hranice) {
                try {
                    f.delete()
                } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: RuntimeException) {
                    logger?.w { "export uklid vyjimka=${typ(e)}" }
                }
            }
        }
    }
}
