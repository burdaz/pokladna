package cz.ok3nko.pokladna.uctenka

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Mapování Compose resources na `TextyUctenky` (docs/34 kap. 10). Existenci klíčů hlídá překladač
 * (`Res.string.receipt_*` se generují ze `strings_uctenka.xml`); resources se na hostiteli Androidu načíst nedají,
 * proto se čtení nahrazuje.
 */
class TextyUctenkyZdrojeTest {
    @Test
    fun kazdePoleMaSvujKlicReceipt() = runTest {
        val pozadane = mutableListOf<String>()
        val t = nactiTextyUctenky(zkusebni = false) {
            pozadane += it.key
            "t:" + it.key
        }
        assertEquals(23, pozadane.size)
        assertEquals(pozadane.size, pozadane.toSet().size, "každý popisek má vlastní klíč: $pozadane")
        assertTrue(pozadane.all { it.startsWith("receipt_") }, "$pozadane")
        assertEquals("t:receipt_copy", t.kopie)
        assertEquals("t:receipt_eet_pending", t.eetCeka)
        assertEquals("t:receipt_pdf_title_test", t.pdfNazevTest)
        assertEquals("t:receipt_refund_to_document", t.vraceniKDokladu)
    }

    /** docs/45 kap. 3.3: zkušební znění mají právě tyto popisky, ostatní zůstávají stejné. */
    @Test
    fun zkouskaMaVlastniPopisky() = runTest {
        val ostry = nactiTextyUctenky(zkusebni = false) { it.key }
        val zkouska = nactiTextyUctenky(zkusebni = true) { it.key }
        assertEquals(
            ostry.copy(
                testovaciProstredi = "zk_receipt_banner",
                doklad = "zk_receipt_number",
                eetCeka = "zk_receipt_eet",
                stornoDokladu = "zk_receipt_storno_of",
                vraceniKDokladu = "zk_receipt_refund_to",
                zaplacenoHotove = "zk_receipt_paid_cash",
                zaplacenoQr = "zk_receipt_paid_transfer",
                vracenoHotove = "zk_receipt_refunded_cash",
                vracenoQr = "zk_receipt_refunded_transfer",
                pdfNazevTest = "zk_receipt_title",
            ),
            zkouska,
        )
    }
}
