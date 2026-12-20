package cz.ok3nko.pokladna.obnova

import cz.ok3nko.pokladna.core.zaloha.VysledekObnovy
import cz.ok3nko.pokladna.start.StartStav
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Trasy obnovy po smrti procesu (Android obnoví zásobník tras): otázka „Máte zálohu?“ a obnova z onboardingu patří jen
 * telefonu bez pokladny. Po doběhlé výměně nebo po vzniku pokladny vedou na Start, výměna v běhu se nepřeruší.
 */
class ObnovaVstupTest {
    private val hotovo = StavObnovy.Hotovo(VysledekObnovy("id", 0, 0, 0))
    private val chyba = StavObnovy.Chyba(ChybaObnovy(DruhChybyObnovy.CHYBA_PRI_OBNOVE, poVymene = true))

    @Test
    fun otazkaSeNikdyNeukazePoObnoveAniKdyzPokladnaExistuje() {
        // smrt procesu po výměně: Start říká Prodej, správce je nový (Klid)
        assertTrue(mamSeVratitNaStart(VstupObnovy.OTAZKA, StartStav.Prodej, StavObnovy.Klid))
        assertTrue(mamSeVratitNaStart(VstupObnovy.OTAZKA, StartStav.Prodej, chyba))
        // telefon bez pokladny: otázka zůstává
        assertFalse(mamSeVratitNaStart(VstupObnovy.OTAZKA, StartStav.Onboarding, StavObnovy.Klid))
        assertFalse(mamSeVratitNaStart(VstupObnovy.OTAZKA, StartStav.Nacitam, StavObnovy.Klid))
    }

    @Test
    fun smrtProcesuBehemVymenyAPoNiVedeNaStartAzKdyzPokladnaJe() {
        // během výměny proces zemřel, DB zůstala prázdná: obnova se nabídne znovu
        assertFalse(mamSeVratitNaStart(VstupObnovy.OBNOVA_Z_ONBOARDINGU, StartStav.Onboarding, StavObnovy.Klid))
        // výměna doběhla, proces zemřel před potvrzením výsledku: nový správce je v Klidu, pokladna existuje
        assertTrue(mamSeVratitNaStart(VstupObnovy.OBNOVA_Z_ONBOARDINGU, StartStav.Prodej, StavObnovy.Klid))
    }

    @Test
    fun probihajiciObnovaSeNepreruseniPokladnaNeni() {
        val zivy = listOf(StavObnovy.Obnovuje, hotovo, chyba, StavObnovy.Cte())
        zivy.forEach {
            assertFalse(mamSeVratitNaStart(VstupObnovy.OBNOVA_Z_ONBOARDINGU, StartStav.Prodej, it), it.toString())
        }
        // otázka za běhu výměny nebo s výsledkem také zůstane
        assertFalse(mamSeVratitNaStart(VstupObnovy.OTAZKA, StartStav.Prodej, StavObnovy.Obnovuje))
        assertFalse(mamSeVratitNaStart(VstupObnovy.OTAZKA, StartStav.Prodej, hotovo))
    }

    @Test
    fun dialogVolbyZSePotlacujeJenNaTraseObnovyZaBehuASVysledkem() {
        assertTrue(jeDialogPotlacen(naTraseObnovy = true, obnova = hotovo))
        // po zániku Activity je zásobník jinde (Start, Prodej): dialog se ukáže, i když správce výsledek ještě drží
        assertFalse(jeDialogPotlacen(naTraseObnovy = false, obnova = hotovo))
        assertFalse(jeDialogPotlacen(naTraseObnovy = true, obnova = StavObnovy.Klid))
        // DB se otevře dřív, než správce ohlásí výsledek: dialog nesmí probliknout
        assertTrue(jeDialogPotlacen(naTraseObnovy = true, obnova = StavObnovy.Obnovuje))
        assertFalse(jeDialogPotlacen(naTraseObnovy = true, obnova = chyba))
    }

    @Test
    fun zKartyZalohySeNevraciNikdy() {
        listOf(StartStav.Prodej, StartStav.Onboarding, StartStav.Nacitam).forEach { start ->
            assertFalse(mamSeVratitNaStart(VstupObnovy.OBNOVA_Z_KARTY, start, StavObnovy.Klid))
        }
    }
}
