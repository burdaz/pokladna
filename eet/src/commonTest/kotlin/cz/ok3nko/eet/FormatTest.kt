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
        assertEquals("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", hex(Sha256.digest(ByteArray(0))))
        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", hex(Sha256.digest("abc".encodeToByteArray())))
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
        val end = 1_824_944_400L   // 2027-10-31T01:00:00Z
        assertEquals("2027-03-28T01:59:59+01:00", PragueTime.format(start - 1))
        assertEquals("2027-03-28T03:00:00+02:00", PragueTime.format(start))
        assertEquals("2027-10-31T02:59:59+02:00", PragueTime.format(end - 1))
        assertEquals("2027-10-31T02:00:00+01:00", PragueTime.format(end))
    }

    @Test
    fun uuidAJednotka() {
        repeat(50) { assertTrue(EetValidation.UUID.matches(EetFormat.newUuid())) }
        assertTrue(EetValidation.idJednotkyLooksAssigned(181))
        assertFalse(EetValidation.idJednotkyLooksAssigned(5))
        assertFalse(EetValidation.idJednotkyLooksAssigned(185))
    }
}
