package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.smiTrezorAWorkManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/45 kap. 3.1, 3.2: výběr platformních služeb podle provozu a druh procesu pro trezor a WorkManager. */
class VolbaPlatformyTest {
    @Test
    fun zkouskaMaVlastniAdresarNepodporovanyTrezorLogAActivity() {
        val v = volbaPlatformy(Provoz.ZKUSEBNI)
        assertEquals(AdresarDb.ZKOUSKA, v.adresarDb)
        assertEquals(VolbaTrezoru.NEPODPOROVANY, v.trezor)
        assertEquals(VolbaPlanovace.LOG, v.planovac)
        assertEquals(VolbaPopredi.ACTIVITY, v.popredi)
        assertFalse(v.produkcePovolena)
    }

    @Test
    fun ostryProvozPoStare() {
        val v = volbaPlatformy(Provoz.OSTRY)
        assertEquals(AdresarDb.POKLADNA, v.adresarDb)
        assertEquals(VolbaTrezoru.ZARIZENI_V_HLAVNIM_PROCESU, v.trezor)
        assertEquals(VolbaPlanovace.WORK_MANAGER, v.planovac)
        assertEquals(VolbaPopredi.PROCESS_LIFECYCLE, v.popredi)
        assertTrue(v.produkcePovolena)
    }

    @Test
    fun vyvojPoStareBezProdukce() {
        val v = volbaPlatformy(Provoz.VYVOJ)
        assertEquals(AdresarDb.POKLADNA, v.adresarDb)
        assertEquals(VolbaTrezoru.ZARIZENI_V_HLAVNIM_PROCESU, v.trezor)
        assertEquals(VolbaPlanovace.WORK_MANAGER, v.planovac)
        assertEquals(VolbaPopredi.PROCESS_LIFECYCLE, v.popredi)
        assertFalse(v.produkcePovolena, "produkce jen v ostrém provozu")
    }

    @Test
    fun trezorAWorkManagerPovoliJenHlavniProces() {
        assertTrue(smiTrezorAWorkManager(DruhProcesu.HLAVNI))
        assertFalse(smiTrezorAWorkManager(DruhProcesu.ZKOUSKA))
        assertFalse(smiTrezorAWorkManager(DruhProcesu.JINY))
    }
}
