package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Kontrakt nad JVM procesním úložištěm (docs/31 kap. 4.4) + instalace v metadatech. */
internal class UlozisteKlicuJvmTest : UlozisteKlicuKontrakt() {

    @Test
    fun instalaceVMetadatech() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, "jina"))
        assertTrue(uloziste.aktualizujInstalaci(PLAYGROUND, c.alias, "jina"))
        assertEquals(StavAliasu.Ano, uloziste.existuje(PLAYGROUND, c.alias, "jina"))
        // opakované uloz (týž pár) zapíše instalaci znovu
        assertEquals(UlozeniKlice.Ulozeno(novy = false), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        assertEquals(StavAliasu.Ano, uloziste.existuje(PLAYGROUND, c.alias, INSTALACE))
        assertTrue(uloziste.smazAliasSpiku())
    }

    @Test
    fun vycisteniProTesty() {
        val c = Pripad()
        assertEquals(UlozeniKlice.Ulozeno(novy = true), uloziste.uloz(c.overeny, c.p12, INSTALACE))
        JvmUloziste.vycistitProTesty()
        assertEquals(StavAliasu.Ne, uloziste.existuje(PLAYGROUND, c.alias, null))
        assertFalse(uloziste.aktualizujInstalaci(PLAYGROUND, c.alias, "x"))
    }
}
