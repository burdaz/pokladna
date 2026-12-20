package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Co po obnově ze zálohy patří starému telefonu (docs/43 kap. 2.4): potvrzení času a počítadla poruch rozhoduje `id`
 * auditu `OBNOVA_ZALOHY`, nikdy čas; 24 h upozornění se počítá nejpozději od času obnovy; odklad pokusů, `sqlite_stat`.
 * Na iOS (balení stub) se přeskočí.
 */
class ObnovaCasTest {
    private val pg = EetEnvironment.PLAYGROUND
    private val trezorDetail = "op=ZNACKA;kod=5"

    private class Pred(var potvrzeni: Boolean = false, var k5: Long = 0, var po24h: Long = 0, var odklad: Long = 0)

    @Test
    fun poObnoveSePotvrzeniPocitadlaAOdkladVyradi() = sCore { a ->
        val pred = Pred()
        val tedNovy = longArrayOf(0)
        pripravDb(a) { t ->
            naplnVsechnyTabulky(t)
            tedNovy[0] = t.cas + 3 * 86_400L
            // potvrzení času starého telefonu a poruchy trezoru ve starém telefonu
            t.sql(
                "INSERT INTO udalost (cas, typ, detail) VALUES (${t.cas}, 'NEVEROHODNY_CAS', " +
                    "'potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=${t.cas};idT=1;idC=1')",
            )
            repeat(4) { i ->
                t.sql(
                    "INSERT INTO udalost (cas, typ, detail) VALUES (${t.cas + i}, 'TREZOR_NEDOSTUPNY', " +
                        "'$trezorDetail')",
                )
            }
            t.sql("UPDATE trzba SET dalsi_pokus_po = ${t.cas + 100} WHERE stav_eet = 'CEKA'")
            t.sql("ANALYZE")
            pred.potvrzeni = t.db.udalostQueries.posledniTypuSPrefixem(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;")
                .executeAsOneOrNull() != null
            val q = t.db.udalostQueries
            pred.k5 = q.pocetTypuSDetailemOd(TypUdalosti.TREZOR_NEDOSTUPNY, trezorDetail, 0).executeAsOne()
            pred.po24h = t.db.trzbaQueries.souhrnCeka(tedNovy[0]).executeAsOne().po24h
            pred.odklad = t.d.dotazLong("SELECT count(*) FROM trzba WHERE dalsi_pokus_po IS NOT NULL")!!
        }
        assertTrue(pred.potvrzeni)
        assertEquals(4L, pred.k5)
        assertTrue(pred.po24h > 0, "před obnovou jsou tržby starší než 24 h")
        assertTrue(pred.odklad > 0)
        if (!platforma.uloziste(a).baleni.podporovano) return@sCore
        val cas = tedNovy[0] - 3 * 86_400L
        val zip = zabalDb(a, vytvoreno = cas)
        val novy = platforma.novyAdresar()
        try {
            // nový telefon má hodiny o 3 dny napřed za zálohou (čas obnovy = tedNovy)
            val hodiny = FakeHodiny(tedNovy[0])
            assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core.zavri()
            val ob = ObnovaZalohyDb(platforma.uloziste(novy), pg, hodiny, 0, null)
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(ob.nacti(zip)).hodnota
            assertIs<ObnovaVysledek.Ok<VysledekObnovy>>(ob.obnov(n.token))
            val c = assertIs<OtevreniVysledek.Ok>(Otevirac(novy, hodiny).otevri()).core
            try {
                val q = c.db.udalostQueries
                assertNull(q.posledniTypuSPrefixem(TypUdalosti.NEVEROHODNY_CAS, "potvrzeno;").executeAsOneOrNull())
                assertEquals(0L, q.pocetTypuSDetailemOd(TypUdalosti.TREZOR_NEDOSTUPNY, trezorDetail, 0).executeAsOne())
                // lhůty R7 se po obnově počítají jen od `dat_trzby` (jako před obnovou), `po48h` ≤ `po24h`
                val souhrn = c.db.trzbaQueries.souhrnCeka(tedNovy[0]).executeAsOne()
                assertEquals(pred.po24h, souhrn.po24h)
                assertTrue(souhrn.po48h <= souhrn.po24h)
                // uzávěrka po obnově s tržbami staršími 48 h projde (CHECK `po48h ≤ po24h`)
                val navrh = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(c.uzaverky.navrh(0.seconds)).hodnota
                assertIs<UzaverkaVysledek.Ok<*>>(c.uzaverky.uzavri(navrh, h(100_000), h(50_000)))
                assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba WHERE dalsi_pokus_po IS NOT NULL"))
                assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM sqlite_stat1"))
                assertNotNull(q.idPosledniObnovy().executeAsOne().takeIf { it > 0 }, "audit obnovy je v evidenci")
            } finally {
                c.zavri()
            }
        } finally {
            platforma.smaz(novy)
        }
    }
}
