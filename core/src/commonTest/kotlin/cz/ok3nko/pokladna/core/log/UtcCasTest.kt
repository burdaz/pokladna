package cz.ok3nko.pokladna.core.log

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class UtcCasTest {
    @Test
    fun isoSMilisekundami() {
        assertEquals("1970-01-01T00:00:00.000Z", UtcCas.iso(0))
        assertEquals("2026-12-12T09:15:30.123Z", UtcCas.iso(CAS_MS))
        assertEquals("1969-12-31T23:59:59.999Z", UtcCas.iso(-1))
        assertEquals("2000-02-29T23:59:59.007Z", UtcCas.iso(951_868_799_007))
    }

    @Test
    fun kompaktniTvarAZpet() {
        // referenční hodnoty z Pythonu (datetime, UTC)
        val pripady = mapOf(
            1_797_066_930L to "20261212T091530Z",
            951_868_799L to "20000229T235959Z",
            4_107_542_400L to "21000301T000000Z",
            -1L to "19691231T235959Z",
        )
        for ((s, text) in pripady) {
            assertEquals(text, UtcCas.kompaktni(s))
            assertEquals(s, UtcCas.zKompaktniho(text))
        }
    }

    @Test
    fun kompaktniSMilisekundami() {
        assertEquals("20261212T091530123Z", UtcCas.kompaktniMs(CAS_MS))
        assertEquals("19691231T235959999Z", UtcCas.kompaktniMs(-1))
        assertEquals(1_797_066_930L, UtcCas.zKompaktniho("20261212T091530123Z"))
        assertNull(UtcCas.zKompaktniho("20261212T0915301x3Z"))
    }

    @Test
    fun neplatnyKompaktniTvar() {
        listOf("", "20261212T091530", "20261312T091530Z", "2026121xT091530Z", "20261212 091530Z", "20261212T246030Z")
            .forEach { assertNull(UtcCas.zKompaktniho(it), it) }
    }
}
