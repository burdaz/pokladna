package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/**
 * Z v PRODUKCI jen přes volbu (docs/25 kap. 6.3, 2.5; `ZJenPresVolbuTest`, 15.1 ř. 7): každá cesta API zapíše
 * audit těsně před změnou (stejný čas jako `pokladna.zmeneno`, `;z=<a>-><b>`), `upravPokladnu` Z nemění a starý
 * audit vyřešení klonu pozdější změnu instalace nepovolí (bz N-2.1). Schéma triggerů samotných: `SchemaPr5Test`.
 */
class ZJenPresVolbuTest {

    /** Onboarding → nastavení → úprava: audit Z je vždy poslední záznam před změnou se stejným časem. */
    @Test
    fun kazdaCestaSAuditem() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prod()
        val udaje = UdajePokladny("CZ00000019", 11, "MOBIL-AB23", 2000)
        val onb = OdpovediOnboardingu(false, RucniVylouceni())
        val v = c.volba(null)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.zalozPokladnu(v, udaje, 4, onb, emptySet()))
        overAuditPredZmenou(c.driver, "prvni;z=->4")
        o.hodiny.posun(60)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(c.volba(null), 6, "MOBIL-AB23", OdpovediVolby(null, false)))
        overAuditPredZmenou(c.driver, "zmena;z=4->6")
        o.hodiny.posun(60)
        val zmena = udaje.copy(idPokl = "MOBIL-CD67")
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(zmena, emptySet()))
        assertEquals(6L, c.zDb(), "upravPokladnu Z nemění")
        overAuditPredZmenou(c.driver, "pole=id_pokl")
    }

    /**
     * Bz N-2.1: po vyřešení klonu (nová instalace) a pozdější úpravě pokladny starý audit vyřešení další změnu
     * instalace nepovolí; stejně když po něm přibyl jiný záznam.
     */
    @Test
    fun druhaInstalacePoVyreseniKlonu() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(z = 1) }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c = o.prod()
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c.zvolZ(c.volba(), 2, "MOBIL-AB23", OdpovediVolby(true, false)),
        )
        o.hodiny.posun(60)
        val udaje = UdajePokladny("CZ00000019", 1, "MOBIL-EF89", 2000)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.konfigurace.upravPokladnu(udaje, emptySet()))
        c.zavri()
        pripravDb(adresar, PROD) { t ->
            t.odmitneSql(INSTALACE, "UPDATE db_info SET instalace = '${Uuid.random()}'", "db_info")
        }
        // jiný poslední záznam po auditu vyřešení
        val a2 = cesta(adresar, "b")
        platforma.mkdir(a2)
        pripravProdukci(a2) { it.provoz(z = 1) }
        val o2 = Otevirac(a2)
        o2.trezor.znacka = Trezor.Nalezeno("cizi-znacka")
        val c2 = o2.prod()
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c2.zvolZ(c2.volba(), 3, "MOBIL-AB23", OdpovediVolby(true, false)),
        )
        c2.zavri()
        pripravDb(a2, PROD) { t ->
            t.udalost(TypUdalosti.TREZOR_NEDOSTUPNY)
            t.odmitneSql(INSTALACE, "UPDATE db_info SET instalace = '${Uuid.random()}'", "db_info")
        }
    }

    /** Poslední záznam `udalost` nese [detail] (prefix) a čas = `pokladna.zmeneno`. */
    private fun overAuditPredZmenou(d: SqlDriver, detail: String) {
        val posledni = d.radky("SELECT cas, detail FROM udalost ORDER BY id DESC LIMIT 1", 2).single()
        val zmeneno = d.dotazLong("SELECT zmeneno FROM pokladna WHERE id = 1")
        assertTrue(posledni.substringAfter('|').startsWith(detail), posledni)
        assertEquals(zmeneno, posledni.substringBefore('|').toLong(), "audit se stejným časem jako změna")
    }

    private companion object {
        const val INSTALACE = "zmena instalace bez auditu"
    }
}
