package cz.ok3nko.pokladna.core.zaloha

import java.security.MessageDigest
import java.util.TimeZone
import java.util.zip.DataFormatException
import java.util.zip.Deflater
import java.util.zip.Inflater

// Testovací primitiva ZIP kontejneru na zařízení Android (docs/53 kap. 11.1): kopie KompreseProTest.jvm.kt z jvmTest
// (společná testová zdrojová sada by potřebovala srcDir mimo allowlist kontroly-zdroju Z2). Změny dělat v obou.

internal actual fun kompreseProTest(): KompreseZip = KompreseJavaZipAndroid

internal actual fun shaProTest(): ProudovySha256 = Sha256JavaAndroid()

internal actual fun nastavPasmoProcesu(zona: String?): String? {
    val predchozi = TimeZone.getDefault().id
    TimeZone.setDefault(zona?.let { TimeZone.getTimeZone(it) })
    return predchozi
}

/** `Deflater`/`Inflater` s `nowrap = true`; bez „dummy“ bajtu (zdůvodnění v KompreseProTest.jvm.kt). */
private object KompreseJavaZipAndroid : KompreseZip {
    override fun deflator(uroven: Int): ProudKomprese = ProudJavaAndroid(Deflater(uroven, true), null)

    override fun inflator(): ProudKomprese = ProudJavaAndroid(null, Inflater(true))

    private val TABULKA = LongArray(256) { n ->
        var c = n.toLong()
        repeat(8) { c = if (c and 1L != 0L) 0xEDB88320L xor (c ushr 1) else c ushr 1 }
        c
    }

    override fun crc32(crc: Long, b: ByteArray, od: Int, delka: Int): Long {
        var c = crc xor 0xFFFFFFFFL
        for (i in od until od + delka) c = TABULKA[((c xor b[i].toLong()) and 0xFF).toInt()] xor (c ushr 8)
        return c xor 0xFFFFFFFFL
    }
}

private class ProudJavaAndroid(private val d: Deflater?, private val i: Inflater?) : ProudKomprese {
    private var zavreno = false

    override fun zpracuj(vstup: ByteArray, od: Int, delka: Int, vystup: ByteArray, dokoncit: Boolean): Krok {
        check(!zavreno) { "Proud komprese je zavřený" }
        if (d != null) {
            d.setInput(vstup, od, delka)
            if (dokoncit) d.finish()
            val pred = d.bytesRead
            val n = d.deflate(vystup, 0, vystup.size, Deflater.NO_FLUSH)
            return Krok((d.bytesRead - pred).toInt(), n, d.finished())
        }
        val inf = i!!
        return try {
            inf.setInput(vstup, od, delka)
            val n = inf.inflate(vystup, 0, vystup.size)
            if (inf.needsDictionary()) throw ZalohaZipException("poskozeny")
            Krok(delka - inf.remaining, n, inf.finished())
        } catch (@Suppress("SwallowedException") e: DataFormatException) {
            throw ZalohaZipException("poskozeny")
        }
    }

    override fun close() {
        if (zavreno) return
        zavreno = true
        d?.end()
        i?.end()
    }
}

private class Sha256JavaAndroid : ProudovySha256 {
    private val md = MessageDigest.getInstance("SHA-256")
    private var hex: String? = null

    override fun update(b: ByteArray, od: Int, delka: Int) {
        check(hex == null) { "SHA-256 je uzavřený" }
        md.update(b, od, delka)
    }

    override fun hex(): String = hex ?: md.digest().joinToString("") { "%02x".format(it) }.also { hex = it }

    override fun close() = Unit
}
