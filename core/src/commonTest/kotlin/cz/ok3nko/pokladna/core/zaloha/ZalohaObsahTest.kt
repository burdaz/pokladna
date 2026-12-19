package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Záloha je úplná a funkční DB (docs/41 kap. 4.1). **Společný test** (JVM, Android zařízení API 31 a aktuální;
 * `commonTest` běží jako instrumentační – `core/build.gradle.kts`, S7). Na iOS (balení zatím stub) se přeskočí.
 * Testy nedokazují, že obnova funguje; dokládají, že v souboru nic nechybí a že jde otevřít.
 */
class ZalohaObsahTest {
    /** Shoda obsahu **všech tabulek ze `sqlite_master`** (i `rowid`, `sqlite_sequence`), schématu a `user_version`. */
    @Test
    fun obsahVsechTabulekJeShodny() = sCore { adresar ->
        val ceka = pripravNaplnenou(adresar)
        val c = Otevirac(adresar).ok()
        // běžící pokus (PROBIHA) vznikne až po otevření: krok 8 otevření by ho převedl; část dat leží jen ve WAL
        TestDb(c.driver, EetEnvironment.PLAYGROUND).pokus(ceka)
        val zdroj = precti(c.uloziste, SouborDb(EetEnvironment.PLAYGROUND).db)
        assertVsechnyTabulkyMajiRadky(zdroj)
        assertTrue(zdroj.tabulky.getValue("pokus_odeslani").any { "'PROBIHA'" in it }, "chybí běžící pokus")
        assertTrue(zdroj.tabulky.getValue("trzba").any { "'CEKA'" in it }, "chybí tržba CEKA")
        assertTrue(zdroj.tabulky.getValue("trzba").any { "'ODMITNUTA'" in it }, "chybí tržba ODMITNUTA")
        assertTrue(zdroj.tabulky.getValue("cislo_dokladu").any { "'PROPADLO'" in it }, "chybí propadlé číslo")
        assertTrue(zdroj.tabulky.getValue("cislo_dokladu").any { "'REZERVOVANO'" in it }, "chybí otevřená rezervace")
        assertTrue(zdroj.tabulky.getValue("trzba").any { "'STORNO'" in it }, "chybí storno")

        val z = c.vytvorNeboNull() ?: return@sCore
        val (kopie, adresarKopie) = rozbalDoAdresare(c.uloziste, z.bajty, EetEnvironment.PLAYGROUND)
        try {
            val zaloha = precti(kopie, SouborDb(EetEnvironment.PLAYGROUND).db)
            assertEquals(zdroj.verze, zaloha.verze, "user_version")
            assertEquals(zdroj.schema, zaloha.schema, "schéma")
            assertEquals(zdroj.tabulky.keys, zaloha.tabulky.keys, "sada tabulek")
            for ((tabulka, radky) in zdroj.tabulky) {
                assertEquals(radky, zaloha.tabulky.getValue(tabulka), "obsah tabulky $tabulka")
            }
            // snímek nad běžící instancí nezanechal nic a rozbalený soubor je bez -wal/-shm
            assertEquals(emptyList(), zbytkySnimku(adresar, EetEnvironment.PLAYGROUND))
            assertTrue(platforma.vypis(adresarKopie).none { it.endsWith("-wal") || it.endsWith("-shm") })
        } finally {
            platforma.smaz(adresarKopie)
        }
    }
}
