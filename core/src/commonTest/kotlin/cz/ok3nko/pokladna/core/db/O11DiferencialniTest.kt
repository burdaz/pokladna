package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * O11 [F2], bz 5 (docs/28 kap. 3.3): diferenciální test „staré schéma (CHECK, `origin/main` 61bf5ab) × nové
 * (vyměnitelné triggery)“. Staré DDL ([STARY_POKUS_DDL] …) rozšířené jen o nové literály (O9, O12, N11, fronta)
 * je orákulum;
 * nová tabulka vznikne ze `sqlite_master` čerstvé DB s přesunutými triggery (ostatní triggery a FK se nekopírují,
 * aby se porovnávalo jen to, co se přesunulo). Náhodné řádky (pevné semínko) INSERT i UPDATE musí v obou dopadnout
 * stejně – přijetí i odmítnutí, a po přijetí stejný obsah řádku.
 *
 * Doba běhu na iOS (řádově desítky sekund) závisí na tichém loggeru SQLiteru (`TichyLoggerSqliteru`):
 * s výchozím loggerem SQLiter symbolizuje stack trace každé záměrné chyby a test trvá přes 1000 s
 * a vyrobí stovky MB výstupu. Takové zpomalení signalizuje návrat výchozího loggeru.
 */
class O11DiferencialniTest {

    private val nahradyPokusu = listOf(
        "'TELO_PRILIS_VELKE'))," to "'TELO_PRILIS_VELKE', 'PRED_ODESLANIM', 'PODPIS_NEOVEREN')),",
        "'SESTAVENI', 'ZASTARALA'), 0)" to "'SESTAVENI', 'ZASTARALA', 'PRED_ODESLANIM'), 0)",
        "'OVERENI_V_OSTREM'), 0)" to "'OVERENI_V_OSTREM', 'PODPIS_NEOVEREN'), 0)",
        "'UZAVERKA'))" to "'UZAVERKA', 'CERTIFIKAT'))",
    )
    private val nahradyUdalosti = listOf(
        "'QR_PO_RESTARTU'))" to "'QR_PO_RESTARTU', 'OVERENI_SPOJENI', 'ROCNI_MAZANI', 'NESHODA_SCHEMATU'))",
    )

    @Test
    fun pokus() = sDb { t ->
        val stary = "stary_pokus"
        val novy = "novy_pokus"
        pripravDvojici(t, rozsirStareDdl(STARY_POKUS_DDL, nahradyPokusu), "pokus_odeslani", stary, novy)
        val r = Random(20261214)
        val sloupce = "id, trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, certifikat_id, stav, duvod, " +
            "kod_chyby, pok, dat_prij, test, ukonceno"

        // UUID podle id: stejný v obou tabulkách, jedinečný v každé
        fun radek(id: Long, s: String, z: Map<String, String>): String {
            val u = "'" + id.toString().padStart(36, '0') + "'"
            return "INSERT INTO $s ($sloupce) VALUES ($id, 1, $u, 1, 1, ${z["spoustec"]}, 1, ${z["stav"]}, " +
                "${z["duvod"]}, ${z["kod_chyby"]}, ${z["pok"]}, ${z["dat_prij"]}, ${z["test"]}, ${z["ukonceno"]})"
        }
        var prijato = 0
        var odmitnuto = 0
        // tester: každá fáze (INSERT, UPDATE) zvlášť musí mít přijetí i odmítnutí
        val vInsert = IntArray(2)
        val vUpdate = IntArray(2)
        val zInsert = mutableListOf<String>()
        val zUpdate = mutableListOf<String>()
        t.db.transaction {
            // INSERT: náhodné kombinace (i mimo výčty, NULL, malá písmena, text v kod_chyby)
            for (i in 1L..1500L) {
                val z = nahodnyPokus(r)
                val v = porovnej(t, radek(i, stary, z), radek(i, novy, z), stary, novy, "id = $i", zInsert)
                if (v) prijato++ else odmitnuto++
                vInsert[if (v) 0 else 1]++
            }
            // UPDATE: platný běžící pokus, pak náhodné SET (jako ukoncit / naLokalniChybu / přímé SQL)
            for (i in 10_001L..11_500L) {
                val zaklad = mapOf(
                    "spoustec" to "'PRODEJ'",
                    "stav" to "'PROBIHA'",
                    "duvod" to "NULL",
                    "kod_chyby" to "NULL",
                    "pok" to "NULL",
                    "dat_prij" to "NULL",
                    "test" to "NULL",
                    "ukonceno" to "NULL",
                )
                t.sql(radek(i, stary, zaklad))
                t.sql(radek(i, novy, zaklad))
                val z = nahodnyPokus(r)
                val sady = z.keys.filter { r.nextInt(3) != 0 }.ifEmpty { listOf("stav") }
                val set = sady.joinToString { "$it = ${z.getValue(it)}" }
                val v = porovnej(
                    t,
                    "UPDATE $stary SET $set WHERE id = $i",
                    "UPDATE $novy SET $set WHERE id = $i",
                    stary,
                    novy,
                    "id = $i",
                    zUpdate,
                )
                if (v) prijato++ else odmitnuto++
                vUpdate[if (v) 0 else 1]++
            }
        }
        // test musí pokrýt obě strany (jinak by shoda nic neříkala)
        assertTrue(prijato > 300 && odmitnuto > 300, "přijato $prijato, odmítnuto $odmitnuto")
        assertTrue(vInsert.all { it > 100 }, "INSERT přijato/odmítnuto ${vInsert.toList()}")
        assertTrue(vUpdate.all { it > 100 }, "UPDATE přijato/odmítnuto ${vUpdate.toList()}")
        // spoustec náhodná data skoro vždy maskuje jiná chyba řádku – vyčerpávající varianta níže (pokusVycerpavajici)
        val triggery = listOf("duvod pokusu mimo vycet", "vysledek pokusu je nekonzistentni")
        pokryto("INSERT", zInsert, triggery, 20)
        pokryto("UPDATE", zUpdate, triggery, 20)
    }

