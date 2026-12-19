package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Validátor evidence (docs/43 kap. 2.7): pro každé pravidlo aspoň jeden **podvržený soubor, který jinak projde**
 * (schéma i otisk beze změny, `integrity_check` a cizí klíče čisté). Soubor vzniká z fixtury všech tabulek, v níž se
 * po vypnutí triggerů (a jejich vrácení v původním znění) změní jediná věc; ZIP sestaví [zabalDb]. Kontrolní běh bez
 * změny musí projít, jinak by pravidla byla příliš přísná.
 *
 * Pravidla, která nejde podvrhnout bez porušení PK, UNIQUE nebo CHECK (a ta chrání samo schéma a `integrity_check`):
 * `db_info`, `pokladna_jedna`, `certifikat_aktivni`, `z_trzba`.
 */
class ValidatorEvidenceTest {
    private class Podvrh(val pravidlo: String, val sql: String)

    /** Podvrhy: jedna úprava SQL, očekávané pravidlo. Id fixtury: tržby 1 POTVRZENA, 2 CEKA, 3 ODMITNUTA, 4 STORNO. */
    private val podvrhy = listOf(
        Podvrh("typeof_trzba", "UPDATE trzba SET vytvoreno = 1800000000.5 WHERE id = 2"),
        Podvrh(
            "typeof_cislo",
            "UPDATE cislo_dokladu SET pridelen = 1800000000.5 WHERE porad_cis = $PORAD_TRZBY_2",
        ),
        Podvrh("typeof_pokus", "UPDATE pokus_odeslani SET dat_odesl = 1800000000.5 WHERE id = 2"),
        Podvrh("typeof_ostatni", "UPDATE udalost SET cas = 1800000000.5 WHERE id = 1"),
        Podvrh("prostredi_trzba", "UPDATE trzba SET prostredi = 'PRODUKCE' WHERE id = 2"),
        Podvrh("z_rady", "UPDATE pokladna SET cislo_zarizeni = 5"),
        Podvrh("casy_trzba", "UPDATE trzba SET vytvoreno = 9999999999 WHERE id = 2"),
        Podvrh("casy_pokus", "UPDATE pokus_odeslani SET ukonceno = 9999999999 WHERE id = 2"),
        Podvrh("casy_udalost", "UPDATE udalost SET cas = 9999999999 WHERE id = 1"),
        Podvrh("casy_cislo", "UPDATE cislo_dokladu SET uzavren = 9999999999 WHERE stav = 'PROPADLO'"),
        Podvrh("casy_ostatni", "UPDATE certifikat SET importovan = 9999999999"),
        Podvrh("dat_prij", "UPDATE pokus_odeslani SET dat_prij = ukonceno + 200000 WHERE id = 1"),
        Podvrh("rada_bez_mezer", "UPDATE ciselna_rada SET posledni = posledni + 1"),
        Podvrh(
            "rezervace_qr",
            "INSERT INTO rezervace_qr (porad_cis, castka_qr, celkem) " +
                "VALUES ((SELECT porad_cis FROM trzba WHERE id = 1), 100, 100)",
        ),
        Podvrh("rezervace_polozky", "UPDATE rezervace_polozka SET mnozstvi_tisicin = 0"),
        Podvrh(
            "trzba_cislo",
            "UPDATE cislo_dokladu SET stav = 'PROPADLO', duvod_propadnuti = 'ZRUSENO', uzavren = pridelen " +
                "WHERE porad_cis = (SELECT porad_cis FROM trzba WHERE id = 2)",
        ),
        Podvrh(
            "trzba_shoda",
            "UPDATE cislo_dokladu SET pridelen = pridelen + 5 WHERE porad_cis = $PORAD_TRZBY_2",
        ),
        Podvrh("storno_vazba", "UPDATE trzba SET puvodni_porad_cis = '0000000000' WHERE id = 4"),
        Podvrh(
            "storno_soucet",
            "UPDATE trzba SET celk_trzba = -20000, castka_hotove = -20000, " +
                "data_xml = replace(data_xml, '-50.00', '-200.00') WHERE id = 4",
        ),
        Podvrh(
            "trzba_potvrzena",
            "UPDATE pokus_odeslani SET pok = replace(pok, substr(pok, 1, 8), 'AAAAAAAA') WHERE id = 1",
        ),
        Podvrh("trzba_odmitnuta", "UPDATE pokus_odeslani SET kod_chyby = 4 WHERE id = 3"),
        Podvrh("pokus_vysledek", "UPDATE pokus_odeslani SET duvod = 'TIMEOUT' WHERE id = 1"),
        Podvrh("pokus_spoustec", "UPDATE pokus_odeslani SET spoustec = 'NECO' WHERE id = 2"),
        Podvrh("pokus_prvni", "UPDATE pokus_odeslani SET prvni_zaslani = 0 WHERE id = 1"),
        Podvrh("pokus_certifikat", "UPDATE certifikat SET platny_do = platny_od + 1"),
        Podvrh("certifikat_alias", "UPDATE certifikat SET alias = 'eet-prod-' || substr(otisk_sha256, 1, 16)"),
        Podvrh("uzaverka_navaznost", "UPDATE uzaverka SET trzba_po = 1"),
        Podvrh("vydana_poradi", "UPDATE vydana_uctenka SET poradi = 3 WHERE poradi = 2"),
        Podvrh("vydana_popis", "UPDATE vydana_uctenka SET popis_sortimentu = 'x' WHERE poradi = 2"),
        Podvrh("cislo_propadnuti", "UPDATE cislo_dokladu SET duvod_propadnuti = 'NECO' WHERE stav = 'PROPADLO'"),
        Podvrh("udalost_typ", "UPDATE udalost SET typ = 'NECO' WHERE id = 1"),
        Podvrh("certifikat_der", "UPDATE certifikat SET der = zeroblob(400)"),
        Podvrh("data_xml", "UPDATE trzba SET data_xml = replace(data_xml, '<v4:Data ', '<v4:Data  ') WHERE id = 2"),
    )

