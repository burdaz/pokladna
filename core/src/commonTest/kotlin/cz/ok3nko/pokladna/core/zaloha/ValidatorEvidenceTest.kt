package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.lit
import cz.ok3nko.pokladna.core.db.sCore
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Validátor evidence (docs/43 kap. 2.7): pro každé tvrzení tabulky triggerů aspoň jeden **podvržený soubor, který
 * jinak projde** (otisk schématu, `integrity_check` včetně CHECK a cizí klíče čisté) a neprojde **právě** uvedeným
 * pravidlem. Přesnost drží výčet všech porušených SQL pravidel ([Podvrh.navic]): podvrh, který by odmítlo i jiné
 * pravidlo, musí to přiznat. Kontrolní běhy bez chyby (a na hranici) musí projít, jinak by pravidla byla přísná.
 *
 * Pravidla, která nejde podvrhnout bez porušení PK, UNIQUE nebo CHECK (a ta chrání samo schéma a `integrity_check`):
 * `db_info`, `pokladna_jedna`, `certifikat_aktivni`.
 *
 * Co validátor **propustí**, je v [ValidatorMezeryTest].
 */
@Suppress("TooManyFunctions") // jeden test na řádek tabulky kap. 2.7
class ValidatorEvidenceTest {
    // Id fixtury: tržby 1 POTVRZENA (10 000), 2 CEKA, 3 ODMITNUTA, 4 STORNO tržby 1 (−5 000); pokusy 1–3 k tržbám 1–3;
    // čísla 5 PROPADLO, 6 REZERVOVANO (obě QR).

    private val typy = listOf(
        Podvrh("typeof_trzba", "UPDATE trzba SET vytvoreno = $CAS_ZALOHY - 0.5 WHERE id = 2"),
        Podvrh("typeof_trzba", "UPDATE trzba SET vytvoreno = 'abc' WHERE id = 2", navic = setOf("casy_rok")),
        Podvrh("typeof_trzba", "UPDATE trzba SET dalsi_pokus_po = 'abc' WHERE id = 2"),
        Podvrh("typeof_trzba", "UPDATE trzba SET id_pokl = CAST(id_pokl AS BLOB) WHERE id = 2"),
        Podvrh("typeof_cislo", "UPDATE cislo_dokladu SET pridelen = $CAS_ZALOHY - 0.5 WHERE poradi = 5"),
        Podvrh("typeof_cislo", "UPDATE cislo_dokladu SET uzavren = 'x' WHERE poradi = 5", navic = setOf("casy_rok")),
        Podvrh("typeof_pokus", "UPDATE pokus_odeslani SET dat_odesl = $CAS_ZALOHY - 0.5 WHERE id = 2"),
        Podvrh("typeof_pokus", "UPDATE pokus_odeslani SET kod_chyby = 'abc' WHERE id = 3"),
        Podvrh("typeof_ostatni", "UPDATE udalost SET cas = $CAS_ZALOHY - 0.5 WHERE id = 1"),
        Podvrh("typeof_ostatni", "UPDATE certifikat SET platny_do = 'abc'"),
        Podvrh("typeof_ostatni", "UPDATE pokladna SET id_pokl = CAST(id_pokl AS BLOB)"),
        Podvrh("typeof_ostatni", "UPDATE uzaverka SET vytvoreno = $CAS_ZALOHY - 0.5"),
        Podvrh("typeof_ostatni", "UPDATE vydana_uctenka SET cas = 'x' WHERE poradi = 1"),
        Podvrh("typeof_ostatni", "UPDATE rezervace_qr SET celkem = 'abc'"),
        Podvrh("typeof_ostatni", "UPDATE rezervace_polozka SET mnozstvi_tisicin = 'abc'"),
    )

    private val prostrediAZ = listOf(
        Podvrh("prostredi_trzba", "UPDATE trzba SET prostredi = 'PRODUKCE' WHERE id = 2"),
        Podvrh("z_rady", "UPDATE pokladna SET cislo_zarizeni = 5"),
        Podvrh("z_rady", "INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES (2027, 5, 0)"),
        // celá tržba, číslo i řada ze Z = 5 (produkční tvar čísla) v PLAYGROUNDu
        Podvrh(
            "z_trzba",
            "INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES (2027, 5, 1)",
            "INSERT INTO cislo_dokladu (porad_cis, rok, zarizeni, poradi, ucel, stav, pridelen, uzavren) " +
                "VALUES (${c(1, z = 5)}, 2027, 5, 1, 'HOTOVE', 'POUZITO', $CAS_ZALOHY, $CAS_ZALOHY)",
            vlozTrzbu(c(1, z = 5)),
            navic = setOf("z_rady"),
        ),
    )

