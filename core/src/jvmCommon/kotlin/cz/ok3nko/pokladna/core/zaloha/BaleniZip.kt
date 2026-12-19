package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.ProudovyZapis
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Balení zálohy pro JVM a Android (docs/41 kap. 2.3, 6.4) přes `java.util.zip`; otisky proudově přes
 * [MessageDigest] (ne `Sha256` z `eet`, ten kopíruje vstup). Do paměti jde jen hotový ZIP (nejvýš
 * [LimityZalohy.MAX_ZIP]); DB se čte po [BLOK] bajtech.
 */
@Suppress("TooManyFunctions") // balení, kontrola, rozbalení a jejich pomocné čtení nad java.util.zip
internal class BaleniZip(private val adresar: File) : BaleniZalohy {
    override val podporovano: Boolean = true

    override fun otiskSouboru(n: NazevSouboru): OtiskSouboru =
        File(adresar, n.nazev).inputStream().use { otisk(it, Long.MAX_VALUE) }

    override fun otisk(bajty: ByteArray): String = otisk(ByteArrayInputStream(bajty), Long.MAX_VALUE).sha256

    /** Nedostatek paměti při balení nebo čtení ZIPu = soubor je pro tento telefon příliš velký (ne pád aplikace). */
    private inline fun <T> bezOom(blok: () -> T): T = try {
        blok()
    } catch (@Suppress("SwallowedException") e: OutOfMemoryError) {
        throw ZalohaPrilisVelkaException()
    }

    override fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray =
        bezOom { zabalZip(manifest, db, cas) }

    private fun zabalZip(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray {
        if (manifest.size > LimityZalohy.MAX_MANIFEST) throw ZalohaPrilisVelkaException()
        val soubor = File(adresar, db.nazev)
        if (soubor.length() > LimityZalohy.MAX_DB) throw ZalohaPrilisVelkaException()
        val ven = LimitovanyVystup(LimityZalohy.MAX_ZIP)
        ZipOutputStream(ven).use { z ->
            z.setLevel(UROVEN)
            z.putNextEntry(polozka(LimityZalohy.NAZEV_MANIFESTU, cas))
            z.write(manifest)
            z.closeEntry()
            z.putNextEntry(polozka(LimityZalohy.NAZEV_DB, cas))
            soubor.inputStream().use { vstup ->
                val buf = ByteArray(BLOK)
                while (true) {
                    val n = vstup.read(buf)
                    if (n < 0) break
                    z.write(buf, 0, n)
                }
            }
            z.closeEntry()
        }
        return ven.toByteArray()
    }

    override fun zkontroluj(zip: ByteArray): ObsahZip = bezOom { projdi(zip, null) }

    override fun rozbal(zip: ByteArray, db: ProudovyZapis): ObsahZip = bezOom { projdi(zip, db) }

    override fun prvniManifest(zip: ByteArray): ByteArray? = bezOom {
        try {
            ZipInputStream(ByteArrayInputStream(zip)).use { z ->
                val e = z.nextEntry
                if (e == null || e.name != LimityZalohy.NAZEV_MANIFESTU || e.isDirectory) {
                    null
                } else {
                    ctiNejvys(z, LimityZalohy.MAX_MANIFEST + 1)
                }
            }
        } catch (@Suppress("SwallowedException") e: IOException) {
            null // poškozená první položka: přísná kontrola ji odmítne s vlastním důvodem
        }
    }

    private fun projdi(zip: ByteArray, cil: ProudovyZapis?): ObsahZip {
        if (zip.size > LimityZalohy.MAX_ZIP) prilisVelka()
        try {
            ZipInputStream(ByteArrayInputStream(zip)).use { z ->
                dalsi(z, LimityZalohy.NAZEV_MANIFESTU)
                val manifest = ctiNejvys(z, LimityZalohy.MAX_MANIFEST + 1) // o bajt víc, aby se překročení poznalo
                if (manifest.size > LimityZalohy.MAX_MANIFEST) prilisVelka()
                dalsi(z, LimityZalohy.NAZEV_DB)
                val db = otisk(z, LimityZalohy.MAX_DB, cil)
                if (z.nextEntry != null) zipChyba("polozky")
                return ObsahZip(manifest, db)
            }
        } catch (@Suppress("SwallowedException") e: IOException) {
            // ZipException (CRC, poškození) je IOException; zpráva může nést název, loguje se jen důvod
            zipChyba("poskozeny")
        }
    }

    /** Další položka musí mít přesný [nazev] a nesmí být adresář. */
    private fun dalsi(z: ZipInputStream, nazev: String) {
        val e = z.nextEntry ?: zipChyba("polozky")
        if (e.name != nazev || e.isDirectory) zipChyba("nazev")
    }

    private fun zipChyba(duvod: String): Nothing = throw ZalohaZipException(duvod)

    private fun prilisVelka(): Nothing = throw ZalohaPrilisVelkaException()

    override fun rozbalDb(zip: ByteArray): ByteArray {
        ZipInputStream(ByteArrayInputStream(zip)).use { z ->
            dalsi(z, LimityZalohy.NAZEV_MANIFESTU)
            dalsi(z, LimityZalohy.NAZEV_DB)
            return z.readBytes()
        }
    }

    /** Přečte nejvýš [max] bajtů (`readNBytes(int)` je až od Javy 11, Android API 31 ho nemá). */
    private fun ctiNejvys(vstup: InputStream, max: Int): ByteArray {
        val ven = ByteArrayOutputStream()
        val buf = ByteArray(minOf(BLOK, max))
        var zbyva = max
        while (zbyva > 0) {
            val n = vstup.read(buf, 0, minOf(buf.size, zbyva))
            if (n < 0) break
            ven.write(buf, 0, n)
            zbyva -= n
        }
        return ven.toByteArray()
    }

    /** Proudový SHA-256 s mezí [limit] bajtů (přes ni [ZalohaPrilisVelkaException]). */
    private fun otisk(vstup: InputStream, limit: Long, cil: ProudovyZapis? = null): OtiskSouboru {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(BLOK)
        var celkem = 0L
        while (true) {
            val n = vstup.read(buf)
            if (n < 0) break
            celkem += n
            if (celkem > limit) throw ZalohaPrilisVelkaException()
            md.update(buf, 0, n)
            cil?.zapis(buf, 0, n)
        }
        return OtiskSouboru(celkem, md.digest().joinToString("") { "%02x".format(it) })
    }

    private fun polozka(nazev: String, cas: Long) = ZipEntry(nazev).apply { time = cas * MS }

    /** Výstup do paměti, který nad [limit] bajtů selže (ZIP bomba na straně zápisu, kap. 2.3). */
    private class LimitovanyVystup(private val limit: Int) : OutputStream() {
        private val v = ByteArrayOutputStream()

        override fun write(b: Int) {
            if (v.size() + 1 > limit) throw ZalohaPrilisVelkaException()
            v.write(b)
        }

        override fun write(b: ByteArray, off: Int, len: Int) {
            if (v.size().toLong() + len > limit) throw ZalohaPrilisVelkaException()
            v.write(b, off, len)
        }

        fun toByteArray(): ByteArray = v.toByteArray()
    }

    private companion object {
        const val BLOK = 64 * 1024
        const val UROVEN = 6
        const val MS = 1000L
    }
}
