package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/** `ciselna_rada`, `cislo_dokladu` (docs/16 kap. 4.3, 6; D1, D8, D9). */
class CiselnaRadaSchemaTest {

    private val chk = "CHECK constraint failed"

    private fun rada(rok: Int, z: Int, posledni: Long = 0) =
        mapOf("rok" to "$rok", "zarizeni" to "$z", "posledni" to "$posledni")

    @Test
    fun rozsahyRady() = sDb(EetEnvironment.PRODUKCE) { t ->
        t.sql("DROP TRIGGER rada_od_nuly") // test rozsahů CHECK; počáteční posledni hlídá SchemaPr5Test
        for (r in listOf(rada(2025, 1), rada(2100, 1), rada(ROK, 10), rada(ROK, 1, -1), rada(ROK, 1, 10_000_000))) {
            t.odmitneSql(chk, t.insert("ciselna_rada", r), "ciselna_rada")
        }
        t.vloz("ciselna_rada", rada(2026, 1, 9_999_999))
        t.vloz("ciselna_rada", rada(2099, 9))
        assertEquals(2L, t.pocet("ciselna_rada"))
    }

    @Test
    fun radaNeklesaAIdentita() = sDb { t ->
        t.rada()
        repeat(5) { t.cislo() } // řada roste jen s číslem k předchozímu posledni (rada_po_jedne)
        // pokles hlídají rada_neklesa i rada_po_jedne (docs/25 kap. 2.5); pořadí triggerů SQLite nezaručuje (S8)
        val pokles = listOf("ciselna rada nesmi klesnout", "rada roste po jedne")
        t.odmitneNekterou(pokles, "UPDATE ciselna_rada SET posledni = 4", "ciselna_rada")
        t.odmitneNekterou(pokles, "UPDATE ciselna_rada SET posledni = NULL", "ciselna_rada")
        // rada_po_jedne: beze změny ani skokem
        t.odmitneSql("rada roste po jedne", "UPDATE ciselna_rada SET posledni = 5", "ciselna_rada")
        t.odmitneSql("rada roste po jedne", "UPDATE ciselna_rada SET posledni = 7", "ciselna_rada")
        t.odmitneSql("identita rady je nemenna", "UPDATE ciselna_rada SET rok = $STARSI", "ciselna_rada")
        t.odmitneSql("identita rady je nemenna", "UPDATE ciselna_rada SET zarizeni = 0", "ciselna_rada")
        t.db.ciselnaRadaQueries.zalozitRadu(ROK.toLong(), 0) // idempotentní
        assertEquals(listOf("$ROK|0|5"), t.d.radky("SELECT rok, zarizeni, posledni FROM ciselna_rada", 3))
    }

    /** D8: Z = 0 právě v playgroundu, fail-closed bez db_info. */
    @Test
    fun radaZProstredi() {
        val msg = "rada neodpovida prostredi"
        sDb { t ->
            t.odmitneSql(msg, t.insert("ciselna_rada", rada(ROK, 1)), "ciselna_rada")
            t.odmitne(msg, "ciselna_rada") { t.rada(z = 1) }
            t.rada(z = 0)
        }
        sDb(EetEnvironment.PRODUKCE) { t ->
            t.odmitneSql(msg, t.insert("ciselna_rada", rada(ROK, 0)), "ciselna_rada")
            t.rada(z = 1)
        }
        sDbBezDbInfo { t ->
            // bez db_info odmítne i rada_jen_plny (docs/25 kap. 2.5); pořadí triggerů SQLite nezaručuje (S8)
            val msgs = listOf(msg, "rada jen v rezimu PLNY")
            t.odmitneNekterou(msgs, t.insert("ciselna_rada", rada(ROK, 0)), "ciselna_rada")
            t.odmitneNekterou(msgs, t.insert("ciselna_rada", rada(ROK, 1)), "ciselna_rada")
        }
    }

    /** D1: řada se nemaže v žádném roce, ani prázdná. */
    @Test
    fun radaNemazat() = sDb { t ->
        t.rada(STARSI)
        t.cislo(rok = ROK)
        for (kde in listOf("rok = $STARSI", "rok = $ROK", "1 = 1")) {
            t.odmitneSql("radu nelze smazat", "DELETE FROM ciselna_rada WHERE $kde", "ciselna_rada")
        }
    }

    @Test
    fun formatCisla() = sDb { t ->
        // CHECK formátu a FK zakrývá cislo_z_rady (docs/25 kap. 2.5) – ověřuje ho PrideleniCislaTest
        t.sql("DROP TRIGGER cislo_z_rady")
        val r = t.cisloRadek()
        t.odmitneSql(chk, t.insert("cislo_dokladu", r + ("porad_cis" to "'2701000001'")), "cislo_dokladu")
        t.odmitneSql(chk, t.insert("cislo_dokladu", r + ("porad_cis" to "'27000000001'")), "cislo_dokladu")
        t.odmitneSql(
            chk,
            t.insert("cislo_dokladu", r + ("poradi" to "0") + ("porad_cis" to "'${poradCis(ROK, 0, 0)}'")),
            "cislo_dokladu",
        )
        // D9: 10 000 000 se do 7 číslic nevejde
        t.odmitneSql(
            chk,
            t.insert(
                "cislo_dokladu",
                r + ("poradi" to "10000000") + ("porad_cis" to "'${poradCis(ROK, 0, 10_000_000)}'"),
            ),
            "cislo_dokladu",
        )
        // FK (rok, zarizeni) → ciselna_rada: řada roku STARSI neexistuje
        t.odmitneSql(
            "FOREIGN KEY constraint failed",
            t.insert("cislo_dokladu", t.cisloRadek(rok = STARSI, poradi = 1)),
            "cislo_dokladu",
        )
        t.vloz("cislo_dokladu", r)
        t.vloz("cislo_dokladu", t.cisloRadek(poradi = 9_999_999))
        assertEquals(
            listOf(poradCis(ROK, 0, 1), "2709999999"),
            t.d.radky("SELECT porad_cis FROM cislo_dokladu ORDER BY poradi", 1),
        )
    }