    private val casy = listOf(
        // časy po záloze jen varují (rozhodnutí autora); odmítne se jen rok mimo 2026–2099
        Podvrh("casy_rok", "UPDATE trzba SET vytvoreno = $ROK_MIMO WHERE id = 2"),
        Podvrh("casy_rok", *datTrzby2(ROK_MIMO)),
        Podvrh("casy_rok", "UPDATE trzba SET vytvoreno = $PRED_ROKEM WHERE id = 2"),
        Podvrh("casy_rok", "UPDATE pokus_odeslani SET ukonceno = $ROK_MIMO WHERE id = 2"),
        Podvrh(
            "casy_rok",
            "UPDATE pokus_odeslani SET dat_odesl = $ROK_MIMO WHERE id = 2",
            navic = setOf("pokus_certifikat"),
        ),
        Podvrh("casy_rok", "UPDATE udalost SET cas = $ROK_MIMO WHERE id = 1"),
        Podvrh("casy_rok", "UPDATE cislo_dokladu SET uzavren = $ROK_MIMO WHERE poradi = 5"),
        Podvrh("casy_rok", "UPDATE cislo_dokladu SET pridelen = $PRED_ROKEM WHERE poradi = 5"),
    )

    private val rada = listOf(
        Podvrh("rada_bez_mezer", "UPDATE ciselna_rada SET posledni = posledni + 1 WHERE rok = 2027"),
        Podvrh("rada_bez_mezer", "UPDATE ciselna_rada SET posledni = posledni - 1 WHERE rok = 2027"),
        // mezera uprostřed řady: s původním `posledni` i se sníženým (počet sedí, nejvyšší pořadí ne)
        Podvrh("rada_bez_mezer", "DELETE FROM cislo_dokladu WHERE poradi = 5"),
        Podvrh(
            "rada_bez_mezer",
            "DELETE FROM cislo_dokladu WHERE poradi = 5",
            "UPDATE ciselna_rada SET posledni = 5 WHERE rok = 2027",
        ),
        Podvrh("cislo_propadnuti", "UPDATE cislo_dokladu SET duvod_propadnuti = 'NECO' WHERE stav = 'PROPADLO'"),
    )

    private val rezervace = listOf(
        Podvrh("rezervace_qr", "INSERT INTO rezervace_qr (porad_cis, castka_qr, celkem) VALUES (${c(2)}, 100, 100)"),
        Podvrh("rezervace_polozky", "UPDATE rezervace_polozka SET mnozstvi_tisicin = 0"),
        Podvrh("rezervace_polozky", "UPDATE rezervace_polozka SET nazev = ''"),
        Podvrh("rezervace_polozky", "UPDATE rezervace_polozka SET nazev = '${"x".repeat(101)}'"),
        Podvrh(
            "rezervace_polozky",
            "UPDATE rezervace_polozka SET nazev = 'Káva' || char(0) || 'x'",
            navic = setOf("texty_znaky"),
        ),
    )

    private val trzbaACislo = listOf(
        Podvrh(
            "trzba_cislo",
            "UPDATE cislo_dokladu SET stav = 'PROPADLO', duvod_propadnuti = 'ZRUSENO' WHERE poradi = 2",
        ),
        Podvrh("trzba_cislo", "UPDATE cislo_dokladu SET ucel = 'STORNO' WHERE poradi = 2"),
        Podvrh("trzba_cislo", "UPDATE cislo_dokladu SET ucel = 'HOTOVE' WHERE poradi = 4"),
        Podvrh("trzba_shoda", "UPDATE cislo_dokladu SET pridelen = pridelen - 5 WHERE poradi = 2"),
        // QR: jiná část převodem, jiný celek, jiný čas „Zaplaceno“, číslo bez rezervace
        Podvrh("trzba_shoda", *noveCislo(ucel = "QR"), REZERVACE_7, vlozTrzbu(c(7), qr = 5_999)),
        Podvrh("trzba_shoda", *noveCislo(ucel = "QR"), REZERVACE_7, vlozTrzbu(c(7), castka = 9_999, qr = 6_000)),
        Podvrh(
            "trzba_shoda",
            *noveCislo(ucel = "QR", uzavren = CAS_ZALOHY + 1),
            REZERVACE_7,
            vlozTrzbu(c(7), qr = 6_000),
        ),
        Podvrh("trzba_shoda", *noveCislo(ucel = "QR"), vlozTrzbu(c(7), qr = 6_000)),
    )

