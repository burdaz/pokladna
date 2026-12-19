package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.sCore
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pravidla validátoru doplněná po review (docs/43 kap. 2.7): každý podvrh odmítne právě očekávané pravidlo a žádné
 * další než přiznané ([Podvrh.navic]). Skutečné zálohy z provozu tato pravidla projdou ([ObnovaProvozTest]).
 */
class ValidatorOpravyTest {
    @Test
    fun doplnenaPravidlaOdmitajiPodvrhy() = sCore { _ ->
        val zaklad = fixturaDb()
        val sqlKody = ValidatorEvidence.SQL_PRAVIDLA.map { it.kod }.toSet()
        val chyby = mutableListOf<String>()
        for (p in PODVRHY) {
            val v = nactiPodvrh(zaklad, p.sql.toList()) ?: return@sCore
            val ocekavana = setOf(p.pravidlo).filter { it in sqlKody }.toSet() + p.navic
            if (v.kod != "validator_${p.pravidlo}" || v.porusena != ocekavana) {
                chyby += "${p.pravidlo} ${p.sql.last().take(120)}: ${v.kod}, porušena ${v.porusena}"
            }
        }
        assertEquals(emptyList(), chyby, "podvržené soubory neodhalené právě očekávaným pravidlem")
    }

    /** Čítač se smí lišit od největšího `id` jen o rezervu; v provozu je roven. */
    @Test
    fun citacBlizkoMaximaProjde() = projde("UPDATE sqlite_sequence SET seq = seq + 1000 WHERE name = 'udalost'")

    /** Řez `pokus=` nad posledním pokusem odmítne i `ZASAH_BLOKACE` a `ZASAH_ODMITNUTA`; do maxima projdou. */
    @Test
    fun rezDoMaximaPokusuProjde() = projde(
        vlozUdalost("ZASAH_BLOKACE", "blokace=CERTIFIKAT_ODMITNUT;zdroj=X;pokus=1;verze=1"),
        vlozUdalost("ZASAH_ODMITNUTA", "trzba=3;pokus=3"),
    )

    @Test
    fun potvrzeniCasuDoMaximaProjde() = projde(
        vlozUdalost("NEVEROHODNY_CAS", "potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=1;idT=1;idC=1"),
    )

    /** Audit z roku 1970 (špatné hodiny) zálohu neznemožní: `udalost.cas`, `pokus.ukonceno`, `uzavren` jen varují. */
    @Test
    fun auditZRoku1970ZalohuNeznemozni() = projde(
        "UPDATE udalost SET cas = 0 WHERE id = 1",
        "INSERT INTO udalost (cas, typ, detail) VALUES (0, 'NEVEROHODNY_CAS', 'duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=0')",
        "UPDATE pokus_odeslani SET ukonceno = 0 WHERE id = 2",
        "UPDATE cislo_dokladu SET uzavren = 0 WHERE poradi = 5",
    )

    /** Vratka JINE_ZARIZENI k číslu, které tento telefon vydá sám až později (po volbě Z), je platná. */
    @Test
    fun vratkaKPozdejiVydanemuCisluProjde() = projde(
        *noveCislo(7, ucel = "STORNO"),
        vlozTrzbu(c(7), castka = -100, typ = "STORNO", puvodni = "NULL, 'JINE_ZARIZENI', ${c(8)}"),
        *noveCislo(8),
        vlozTrzbu(c(8)),
    )

    private fun projde(vararg sql: String): TestResult = sCore { _ ->
        val v = nactiPodvrh(fixturaDb(), sql.toList()) ?: return@sCore
        assertEquals("Ok", v.kod, "${v.porusena}")
    }

