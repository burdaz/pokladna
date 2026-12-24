package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.vAdresari
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * ZIP kontejner zálohy (docs/53 kap. 4.2, 11.1): zápis a čtení, limity, čas DOS (g), opakované `close` (f) a vektory
 * primitiv (RFC 1951, NIST SHA-256, CRC-32). Na JVM nad `java.util.zip`, na iOS nad produkční zlib a CommonCrypto.
 */
class ZipKontejnerTest {
    private val db = SouborDb(EetEnvironment.PLAYGROUND).snimekZalohy
    private val manifest = "POKLADNA-ZALOHA 1\nid=x\n".encodeToByteArray()

    private fun sKontejnerem(obsahDb: ByteArray, blok: (BaleniZipKontejner) -> Unit) = vAdresari { a ->
        platforma.zapis("$a/${db.nazev}", obsahDb)
        blok(kontejnerProTest(a))
    }

    private fun zabalenaDb(obsah: ByteArray, cas: Long = CAS_ZALOHY): ByteArray {
        var zip = ByteArray(0)
        sKontejnerem(obsah) { zip = it.zabal(manifest, db, cas) }
        return zip
    }

    @Test
    fun zabaleniAZpetneCteni() {
        // větší než blok (64 KiB), část nekomprimovatelná
        val obsah = ByteArray(300_000) { if (it < 150_000) (it % 251).toByte() else 0 }
        Random(7).nextBytes(obsah, 0, 40_000)
        sKontejnerem(obsah) { k ->
            val z = k.zabal(manifest, db, CAS_ZALOHY)
            val o = k.zkontroluj(z)
            assertContentEquals(manifest, o.manifest)
            assertEquals(obsah.size.toLong(), o.db.bajtu)
            assertEquals(shaTest(obsah), o.db.sha256)
            assertEquals(o.db.sha256, k.otiskSouboru(db).sha256)
            assertEquals(obsah.size.toLong(), k.otiskSouboru(db).bajtu)
            assertEquals(shaTest(z), k.otisk(z))
            assertContentEquals(obsah, k.rozbalDb(z))
            assertContentEquals(manifest, k.prvniManifest(z))
            val zapsano = VystupZip(Int.MAX_VALUE)
            val r = k.rozbal(z) { b, od, n -> zapsano.bajty(b, od, n) }
            assertContentEquals(obsah, zapsano.hotovo())
            assertEquals(o.db.sha256, r.db.sha256)
        }
    }

    @Test
    fun prazdnaDbIPrazdnyManifest() = sKontejnerem(ByteArray(0)) { k ->
        val z = k.zabal(ByteArray(0), db, 0)
        val o = k.zkontroluj(z)
        assertEquals(0, o.manifest.size)
        assertEquals(0L, o.db.bajtu)
        assertEquals(shaTest(ByteArray(0)), o.db.sha256)
        assertContentEquals(ByteArray(0), k.prvniManifest(z))
    }

    @Test
    fun zapisMaPevnyTvar() {
        val z = zabalenaDb(ByteArray(1000) { 3 })
        // lokální hlavička 1: verze 20, jen příznak UTF-8 (bez deskriptoru), DEFLATE, bez extra
        assertEquals(FormatZip.SIG_LOKALNI, FormatZip.u32(z, 0))
        assertEquals(FormatZip.VERZE, FormatZip.u16(z, 4))
        assertEquals(FormatZip.BIT_UTF8, FormatZip.u16(z, 6))
        assertEquals(FormatZip.DEFLATE, FormatZip.u16(z, 8))
        assertEquals(0, FormatZip.u16(z, 28))
        assertEquals(crcTest(manifest), FormatZip.u32(z, 14))
        assertEquals(manifest.size.toLong(), FormatZip.u32(z, 22))
        // EOCD přesně na konci, dva záznamy, bez komentáře
        val e = z.size - FormatZip.EOCD_B
        assertEquals(FormatZip.SIG_EOCD, FormatZip.u32(z, e))
        assertEquals(2, FormatZip.u16(z, e + 8))
        assertEquals(2, FormatZip.u16(z, e + 10))
        assertEquals(0, FormatZip.u16(z, e + 20))
        assertEquals(e.toLong(), FormatZip.u32(z, e + 12) + FormatZip.u32(z, e + 16))
    }

    /** (g) Čas DOS v UTC (ne v pásmu procesu), nejdřív 1. 1. 1980, nejpozději 2107. */
    @Test
    fun casDosVUtcSMinimem1980() {
        // 2027-01-15T08:00:00Z
        assertEquals(dos(2027, 1, 15, 8, 0, 0), FormatZip.dosCas(1_800_000_000))
        // 2024-02-29T23:59:59Z: liché sekundy dolů
        assertEquals(dos(2024, 2, 29, 23, 59, 58), FormatZip.dosCas(1_709_251_199))
        assertEquals(dos(1980, 1, 1, 0, 0, 0), FormatZip.dosCas(0))
        assertEquals(dos(1980, 1, 1, 0, 0, 0), FormatZip.dosCas(-5_000))
        assertEquals(dos(1980, 1, 1, 0, 0, 0), FormatZip.dosCas(FormatZip.DOS_MIN))
        assertEquals(dos(2107, 12, 31, 23, 59, 58), FormatZip.dosCas(Long.MAX_VALUE / 2))
        val predchozi = nastavPasmoProcesu("Pacific/Kiritimati")
        try {
            assertEquals(dos(2027, 1, 15, 8, 0, 0), FormatZip.dosCas(1_800_000_000))
            val z = zabalenaDb(ByteArray(10), cas = 1_800_000_000)
            assertEquals(dos(2027, 1, 15, 8, 0, 0) and 0xFFFFL, FormatZip.u16(z, 10).toLong())
            assertEquals(dos(2027, 1, 15, 8, 0, 0) ushr 16, FormatZip.u16(z, 12).toLong())
        } finally {
            nastavPasmoProcesu(predchozi)
        }
    }

