package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/** `trzba` (docs/16 kap. 4.3, 5, 7; D1, D5, D11). */
class TrzbaSchemaTest {

    private val chk = "CHECK constraint failed"
    private val cisloMsg = "cislo dokladu neni pouzito nebo neodpovida typu"

    @Test
    fun vznik() = sDb { t ->
        t.odmitneSql("trzba vznika jen jako CEKA", t.insert("trzba", t.trzbaRadek() + ("stav_eet" to "'ODMITNUTA'")), "trzba")
        t.odmitneSql(
            "trzba vznika jen jako CEKA",
            t.insert("trzba", t.trzbaRadek() + ("stav_eet" to "'POTVRZENA'") + ("pok" to lit(pok(Uuid36))) + ("dat_prij" to "1")),
            "trzba",
        )
        t.odmitneSql("prostredi trzby neodpovida databazi", t.insert("trzba", t.trzbaRadek() + ("prostredi" to "'PRODUKCE'")), "trzba")
        t.odmitneSql(cisloMsg, t.insert("trzba", t.trzbaRadek(t.cislo(UcelCisla.QR, StavCisla.PROPADLO))), "trzba")
        t.odmitneSql(cisloMsg, t.insert("trzba", t.trzbaRadek(t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO))), "trzba")
        t.odmitneSql(cisloMsg, t.insert("trzba", t.trzbaRadek("2700009999")), "trzba")
        t.odmitneSql(cisloMsg, t.insert("trzba", t.trzbaRadek(t.cislo(UcelCisla.STORNO))), "trzba")
        t.vloz("trzba", t.trzbaRadek(t.cislo(UcelCisla.QR)) + ("castka_hotove" to "0") + ("castka_qr" to "10000"))
        t.vloz("trzba", t.trzbaRadek(t.cislo(UcelCisla.HOTOVE)))
        assertEquals(listOf("CEKA", "CEKA"), t.d.radky("SELECT stav_eet FROM trzba", 1))
    }

    @Test
    fun produkce() = sDb(EetEnvironment.PRODUKCE) { t ->
        t.odmitneSql("prostredi trzby neodpovida databazi", t.insert("trzba", t.trzbaRadek() + ("prostredi" to "'PLAYGROUND'")), "trzba")
        t.vloz("trzba", t.trzbaRadek())
        assertEquals("PRODUKCE", t.d.dotazString("SELECT prostredi FROM trzba"))
    }

    /** R22: DB jen pro ověření nemá tržby. */
    @Test
    fun jenOvereniBezTrzeb() = sDb(rezim = RezimDb.JEN_OVERENI) { t ->
        t.odmitneSql("databaze jen pro overeni", t.insert("trzba", t.trzbaRadek()), "trzba")
    }

    @Test
    fun bezDbInfo() = sDbBezDbInfo { t ->
        // bez db_info selže už na prostředí a režimu (fail-closed)
        t.selze(t.insert("trzba", t.trzbaRadek("2700000001")), "trzba")
    }

    @Test
    fun check() = sDb { t ->
        for (prepis in listOf(
            mapOf("castka_qr" to "1"),
            mapOf("celk_trzba" to "0", "castka_hotove" to "0"),
            mapOf("castka_hotove" to "10001", "castka_qr" to "-1"),
            mapOf("puvodni_trzba_id" to "1"),
            mapOf("celk_trzba" to "10000000000", "castka_hotove" to "10000000000"),
            mapOf("data_xml" to lit("<v4:Data/>")),
            mapOf("data_xml" to lit("<v4:Data " + "x".repeat(2040))),
        )) t.odmitneSql(chk, t.insert("trzba", t.trzbaRadek() + prepis), "trzba")
        t.vloz("trzba", t.trzbaRadek() + ("data_xml" to lit("<v4:Data " + "x".repeat(2039))))
        t.vloz("trzba", t.trzbaRadek() + ("celk_trzba" to "9999999999") + ("castka_hotove" to "9999999999"))
        val id = t.maxId("trzba")
        // pok ⇔ dat_prij a stav ⇔ pok (bez potvrzení)
        t.odmitneSql(chk, "UPDATE trzba SET dat_prij = 1 WHERE id = $id", "trzba")
        t.odmitneSql(chk, "UPDATE trzba SET pok = '${pok(Uuid36)}', dat_prij = 1 WHERE id = $id", "trzba")
        // POK délky 38 s odpovídajícím přijatým pokusem: projde trigger, zastaví CHECK
        val p = t.pokus(id)
        val kratky = pok(t.uuid(p)).dropLast(1)
        t.ukonci(p, StavPokusu.PRIJATO, pok = kratky, datPrij = t.cas)
        t.odmitne(chk, "trzba") { t.db.trzbaQueries.potvrdit(kratky, t.cas, id) }
    }

    @Test
    fun dataNemenna() = sDb { t ->
        val id = t.trzba()
        for (s in listOf(
            "prostredi", "typ", "porad_cis", "eic_popl", "id_jednotky", "id_pokl", "dat_trzby", "celk_trzba",
            "data_xml", "puvodni_trzba_id", "vytvoreno",
        )) t.odmitneSql("data trzby jsou nemenna", "UPDATE trzba SET $s = $s WHERE id = $id", "trzba")
        for (s in listOf("id", "rowid", "_rowid_", "oid"))
            t.odmitneSql("id trzby je nemenne", "UPDATE trzba SET $s = 99 WHERE id = $id", "trzba")
    }

    @Test
    fun opravaRozpaduAStavy() = sDb { t ->
        val id = t.trzba(celkem = 10_000)
        t.sql("UPDATE trzba SET castka_hotove = 4000, castka_qr = 6000 WHERE id = $id")
        t.odmitneSql(chk, "UPDATE trzba SET castka_hotove = 4001 WHERE id = $id", "trzba")
        t.odmitneSql(chk, "UPDATE trzba SET castka_hotove = -1, castka_qr = 10001 WHERE id = $id", "trzba")
        t.sql("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $id")
        t.sql("UPDATE trzba SET stav_eet = 'CEKA', dalsi_pokus_po = 5 WHERE id = $id")
        assertEquals(listOf("4000|6000|CEKA|5"), t.d.radky("SELECT castka_hotove, castka_qr, stav_eet, dalsi_pokus_po FROM trzba", 4))
    }

    /** D11: potvrdit jen z CEKA s přijatým pokusem téže tržby, stejným POK a dat_prij. */
    @Test
    fun potvrzeni() = sDb { t ->
        val msg = "potvrzeni bez prijateho pokusu"
        val a = t.trzba()
        val b = t.trzba()
        val pa = t.pokus(a)
        val pokA = pok(t.uuid(pa))
        // bez PRIJATO (pokus běží)
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pokA, t.cas, a) }
        t.ukonci(pa, StavPokusu.PRIJATO, pok = pokA, datPrij = t.cas)
        // cizí pokus, jiný POK, jiné dat_prij
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pokA, t.cas, b) }
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pok(Uuid36), t.cas, a) }
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pokA, t.cas + 1, a) }
        // z ODMITNUTA (raw UPDATE; label potvrdit má WHERE stav_eet = 'CEKA')
        t.sql("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $a")
        t.odmitneSql(msg, "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$pokA', dat_prij = ${t.cas} WHERE id = $a", "trzba")
        t.db.trzbaQueries.potvrdit(pokA, t.cas, a)
        assertEquals("ODMITNUTA", t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $a"))
        t.sql("UPDATE trzba SET stav_eet = 'CEKA' WHERE id = $a")
        t.db.trzbaQueries.potvrdit(pokA, t.cas, a)
        assertEquals(listOf("POTVRZENA|$pokA|${t.cas}"), t.d.radky("SELECT stav_eet, pok, dat_prij FROM trzba WHERE id = $a", 3))
    }

    @Test
    fun potvrzenaJeKonecna() = sDb { t ->
        val id = t.trzba()
        t.potvrd(id)
        val msg = "potvrzena trzba je konecna"
        t.odmitneSql(msg, "UPDATE trzba SET stav_eet = 'CEKA', pok = NULL, dat_prij = NULL WHERE id = $id", "trzba")
        t.odmitneSql(msg, "UPDATE trzba SET stav_eet = 'ODMITNUTA', pok = NULL, dat_prij = NULL WHERE id = $id", "trzba")
        // NEW.stav_eet zůstává POTVRZENA → reaguje i trzba_potvrzeni (pořadí triggerů není dané)
        val obe = listOf(msg, "potvrzeni bez prijateho pokusu")
        t.odmitneNekterou(obe, "UPDATE trzba SET pok = pok WHERE id = $id", "trzba")
        t.odmitneNekterou(obe, "UPDATE trzba SET dat_prij = dat_prij + 1 WHERE id = $id", "trzba")
        t.odmitneNekterou(obe, "UPDATE trzba SET stav_eet = stav_eet WHERE id = $id", "trzba")
        // pokus k potvrzené tržbě nevznikne (D6)
        t.odmitne("pokus vznika jen jako PROBIHA k cekajici trzbe", "pokus_odeslani") { t.pokus(id) }
    }

    /** D1: tržba se nemaže v žádném stavu ani roce. */
    @Test
    fun nemazat() = sDb { t ->
        val cek = t.trzba()
        val odm = t.trzba()
        t.sql("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $odm")
        val pot = t.trzba()
        t.potvrd(pot)
        val starsi = t.trzba(porad = t.cislo(rok = STARSI))
        t.potvrd(starsi)
        for (id in listOf(cek, odm, pot, starsi))
            t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = $id", "trzba", "pokus_odeslani")
        t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba", "trzba", "pokus_odeslani")
    }

    private companion object {
        const val Uuid36 = "00000000-0000-4000-8000-000000000000"
    }
    /** D11 (tester): další cesty k potvrzení bez shodného přijatého pokusu. */
    @Test
    fun potvrzeniDalsiPripady() = sDb { t ->
        val msg = "potvrzeni bez prijateho pokusu"
        val a = t.trzba()
        val p = t.pokus(a)
        val pokA = pok(t.uuid(p))
        t.ukonci(p, StavPokusu.PRIJATO, pok = pokA, datPrij = t.cas)
        // jen stav bez POK a dat_prij
        t.odmitneSql(msg, "UPDATE trzba SET stav_eet = 'POTVRZENA' WHERE id = $a", "trzba")
        // POK jinou velikostí písmen (porovnání BINARY), dat_prij NULL
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pokA.uppercase(), t.cas, a) }
        t.odmitneSql(msg, "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$pokA', dat_prij = NULL WHERE id = $a", "trzba")
        // POK a dat_prij z pokusu jiného stavu (NEPLATNA_ODPOVED nemá POK) – POK cizí tržby se stejným dat_prij
        val b = t.trzba()
        val q = t.pokus(b)
        t.ukonci(q, StavPokusu.NEPLATNA_ODPOVED, DuvodPokusu.POK_NEPLATNY)
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pok(t.uuid(q)), t.cas, b) }
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pokA, t.cas, b) }
        // OR REPLACE nic nemění
        t.odmitneSql(
            msg,
            "UPDATE OR REPLACE trzba SET stav_eet = 'POTVRZENA', pok = '${pok(Uuid36)}', dat_prij = ${t.cas} WHERE id = $a",
            "trzba",
        )
        // správně
        t.db.trzbaQueries.potvrdit(pokA, t.cas, a)
        assertEquals("POTVRZENA", t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $a"))
    }

    /** Storno se potvrzuje stejně jako prodej (D11 nerozlišuje typ). */
    @Test
    fun potvrzeniStorna() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        val storno = t.storno(prodej, -100)
        t.odmitne("potvrzeni bez prijateho pokusu", "trzba") { t.db.trzbaQueries.potvrdit(pok(Uuid36), t.cas, storno) }
        t.potvrd(storno)
        t.potvrd(prodej)
        assertEquals(2L, t.pocet("trzba", "stav_eet = 'POTVRZENA'"))
    }

    /** Opakovaný `potvrdit` (WHERE stav_eet = 'CEKA') potvrzenou tržbu nezmění. */
    @Test
    fun opakovanePotvrzeniNicNezmeni() = sDb { t ->
        val a = t.trzba()
        val pokA = t.potvrd(a)
        val pred = t.tabulka("trzba")
        t.db.trzbaQueries.potvrdit(pokA, t.cas + 5, a)
        t.db.trzbaQueries.potvrdit(pok(Uuid36), t.cas, a)
        assertEquals(pred, t.tabulka("trzba"))
    }
}
