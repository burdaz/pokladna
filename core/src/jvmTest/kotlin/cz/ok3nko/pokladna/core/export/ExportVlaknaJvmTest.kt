package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Těžká práce exportu neběží na vlákně volajícího (Main, ANR): zápis do cíle na IO, jinak mimo volajícího. */
class ExportVlaknaJvmTest {
    private class CilSVlaknem : CilExportu {
        val vlakna = mutableSetOf<String>()

        override fun zapis(bajty: ByteArray, od: Int, delka: Int) {
            vlakna += Thread.currentThread().name
        }
    }

    @Test
    fun zapisDoCileBeziNaIoMimoVolajiciho() = sCore { adresar ->
        pripravDb(adresar) { t ->
            t.pokladna()
            t.potvrd(t.trzbaV(t.cisloV(STARSI, T1), T1))
        }
        val c = Otevirac(adresar).ok()
        val volajici = Thread.currentThread().name
        val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(STARSI)).hodnota
        val cil = CilSVlaknem()
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zapisRocni(e.id, cil))
        assertTrue(cil.vlakna.isNotEmpty())
        for (v in cil.vlakna) {
            assertNotEquals(volajici, v)
            assertTrue(v.startsWith("DefaultDispatcher-worker"), "vlákno cíle: $v")
        }
        val prub = CilSVlaknem()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisObdobi(0, Long.MAX_VALUE, prub))
        assertEquals(1, prub.vlakna.size)
        assertTrue(prub.vlakna.single().startsWith("DefaultDispatcher-worker"))
    }
}
