package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.FakeSouboryExportu
import cz.ok3nko.pokladna.export.nastaveniSdileni
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** Úloha na pozadí kolem výměny DB (docs/53 kap. 2.4) a výchozí nastavení sdílení (Android beze změny chování). */
class DokonceniNaPozadiTest {
    private class Zaznamenavajici(val udalosti: MutableList<String>) : DokonceniNaPozadi {
        override suspend fun <T> pod(blok: suspend () -> T): T {
            udalosti += "pod-start"
            try {
                return blok()
            } finally {
                udalosti += "pod-konec"
            }
        }
    }

    @Test
    fun zadneJenSpustiBlokABezZmeny() = runTest {
        assertEquals(7, DokonceniNaPozadi.Zadne.pod { 7 })
        val e = runCatching { DokonceniNaPozadi.Zadne.pod { error("x") } }.exceptionOrNull()
        assertIs<IllegalStateException>(e)
    }

    @Test
    fun vymenaDbJdePresDokonceniNaPozadi() = runTest {
        val obnova = FakeObnovaPristup()
        val relace = FakeObnovaRelace()
        val udalosti = mutableListOf<String>()
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1, 2, 3)) } }
        val spravce = novySpravce(this, obnova, soubory, relace, dokonceni = Zaznamenavajici(udalosti))
        spravce.vybrano(umisteni())
        runCurrent()
        assertIs<StavObnovy.Nahled>(spravce.stav.value)
        spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertIs<StavObnovy.Hotovo>(spravce.stav.value)
        // celá výměna (relace i obnov) běží uvnitř úlohy na pozadí
        assertEquals(listOf("pod-start", "pod-konec"), udalosti)
        assertEquals(1, obnova.pocetObnov)
        assertEquals(listOf("relace-start", "relace-konec"), relace.udalosti)
    }

    @Test
    fun vymenaBezDokonceniFunguje() = runTest {
        val obnova = FakeObnovaPristup()
        val soubory = FakeSouboryExportu().also { it.cteni = { CteniSouboru.Ok(byteArrayOf(1)) } }
        val spravce = novySpravce(this, obnova, soubory, FakeObnovaRelace())
        spravce.vybrano(umisteni())
        runCurrent()
        spravce.obnov(udajeSpravne = true)
        runCurrent()
        assertIs<StavObnovy.Hotovo>(spravce.stav.value)
    }

    @Test
    fun nastaveniSdileniVratiNastaveniBezVyjimky() {
        // Android: výchozí nastavení FileKitu; iOS: s omezením cílů. Hlavně se nesmí vyhodit výjimka.
        assertNotNull(nastaveniSdileni())
    }
}
