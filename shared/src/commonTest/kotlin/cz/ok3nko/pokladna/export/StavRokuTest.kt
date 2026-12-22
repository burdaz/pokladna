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

    /** Ověřený, ale zastaralý export nesmí zastínit živý: rok není ověřený, ani když je živý jen potvrzený. */
    @Test
    fun zastaralyOverenyNedelaRokOverenym() {
        val zastaraly = e(9, vytvoreno = 900, overeno = 950, zastaraly = true, otisk = "3fa81c0e12345678")
        assertEquals(StavRoku.Potvrzeno(2, 120), stav(zastaraly, e(2, vytvoreno = 100, potvrzeno = 120)))
        assertEquals(StavRoku.Zapsano(3), stav(e(3, vytvoreno = 100), zastaraly))
    }

    /** Překážka má přednost i před ověřeným exportem (rok s otevřenou QR platbou nebo nepotvrzenou tržbou). */
    @Test
    fun kazdaPrekazkaMaPrednostPredOverenym() {
        val overeny = e(5, overeno = 99, otisk = "3fa81c0e12345678")
        for (p in PrekazkaUplnosti.entries) {
            val ocekavany = if (p == PrekazkaUplnosti.ROK_NEUKONCEN) StavRoku.Probiha else StavRoku.Blokovano(setOf(p))
            assertEquals(ocekavany, stav(overeny, prekazky = setOf(p)), p.name)
        }
    }

    /** Uvnitř stejné úrovně rozhoduje id jako v `core`, ne čas vzniku (hodiny se mohou vracet); pořadí nehraje roli. */
    @Test
    fun relevantniPriShodeUrovneJeNejnovejsi() {
        val starsi = e(8, vytvoreno = 100, overeno = 500, otisk = "aaaaaaaa1")
        val novejsi = e(3, vytvoreno = 200, overeno = 300, otisk = "bbbbbbbb2")
        assertEquals(StavRoku.Overeno(8, 500, "aaaaaaaa"), stav(starsi, novejsi))
        assertEquals(StavRoku.Overeno(8, 500, "aaaaaaaa"), stav(novejsi, starsi))
        assertEquals(StavRoku.Zapsano(7), stav(e(7, vytvoreno = 100), e(6, vytvoreno = 100)))
        assertEquals(StavRoku.Zapsano(7), stav(e(6, vytvoreno = 200), e(7, vytvoreno = 100)))
        val nizsiId = e(6, vytvoreno = 100, potvrzeno = 9)
        assertEquals(StavRoku.Potvrzeno(7, 1), stav(nizsiId, e(7, vytvoreno = 100, potvrzeno = 1)))
    }

    /** Potvrzené sdílení není ověření: jen `overeno` dá [StavRoku.Overeno]. */
    @Test
    fun overenoIPotvrzenoJeOverenoSamotnePotvrzeniNe() {
        assertEquals(
            StavRoku.Overeno(5, 99, "3fa81c0e"),
            stav(e(5, potvrzeno = 50, overeno = 99, otisk = "3fa81c0e12345678")),
        )
        assertEquals(StavRoku.Potvrzeno(5, 50), stav(e(5, potvrzeno = 50, otisk = "3fa81c0e12345678")))
    }
}
