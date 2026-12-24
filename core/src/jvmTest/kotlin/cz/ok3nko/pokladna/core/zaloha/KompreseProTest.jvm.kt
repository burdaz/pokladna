package cz.ok3nko.pokladna.core.zaloha

import java.security.MessageDigest
import java.util.TimeZone
import java.util.zip.CRC32
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

// Testovací primitiva ZIP kontejneru pro JVM (docs/53 kap. 11.1). Kopie pro zařízení je v androidDeviceTest
// (KompreseProTest.android.kt): společná testová zdrojová sada by potřebovala srcDir mimo allowlist kontroly-zdroju Z2.

internal actual fun kompreseProTest(): KompreseZip = KompreseJavaZip

internal actual fun shaProTest(): ProudovySha256 = Sha256Java()

internal actual fun nastavPasmoProcesu(zona: String?): String? {
    val predchozi = TimeZone.getDefault().id
    TimeZone.setDefault(zona?.let { TimeZone.getTimeZone(it) })
    return predchozi
}

/** `Deflater`/`Inflater` s `nowrap = true` (raw DEFLATE jako zlib s `windowBits` −15). */
internal object KompreseJavaZip : KompreseZip {
    override fun deflator(uroven: Int): ProudKomprese = ProudJava(Deflater(uroven, true), null)

    override fun inflator(): ProudKomprese = ProudJava(null, Inflater(true))

    override fun crc32(crc: Long, b: ByteArray, od: Int, delka: Int): Long {
        if (delka == 0) return crc
        // CRC32 neumí pokračovat od dané hodnoty: kombinace přes počáteční stav není v API, proto výpočet tabulkou
        return pokracujCrc(crc, b, od, delka)
    }

    private val TABULKA = LongArray(256) { n ->
        var c = n.toLong()
        repeat(8) { c = if (c and 1L != 0L) 0xEDB88320L xor (c ushr 1) else c ushr 1 }
        c
    }

    private fun pokracujCrc(crc: Long, b: ByteArray, od: Int, delka: Int): Long {
        var c = crc xor 0xFFFFFFFFL
        for (i in od until od + delka) c = TABULKA[((c xor b[i].toLong()) and 0xFF).toInt()] xor (c ushr 8)
        return c xor 0xFFFFFFFFL
    }

    /** Kontrola tabulky proti `java.util.zip.CRC32` (jen testy). */
    fun crcJava(b: ByteArray): Long = CRC32().apply { update(b) }.value
}

/**
 * Jeden proud nad `Deflater`, nebo `Inflater`.
 *
 * „Dummy“ bajt: dokumentace `Inflater(nowrap)` žádá za koncem vstupu jeden bajt navíc (pozůstatek zlib 1.1). Adaptér
 * ho **nedodává**: dnešní zlib v JDK i v Androidu konec proudu ohlásí i bez něj (ověřují to všechny testy čtení
 * kontejneru, které na JVM končí `finished()`), a nulový bajt navíc by naopak mohl „dokončit“ proud useknutý těsně
 * před kódem konce bloku (v pevném Huffmanovi sedm nulových bitů) – test useknutého proudu by na JVM falešně prošel.
 */
private class ProudJava(private val d: Deflater?, private val i: Inflater?) : ProudKomprese {
    private var zavreno = false

    override fun zpracuj(vstup: ByteArray, od: Int, delka: Int, vystup: ByteArray, dokoncit: Boolean): Krok {
        check(!zavreno) { "Proud komprese je zavřený" }
        return if (d != null) deflate(d, vstup, od, delka, vystup, dokoncit) else inflate(i!!, vstup, od, delka, vystup)
    }

    private fun deflate(d: Deflater, vstup: ByteArray, od: Int, delka: Int, vystup: ByteArray, konec: Boolean): Krok {
        d.setInput(vstup, od, delka)
        if (konec) d.finish()
        val pred = d.bytesRead
        val n = d.deflate(vystup, 0, vystup.size, Deflater.NO_FLUSH)
        return Krok((d.bytesRead - pred).toInt(), n, d.finished())
    }

    private fun inflate(i: Inflater, vstup: ByteArray, od: Int, delka: Int, vystup: ByteArray): Krok = try {
        i.setInput(vstup, od, delka)
        val n = i.inflate(vystup, 0, vystup.size)
        if (i.needsDictionary()) throw ZalohaZipException("poskozeny")
        Krok(delka - i.remaining, n, i.finished())
    } catch (@Suppress("SwallowedException") e: DataFormatException) {
        throw ZalohaZipException("poskozeny")
    }

    override fun close() {
        if (zavreno) return
        zavreno = true
        d?.end()
        i?.end()
    }
}

/** `MessageDigest` SHA-256. */
private class Sha256Java : ProudovySha256 {
    private val md = MessageDigest.getInstance("SHA-256")
    private var hex: String? = null

    override fun update(b: ByteArray, od: Int, delka: Int) {
        check(hex == null) { "SHA-256 je uzavřený" }
        md.update(b, od, delka)
    }

    override fun hex(): String = hex ?: md.digest().joinToString("") { "%02x".format(it) }.also { hex = it }

    override fun close() = Unit
}