    private fun dos(rok: Int, mesic: Int, den: Int, hod: Int, min: Int, sek: Int): Long =
        ((((rok - 1980) shl 9) or (mesic shl 5) or den).toLong() shl 16) or
            ((hod shl 11) or (min shl 5) or (sek / 2)).toLong()

    @Test
    fun manifestNadLimitPriZapisu() = sKontejnerem(ByteArray(10)) { k ->
        assertFailsWith<ZalohaPrilisVelkaException> { k.zabal(ByteArray(LimityZalohy.MAX_MANIFEST + 1), db, 0) }
        k.zabal(ByteArray(LimityZalohy.MAX_MANIFEST) { 'a'.code.toByte() }, db, 0)
    }

    @Test
    fun zipNadLimitPriCteni() = sKontejnerem(ByteArray(10)) { k ->
        assertFailsWith<ZalohaPrilisVelkaException> { k.zkontroluj(ByteArray(LimityZalohy.MAX_ZIP + 1)) }
        assertEquals(null, k.prvniManifest(ByteArray(LimityZalohy.MAX_ZIP + 1)))
    }

    /** (f) Opakované `close`, `close` bez použití a použití po `close`. */
    @Test
    fun opakovanyClose() {
        val k = kompreseProTest()
        for (p in listOf(k.deflator(6), k.inflator())) {
            p.close()
            p.close()
            assertFailsWith<IllegalStateException> { p.zpracuj(ByteArray(1), 0, 1, ByteArray(10), dokoncit = true) }
        }
        val d = k.deflator(6)
        d.zpracuj(ByteArray(100), 0, 100, ByteArray(1000), dokoncit = false)
        d.close()
        d.close()
        val s = shaProTest()
        s.update(ByteArray(3), 0, 3)
        s.close()
        s.close()
        shaProTest().close()
    }

    /** Neplatný začátek proudu se nevydává za data: chyba zlib = `poskozeny`. */
    @Test
    fun neplatnyProudJePoskozeny() {
        // BTYPE = 11 (rezervováno, RFC 1951 kap. 3.2.3)
        val e = assertFailsWith<ZalohaZipException> { inflateTest(byteArrayOf(0x07, 0, 0, 0)) }
        assertEquals("poskozeny", e.duvod)
    }

    /** RFC 1951: blok bez komprese, pevný a dynamický Huffman; výstup platformní komprese se přečte zpět. */
    @Test
    fun vektoryRfc1951() {
        assertContentEquals("hello".encodeToByteArray(), inflateTest(hex("0105 00fa ff68 656c 6c6f")))
        assertContentEquals("hello".encodeToByteArray(), inflateTest(hex("cb48 cdc9 c907 00")))
        assertContentEquals(ByteArray(0), inflateTest(hex("0300")))
        val dynamicky = ByteArray(2000) { i -> (97 + ((i * i + 3 * i) % 17) % (1 + i % 7)).toByte() }
        val rozbaleno = inflateTest(hex(DYNAMICKY_HUFFMAN))
        assertContentEquals(dynamicky, rozbaleno)
        assertEquals(0xda350eb1L, crcTest(rozbaleno))
        for (uroven in listOf(0, 1, 6, 9)) assertContentEquals(dynamicky, inflateTest(deflateTest(dynamicky, uroven)))
    }

    /** NIST FIPS 180-2 (příklady SHA-256) a kontrolní hodnota CRC-32 (ISO-HDLC). */
    @Test
    fun vektoryNistACrc() {
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", shaTest("abc".bajty()))
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", shaTest(ByteArray(0)))
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            shaTest("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".bajty()),
        )
        // milion „a“ po částech: proudové volání se rovná jednomu celku
        val s = shaProTest()
        s.use {
            val blok = ByteArray(1000) { 'a'.code.toByte() }
            repeat(1000) { s.update(blok, 0, blok.size) }
            assertEquals("cdc76e5c9914fb9281a1c7e284d73e67f1809a48a497200e046d39ccc7112cd0", s.hex())
            assertEquals(s.hex(), s.hex())
        }
        assertEquals(0xCBF43926L, crcTest("123456789".bajty()))
        // pokračování CRC po částech
        val d = "123456789".bajty()
        assertEquals(0xCBF43926L, kompreseProTest().let { it.crc32(it.crc32(0, d, 0, 4), d, 4, 5) })
        assertTrue(crcTest(ByteArray(0)) == 0L)
    }

    private fun String.bajty() = encodeToByteArray()

    private fun hex(s: String): ByteArray = s.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    private companion object {
        /** Raw DEFLATE (BTYPE = 10) 2000 B z [vektoryRfc1951], zlib 9, `windowBits` −15. */
        const val DYNAMICKY_HUFFMAN = "ed8dc111c03008c366b530e9fe1bd4e43a429f3c4230279004c8caa33b9fba5354566ba21330ae" +
            "ccf866226499337d8049e5ac40dd1b14e7992be08bf435949f20c983ac76b5ab5ded6a57bbdabfb42f"
    }
}