    private val storna = listOf(
        Podvrh("storno_vazba", "UPDATE trzba SET puvodni_porad_cis = '0000000000' WHERE id = 4"),
        Podvrh("storno_vazba", "UPDATE trzba SET duvod_bez_vazby = 'JINE_ZARIZENI' WHERE id = 4"),
        Podvrh("storno_vazba", "UPDATE trzba SET puvodni_trzba_id = NULL WHERE id = 4"),
        Podvrh(
            "storno_vazba",
            "UPDATE trzba SET puvodni_trzba_id = NULL, duvod_bez_vazby = 'NECO' WHERE id = 4",
            navic = setOf("storno_tvar"),
        ),
        // storno storna
        Podvrh(
            "storno_vazba",
            *noveCislo(ucel = "STORNO"),
            vlozTrzbu(c(7), castka = -100, typ = "STORNO", puvodni = "4, NULL, ${c(4)}"),
        ),
        // přes zbytek prodeje 1 (10 000 − 5 000): s vazbou i bez vazby podle čísla prodeje
        Podvrh(
            "storno_soucet",
            *noveCislo(ucel = "STORNO"),
            vlozTrzbu(c(7), castka = -5_001, typ = "STORNO", puvodni = "1, NULL, ${c(1)}"),
        ),
        Podvrh(
            "storno_soucet",
            *noveCislo(ucel = "STORNO"),
            vlozTrzbu(c(7), castka = -5_001, typ = "STORNO", puvodni = "NULL, 'PRODEJ_NEDOSTUPNY', ${c(1)}"),
            navic = setOf("storno_tvar"), // prodej 1 existuje, takže „bez vazby“ je samo o sobě porušení
        ),
    )

    private val stavyTrzby = listOf(
        // bez jediného přijatého pokusu; s POK přijatého pokusu jiné tržby; s jiným POK, časem a příznakem test
        Podvrh(
            "trzba_potvrzena",
            "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$CIZI_POK', dat_prij = $CAS_ZALOHY WHERE id = 2",
        ),
        Podvrh(
            "trzba_potvrzena",
            "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = (SELECT pok FROM pokus_odeslani WHERE id = 1), " +
                "dat_prij = $CAS_ZALOHY WHERE id = 2",
            navic = setOf("pok_shoda"),
        ),
        Podvrh(
            "trzba_potvrzena",
            "UPDATE pokus_odeslani SET pok = '$CIZI_POK' WHERE id = 1",
            navic = setOf("pok_shoda"),
        ),
        Podvrh("trzba_potvrzena", "UPDATE trzba SET dat_prij = dat_prij + 1 WHERE id = 1"),
        Podvrh("trzba_potvrzena", "UPDATE pokus_odeslani SET test = 0 WHERE id = 1"),
        // POK produkčního tvaru v PLAYGROUNDu, shodně u tržby i pokusu
        Podvrh(
            "trzba_potvrzena",
            "UPDATE pokus_odeslani SET pok = substr(pok, 1, 36) || '-01' WHERE id = 1",
            "UPDATE trzba SET pok = substr(pok, 1, 36) || '-01' WHERE id = 1",
        ),
        // ODMITNUTA: poslední pokus s kódem 4, nedoručený, žádný, nebo odmítnutí není poslední
        Podvrh("trzba_odmitnuta", "UPDATE pokus_odeslani SET kod_chyby = 4 WHERE id = 3"),
        Podvrh("trzba_odmitnuta", "UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = 2"),
        Podvrh("trzba_odmitnuta", "UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = 4"),
        Podvrh("trzba_odmitnuta", vlozPokus(3, "'NEDORUCENO', 'SIT', NULL")),
    )

