package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.pozadi.PlanovacBgTask
import cz.ok3nko.pokladna.pozadi.Popredi
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import cz.ok3nko.pokladna.zkouska.PrepinacNedostupny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Skutečná platforma iOS (docs/52 kap. 6.1, docs/54 kap. 8.2): PRODUKCE je povolená, zkouška se nabízí a plánovač
 * pracuje jen s povolenou DB. Celý release graf ověřuje `ProdukceNaIphonuTest`, instalaci pojistka prostředí.
 */
class PlatformaPozadiIosTest {
    /** Zkouška je zapnutá nezávisle na PRODUKCI (docs/56 Q6 A); bez továrny grafu se nenabízí. */
    @Test
    fun zkouskaSeNaIosNabizi() {
        assertTrue(ZKOUSKA_POVOLENA_IOS)
        val p = platformaPozadi(zkusebniBeh = { null })
        assertTrue(p.prepinacZkousky.dostupny)
        assertNotNull(p.behZkousky)
        val bez = platformaPozadi()
        assertSame(PrepinacNedostupny, bez.prepinacZkousky)
        assertNull(bez.behZkousky)
    }

    @Test
    fun produkceNaIosJePovolenaSeSkutecnymTrezorem() {
        val p = platformaPozadi()
        assertTrue(p.produkcePovolena)
        assertTrue(p.trezor().produkcni, "skutečný trezor v Keychainu")
    }

    /** E8: plánovač pozadí smí plánovat jen PLNY DB, kterou platforma smí otevřít. */
    @Test
    fun planovacPozadiPlanujeJenPovolenouDb() {
        val pg = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)
        val prod = PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)
        val jenOverit = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI)
        assertEquals(emptySet(), (platformaPozadi().pozadi as PlanovacBgTask).povolene)
        assertEquals(setOf(EetEnvironment.PLAYGROUND), (platformaPozadi(setOf(pg)).pozadi as PlanovacBgTask).povolene)
        assertEquals(setOf(EetEnvironment.PRODUKCE), (platformaPozadi(setOf(prod)).pozadi as PlanovacBgTask).povolene)
        assertEquals(emptySet(), (platformaPozadi(setOf(jenOverit)).pozadi as PlanovacBgTask).povolene)
    }

    @Test
    fun stavPopredinaStartuNeniPopredi() {
        assertEquals(Popredi(viditelne = false, odemceno = false), platformaPozadi().stavPopredi.stav.value)
    }

    /** Sonda chráněných dat je zapojená (ne výchozí `{ null }` Androidu): na simulátoru je čitelná. */
    @Test
    fun sondaJeZapojena() {
        assertEquals(true, platformaPozadi().chranenaDataDostupna())
    }
}