    @Test
    fun stavUzavrenDuvod() = sDb { t ->
        val r = t.cisloRadek() // jedno zvýšení řady; vadné řádky se nevloží (rada_po_jedne: další zvýšení až s číslem)
        for (prepis in listOf(
            mapOf("uzavren" to "NULL"),
            mapOf("stav" to "'REZERVOVANO'", "ucel" to "'QR'", "uzavren" to "${t.cas}"),
            mapOf("stav" to "'PROPADLO'"),
            mapOf("duvod_propadnuti" to "'ZRUSENO'"),
            mapOf("stav" to "'REZERVOVANO'", "uzavren" to "NULL"),
        )) {
            t.odmitneSql(chk, t.insert("cislo_dokladu", r + prepis), "cislo_dokladu")
        }
        t.vloz("cislo_dokladu", r + mapOf("ucel" to "'QR'", "stav" to "'REZERVOVANO'", "uzavren" to "NULL"))
        t.vloz("cislo_dokladu", t.cisloRadek(stav = "PROPADLO") + ("duvod_propadnuti" to "'OBNOVA_ZALOHY'"))
    }

    @Test
    fun jednaRezervace() = sDb { t ->
        t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        t.odmitne("UNIQUE constraint failed", "cislo_dokladu") { t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO) }
    }

    @Test
    fun prechody() = sDb { t ->
        val q = t.db.ciselnaRadaQueries
        val a = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        q.pouzitRezervaci(t.cas, a)
        val b = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        q.propadnout(t.cas, DuvodPropadnuti.NEDOKONCENO, b)
        assertEquals(listOf("POUZITO", "PROPADLO"), t.d.radky("SELECT stav FROM cislo_dokladu ORDER BY poradi", 1))
        val uz = "cislo dokladu je uzavrene"
        t.odmitneSql(
            uz,
            "UPDATE cislo_dokladu SET stav = 'PROPADLO', duvod_propadnuti = 'ZRUSENO' WHERE porad_cis = '$a'",
            "cislo_dokladu",
        )
        t.odmitneSql(
            uz,
            "UPDATE cislo_dokladu SET stav = 'POUZITO', duvod_propadnuti = NULL WHERE porad_cis = '$b'",
            "cislo_dokladu",
        )
        t.odmitneSql(
            uz,
            "UPDATE cislo_dokladu SET stav = 'REZERVOVANO', uzavren = NULL WHERE porad_cis = '$a'",
            "cislo_dokladu",
        )
        t.odmitneSql(uz, "UPDATE cislo_dokladu SET uzavren = 1 WHERE porad_cis = '$a'", "cislo_dokladu")
        t.odmitneSql(
            uz,
            "UPDATE cislo_dokladu SET duvod_propadnuti = 'ZRUSENO' WHERE porad_cis = '$b'",
            "cislo_dokladu",
        )
        // labely mění jen REZERVOVANO
        q.pouzitRezervaci(1, b)
        q.propadnout(1, DuvodPropadnuti.ZRUSENO, a)
        assertEquals(listOf("POUZITO", "PROPADLO"), t.d.radky("SELECT stav FROM cislo_dokladu ORDER BY poradi", 1))
    }

    @Test
    fun identitaCisla() = sDb { t ->
        val c = t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        for (s in listOf("porad_cis", "rok", "zarizeni", "poradi", "ucel", "pridelen")) {
            t.odmitneSql(
                "identita cisla je nemenna",
                "UPDATE cislo_dokladu SET $s = $s WHERE porad_cis = '$c'",
                "cislo_dokladu",
            )
        }
    }

    /** D1: číslo se nemaže v žádném stavu ani roce. */
    @Test
    fun cisloNemazat() = sDb { t ->
        t.cislo(rok = STARSI)
        t.cislo(UcelCisla.QR, StavCisla.PROPADLO, STARSI)
        t.cislo()
        t.cislo(UcelCisla.QR, StavCisla.PROPADLO)
        t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        for (kde in listOf(
            "rok = $STARSI AND stav = 'POUZITO'",
            "rok = $STARSI AND stav = 'PROPADLO'",
            "stav = 'POUZITO'",
            "stav = 'PROPADLO'",
            "stav = 'REZERVOVANO'",
            "1 = 1",
        )) {
            t.odmitneSql("cislo nelze smazat", "DELETE FROM cislo_dokladu WHERE $kde", "cislo_dokladu")
        }
    }

    /** D8 (tester): každé Z 0–9 v obou prostředích, přímým INSERT i labelem. */
    @Test
    fun radaZVsechnyHodnoty() {
        val msg = "rada neodpovida prostredi"
        for (p in EetEnvironment.entries) {
            sDb(p) { t ->
                for (zz in 0..9) {
                    val ok = (p == EetEnvironment.PLAYGROUND) == (zz == 0)
                    if (ok) {
                        t.vloz("ciselna_rada", rada(ROK, zz))
                        t.rada(STARSI, zz)
                    } else {
                        t.odmitneSql(msg, t.insert("ciselna_rada", rada(ROK, zz)), "ciselna_rada")
                        t.odmitne(msg, "ciselna_rada") { t.rada(STARSI, zz) }
                    }
                }
                assertEquals(if (p == EetEnvironment.PLAYGROUND) 2L else 18L, t.pocet("ciselna_rada"))
            }
        }
    }
}
