package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.mazani.CAS_MAZANI
import cz.ok3nko.pokladna.core.mazani.DEN
import cz.ok3nko.pokladna.core.mazani.TokMazani
import cz.ok3nko.pokladna.core.mazani.celyRok
import cz.ok3nko.pokladna.core.mazani.dvaRoky
import cz.ok3nko.pokladna.core.mazani.exportRoku
import cz.ok3nko.pokladna.core.mazani.prijatyProdej
import cz.ok3nko.pokladna.core.mazani.prodejV
import cz.ok3nko.pokladna.core.mazani.zacatekRoku
import cz.ok3nko.pokladna.core.mazani.zalozV1
import cz.ok3nko.pokladna.core.model.StavPokusu
import kotlinx.coroutines.test.TestResult
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Validátor zálohy po ročním mazání (docs/48 kap. 4.2): skutečně smazaný rok projde, podvržené audity `ROCNI_MAZANI`
 * odmítne právě pravidlo `rocni_mazani`. Základ je DB po celém toku mazání roku 2026.
 */
class ValidatorMazaniTest {
    private fun poMazani(): ByteArray = fixturaDb { t ->
        vlozCertifikat(t)
        t.dvaRoky()
        t.exportRoku(2026)
        TokMazani(t, 2026, CAS_MAZANI).cele()
    }

    private suspend fun kod(zaklad: ByteArray, vararg sql: String): String? =
        nactiPodvrh(zaklad, sql.toList())?.let { v -> if (v.porusena.isEmpty()) v.kod else "${v.kod} ${v.porusena}" }

    @Test
    fun zalohaPoMazaniProjde() = sCore { _ ->
        val kod = kod(
            poMazani(),
            // oba tvary opravy kombinované platby, i ke smazanému prodeji
            vlozUdalost("OPRAVA_PLATBY", "hotovost;zaevidovano=2700000001;puvodni=2600000001"),
            vlozUdalost("OPRAVA_PLATBY", "hotovost;zaevidovano=2600000002;puvodni=2600000001"),
        ) ?: return@sCore
        assertEquals("Ok", kod)
    }

    @Test
    fun podvrzeneAuditySeOdmitnou(): TestResult = sCore { _ ->
        val zaklad = poMazani()
        val chyby = mutableListOf<String>()
        for (p in PODVRHY) {
            // bez auditů QR po restartu: k číslům smazaného roku by podvrh odmítlo už dřívější qr_restart_vazba
            val kod = kod(zaklad, "DELETE FROM udalost WHERE typ = '$QR'", *p.sql) ?: return@sCore
            if (kod != "validator_rocni_mazani") chyby += "$kod: ${p.sql.joinToString(" / ")}"
        }
        assertEquals(emptyList(), chyby)
    }

    /**
     * Detail auditu jako BLOB zálohu také odmítne. Android BLOB jako text nepřečte (výjimka kurzoru), místo kódu
     * pravidla proto vrátí obecnou chybu; jednotlivá pravidla se tu zvlášť nespouštějí ze stejného důvodu.
     */
    @Test
    fun auditJakoBlob() = sCore { _ ->
        val sql = "UPDATE udalost SET detail = CAST(detail AS BLOB) WHERE $HOTOVO"
        val podvrh = listOf("DELETE FROM udalost WHERE typ = '$QR'", sql)
        val zip = zipPodvrhu(poMazani(), podvrh, EetEnvironment.PLAYGROUND) ?: return@sCore
        val (v, novy) = nactiDoNovehoTelefonu(zip)
        platforma.smaz(novy)
        val ceka = if (platforma.nazev.startsWith("Android")) "Chyba" else "validator_rocni_mazani"
        assertEquals(ceka, kodVysledku(v))
    }

    /** Bez jakékoli řady po smazaném roce (jinak prázdná evidence). */
    @Test
    fun chybiPozdejsiRada() = sCore { _ ->
        val zaklad = fixturaDb { t ->
            vlozCertifikat(t)
            t.pokladna()
        }
        assertEquals("Ok", kod(zaklad) ?: return@sCore)
        assertEquals("validator_rocni_mazani", kod(zaklad, *DVOJICE_2026))
    }