    /**
     * Tester: vyčerpávající diferenciál pokusu – každý spouštěč na jinak platném řádku a každá kombinace
     * stav × duvod × kod_chyby (pok, dat_prij, test, ukonceno konzistentní se stavem, aby rozhodla přesunutá
     * pravidla, ne stabilní CHECK), pro INSERT i UPDATE z běžícího pokusu.
     */
    @Test
    fun pokusVycerpavajici() = sDb { t ->
        val stary = "stary_pokus"
        val novy = "novy_pokus"
        pripravDvojici(t, rozsirStareDdl(STARY_POKUS_DDL, nahradyPokusu), "pokus_odeslani", stary, novy)
        val sloupce = "id, trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, certifikat_id, stav, duvod, " +
            "kod_chyby, pok, dat_prij, test, ukonceno"
        val stavy = StavPokusu.entries.map { "'${it.kod}'" } + listOf("'JINY'", "NULL", "'probiha'")
        val duvody = DuvodPokusu.entries.map { "'${it.kod}'" } + listOf("NULL", "'JINY'", "'timeout'", "''", "7")
        val kody = listOf("NULL", "-1000", "-999", "-500", "-1", "0", "1", "3", "4", "7", "8", "9", "999", "'8'", "'x'")
        val spoustece = Spoustec.entries.map { "'${it.kod}'" } + listOf("'JINY'", "NULL", "'prodej'", "''", "1")

        fun doplnky(stav: String): Map<String, String> {
            val prij = stav == "'PRIJATO'"
            return mapOf(
                "pok" to if (prij) "'${"p".repeat(39)}'" else "NULL",
                "dat_prij" to if (prij) "1" else "NULL",
                "test" to if (prij) "1" else "NULL",
                "ukonceno" to if (stav == "'PROBIHA'") "NULL" else "1",
            )
        }

        fun vloz(id: Long, s: String, spoustec: String, stav: String, duvod: String, kod: String): String {
            val u = "'" + id.toString().padStart(36, '0') + "'"
            val d = doplnky(stav)
            return "INSERT INTO $s ($sloupce) VALUES ($id, 1, $u, 1, 1, $spoustec, 1, $stav, $duvod, $kod, " +
                "${d["pok"]}, ${d["dat_prij"]}, ${d["test"]}, ${d["ukonceno"]})"
        }
        val kombinace = stavy.flatMap { s -> duvody.flatMap { d -> kody.map { k -> Triple(s, d, k) } } }
        val vysledky = mutableMapOf<String, IntArray>()
        val zpravy = mutableMapOf<String, MutableList<String>>()
        var id = 0L
        t.db.transaction {
            for (faze in listOf("INSERT", "UPDATE")) {
                val v = vysledky.getOrPut(faze) { IntArray(2) }
                val z = zpravy.getOrPut(faze) { mutableListOf() }

                fun porovnejRadek(spoustec: String, stav: String, duvod: String, kod: String) {
                    id++
                    val ok = if (faze == "INSERT") {
                        porovnej(
                            t,
                            vloz(id, stary, spoustec, stav, duvod, kod),
                            vloz(id, novy, spoustec, stav, duvod, kod),
                            stary,
                            novy,
                            "id = $id",
                            z,
                        )
                    } else {
                        t.sql(vloz(id, stary, "'PRODEJ'", "'PROBIHA'", "NULL", "NULL"))
                        t.sql(vloz(id, novy, "'PRODEJ'", "'PROBIHA'", "NULL", "NULL"))
                        val d = doplnky(stav)
                        val set = "spoustec = $spoustec, stav = $stav, duvod = $duvod, kod_chyby = $kod, " +
                            "pok = ${d["pok"]}, dat_prij = ${d["dat_prij"]}, test = ${d["test"]}, " +
                            "ukonceno = ${d["ukonceno"]}"
                        porovnej(
                            t,
                            "UPDATE $stary SET $set WHERE id = $id",
                            "UPDATE $novy SET $set WHERE id = $id",
                            stary,
                            novy,
                            "id = $id",
                            z,
                        )
                    }
                    v[if (ok) 0 else 1]++
                }
                for (sp in spoustece) porovnejRadek(sp, "'PROBIHA'", "NULL", "NULL")
                for ((s, d, k) in kombinace) porovnejRadek("'PRODEJ'", s, d, k)
            }
        }
        for ((faze, v) in vysledky) {
            assertTrue(v.all { it > 100 }, "$faze přijato/odmítnuto ${v.toList()}")
            // 5 cizích spouštěčů ('JINY', NULL, 'prodej', '', 1) na jinak platném řádku
            pokryto(faze, zpravy.getValue(faze), listOf("spoustec pokusu mimo vycet"), 5)
            pokryto(
                faze,
                zpravy.getValue(faze),
                listOf("duvod pokusu mimo vycet", "vysledek pokusu je nekonzistentni"),
                100,
            )
        }
        assertEquals(setOf("INSERT", "UPDATE"), vysledky.keys)
    }