    private val pokusy = listOf(
        Podvrh("pokus_vysledek", "UPDATE pokus_odeslani SET duvod = 'TIMEOUT' WHERE id = 1"),
        Podvrh("pokus_vysledek", "UPDATE pokus_odeslani SET duvod = 'NECO' WHERE id = 2"),
        Podvrh("pokus_vysledek", "UPDATE pokus_odeslani SET duvod = 'PODPIS' WHERE id = 2"),
        Podvrh("pokus_vysledek", "UPDATE pokus_odeslani SET kod_chyby = 8 WHERE id = 3"),
        Podvrh("pokus_vysledek", "UPDATE pokus_odeslani SET kod_chyby = NULL WHERE id = 3"),
        Podvrh("pokus_vysledek", vlozPokus(2, "'DOCASNA_CHYBA', NULL, 5")),
        Podvrh("pokus_vysledek", vlozPokus(2, "'LOKALNI_CHYBA', NULL, NULL")),
        Podvrh("pokus_vysledek", vlozPokus(2, "'NEPLATNA_ODPOVED', 'SIT', NULL")),
        Podvrh("pokus_spoustec", "UPDATE pokus_odeslani SET spoustec = 'NECO' WHERE id = 2"),
        Podvrh("pokus_prvni", "UPDATE pokus_odeslani SET prvni_zaslani = 0 WHERE id = 1"),
        // první zaslání po pokusu, který zprávu neodeslal, je dál první (R24)
        Podvrh(
            "pokus_prvni",
            vlozPokus(4, "'LOKALNI_CHYBA', 'PODPIS', NULL", prvni = 1, uuid = 1),
            vlozPokus(4, "'NEDORUCENO', 'SIT', NULL", prvni = 0, uuid = 2),
        ),
        Podvrh("pokus_certifikat", "UPDATE certifikat SET platny_do = $CAS_ZALOHY + 600"),
        Podvrh("pokus_certifikat", "UPDATE certifikat SET platny_od = $CAS_ZALOHY + 1"),
    )

    private val ostatni = listOf(
        Podvrh("certifikat_alias", "UPDATE certifikat SET alias = 'eet-prod-' || substr(otisk_sha256, 1, 16)"),
        Podvrh("certifikat_alias", "UPDATE certifikat SET alias = 'eet-pg-0000000000000000'"),
        Podvrh("certifikat_der", "UPDATE certifikat SET der = zeroblob(400)"),
        // otisk a alias spolu sedí, ale patří jinému DER
        Podvrh(
            "certifikat_der",
            "UPDATE certifikat SET otisk_sha256 = '${"f".repeat(64)}', alias = 'eet-pg-${"f".repeat(16)}'",
        ),
        Podvrh("udalost_typ", "UPDATE udalost SET typ = 'NECO' WHERE id = 1"),
        Podvrh("uzaverka_navaznost", "UPDATE uzaverka SET trzba_po = 1"),
        Podvrh("uzaverka_navaznost", "UPDATE uzaverka SET trzba_do = 5"),
        Podvrh("uzaverka_navaznost", UZAVERKA_2.replace("OD", "0")), // překryv
        Podvrh("uzaverka_navaznost", UZAVERKA_2.replace("OD", "2")), // mezera
        Podvrh("vydana_poradi", "UPDATE vydana_uctenka SET poradi = 3 WHERE poradi = 2"),
        Podvrh("vydana_popis", "UPDATE vydana_uctenka SET popis_sortimentu = 'x' WHERE poradi = 2"),
        Podvrh(
            "vydana_popis",
            "INSERT INTO vydana_uctenka (trzba_id, poradi, kanal, cas) VALUES (4, 1, 'PDF', $CAS_ZALOHY)",
        ),
        // Data: jiný čas než ve sloupci (CHECK ho nehlídá), atribut navíc, jiné bajty téhož XML
        Podvrh("data_xml", "UPDATE trzba SET data_xml = ${lit(dataXml(c(2).trim('\''), 10_000))} || ' ' WHERE id = 2"),
        Podvrh(
            "data_xml",
            "UPDATE trzba SET data_xml = ${lit(dataXml(c(2).trim('\''), 10_000, datTrzby = CAS_ZALOHY - 60))} " +
                "WHERE id = 2",
        ),
        Podvrh(
            "data_xml",
            "UPDATE trzba SET data_xml = replace(data_xml, ' eic_popl', ' a=\"1\" eic_popl') WHERE id = 2",
        ),
        Podvrh("data_xml", "UPDATE trzba SET data_xml = replace(data_xml, '<v4:Data ', '<v4:Data  ') WHERE id = 2"),
    )

