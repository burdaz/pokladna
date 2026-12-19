@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class StavRokuTest {
    private fun e(
        id: Long,
        vytvoreno: Long = 1_000 + id,
        potvrzeno: Long? = null,
        overeno: Long? = null,
        zastaraly: Boolean = false,
        otisk: String? = null,
    ) = TestovaciTovarny.exportInfo(
        id = id,
        vytvoreno = vytvoreno,
        potvrzeno = potvrzeno,
        overeno = overeno,
        zastaraly = zastaraly,
        otisk = otisk,
    )

    private fun stav(vararg exporty: ExportInfo, prekazky: Set<PrekazkaUplnosti> = emptySet()) =
        stavRoku(TestovaciTovarny.rokEvidence(exporty = exporty.toList(), prekazkyUplnosti = prekazky))

    @Test
    fun probihaMaPrednostPredOstatnimiPrekazkami() {
        assertEquals(
            StavRoku.Probiha,
            stav(prekazky = setOf(PrekazkaUplnosti.ROK_NEUKONCEN, PrekazkaUplnosti.NEPOTVRZENE_TRZBY)),
        )
    }

    @Test
    fun blokovanoJinymiPrekazkami() {
        val s = stav(prekazky = setOf(PrekazkaUplnosti.OTEVRENA_REZERVACE, PrekazkaUplnosti.NEVYRIZENA_QR))
        assertEquals(
            StavRoku.Blokovano(setOf(PrekazkaUplnosti.OTEVRENA_REZERVACE, PrekazkaUplnosti.NEVYRIZENA_QR)),
            s,
        )
    }

    @Test
    fun bezExportu() {
        assertEquals(StavRoku.BezExportu, stav())
    }

    @Test
    fun zapsanoIBezOtisku() {
        assertEquals(StavRoku.Zapsano(3), stav(e(3, otisk = null)))
        assertEquals(StavRoku.Zapsano(3), stav(e(3, otisk = "abc")))
    }

    @Test
    fun potvrzenoBezOvereni() {
        assertEquals(StavRoku.Potvrzeno(4, 77), stav(e(4, potvrzeno = 77)))
    }

    @Test
    fun overenoSOtiskem8Znaku() {
        val s = stav(e(5, overeno = 99, otisk = "3fa81c0e1234567890"))
        assertEquals(StavRoku.Overeno(5, 99, "3fa81c0e"), s)
    }

    @Test
    fun zastaralyJenZastarale() {
        assertEquals(StavRoku.Zastaraly, stav(e(1, zastaraly = true), e(2, overeno = 5, zastaraly = true)))
    }

    @Test
    fun relevantniExportOverenoPotvrzenoNejnovejsi() {
        val stare = e(1, vytvoreno = 100)
        val nove = e(2, vytvoreno = 200)
        val potvrzeny = e(3, vytvoreno = 150, potvrzeno = 160)
        val overeny = e(4, vytvoreno = 120, overeno = 130)
        fun r(vararg x: ExportInfo) = TestovaciTovarny.rokEvidence(exporty = x.toList())
        assertEquals(2L, relevantniExport(r(stare, nove))?.id)
        assertEquals(3L, relevantniExport(r(stare, nove, potvrzeny))?.id)
        assertEquals(4L, relevantniExport(r(stare, nove, potvrzeny, overeny))?.id)
    }

    @Test
    fun zastaraleSeNepocitajiDoRelevantniho() {
        val zastaraly = e(9, overeno = 1, zastaraly = true, vytvoreno = 900)
        val zivy = e(2, vytvoreno = 100)
        val r = TestovaciTovarny.rokEvidence(exporty = listOf(zastaraly, zivy))
        assertEquals(2L, relevantniExport(r)?.id)
        assertIs<StavRoku.Zapsano>(stavRoku(r))
        assertNull(relevantniExport(TestovaciTovarny.rokEvidence(exporty = listOf(zastaraly))))
    }
}
