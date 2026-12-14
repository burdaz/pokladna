package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid

/**
 * Z a instalace jen přes volbu – doplněk testera nad **otevřenou** DB (docs/25 kap. 2.5, 6.3; `ZJenPresVolbuTest`):
 * pojistky triggerů v běžící instanci po skutečné volbě (ne jen nad čerstvým schématem jako `SchemaPr5Test`).
 */
class ZJenPresVolbuDoplnekTest {

    /**
     * Bezpecak S4: po skutečné změně Z v nastavení (audit je poslední záznam) přímý UPDATE Z ani instalace bez
     * vlastního auditu neprojde; audit staré změny (`z=1->3`) nepovolí ani návrat, ani další změnu.
     */
    @Test
    fun updateZAInstalaceBezAudituPoVolbe() = sCore { adresar ->
        val inst = pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno(inst)
        val c = o.prod()
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(null), 3, ID_POKL, OdpovediVolby(null, false)))
        val t = TestDb(c.driver, PROD)
        val zmeneno = c.driver.dotazLong("SELECT zmeneno FROM pokladna WHERE id = 1")
        for (z in listOf(1, 5)) {
            t.odmitneSql(BEZ_AUDITU_Z, "UPDATE pokladna SET cislo_zarizeni = $z, zmeneno = $zmeneno", "pokladna")
        }
        t.odmitneSql(BEZ_AUDITU_INST, "UPDATE db_info SET instalace = '${Uuid.random()}'", "db_info")
        assertEquals(3L, c.zDb())
    }

    /**
     * Bezpecak N-2.2: v otevřené PLAYGROUND DB první INSERT pokladny bez auditu → ABORT; s auditem
     * `prvni;z=->0` (poslední záznam, stejný čas) projde.
     */
    @Test
    fun insertPokladnyVPlaygroundu() = sCore { adresar ->
        val pg = Otevirac(adresar).ok()
        val t = TestDb(pg.driver, EetEnvironment.PLAYGROUND)
        t.odmitneSql(BEZ_AUDITU_INSERT, t.insert("pokladna", t.pokladnaRadek(0)), "pokladna")
        t.auditZ("prvni;z=->1") // jiné Z
        t.odmitneSql(BEZ_AUDITU_INSERT, t.insert("pokladna", t.pokladnaRadek(0)), "pokladna")
        t.auditZ("prvni;z=->0")
        t.sql(t.insert("pokladna", t.pokladnaRadek(0)))
        assertEquals(0L, pg.zDb())
        // první konfigurace přes API pak už nejde (pokladna existuje)
        assertEquals(
            ZmenaZVysledek.Nepovoleno,
            pg.konfigurace.zalozPokladnu(
                null,
                UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000),
                0,
                OdpovediOnboardingu(false, RucniVylouceni()),
                emptySet(),
            ),
        )
    }

    /**
     * **[CHYBA 5b-T1]** Bezpecak N-2.1, docs/25 kap. 2.5: „Starý audit vyřešení tedy pozdější změnu instalace
     * nepovolí.“ Neplatí, když po vyřešení klonu nepřibyl žádný záznam `udalost` ani úprava pokladny: běžný prodej
     * audit nepíše, takže audit `KLON_INSTALACE` zůstává posledním záznamem s časem = `pokladna.zmeneno` a trigger
     * `db_info_instalace_audit` pustí libovolnou pozdější změnu instalace (i po dnech a prodejích).
     *
     * Reprodukce: klon → `zvolZ(puvodniProdava = true)` → prodeje (bez auditu) → posun hodin → přímý
     * `UPDATE db_info SET instalace = …` projde. Test je vypnutý (`@Ignore`), dokud autor nerozhodne o opravě
     * (trigger nebo dokumentace); po odstranění `@Ignore` selže.
     */
    @Ignore
    @Test
    fun druhaInstalaceBezNovehoAudituPoProdejich() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(), 2, "MOBIL-AB23", OdpovediVolby(true, false)))
        repeat(3) {
            o.hodiny.posun(86_400)
            c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        }
        assertEquals("KLON_INSTALACE", c.driver.dotazString("SELECT typ FROM udalost ORDER BY id DESC LIMIT 1"))
        val sql = "UPDATE db_info SET instalace = '${Uuid.random()}'"
        TestDb(c.driver, PROD).odmitneSql(BEZ_AUDITU_INST, sql, "db_info")
    }

    private companion object {
        const val BEZ_AUDITU_Z = "zmena cisla zarizeni bez auditu"
        const val BEZ_AUDITU_INSERT = "nastaveni cisla zarizeni bez auditu"
        const val BEZ_AUDITU_INST = "zmena instalace bez auditu"
    }
}