    /**
     * Podmínka bezpečáka: DB v1 mazat neuměla, stejná dvojice auditů (i shodná evidence) je ve v1 podvrh. Kód umí
     * v2, bez ověřené verze zdroje by dvojice prošla a po migraci na v2 by platila.
     */
    @Test
    fun zalohaV1NesmiMitRocniMazani() = sCore { _ ->
        val evidence: (TestDb) -> Unit = { t ->
            vlozCertifikat(t)
            t.pokladna()
            t.prijatyProdej(2027)
        }
        assertEquals("Ok", kod(fixturaDb(priprava = evidence), *DVOJICE_2026) ?: return@sCore, "ve v2 platná")
        assertEquals("Ok", kodV1(evidence), "v1 bez auditu")
        val sDvojici: (TestDb) -> Unit = { t ->
            evidence(t)
            DVOJICE_2026.forEach { t.sql(it) }
        }
        assertEquals("validator_rocni_mazani", kodV1(sDvojici))
        // i jediný záznam v jakémkoli tvaru
        for (detail in listOf("hotovo;rok=2099;trzeb=0;cisel=0;rady=0:0", "rok=2026;trzba_max=1", "x")) {
            val kod = kodV1 { t ->
                evidence(t)
                t.sql(vlozUdalost("ROCNI_MAZANI", detail))
            }
            assertEquals("validator_rocni_mazani", kod, detail)
        }
    }

    /** Načtení zálohy z vydané v1 kódem se skutečnou v2. */
    private suspend fun kodV1(napln: (TestDb) -> Unit): String {
        val a = platforma.novyAdresar()
        try {
            zalozV1(a, parametry(EetEnvironment.PLAYGROUND), napln)
            val (v, novy) = nactiDoNovehoTelefonu(zabalDb(a, schema = 1))
            platforma.smaz(novy)
            return kodVysledku(v)
        } finally {
            platforma.smaz(a)
        }
    }

    /** U čísel smazaného roku se existence nevyžaduje, tvar, jediný závěr a pozdější čísla ano. */
    @Test
    fun vazbaQrPoRestartu() = sCore { _ ->
        val zaklad = poMazani()
        assertEquals("Ok", kod(zaklad, vlozUdalost(QR, "odmitnuto;puvodni=2600000099")) ?: return@sCore)
        assertEquals("Ok", kod(zaklad, vlozUdalost(QR, "porad=2600000098;puvodni=2600000099")))
        val vadne = "validator_qr_restart_vazba [qr_restart_vazba]"
        for (detail in listOf(
            "odmitnuto;puvodni=2700000099",
            "zaplaceno;porad=2700000099",
            "porad=2700000099;puvodni=2600000099",
            "porad=2600000098;puvodni=2700000099",
            "odmitnuto;puvodni=260000009",
        )) {
            assertEquals(vadne, kod(zaklad, vlozUdalost(QR, detail)), detail)
        }
        val dvakrat = vlozUdalost(QR, "odmitnuto;puvodni=2600000099")
        assertEquals(vadne, kod(zaklad, dvakrat, dvakrat), "dva závěry")
        // text za NUL: length(), substr() i GLOB na něm končí
        for (detail in listOf(
            "odmitnuto;puvodni=2600000099",
            "zaplaceno;porad=2600000099",
            "porad=2600000098;puvodni=2600000099",
        )) {
            val vloz = vlozUdalost(QR, detail)
            assertEquals("Ok", kod(zaklad, vloz), detail)
            val nul = "UPDATE udalost SET detail = detail || char(0) || 'x' WHERE id = (SELECT max(id) FROM udalost)"
            assertEquals(vadne, kod(zaklad, vloz, nul), "$detail + NUL")
        }
    }

    /**
     * V PRODUKCI pozdější rok doloží jen přijetí s ověřeným podpisem odpovědi FS, v playgroundu i neověřené. Tržba
     * bez jediného ověřeného přijetí neprojde už dřívějšími pravidly, podvrh proto má dvě: ověřené posunuté do
     * mazaného roku a neověřené z roku následujícího.
     */
    @Test
    fun produkceChceOverenyPodpis() = sCore { _ ->
        val posun = "SET dat_prij = ${zacatekRoku(2027) - 1}"
        val overeneDoMazanehoRoku = arrayOf(
            "UPDATE pokus_odeslani $posun WHERE stav = 'PRIJATO' AND podpis_overen = 1",
            "UPDATE trzba $posun WHERE dat_prij IS NOT NULL",
        )
        for (prostredi in listOf(EetEnvironment.PLAYGROUND, EetEnvironment.PRODUKCE)) {
            val zaklad = fixturaDb(prostredi) { t ->
                vlozCertifikat(t)
                t.celyRok(2026)
                val cas = zacatekRoku(2027) + DEN
                val id = t.prodejV(2027, cas)
                // opakované zaslání: FS vrátí týž POK
                val prvni = t.pokus(id)
                val pok = t.pokProstredi(t.uuid(prvni))
                t.ukonci(prvni, StavPokusu.PRIJATO, pok = pok, datPrij = cas, podpisOveren = null)
                t.ukonci(t.pokus(id), StavPokusu.PRIJATO, pok = pok, datPrij = cas + 5, podpisOveren = 1)
                t.db.trzbaQueries.potvrdit(pok, cas + 5, id)
                t.exportRoku(2026)
                TokMazani(t, 2026, CAS_MAZANI).cele()
            }
            suspend fun kod(vararg sql: String) = nactiPodvrh(zaklad, sql.toList(), prostredi, CAS_MAZANI)?.kod
            assertEquals("Ok", kod() ?: return@sCore, "$prostredi")
            val ceka = if (prostredi == EetEnvironment.PRODUKCE) "validator_rocni_mazani" else "Ok"
            assertEquals(ceka, kod(*overeneDoMazanehoRoku), "$prostredi")
        }
    }

