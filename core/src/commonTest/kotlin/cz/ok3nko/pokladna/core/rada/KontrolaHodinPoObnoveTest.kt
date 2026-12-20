package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Kontrola hodin po obnově ze zálohy (docs/43, rozhodnutí Q3 A): `ROK_PRED_POTVRZENYM` z odložených DB nebo trezoru
 * smí obsluha potvrdit **jen** u obnovené pokladny; mimo obnovu zůstává nepotvrditelný.
 */
class KontrolaHodinPoObnoveTest {
    /** 15. 6. 2027 12:00 Praha. */
    private val ted = EetFormat.parseDateTime("2027-06-15T12:00:00+02:00")!!

    private fun vstupy(
        rokOdl: Int? = null,
        stavy: List<StavRady> = emptyList(),
        poObnove: Boolean = false,
        potvrzeno: Boolean = false,
        mez: Int? = if (potvrzeno) 2099 else null,
    ) = VstupyHodin(
        EetEnvironment.PRODUKCE,
        null,
        null,
        null,
        null,
        rokOdl,
        stavy,
        datumOvereno = true,
        evidencePrazdna = false,
        poObnove = poObnove,
        rokPotvrzenObsluhou = potvrzeno,
        rokPotvrzenDo = mez,
    )

    private fun ne(v: VstupyHodin) = assertIs<VerdiktHodin.Neverohodne>(KontrolaHodin.vyhodnot(ted, v))

    @Test
    fun rokOdlozenychPoObnoveJdePotvrdit() {
        // rokOdl letos + 1 (2028) a letos + 3 (2030, nad rok(teď) + 1 se ignoruje, tedy ne zásah)
        val v = ne(vstupy(rokOdl = 2028, poObnove = true))
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, v.duvod)
        assertTrue(v.potvrditLze)
        assertIs<VerdiktHodin.Ok>(KontrolaHodin.vyhodnot(ted, vstupy(rokOdl = 2030, poObnove = true)))
    }

    @Test
    fun mimoObnovuRokOdlozenychNeniPotvrditelny() {
        val v = ne(vstupy(rokOdl = 2028, poObnove = false))
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, v.duvod)
        assertEquals(false, v.potvrditLze)
    }

    @Test
    fun dveZVBudoucimRoceVTrezoruPoObnoveJdouPotvrdit() {
        val stavy = listOf(StavRady(2028, 1, 3), StavRady(2028, 2, 1))
        val v = ne(vstupy(stavy = stavy, poObnove = true))
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, v.duvod)
        assertTrue(v.potvrditLze)
        assertEquals(false, ne(vstupy(stavy = stavy, poObnove = false)).potvrditLze)
    }

    /** Potvrzení platí jen do potvrzeného roku; bez meze (starý tvar) po obnově neplatí. */
    @Test
    fun potvrzeniMaMezAVyssiRokVyzadaNove() {
        val stavy = listOf(StavRady(2028, 1, 3), StavRady(2028, 2, 1))
        fun s(rokOdl: Int, mez: Int?) =
            vstupy(rokOdl = rokOdl, stavy = stavy, poObnove = true, potvrzeno = true, mez = mez)
        assertIs<VerdiktHodin.Ok>(KontrolaHodin.vyhodnot(ted, s(2028, 2028)))
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, ne(s(2028, 2027)).duvod, "vyšší rok než mez")
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, ne(s(2028, null)).duvod, "bez meze neplatí")
    }

    @Test
    fun poPotvrzeniObsluhouSlepaUlickaMizi() {
        val stavy = listOf(StavRady(2028, 1, 3), StavRady(2028, 2, 1))
        val potvrzene = vstupy(rokOdl = 2028, stavy = stavy, poObnove = true, potvrzeno = true)
        assertIs<VerdiktHodin.Ok>(KontrolaHodin.vyhodnot(ted, potvrzene))
        // potvrzení bez obnovy nic neznamená
        assertEquals(
            DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM,
            ne(vstupy(rokOdl = 2028, stavy = stavy, poObnove = false, potvrzeno = true)).duvod,
        )
    }
}
