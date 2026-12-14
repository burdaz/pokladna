package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid

/**
 * Cizí klíče jako druhá vrstva (všech 9 FK schématu v1, `SchemaSnimekTest.cileCizichKlicuJsouKlice`).
 * Kde FK zakrývá dřívější BEFORE trigger, test ho v testovací DB zruší a ověří, že FK sám odmítne;
 * mazání rodiče (NO ACTION / CASCADE) se ověřuje se zrušenou stráží mazání (simulace fáze 4).
 */
class CiziKliceTest {

    private val fk = "FOREIGN KEY constraint failed"

    /** cislo_dokladu (rok, zarizeni) → ciselna_rada (vložení zakryto `cislo_z_rady`) a smazání řady s čísly. */
    @Test
    fun cisloNaRadu() = sDb { t ->
        t.sql("DROP TRIGGER cislo_z_rady")
        t.odmitneSql(fk, t.insert("cislo_dokladu", t.cisloRadek(rok = 2030, poradi = 1)), "cislo_dokladu")
        t.cislo(rok = STARSI)
        t.rada(2030)
        t.sql("DROP TRIGGER rada_nemazat")
        t.odmitneSql(fk, "DELETE FROM ciselna_rada WHERE rok = $STARSI", "ciselna_rada", "cislo_dokladu")
        t.sql("DELETE FROM ciselna_rada WHERE rok = 2030") // řada bez čísel: jen stráž mazání (pozitivní kontrola)
        assertEquals(0L, t.pocet("ciselna_rada", "rok = 2030"))
    }

    /** rezervace_qr → cislo_dokladu (zakryto `rezervace_qr_vznik`). */
    @Test
    fun rezervaceNaCislo() = sDb { t ->
        t.sql("DROP TRIGGER rezervace_qr_vznik")
        t.odmitneSql(
            fk,
            "INSERT INTO rezervace_qr (porad_cis, castka_qr, celkem) VALUES ('2700009999', 1, 1)",
            "rezervace_qr",
        )
        val r = t.rezervace()
        t.sql("DROP TRIGGER cislo_nemazat")
        t.odmitneSql(fk, "DELETE FROM cislo_dokladu WHERE porad_cis = '$r'", "cislo_dokladu", "rezervace_qr")
    }

    /**
     * rezervace_polozka → rezervace_qr ON DELETE CASCADE (fáze 4): kaskáda u uzavřeného čísla projde,
     * u aktivní rezervace ji zastaví `rezervace_polozka_nemazat`.
     */
    @Test
    fun polozkyRezervaceKaskadou() = sDb { t ->
        val r = t.rezervace(polozek = 2)
        t.sql("DROP TRIGGER rezervace_qr_nemazat")
        t.odmitneSql(
            "polozky aktivni rezervace nelze smazat",
            "DELETE FROM rezervace_qr WHERE porad_cis = '$r'",
            "rezervace_qr",
            "rezervace_polozka",
        )
        t.db.ciselnaRadaQueries.propadnout(t.cas, DuvodPropadnuti.ZRUSENO, r)
        t.sql("DELETE FROM rezervace_qr WHERE porad_cis = '$r'")
        assertEquals(listOf(0L, 0L), listOf(t.pocet("rezervace_qr"), t.pocet("rezervace_polozka")))
        assertEquals(emptyList(), t.d.pragma("PRAGMA foreign_key_check", 4))
    }

    /** trzba.porad_cis → cislo_dokladu (zakryto `trzba_vznik`, `trzba_shoda_cisla`) a smazání použitého čísla. */
    @Test
    fun trzbaNaCislo() = sDb { t ->
        t.sql("DROP TRIGGER trzba_vznik")
        t.sql("DROP TRIGGER trzba_shoda_cisla")
        t.odmitneSql(fk, t.insert("trzba", t.trzbaRadek("2700009999")), "trzba")
        val porad = t.cislo()
        t.trzba(porad = porad)
        t.sql("DROP TRIGGER cislo_nemazat")
        t.odmitneSql(fk, "DELETE FROM cislo_dokladu WHERE porad_cis = '$porad'", "cislo_dokladu", "trzba")
    }

    /** trzba.puvodni_trzba_id → trzba (zakryto `trzba_storno`). */
    @Test
    fun stornoNaTrzbu() = sDb { t ->
        t.sql("DROP TRIGGER trzba_storno")
        t.odmitne(fk, "trzba") { t.storno(9999, -1) }
        val prodej = t.trzba(celkem = 100)
        t.storno(prodej, -1)
        assertEquals(1L, t.pocet("trzba", "puvodni_trzba_id = $prodej"))
    }

    /** pokus_odeslani.trzba_id → trzba (zakryto `pokus_vznik`). */
    @Test
    fun pokusNaTrzbu() = sDb { t ->
        t.sql("DROP TRIGGER pokus_vznik")
        t.odmitneSql(fk, t.insert("pokus_odeslani", t.pokusRadek(9999, prvni = true)), "pokus_odeslani")
    }

    /**
     * pokus_odeslani.certifikat_id → certifikat: bez triggeru (stráž certifikátu v pokus_vznik by neexistující
     * certifikát odmítla dřív, docs/28 kap. 3.2); smazání použitého certifikátu (NO ACTION).
     */
    @Test
    fun pokusNaCertifikat() = sDb { t ->
        t.sql("DROP TRIGGER pokus_vznik")
        val tr = t.trzba()
        t.odmitne(fk, "pokus_odeslani") {
            t.db.pokusQueries.zahajit(tr, Uuid.random().toString(), 1, t.cas, Spoustec.PRODEJ, 0, 9999)
        }
        val c = t.certifikat()
        val nepouzity = t.certifikat(aktivni = false)
        t.db.pokusQueries.zahajit(tr, Uuid.random().toString(), 1, t.cas, Spoustec.PRODEJ, 0, c)
        assertEquals(c, t.d.dotazLong("SELECT certifikat_id FROM pokus_odeslani"))
        t.sql("DROP TRIGGER certifikat_nemazat")
        t.odmitneSql(fk, "DELETE FROM certifikat WHERE id = $c", "certifikat", "pokus_odeslani")
        t.sql("DELETE FROM certifikat WHERE id = $nepouzity") // pozitivní kontrola: jinak jen stráž mazání
        assertEquals(1L, t.pocet("certifikat"))
    }

    /** cislo_dokladu.stav REZERVOVANO bez řady nevznikne ani přes label (FK, ne jen CHECK; zakryto `cislo_z_rady`). */
    @Test
    fun cisloLabelemBezRady() = sDb { t ->
        t.sql("DROP TRIGGER cislo_z_rady")
        t.odmitne(fk, "cislo_dokladu") {
            t.db.ciselnaRadaQueries.vlozitCislo(
                poradCis(2030, 0, 1),
                2030,
                0,
                1,
                UcelCisla.QR,
                StavCisla.REZERVOVANO,
                t.cas,
                null,
            )
        }
    }
}