    /** Pravidla produkce: ověřený podpis odpovědi FS, `test = 0` a POK bez `-ff`. */
    private val produkce = listOf(
        Podvrh("trzba_potvrzena", "UPDATE pokus_odeslani SET podpis_overen = NULL WHERE id = 1"),
        Podvrh("trzba_potvrzena", "UPDATE pokus_odeslani SET podpis_overen = 0 WHERE id = 1"),
        Podvrh("trzba_potvrzena", "UPDATE pokus_odeslani SET test = 1 WHERE id = 1"),
        Podvrh(
            "trzba_potvrzena",
            "UPDATE pokus_odeslani SET pok = substr(pok, 1, 36) || '-FF' WHERE id = 1",
            "UPDATE trzba SET pok = substr(pok, 1, 36) || '-FF' WHERE id = 1",
        ),
        Podvrh("z_rady", "UPDATE pokladna SET cislo_zarizeni = 0"),
        Podvrh("certifikat_alias", "UPDATE certifikat SET alias = 'eet-pg-' || substr(otisk_sha256, 1, 16)"),
    )

    /** Každý podvrh odmítne očekávané pravidlo a žádné další než přiznané. */
    private fun over(podvrhy: List<Podvrh>, prostredi: EetEnvironment = EetEnvironment.PLAYGROUND): TestResult =
        sCore { _ ->
            val zaklad = fixturaDb(prostredi)
            val sqlKody = ValidatorEvidence.SQL_PRAVIDLA.map { it.kod }.toSet()
            val chyby = mutableListOf<String>()
            for (p in podvrhy) {
                val v = nactiPodvrh(zaklad, p.sql.toList(), prostredi) ?: return@sCore
                val ocekavana = setOf(p.pravidlo).filter { it in sqlKody }.toSet() + p.navic
                if (v.kod != "validator_${p.pravidlo}" || v.porusena != ocekavana) {
                    chyby += "${p.pravidlo} ${p.sql.last().take(120)}: ${v.kod}, porušena ${v.porusena}"
                }
            }
            assertEquals(emptyList(), chyby, "podvržené soubory neodhalené právě očekávaným pravidlem")
        }

    /** Úpravy, které evidenci nepoškodí, musí projít (jinak by podvrhy výše nic nedokazovaly). */
    private fun projde(vararg sql: String, cas: Long = CAS_ZALOHY): TestResult = sCore { _ ->
        val v = nactiPodvrh(fixturaDb(), sql.toList(), cas = cas) ?: return@sCore
        assertEquals(emptySet(), v.porusena)
        assertEquals("Ok", v.kod)
    }

    @Test
    fun souborBezUpravyProjde() = projde()

    /** Pomůcky podvrhů vkládají platné řádky: QR kombinovaná platba, vratka bez vazby, opakovaný pokus. */
    @Test
    fun platneVlozeneRadkyProjdou() = projde(
        *noveCislo(ucel = "QR", pridelen = CAS_ZALOHY - 60, uzavren = CAS_ZALOHY),
        REZERVACE_7,
        vlozTrzbu(c(7), qr = 6_000),
        *noveCislo(8, ucel = "STORNO"),
        vlozTrzbu(c(8), castka = -1_000, typ = "STORNO", puvodni = "NULL, 'JINE_ZARIZENI', 'Pokl-2/15#a'"),
        *noveCislo(9, ucel = "STORNO"),
        vlozTrzbu(c(9), castka = -5_000, typ = "STORNO", puvodni = "1, NULL, ${c(1)}"),
        vlozPokus(2, "'DOCASNA_CHYBA', NULL, 8"),
        vlozPokus(4, "'LOKALNI_CHYBA', 'PODPIS', NULL", prvni = 1, uuid = 2),
        vlozPokus(4, "'NEDORUCENO', 'SIT', NULL", prvni = 1, uuid = 3),
        UZAVERKA_2.replace("OD", "1"),
    )

    /** Hranice časů: přesně 5 min po záloze a `dat_prij` přesně 24 h po ukončení pokusu projdou. */
    @Test
    fun hraniceCasuProjdou() = projde(
        "UPDATE trzba SET vytvoreno = $MEZ_CASU",
        *datTrzby2(MEZ_CASU),
        "UPDATE pokus_odeslani SET dat_odesl = $MEZ_CASU, ukonceno = $MEZ_CASU WHERE id = 2",
        "UPDATE udalost SET cas = $MEZ_CASU",
        "UPDATE vydana_uctenka SET cas = $MEZ_CASU",
        "UPDATE cislo_dokladu SET uzavren = $MEZ_CASU, pridelen = $MEZ_CASU WHERE poradi = 5",
        "UPDATE certifikat SET importovan = $MEZ_CASU, platny_do = $MEZ_CASU + 601",
        "UPDATE uzaverka SET vytvoreno = $MEZ_CASU",
        "UPDATE pokus_odeslani SET dat_prij = ukonceno + 86400 WHERE id = 3",
    )