    /** Fixtura + volitelná úprava (po vypnutí všech triggerů); `null` = platforma bez balení. */
    private fun zip(adresar: String, sql: String?): ByteArray? {
        pripravDb(adresar) { t ->
            naplnVsechnyTabulky(t)
            if (sql != null) upravBezTriggeru(t, sql)
        }
        if (!platforma.uloziste(adresar).baleni.podporovano) return null
        return zabalDb(adresar)
    }

    private fun upravBezTriggeru(t: TestDb, sql: String) {
        val triggery = t.d.radky("SELECT name FROM sqlite_master WHERE type = 'trigger'", 1)
        t.bezTriggeru(*triggery.toTypedArray()) { t.sql(sql) }
    }

    private companion object {
        const val PORAD_TRZBY_2 = "(SELECT porad_cis FROM trzba WHERE id = 2)"
    }

    @Test
    fun souborBezUpravyProjde() = sCore { adresar ->
        val z = zip(adresar, null) ?: return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(z)
        try {
            assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v)
        } finally {
            platforma.smaz(novy)
        }
    }

    @Test
    fun kazdyPodvrhJeOdhalenPravidlem() = sCore { _ ->
        val chyby = mutableListOf<String>()
        for (p in podvrhy) {
            val adresar = platforma.novyAdresar()
            try {
                val z = zip(adresar, p.sql) ?: return@sCore
                val (v, novy) = nactiDoNovehoTelefonu(z)
                try {
                    val ocekavano = "validator_${p.pravidlo}"
                    val skutecne = (v as? ObnovaVysledek.KontrolaSelhala)?.kontrola ?: v::class.simpleName
                    if (skutecne != ocekavano) chyby += "${p.pravidlo}: $skutecne"
                } finally {
                    platforma.smaz(novy)
                }
            } finally {
                platforma.smaz(adresar)
            }
        }
        assertEquals(emptyList(), chyby, "podvržené soubory neodhalené očekávaným pravidlem")
    }

    @Test
    fun kazdePravidloMaPodvrhNeboVyjimku() {
        val kryta = podvrhy.map { it.pravidlo }.toSet()
        val vyjimky = setOf("db_info", "pokladna_jedna", "certifikat_aktivni", "z_trzba")
        val vsechna = PravidloValidatoru.entries.map { it.kod }.toSet() - "trzba_prostredi_z"
        assertEquals(emptySet(), vsechna - kryta - vyjimky, "pravidla bez podvrženého souboru")
        assertTrue(kryta.all { it in vsechna }, "podvrh odkazuje na neexistující pravidlo")
    }
}