    internal companion object {
        /** Podvrhy doplněných pravidel; vedle [ValidatorEvidenceTest] je potřebuje test pokrytí pravidel. */
        val PODVRHY: List<Podvrh> = listOf(
            Podvrh("sekvence", "UPDATE sqlite_sequence SET seq = 5000000 WHERE name = 'udalost'"),
            Podvrh("sekvence", "UPDATE sqlite_sequence SET seq = 9223372036854775807 WHERE name = 'trzba'"),
            Podvrh(
                "neverohodny_cas_id",
                vlozUdalost("NEVEROHODNY_CAS", "potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=1;idT=999999999;idC=1"),
            ),
            Podvrh(
                "neverohodny_cas_id",
                vlozUdalost("NEVEROHODNY_CAS", "potvrzeno;duvod=PRED_POSLEDNIM_ZAZNAMEM;ted=1;idT=1;idC=999999999"),
            ),
            Podvrh(
                "pok_shoda",
                "UPDATE pokus_odeslani SET stav = 'PRIJATO', duvod = NULL, " +
                    "pok = (SELECT pok FROM trzba WHERE id = 1), " +
                    "dat_prij = $CAS_ZALOHY, test = 1, podpis_overen = 1 WHERE id = 2",
                "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = (SELECT pok FROM trzba WHERE id = 1), " +
                    "dat_prij = $CAS_ZALOHY WHERE id = 2",
            ),
            Podvrh(
                "texty_znaky",
                "UPDATE polozka SET nazev = 'a' || char(1) WHERE rowid = (SELECT min(rowid) FROM polozka)",
            ),
            Podvrh("export_maxima", "UPDATE export_dat SET udalost_max = 999999999"),
            Podvrh(
                "cislo_rok",
                "INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES (2099, 0, 1)",
                "INSERT INTO cislo_dokladu (porad_cis, rok, zarizeni, poradi, ucel, stav, pridelen, uzavren) " +
                    "VALUES (${c(1, rok = 2099)}, 2099, 0, 1, 'HOTOVE', 'POUZITO', $CAS_ZALOHY, $CAS_ZALOHY)",
                vlozTrzbu(c(1, rok = 2099)),
            ),
            Podvrh(
                "trzba_id",
                *noveCislo(),
                vlozTrzbu(c(7), id = "-1", data = dataXml("2700000007", 10_000, datTrzby = CAS_ZALOHY)),
            ),
            Podvrh("cislo_bez_trzby", *noveCislo()),
            Podvrh(
                "trzba_prijato",
                "UPDATE trzba SET stav_eet = 'CEKA', pok = NULL, dat_prij = NULL WHERE id = 1",
                navic = setOf("pok_shoda"),
            ),
            Podvrh(
                "storno_tvar",
                *noveCislo(ucel = "STORNO"),
                vlozTrzbu(
                    c(7),
                    castka = -100,
                    typ = "STORNO",
                    puvodni = "NULL, 'PRODEJ_NEDOSTUPNY', '=HYPERLINK(\"x\")' || char(10)",
                ),
            ),
            Podvrh(
                "storno_tvar",
                *noveCislo(ucel = "STORNO"),
                vlozTrzbu(c(7), castka = -5_000, typ = "STORNO", puvodni = "NULL, 'PRODEJ_NEDOSTUPNY', ${c(1)}"),
            ),
            Podvrh(
                "udalost_cert_rez",
                vlozUdalost("CERTIFIKAT_AKTIVACE", "id=1;predchozi=-;zmena=ZNOVU;pokus=999999999"),
            ),
            Podvrh("udalost_cert_rez", vlozUdalost("ZASAH_BLOKACE", "blokace=CERTIFIKAT_ODMITNUT;pokus=999999999")),
            Podvrh("udalost_cert_rez", vlozUdalost("ZASAH_ODMITNUTA", "trzba=1;pokus=999999999")),
            Podvrh("qr_restart_vazba", vlozUdalost("QR_PO_RESTARTU", "porad=2700000001;puvodni=9999999999")),
            Podvrh(
                "typeof_ostatni",
                "UPDATE polozka SET cena_jednotkova = 'abc' WHERE trzba_id = 2",
            ),
            Podvrh(
                "typeof_ostatni",
                "UPDATE rezervace_polozka SET cena_celkem = 'abc'",
            ),
        )
    }
}
