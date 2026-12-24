package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.OchranaSouboruIos
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.assertOchranaDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Celý tok záloha → obnova na iOS (docs/53 kap. 11.1, vzor `ObnovaCelyTokAndroidTest`): skutečné `PokladnaCore` nad
 * produkčním úložištěm `ulozisteDbVAdresari` (ZIP kontejner nad systémovou zlib a CommonCrypto, proudový zápis
 * `ObnovaTmp`) a falešným trezorem. Obnovená DB má Data beze změny a třídu ochrany
 * `CompleteUntilFirstUserAuthentication`.
 */
class ObnovaCelyTokIosTest {
    private val pg = EetEnvironment.PLAYGROUND

    @Test
    fun zalohaAObnovaNadProdukcnimBalenim() = sCore { a ->
        pripravNaplnenou(a)
        val c = Otevirac(a).ok()
        assertIs<BaleniZipKontejner>(c.uloziste.baleni, "iOS balí ZIP kontejnerem")
        val zip = assertNotNull(c.vytvorNeboNull(), "záloha na iOS").bajty
        val data = c.dataTrzeb()
        val cisla = c.cisla()
        c.zavri()
        // ZIP z kontejneru: bez datového deskriptoru, EOCD na konci
        assertEquals(0, FormatZip.u16(zip, 6) and FormatZip.BIT_DESKRIPTOR)
        assertEquals(FormatZip.SIG_EOCD, FormatZip.u32(zip, zip.size - FormatZip.EOCD_B))
        val novy = platforma.novyAdresar()
        try {
            obnovOk(novy, CAS_ZALOHY, zip, pg)
            assertOchranaDb("$novy/${SouborDb(pg).nazev}")
            // výsledná DB leží v adresáři vyloučeném ze zálohy iCloud/Finder (iOS-A, NSURLIsExcludedFromBackupKey)
            val vyloucena = OchranaSouboruIos.SystemoveOperace.zalohaVyloucena(novy)
            assertEquals(true, vyloucena, "adresář DB vyloučen ze zálohy")
            assertTrue(platforma.vypis(novy).none { ".obnova" in it }, "${platforma.vypis(novy)}")
            val c2 = Otevirac(novy, FakeHodiny(CAS_ZALOHY)).ok(pg)
            try {
                assertEquals(data, c2.dataTrzeb(), "Data tržeb beze změny")
                assertTrue(c2.cisla().containsAll(cisla), "čísla dokladů ze zálohy")
            } finally {
                c2.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }
}
