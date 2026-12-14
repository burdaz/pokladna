package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.format.EetValidation
import cz.ok3nko.eet.format.PragueTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FormatTest {

    private fun hex(b: ByteArray) = b.joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

    @Test
    fun sha256TestVectors() {
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            hex(Sha256.digest(ByteArray(0))),
        )
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            hex(Sha256.digest("abc".encodeToByteArray())),
        )
        assertEquals(
            "248d6a61d20638b8e5c026930c3e6039a33ce45964ff2167f6ecedd419db06c1",
            hex(Sha256.digest("abcdbcdecdefdefgefghfghighijhijkijkljklmklmnlmnomnopnopq".encodeToByteArray())),
        )
        // 1 000 000 × 'a'
        assertEquals(
            "cdc76e5c9914fb9281a1c7e284d73e67f1809a48a497200e046d39ccc7112cd0",
            hex(Sha256.digest(ByteArray(1_000_000) { 'a'.code.toByte() })),
        )
    }

    @Test
    fun castkyPodlePopisuRozhrani() {
        assertEquals("20.45", EetFormat.amount(2045))
        assertEquals("0.00", EetFormat.amount(0))
        assertEquals("0.20", EetFormat.amount(20))
        assertEquals("0.56", EetFormat.amount(56))
        assertEquals("-100.00", EetFormat.amount(-10000))
        assertEquals("-187.20", EetFormat.amount(-18720))
        assertEquals("-0.01", EetFormat.amount(-1))
        assertEquals("99999999.99", EetFormat.amount(9_999_999_999))
        assertFailsWith<IllegalArgumentException> { EetFormat.amount(10_000_000_000) }
        listOf(0L, 1L, -1L, 99L, 12345L, -999999L).forEach {
            assertTrue(EetValidation.CASTKA.matches(EetFormat.amount(it)), EetFormat.amount(it))
        }
    }

    @Test
    fun casVZimnimALetnimCase() {
        // příklady z Popisu rozhraní 3.3.3.2: 3:25:28 UTC
        assertEquals("2027-01-09T04:25:28+01:00", PragueTime.format(1_799_465_128))
        assertEquals("2027-06-09T05:25:28+02:00", PragueTime.format(1_812_511_528))
    }

    @Test
    fun prechodyLetnihoCasu2027() {
        // 2027: letní čas od 28. 3. 01:00 UTC do 31. 10. 01:00 UTC
        val start = 1_806_195_600L // 2027-03-28T01:00:00Z
        val end = 1_824_944_400L // 2027-10-31T01:00:00Z
        assertEquals("2027-03-28T01:59:59+01:00", PragueTime.format(start - 1))
        assertEquals("2027-03-28T03:00:00+02:00", PragueTime.format(start))
        assertEquals("2027-10-31T02:59:59+02:00", PragueTime.format(end - 1))
        assertEquals("2027-10-31T02:00:00+01:00", PragueTime.format(end))
    }

    // ------------------------------------------------------------------ parseDateTime (docs/18, kap. 3.5, 7.2)

    @Test
    fun parseDateTimeZony() {
        for (s in listOf(
            "2027-03-04T18:25:21+01:00",
            "2027-03-04T17:25:21Z",
            "2027-03-04T19:25:21+02:00",
            "2027-03-04T12:25:21-05:00",
        )) {
            assertEquals(1_804_181_121L, EetFormat.parseDateTime(s), s)
        }
        assertEquals(1_804_181_121L, EetFormat.parseDateTime("2027-03-04T17:25:21-00:00"))
        assertEquals(1_804_181_121L - 14 * 3600, EetFormat.parseDateTime("2027-03-04T17:25:21+14:00"))
        assertEquals(1_804_181_121L + 14 * 3600, EetFormat.parseDateTime("2027-03-04T17:25:21-14:00"))
        assertEquals(0L, EetFormat.parseDateTime("1970-01-01T00:00:00Z"))
    }

    @Test
    fun parseDateTimePrechodyCasu2027() {
        val p = { s: String -> EetFormat.parseDateTime(s)!! }
        assertEquals(1L, p("2027-03-28T03:00:00+02:00") - p("2027-03-28T01:59:59+01:00"))
        assertEquals(1_806_197_400L, p("2027-03-28T02:30:00+01:00")) // neexistující místní čas, s offsetem jednoznačný
        assertEquals(3_600L, p("2027-10-31T02:30:00+01:00") - p("2027-10-31T02:30:00+02:00"))
    }

    @Test
    fun parseDateTimeRoundTrip() {
        var e = 1_767_225_600L // 2026-01-01T00:00:00Z
        val konec = 1_924_992_000L // 2031-01-01T00:00:00Z
        while (e < konec) {
            assertEquals(e, EetFormat.parseDateTime(PragueTime.format(e)), PragueTime.format(e))
            e += 7_919 // prvočíselný krok
        }
        for (rok in 2026..2030) {
            for (mesic in listOf(3, 10)) {
                val prechod = PragueTime.lastSunday(rok, mesic) * 86_400 + 3_600
                for (d in -1L..1L) assertEquals(prechod + d, EetFormat.parseDateTime(PragueTime.format(prechod + d)))
            }
        }
    }

    @Test
    fun parseDateTimePrestupneRoky() {
        assertTrue(EetFormat.parseDateTime("2028-02-29T00:00:00Z") != null)
        assertTrue(EetFormat.parseDateTime("2000-02-29T00:00:00Z") != null)
        assertEquals(null, EetFormat.parseDateTime("2027-02-29T00:00:00Z"))
        assertEquals(null, EetFormat.parseDateTime("2100-02-29T00:00:00Z"))
    }

    @Test
    fun parseDateTimeNeplatne() {
        val spatne = listOf(
            "2027-13-01T00:00:00Z", "2027-00-01T00:00:00Z", "2027-04-31T00:00:00Z", "2027-04-00T00:00:00Z",
            "2027-03-04T24:00:00Z", "2027-03-04T18:60:00Z", "2027-03-04T18:25:60Z",
            "2027-03-04T18:25:21+15:00", "2027-03-04T18:25:21+14:01", "2027-03-04T18:25:21+01:60",
            "2027-03-04T18:25:21",
            "2027-03-04t18:25:21Z", "2027-03-04T18:25:21z", "2027-3-4T18:25:21Z", "2027-03-04T18:25:21Zx",
            "x2027-03-04T18:25:21Z", "", "2027-03-04 18:25:21+01:00", "2027-03-04T18:25:21+0100",
            "2027-03-04T18:25:21.1234567890+01:00", "2027-03-04T18:25:21.+01:00",
            "\uFF12\uFF10\uFF12\uFF17-03-04T18:25:21Z", "\u0662\u0660\u0662\u0667-03-04T18:25:21Z",
            "2027-03-04T18:25:21\u0660Z",
            "\u00A02027-03-04T18:25:21Z", "2027-03-04T18:25:21Z\u00A0",
            "+2027-03-04T18:25:21Z", "-2027-03-04T18:25:21Z", "12027-03-04T18:25:21Z",
        )
        spatne.forEach {
            assertEquals(null, EetFormat.parseDateTime(it), it)
        }
        assertEquals(null, EetFormat.parseDateTime("2027-03-04T18:25:21.123456789+01:00" + "0"))
    }

    @Test
    fun parseDateTimeZlomkyAOrez() {
        assertEquals(1_804_181_121L, EetFormat.parseDateTime("2027-03-04T18:25:21.999+01:00"))
        assertEquals(1_804_181_121L, EetFormat.parseDateTime("2027-03-04T18:25:21.0+01:00"))
        assertEquals(1_804_181_121L, EetFormat.parseDateTime("2027-03-04T18:25:21.123456789+01:00"))
        for (okraj in listOf(" ", "\t", "\n", "\r\n ")) {
            assertEquals(1_804_181_121L, EetFormat.parseDateTime("${okraj}2027-03-04T18:25:21+01:00$okraj"))
        }
        assertEquals(1_804_181_121L, EetFormat.parseDateTime("2027-03-04T18:25:21.123456789+01:00 "))
    }

    @Test
    fun validaceJenAsciiCislice() {
        assertFalse(EetValidation.DATE_TIME.matches("\uFF12\uFF10\uFF12\uFF17-03-04T18:25:21+01:00"))
        assertTrue(EetValidation.DATE_TIME.matches("2027-03-04T18:25:21+01:00"))
        assertFalse(EetValidation.CASTKA.matches("\u0661.00"))
        assertFalse(EetValidation.POK.matches("987a6be5-6af5-44f3-b4fc-98765432100\u0663-02"))
        assertTrue(EetValidation.POK.matches("987a6be5-6af5-44f3-b4fc-987654321000-02"))
    }

    @Test
    fun uuidAJednotka() {
        repeat(50) { assertTrue(EetValidation.UUID.matches(EetFormat.newUuid())) }
        assertTrue(EetValidation.idJednotkyLooksAssigned(181))
        assertFalse(EetValidation.idJednotkyLooksAssigned(5))
        assertFalse(EetValidation.idJednotkyLooksAssigned(185))
    }
}