    @Test
    fun udalost() = sDb { t ->
        pripravDvojici(
            t,
            rozsirStareDdl(STARA_UDALOST_DDL, nahradyUdalosti),
            "udalost",
            "stara_udalost",
            "nova_udalost",
        )
        val r = Random(7)
        val typy = TypUdalosti.entries.map { "'${it.kod}'" } + listOf("'JINY'", "NULL", "'migrace'", "''", "1")
        var prijato = 0
        var prijatoU = 0
        val zInsert = mutableListOf<String>()
        val zUpdate = mutableListOf<String>()
        t.db.transaction {
            for (i in 1L..400L) {
                val typ = typy[r.nextInt(typy.size)]
                val v = porovnej(
                    t,
                    "INSERT INTO stara_udalost (id, cas, typ) VALUES ($i, 1, $typ)",
                    "INSERT INTO nova_udalost (id, cas, typ) VALUES ($i, 1, $typ)",
                    "stara_udalost",
                    "nova_udalost",
                    "id = $i",
                    zInsert,
                )
                if (v) prijato++
            }
            for (i in 1_001L..1_400L) {
                t.sql("INSERT INTO stara_udalost (id, cas, typ) VALUES ($i, 1, 'MIGRACE')")
                t.sql("INSERT INTO nova_udalost (id, cas, typ) VALUES ($i, 1, 'MIGRACE')")
                val typ = typy[r.nextInt(typy.size)]
                val v = porovnej(
                    t,
                    "UPDATE stara_udalost SET typ = $typ WHERE id = $i",
                    "UPDATE nova_udalost SET typ = $typ WHERE id = $i",
                    "stara_udalost",
                    "nova_udalost",
                    "id = $i",
                    zUpdate,
                )
                if (v) prijatoU++
            }
        }
        assertTrue(prijato in 100..399, "přijato $prijato")
        // tester: i UPDATE musí pokrýt přijetí i odmítnutí
        assertTrue(prijatoU in 100..399, "UPDATE přijato $prijatoU")
        pokryto("INSERT", zInsert, listOf("typ udalosti mimo vycet"), 10)
        pokryto("UPDATE", zUpdate, listOf("typ udalosti mimo vycet"), 10)
    }

