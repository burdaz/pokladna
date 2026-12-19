package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Umělé pokusy po obnově (docs/43 kap. 2.5): s certifikátem platným v čase zálohy dostane `CEKA` bez pokusu pokus
 * `PRERUSENO` (skutečné odeslání pak má `prvni_zaslani = 0`); bez něj pokus nevznikne, příprava nespadne a tržba
 * odejde jako první zaslání (`prvni_zaslani = 1`). Na iOS (balení stub) se přeskočí.
 */
class ObnovaPokusyTest {
    private val pg = EetEnvironment.PLAYGROUND

    private suspend fun obnov(a: String, vytvoreno: Long, cas: Long): Pair<VysledekObnovy, Long> {
        val zip = zabalDb(a, vytvoreno = vytvoreno)
        val novy = platforma.novyAdresar()
        try {
            val hodiny = FakeHodiny(cas)
            assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core.zavri()
            val ob = ObnovaZalohyDb(platforma.uloziste(novy), pg, hodiny, 0, null)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
            if (n.casTelefonuDoUvahy) assertIs<ObnovaVysledek.Ok<Unit>>(ob.potvrdCasTelefonu(n.token))
            val v = assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token)).hodnota
            val c = assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core
            try {
                val umelych = c.driver.dotazLong(
                    "SELECT count(*) FROM pokus_odeslani WHERE stav = 'PRERUSENO' AND dat_odesl = $vytvoreno",
                )!!
                // každý umělý pokus je v auditu označený `umely=1` (export a historie ho podle toho poznají)
                val audit = c.driver.dotazLong(
                    "SELECT count(*) FROM udalost WHERE detail LIKE '%;zdroj=OBNOVA;umely=1'",
                )!!
                assertEquals(umelych, audit)
                // export nezapočítá umělý pokus a vykáže ho jako `DOPLNENO_OBNOVOU`
                val bezExportu = c.driver.dotazLong(
                    "SELECT count(*) FROM pokus_odeslani p WHERE p.stav = 'PRERUSENO' AND p.prvni_zaslani = 1 " +
                        "AND p.dat_odesl = $vytvoreno AND NOT EXISTS (SELECT 1 FROM udalost u WHERE u.detail = " +
                        "'pokus=' || p.id || ';trzba=' || p.trzba_id || ';zdroj=OBNOVA;umely=1')",
                )!!
                assertEquals(0L, bezExportu)
                // historie označí umělý pokus (`PokusDetailu.umely`)
                val tid = c.driver.radky(
                    "SELECT DISTINCT trzba_id FROM pokus_odeslani WHERE stav = 'PRERUSENO' AND dat_odesl = $vytvoreno",
                    1,
                )
                for (id in tid) {
                    val d = assertIs<HistorieVysledek.Ok<DetailTrzby>>(c.historie.detail(TrzbaId(id.toLong()))).hodnota
                    assertTrue(d.pokusy.any { it.umely }, "historie: umělý pokus")
                }
                return v to umelych
            } finally {
                c.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun umelyPokusJenSCertifikatemPlatnymVCaseZalohy() = sCore { a ->
        pripravNaplnenou(a)
        if (!platforma.uloziste(a).baleni.podporovano) return@sCore
        // certifikát fixtury platí od 1 700 000 000: v čase zálohy 1 800 000 000 platí, v 1 600 000 000 ještě ne
        val (sCertifikatem, pocetS) = obnov(a, vytvoreno = CAS_ZALOHY, cas = CAS_ZALOHY)
        assertTrue(sCertifikatem.umelychPokusu > 0)
        assertEquals(sCertifikatem.umelychPokusu.toLong(), pocetS)
        val (bez, pocetBez) = obnov(a, vytvoreno = 1_600_000_000L, cas = CAS_ZALOHY)
        assertEquals(0, bez.umelychPokusu, "bez platného certifikátu pokus nevznikne a příprava nespadne")
        assertEquals(0L, pocetBez)
    }
}
