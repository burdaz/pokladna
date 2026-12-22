@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.export

import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlin.test.Test
import kotlin.test.assertEquals

class VstupMazaniTest {
    private fun karta(rok: Int, stav: StavRoku) = KartaRoku(TestovaciTovarny.rokEvidence(rok = rok), stav)

    private val overeno = StavRoku.Overeno(1, 2, "3fa81c0e")

    private fun nejstarsi(stav: StavRoku) = vstupMazani(karta(2027, stav), 2027, null, zkusebni = false)

    @Test
    fun nejstarsiRok() {
        assertEquals(VstupMazaniRoku.Tlacitko, nejstarsi(overeno))
        assertEquals(VstupMazaniRoku.Zadny, nejstarsi(StavRoku.Probiha))
        listOf(StavRoku.BezExportu, StavRoku.Zapsano(1), StavRoku.Potvrzeno(1, 2), StavRoku.Zastaraly).forEach {
            assertEquals(VstupMazaniRoku.PoOverenemExportu, nejstarsi(it), "$it")
        }
    }

    @Test
    fun blokovanyRokNeslibujeOvereneUlozeni() {
        val nepotvrzene = StavRoku.Blokovano(
            setOf(PrekazkaUplnosti.NEPOTVRZENE_TRZBY, PrekazkaUplnosti.OTEVRENA_REZERVACE),
        )
        assertEquals(VstupMazaniRoku.Nepotvrzene, nejstarsi(nepotvrzene))
        assertEquals(
            VstupMazaniRoku.BezUplnehoExportu,
            nejstarsi(StavRoku.Blokovano(setOf(PrekazkaUplnosti.NEVYRIZENA_QR))),
        )
    }

    @Test
    fun mladsiRok() {
        fun mladsi(stav: StavRoku, uvaznuti: UvaznutiRoku?) =
            vstupMazani(karta(2028, stav), 2027, uvaznuti, zkusebni = false)
        assertEquals(VstupMazaniRoku.NejdrivStarsi(2027), mladsi(overeno, null))
        assertEquals(VstupMazaniRoku.NejdrivStarsi(2027), mladsi(StavRoku.BezExportu, null))
        assertEquals(
            VstupMazaniRoku.StarsiUvizl(2027, UvaznutiRoku.ODMITNUTE_TRZBY),
            mladsi(overeno, UvaznutiRoku.ODMITNUTE_TRZBY),
        )
        assertEquals(VstupMazaniRoku.Zadny, mladsi(StavRoku.Probiha, UvaznutiRoku.STORNO))
    }

    @Test
    fun zkusebniRezimNicNenabizi() {
        assertEquals(VstupMazaniRoku.Zadny, vstupMazani(karta(2027, overeno), 2027, null, zkusebni = true))
        assertEquals(VstupMazaniRoku.Zadny, vstupMazani(karta(2028, overeno), 2027, null, zkusebni = true))
    }
}