    companion object {
        private const val QR = "QR_PO_RESTARTU"
        private const val OPRAVNENI = "typ = 'ROCNI_MAZANI' AND detail LIKE 'rok=%'"
        private const val HOTOVO = "typ = 'ROCNI_MAZANI' AND detail LIKE 'hotovo%'"

        private fun audit(detail: String, cas: Long = CAS_MAZANI) =
            "INSERT INTO udalost (cas, typ, detail) VALUES ($cas, 'ROCNI_MAZANI', '$detail')"

        private fun dvojice(rok: Int, cas: Long = CAS_MAZANI) = arrayOf(
            audit("rok=$rok;trzba_max=1", cas),
            audit("hotovo;rok=$rok;trzeb=0;cisel=1;rady=0:1", cas),
        )

        private val DVOJICE_2026 = dvojice(2026)

        private fun p(vararg sql: String) = Podvrh("rocni_mazani", *sql)

        private fun rok(rok: Int) = arrayOf(
            "UPDATE udalost SET detail = replace(detail, 'rok=2026', 'rok=$rok') WHERE typ = 'ROCNI_MAZANI'",
        )

        internal val PODVRHY: List<Podvrh> = listOf(
            // rok v budoucnu, rok auditu, rok s daty
            p(*rok(2099)),
            p(*rok(2098), "UPDATE udalost SET cas = ${zacatekRoku(2099) + 1} WHERE typ = 'ROCNI_MAZANI'"),
            p(*rok(2027)),
            p(audit("hotovo;rok=2099;trzeb=1;cisel=1;rady=0:1")),
            // čas auditu mimo rozsah a rok auditu = mazaný rok
            p("UPDATE udalost SET cas = ${Long.MAX_VALUE} WHERE $HOTOVO"),
            p("UPDATE udalost SET cas = ${zacatekRoku(2027) - 1} WHERE $OPRAVNENI"),
            // první sekunda po rozsahu casy_rok (rok 2100)
            p("UPDATE udalost SET cas = 4102444800 WHERE typ = 'ROCNI_MAZANI'"),
            // jen jeden z dvojice, různé roky, cizí záznam mezi nimi, prohozené pořadí
            p("DELETE FROM udalost WHERE $HOTOVO"),
            p("DELETE FROM udalost WHERE $OPRAVNENI"),
            p("UPDATE udalost SET detail = replace(detail, 'rok=2026', 'rok=2025') WHERE $HOTOVO"),
            p(
                "UPDATE udalost SET id = id + 1 WHERE $HOTOVO",
                "INSERT INTO udalost (id, cas, typ) SELECT id + 1, cas, 'MIGRACE' FROM udalost WHERE $OPRAVNENI",
            ),
            p(
                "UPDATE udalost SET id = id + 2 WHERE $OPRAVNENI",
                "UPDATE udalost SET id = id - 0 WHERE $HOTOVO",
            ),
            // opakovaný a sestupný rok
            p(*dvojice(2026)),
            p(*dvojice(2025)),
            // tvary
            p("UPDATE udalost SET detail = detail || ';x' WHERE $OPRAVNENI"),
            p("UPDATE udalost SET detail = detail || char(0) WHERE $OPRAVNENI"),
            p("UPDATE udalost SET detail = detail || char(10) WHERE $HOTOVO"),
            p("UPDATE udalost SET detail = 'hotovo;rok=2026;trzeb=1;cisel=1' WHERE $HOTOVO"),
            p("UPDATE udalost SET detail = 'hotovo;rok=2026;trzeb=01;cisel=1;rady=0:1' WHERE $HOTOVO"),
            p("UPDATE udalost SET detail = NULL WHERE $HOTOVO"),
            // zbylá řada smazaného roku
            p("INSERT INTO ciselna_rada (rok, zarizeni, posledni) VALUES (2026, 0, 0)"),
            // FS pozdější rok nepotvrdila: všechna přijetí jsou ještě z mazaného roku
            p(
                "UPDATE trzba SET dat_prij = ${zacatekRoku(2027) - 1} WHERE dat_prij IS NOT NULL",
                "UPDATE pokus_odeslani SET dat_prij = ${zacatekRoku(2027) - 1} WHERE dat_prij IS NOT NULL",
            ),
        )
    }
}