    @Test
    fun cisloDokladu() = sDb { t ->
        pripravDvojici(t, STARE_CISLO_DDL, "cislo_dokladu", "stare_cislo", "nove_cislo")
        val r = Random(11)
        val stavy = listOf("'REZERVOVANO'", "'POUZITO'", "'PROPADLO'", "'JINY'", "NULL")
        val duvody = DuvodPropadnuti.entries.map { "'${it.kod}'" } + listOf("NULL", "NULL", "'JINY'", "'zruseno'", "0")
        val ucely = listOf("'HOTOVE'", "'QR'", "'STORNO'")
        var prijato = 0
        val vInsert = IntArray(2)
        val vUpdate = IntArray(2)
        val zInsert = mutableListOf<String>()
        val zUpdate = mutableListOf<String>()
        fun vloz(s: String, n: Long, ucel: String, stav: String, uzavren: String, duvod: String) =
            "INSERT INTO $s (porad_cis, rok, zarizeni, poradi, ucel, stav, pridelen, uzavren, duvod_propadnuti) " +
                "VALUES ('${poradCis(ROK, 1, n)}', $ROK, 1, $n, $ucel, $stav, 1, $uzavren, $duvod)"

        // stav, uzavren a duvod většinou konzistentní (jinak by skoro vše odmítly stabilní CHECK)
        fun uzavren(s: String) = if ((s == "'REZERVOVANO'") == (r.nextInt(5) != 0)) "NULL" else "1"
        fun duvod(s: String) = if (s == "'PROPADLO'" || r.nextInt(4) == 0) duvody[r.nextInt(duvody.size)] else "NULL"
        t.db.transaction {
            for (n in 1L..600L) {
                val u = ucely[r.nextInt(ucely.size)]
                val s = stavy[r.nextInt(stavy.size)]
                val uz = uzavren(s)
                val d = duvod(s)
                val v = porovnej(
                    t,
                    vloz("stare_cislo", n, u, s, uz, d),
                    vloz("nove_cislo", n, u, s, uz, d),
                    "stare_cislo",
                    "nove_cislo",
                    "poradi = $n",
                    zInsert,
                )
                if (v) prijato++
                vInsert[if (v) 0 else 1]++
            }
            for (n in 1_001L..1_600L) {
                t.sql(vloz("stare_cislo", n, "'QR'", "'REZERVOVANO'", "NULL", "NULL"))
                t.sql(vloz("nove_cislo", n, "'QR'", "'REZERVOVANO'", "NULL", "NULL"))
                val s = stavy[r.nextInt(stavy.size)]
                val set = "stav = $s, uzavren = ${uzavren(s)}, duvod_propadnuti = ${duvod(s)}"
                val v = porovnej(
                    t,
                    "UPDATE stare_cislo SET $set WHERE poradi = $n",
                    "UPDATE nove_cislo SET $set WHERE poradi = $n",
                    "stare_cislo",
                    "nove_cislo",
                    "poradi = $n",
                    zUpdate,
                )
                if (v) prijato++
                vUpdate[if (v) 0 else 1]++
            }
        }
        assertTrue(prijato > 100, "přijato $prijato")
        // tester: každá fáze zvlášť pokryje přijetí i odmítnutí a trigger duvod_propadnuti v ní skutečně odmítá
        assertTrue(vInsert.all { it > 30 }, "INSERT přijato/odmítnuto ${vInsert.toList()}")
        assertTrue(vUpdate.all { it > 30 }, "UPDATE přijato/odmítnuto ${vUpdate.toList()}")
        pokryto("INSERT", zInsert, listOf("duvod propadnuti mimo vycet"), 10)
        pokryto("UPDATE", zUpdate, listOf("duvod propadnuti mimo vycet"), 10)
    }

    /** Náhodné hodnoty sloupců pokusu jako SQL literály; stav a doplňkové sloupce většinou konzistentní. */
    private fun nahodnyPokus(r: Random): Map<String, String> {
        val stavy = StavPokusu.entries.map { "'${it.kod}'" } + listOf("'JINY'", "NULL", "'probiha'")
        val duvody =
            DuvodPokusu.entries.map { "'${it.kod}'" } + listOf("NULL", "NULL", "NULL", "'JINY'", "'timeout'", "7")
        val kody = listOf("NULL", "NULL", "-1000", "-999", "-500", "-1", "0", "1", "3", "4", "7", "8", "9", "999") +
            listOf("'8'", "'x'")
        val spoustece = Spoustec.entries.map { "'${it.kod}'" } + listOf("'JINY'", "NULL", "'prodej'")
        val stav = stavy[r.nextInt(stavy.size)]
        val prij = stav == "'PRIJATO'"
        val shoda = r.nextInt(5) != 0
        return mapOf(
            "spoustec" to if (r.nextInt(4) == 0) spoustece[r.nextInt(spoustece.size)] else "'PRODEJ'",
            "stav" to stav,
            "duvod" to duvody[r.nextInt(duvody.size)],
            "kod_chyby" to kody[r.nextInt(kody.size)],
            "pok" to if (prij == shoda) "'${"p".repeat(39)}'" else "NULL",
            "dat_prij" to if (prij && shoda) "1" else "NULL",
            "test" to if (prij && shoda) "1" else "NULL",
            "ukonceno" to if ((stav == "'PROBIHA'") == shoda) "NULL" else "1",
        )
    }

