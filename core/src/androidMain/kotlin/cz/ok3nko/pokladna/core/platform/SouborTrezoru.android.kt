package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.ctiNejvys
import cz.ok3nko.pokladna.core.db.fsyncAdresareAndroid
import cz.ok3nko.pokladna.core.platform.FormatTrezoru.MAX_BAJTU
import cz.ok3nko.pokladna.core.platform.FormatTrezoru.Obsah
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.util.concurrent.ConcurrentHashMap

/**
 * Soubor trezoru `noBackupFilesDir/trezor/stav-{produkce|playground}.v1` (docs/32 kap. 3.3): stav číselné řady
 * a čas FS ve formátu [FormatTrezoru] (sdílený s iOS, docs/52 Q2 B). Tady jen I/O. Jediný produkční soubor, který
 * soubor trezoru zapisuje a přejmenovává (kontrola Z12/Z12b vázaná na tuto cestu): zápis přes `.tmp`, `fsync`,
 * `rename`, `fsync` adresáře; **nikdy mazání**. Zámek je jeden objekt na kanonickou cestu (ne `synchronized(File)`).
 */
internal class SouborTrezoru(private val adresar: File, private val prostredi: EetEnvironment) {
    internal sealed interface Cteni {
        class Ok(val obsah: Obsah) : Cteni

        /** Soubor neexistuje (nikdy nezapsán). */
        data object Chybi : Cteni

        /** Soubor je čitelný, ale neplatný ([KOD_TREZOR_VADNY]). */
        data object Vadny : Cteni

        /** Nelze přečíst ([KOD_TREZOR_IO]). */
        data object Io : Cteni
    }

    private val nazev = "stav-${prostredi.sufix()}.v1"
    private val soubor get() = File(adresar, nazev)
    private val tmp get() = File(adresar, "$nazev.tmp")

    /** Čte bez zámku (soubor se nahrazuje atomicky, čtenář vidí starý nebo nový obsah). */
    fun cti(): Cteni = try {
        ctiSouboru(soubor)
    } catch (@Suppress("SwallowedException") e: IOException) {
        // I/O chyba → KOD_TREZOR_IO; zpráva se nelogu je (cesta)
        Cteni.Io
    } catch (@Suppress("SwallowedException") e: SecurityException) {
        Cteni.Io
    }

    /**
     * Read-modify-write pod zámkem cesty. [uprav] dostane platný (nebo prázdný, když soubor chybí) obsah a vrátí
     * nový, nebo `null` = beze změny (vrací `true`, nic se nezapisuje). Vadný nebo nečitelný soubor → `false`
     * a nic se nepřepíše.
     */
    fun uprav(uprav: (Obsah) -> Obsah?): Boolean = zamek {
        val stav = when (val c = cti()) {
            is Cteni.Ok -> c.obsah
            Cteni.Chybi -> Obsah.PRAZDNY
            Cteni.Vadny, Cteni.Io -> return@zamek false
        }
        val novy = uprav(stav) ?: return@zamek true
        zapis(novy)
    }

    /**
     * Cesta opravy (docs/32 kap. 3.4): pod týmž zámkem znovu ověří [Cteni.Vadny] těsně před přejmenováním na
     * `<soubor>.vadny-<epoch s>` (cíl existuje → `-1`, `-2`…). Jinak `false`. Nikdy nemaže.
     */
    fun odlozVadny(epochS: Long): Boolean = zamek {
        if (cti() != Cteni.Vadny) return@zamek false
        val zaklad = "$nazev.vadny-$epochS"
        var cil = File(adresar, zaklad)
        var i = 0
        while (cil.exists()) {
            if (++i > MAX_KOLIZI) return@zamek false
            cil = File(adresar, "$zaklad-$i")
        }
        try {
            if (!soubor.renameTo(cil)) return@zamek false
            fsyncAdresareAndroid(adresar)
            true
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // přejmenování proběhlo (nebo ne); fsync selhal → soubor je odložený, ale nepotvrzený
            !soubor.exists()
        }
    }

    @Suppress("ReturnCount") // jednotlivé kroky atomického zápisu
    private fun zapis(obsah: Obsah): Boolean {
        val bajty = FormatTrezoru.serializuj(prostredi, obsah)
        if (bajty.size > MAX_BAJTU) return false
        return try {
            if (!adresar.isDirectory && !adresar.mkdirs() && !adresar.isDirectory) return false
            // plně kvalifikovaně, bez importu: kontrola Z12b povoluje jen přesný tvar volání s argumentem `tmp`
            java.io.FileOutputStream(tmp).use { out ->
                out.write(bajty)
                out.flush()
                out.fd.sync()
            }
            if (!tmp.renameTo(soubor)) return false
            fsyncAdresareAndroid(adresar)
            true
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // I/O i chyba fsync adresáře: zápis se nepovažuje za potvrzený (volající zaloguje kód)
            false
        }
    }

    private inline fun <T> zamek(blok: () -> T): T {
        val klic = try {
            File(adresar, nazev).canonicalPath
        } catch (@Suppress("SwallowedException") e: IOException) {
            File(adresar, nazev).absolutePath
        }
        return synchronized(ZAMKY.computeIfAbsent(klic) { Any() }) { blok() }
    }

    companion object {
        private const val MAX_KOLIZI = 1000
        private val ZAMKY = ConcurrentHashMap<String, Any>()

        fun EetEnvironment.sufix(): String = when (this) {
            EetEnvironment.PRODUKCE -> "produkce"
            EetEnvironment.PLAYGROUND -> "playground"
        }

        /**
         * Atributy přes lstat (`NOFOLLOW_LINKS`, vzor `SouboryDbFile`): `NoSuchFileException` = [Cteni.Chybi], jiná
         * `IOException` (přístup, `ENOTDIR`…) propaguje do [cti] jako [Cteni.Io]; odkaz nebo neregulární soubor =
         * [Cteni.Io]. Čtení bez následování odkazu.
         */
        @Suppress("ReturnCount") // chybí / není soubor / příliš velký / obsah
        private fun ctiSouboru(f: File): Cteni {
            val p = f.toPath()
            val a = try {
                Files.readAttributes(p, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
            } catch (@Suppress("SwallowedException") e: NoSuchFileException) {
                // zpráva nese cestu; chybějící soubor = nikdy nezapsán
                return Cteni.Chybi
            }
            if (a.isSymbolicLink || !a.isRegularFile) return Cteni.Io
            if (a.size() > MAX_BAJTU) return Cteni.Vadny
            val bajty = Files.newInputStream(p, LinkOption.NOFOLLOW_LINKS).use { ctiNejvys(it, MAX_BAJTU + 1) }
            return if (bajty.size > MAX_BAJTU) Cteni.Vadny else parsuj(bajty, f)
        }

        /** Prostředí se ověřuje podle názvu souboru (`stav-{prostredi}.v1`). */
        private fun parsuj(bajty: ByteArray, f: File): Cteni {
            val prostredi = EetEnvironment.entries.firstOrNull { f.name == "stav-${it.sufix()}.v1" }
                ?: return Cteni.Vadny
            val o = FormatTrezoru.rozloz(bajty, prostredi)
            return if (o == null) Cteni.Vadny else Cteni.Ok(o)
        }
    }
}