    /** Hodiny nového telefonu smí být nejvýš 5 min pozadu za zálohou; víc je vlastní výsledek, ne chyba obsahu. */
    @Test
    fun hodinyTelefonuPozaduPetMinutProjdou() = projde(cas = CAS_ZALOHY - 300)

    @Test
    fun hodinyTelefonuPozaduViceNezPetMinutOdmitne() = sCore { _ ->
        val v = nactiPodvrh(fixturaDb(), emptyList(), cas = CAS_ZALOHY - 301) ?: return@sCore
        assertEquals("HodinyTelefonu", v.kod)
    }

    @Test
    fun typyHodnot() = over(typy)

    @Test
    fun prostrediACisloZarizeni() = over(prostrediAZ)

    @Test
    fun casyPoZaloze() = over(casy)

    @Test
    fun ciselnaRada() = over(rada)

    @Test
    fun rezervaceQr() = over(rezervace)

    @Test
    fun trzbaProtiCisluDokladu() = over(trzbaACislo)

    @Test
    fun stornaAVratky() = over(storna)

    @Test
    fun potvrzenaAOdmitnuta() = over(stavyTrzby)

    @Test
    fun pokusyOdeslani() = over(pokusy)

    @Test
    fun certifikatUdalostUzaverkaVydaniData() = over(ostatni)

    @Test
    fun produkcniPodpisAPrijeti() = over(produkce, EetEnvironment.PRODUKCE)

    @Test
    fun kazdePravidloMaPodvrhNeboVyjimku() {
        val podvrhy = listOf(
            typy, prostrediAZ, casy, rada, rezervace, trzbaACislo, storna, stavyTrzby, pokusy, ostatni, produkce,
        )
        val kryta = (podvrhy.flatten() + ValidatorOpravyTest.PODVRHY).map { it.pravidlo }.toSet()
        val vyjimky = setOf("db_info", "pokladna_jedna", "certifikat_aktivni")
        val vsechna = PravidloValidatoru.entries.map { it.kod }.toSet() - "trzba_prostredi_z" // validátor ho nespouští
        assertEquals(emptySet(), vsechna - kryta - vyjimky, "pravidla bez podvrženého souboru")
        assertTrue(kryta.all { it in vsechna }, "podvrh odkazuje na neexistující pravidlo")
    }

    private companion object {
        /** POK platného tvaru, který v evidenci není. */
        /** Čas v roce 2100 a v roce 2025 (mimo 2026–2099). */
        const val ROK_MIMO = 4_200_000_000L
        const val PRED_ROKEM = 1_700_000_000L

        const val CIZI_POK = "aaaaaaaa-0000-4000-8000-000000000000-ff"

        const val REZERVACE_7 =
            "INSERT INTO rezervace_qr (porad_cis, castka_qr, celkem) VALUES ('2700000007', 6000, 10000)"

        /** Druhá uzávěrka (OD, 4]; součty jen vyhovují CHECK. */
        const val UZAVERKA_2 = "INSERT INTO uzaverka (vytvoreno, trzba_po, trzba_do, cas_od, cas_do, pocet_prodeju, " +
            "pocet_storen, prodej_hotove, prodej_qr, storno_hotove, storno_prevod, vratky_bez_vazby, " +
            "pocet_propadlych, eet_potvrzeno, eet_ceka, eet_odmitnuto, fronta_ceka, fronta_odmitnuto, fronta_po24h, " +
            "fronta_po48h, verze) VALUES ($CAS_ZALOHY, OD, 4, $CAS_ZALOHY, $CAS_ZALOHY, 2, 1, 20000, 0, -5000, 0, 0, " +
            "0, 0, 2, 1, 2, 1, 0, 0, 1)"

        /** Tržba 2 konzistentně v čase [cas] (sloupec, Data i číslo). */
        fun datTrzby2(cas: Long) = arrayOf(
            "UPDATE trzba SET dat_trzby = $cas, data_xml = ${lit(dataXml("2700000002", 10_000, datTrzby = cas))} " +
                "WHERE id = 2",
            "UPDATE cislo_dokladu SET pridelen = $cas WHERE poradi = 2",
        )
    }
}
