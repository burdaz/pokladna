package cz.ok3nko.eet

import cz.ok3nko.eet.format.EetFormat
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/** `EetFormat.parseDateTime` – okrajové případy nad rámec [FormatTest] (docs/18, kap. 3.5 a 7.2). */
class ParseDateTimeOkrajeTest {

    private fun p(s: String) = EetFormat.parseDateTime(s)

    @Test
    fun posledniDenKazdehoMesice() {
        val dny2027 = listOf(31, 28, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)
        for ((rok, dny) in listOf(2027 to dny2027, 2028 to dny2027.mapIndexed { i, d -> if (i == 1) 29 else d })) {
            for (m in 1..12) {
                val mm = m.toString().padStart(2, '0')
                val posledni = dny[m - 1]
                assertNotNull(p("$rok-$mm-${posledni}T12:00:00Z"), "$rok-$mm-$posledni")
                assertNull(p("$rok-$mm-${posledni + 1}T12:00:00Z"), "$rok-$mm-${posledni + 1}")
                assertNull(p("$rok-$mm-00T12:00:00Z"), "$rok-$mm-00")
            }
        }
        // následující den po posledním je přesně o 86 400 s dál
        assertEquals(86_400L, p("2028-03-01T00:00:00Z")!! - p("2028-02-29T00:00:00Z")!!)
        assertEquals(86_400L, p("2027-03-01T00:00:00Z")!! - p("2027-02-28T00:00:00Z")!!)
        assertNull(p("2027-99-01T00:00:00Z"))
        assertNull(p("2027-01-99T00:00:00Z"))
    }

    @Test
    fun hraniceCasu() {
        assertEquals(p("2027-03-04T00:00:00Z")!! + 86_399, p("2027-03-04T23:59:59Z"))
        assertNull(p("2027-03-04T24:00:00+01:00"))
        assertNull(p("2027-03-04T25:00:00Z"))
        assertNull(p("2027-03-04T99:99:99Z"))
    }

    @Test
    fun offsety() {
        val utc = p("2027-03-04T17:25:21Z")!!
        assertEquals(utc, p("2027-03-04T17:25:21+00:00"))
        assertEquals(utc, p("2027-03-04T17:25:21-00:00"))
        assertEquals(utc - 59 * 60, p("2027-03-04T17:25:21+00:59"))
        assertEquals(utc + 5 * 3600 + 30 * 60, p("2027-03-04T17:25:21-05:30"))
        assertEquals(utc + 14 * 3600, p("2027-03-04T17:25:21-14:00"))
        val zony = listOf(
            "-14:01", "+14:59", "-15:00", "+99:00", "-00:60", "+1:00", "+01", "+01:0", "+001:00", "−01:00",
            "+01:00:00", "+01.00", "UTC", "GMT", "Z+01:00",
        )
        for (z in zony) {
            assertNull(p("2027-03-04T17:25:21$z"), z)
        }
        // offset se proti pravidlům Europe/Prague nekontroluje: +02:00 v zimě je okamžik jednoznačný
        assertEquals(p("2027-01-15T10:00:00Z"), p("2027-01-15T12:00:00+02:00"))
        // SELČ a SEČ téhož místního času se liší o hodinu
        assertEquals(3_600L, p("2027-07-01T12:00:00+01:00")!! - p("2027-07-01T12:00:00+02:00")!!)
    }

    @Test
    fun prechodyCasu2026() {
        // 2026-03-29 01:00Z a 2026-10-25 01:00Z
        assertEquals(1L, p("2026-03-29T03:00:00+02:00")!! - p("2026-03-29T01:59:59+01:00")!!)
        assertEquals(p("2026-10-25T02:00:00+01:00")!! - 3_600, p("2026-10-25T02:00:00+02:00"))
        assertEquals(p("2026-10-25T01:00:00Z"), p("2026-10-25T02:00:00+01:00"))
    }

    @Test
    fun zlomky() {
        val base = p("2027-03-04T17:25:21Z")!!
        for (n in 1..9) assertEquals(base, p("2027-03-04T17:25:21." + "9".repeat(n) + "Z"), "číslic $n")
        assertNull(p("2027-03-04T17:25:21." + "9".repeat(10) + "Z"))
        assertNull(p("2027-03-04T17:25:21,5Z"))
        assertNull(p("2027-03-04T17:25:21.Z"))
        assertNull(p("2027-03-04T17:25:21..5Z"))
        assertNull(p("2027-03-04T17:25:21.5.5Z"))
        assertNull(p("2027-03-04T17:25:21.\u0665Z")) // arabsko-indická číslice ve zlomku
        assertNull(p("2027-03-04T17:25:21.\uFF15Z")) // plnošířková
        assertNull(p("2027-03-04T17:25.5Z")) // zlomek místo sekund
    }

    @Test
    fun neAsciiCisliceKdekoli() {
        val vzor = "2027-03-04T18:25:21+01:00"
        // nahradit každou ASCII číslici odpovídající arabsko-indickou / plnošířkovou / devanágarí
        for (base in listOf(0x0660, 0xFF10, 0x0966)) {
            for (i in vzor.indices) {
                val c = vzor[i]
                if (c !in '0'..'9') continue
                val s = vzor.substring(0, i) + (base + (c - '0')).toChar() + vzor.substring(i + 1)
                assertNull(p(s), "pozice $i, U+${base.toString(16)}")
            }
        }
        assertNotNull(p(vzor))
    }

    @Test
    fun mezeryAOrez() {
        val ok = 1_804_181_121L
        // ořez proběhne před kontrolou délky
        assertEquals(ok, p(" ".repeat(1_000) + "2027-03-04T18:25:21+01:00" + "\n".repeat(1_000)))
        assertEquals(ok, p("\r\n\t2027-03-04T18:25:21.123456789+01:00\t\r\n"))
        for (s in listOf(
            "2027-03-04T 18:25:21+01:00",
            "2027-03-04 T18:25:21+01:00",
            "2027-03-04T18:25:21 +01:00",
            "2027-03-04T18:25:21+01:00\u0000",
            "\u000B2027-03-04T18:25:21+01:00", // VT není XML whitespace
            "\u000C2027-03-04T18:25:21+01:00", // FF
            "\u20072027-03-04T18:25:21+01:00", // figure space
            "\uFEFF2027-03-04T18:25:21+01:00", // BOM
            "2027-03-04T18:25:21+01:00\u0085", // NEL
            " ", "\n",
        )) {
            assertNull(p(s), s)
        }
    }

    @Test
    fun extremniRokyBezPreteceni() {
        assertEquals(-62_167_219_200L, p("0000-01-01T00:00:00Z"))
        assertNotNull(p("0000-02-29T00:00:00Z")) // rok 0 je přestupný (dělitelný 400)
        assertEquals(253_402_300_799L, p("9999-12-31T23:59:59Z"))
        assertEquals(253_402_300_799L + 14 * 3600, p("9999-12-31T23:59:59-14:00"))
        assertNull(p("1900-02-29T00:00:00Z"))
    }
}