    /**
     * Tabulka [stary] ze starého DDL a [novy] ze `sqlite_master` (tabulka [puvodni] a její triggery z [VYMENITELNE]),
     * obě bez cizích klíčů.
     */
    private fun pripravDvojici(t: TestDb, stareDdl: String, puvodni: String, stary: String, novy: String) {
        val objekty = snimekSchematu(t.d)
        val noveDdl = objekty.single { it.typ == "table" && it.nazev == puvodni }.sqlSurove!!
        t.sql(bezFk(prejmenuj(stareDdl, "CREATE TABLE $puvodni (", "CREATE TABLE $stary (")))
        t.sql(bezFk(prejmenuj(noveDdl, "CREATE TABLE $puvodni (", "CREATE TABLE $novy (")))
        val triggery = objekty.filter { it.typ == "trigger" && it.tabulka == puvodni && it.nazev in VYMENITELNE }
        assertTrue(triggery.size >= 2, "$puvodni: přesunuté triggery chybí")
        for (tr in triggery) {
            val sql = prejmenuj(tr.sqlSurove!!, "CREATE TRIGGER ${tr.nazev} ", "CREATE TRIGGER ${novy}_${tr.nazev} ")
            t.sql(prejmenuj(sql, " ON $puvodni", " ON $novy"))
        }
    }

    private fun prejmenuj(sql: String, z: String, na: String): String {
        assertEquals(1, sql.windowed(z.length).count { it == z }, "„$z“ v: $sql")
        return sql.replace(z, na)
    }

    private fun bezFk(sql: String): String = sql
        .replace(Regex(""",\s*FOREIGN KEY \([^)]*\) REFERENCES \w+ \([^)]*\)"""), "")
        .replace(Regex("""\s+REFERENCES \w+ \([^)]*\)( ON DELETE CASCADE)?"""), "")
        .also { assertTrue(!it.contains("REFERENCES"), it) }

    /**
     * Každý z [triggery] (text RAISE) odmítl v [zpravy] aspoň [min]krát – přesunutá pravidla se v dané fázi skutečně
     * vyhodnotila (tester; jinak by shoda přijetí nic neříkala o triggerech).
     */
    private fun pokryto(faze: String, zpravy: List<String>, triggery: List<String>, min: Int) {
        for (tr in triggery) {
            val n = zpravy.count { it.contains(tr) }
            assertTrue(n >= min, "$faze: „$tr“ odmítl jen $n krát")
        }
    }

    /**
     * Oba příkazy dopadnou stejně (chyba jen porušením omezení, ne SQL); po přijetí shodný řádek. Chybu nové
     * tabulky přidá do [zpravyNove].
     */
    private fun porovnej(
        t: TestDb,
        stary: String,
        novy: String,
        ts: String,
        tn: String,
        kde: String,
        zpravyNove: MutableList<String>? = null,
    ): Boolean {
        val a = runCatching { t.sql(stary) }.exceptionOrNull()
        val b = runCatching { t.sql(novy) }.exceptionOrNull()
        if (b != null) zpravyNove?.add(b.zpravy())
        for (e in listOfNotNull(a, b)) {
            val z = e.zpravy()
            assertTrue(!z.contains("syntax", true) && !z.contains("no such", true), "chyba SQL: $z\n$stary\n$novy")
        }
        assertEquals(
            a == null,
            b == null,
            "rozdíl CHECK × trigger:\n$stary\n$novy\nstaré: ${a?.zpravy()}\nnové: ${b?.zpravy()}",
        )
        assertEquals(t.radek(ts, kde), t.radek(tn, kde), "obsah po: $novy")
        return a == null
    }

    private companion object {
        val VYMENITELNE = setOf(
            "pokus_spoustec_i",
            "pokus_spoustec_u",
            "pokus_vysledek_i",
            "pokus_vysledek_u",
            "udalost_typ_i",
            "udalost_typ_u",
            "cislo_propadnuti_i",
            "cislo_propadnuti_u",
        )
    }
}
