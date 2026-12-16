package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** `trzba` (docs/16 kap. 4.3, 5, 7; D1, D5, D11). */
class TrzbaSchemaTest {

    private val chk = "CHECK constraint failed"
    private val cisloMsg = "cislo dokladu neni pouzito nebo neodpovida typu"

    @Test
    fun vznik() = sDb { t ->
        // shodu tržby s číslem (trzba_shoda_cisla, docs/25 kap. 2.5) ověřuje SchemaPr5Test; zde by zakryla trzba_vznik
        t.sql("DROP TRIGGER trzba_shoda_cisla")
        t.odmitneSql(
            "trzba vznika jen jako CEKA",
            t.insert("trzba", t.trzbaRadek() + ("stav_eet" to "'ODMITNUTA'")),
            "trzba",
        )
        t.odmitneSql(
            "trzba vznika jen jako CEKA",
            t.insert(
                "trzba",
                t.trzbaRadek() + ("stav_eet" to "'POTVRZENA'") + ("pok" to lit(pok(UUID36))) + ("dat_prij" to "1"),
            ),
            "trzba",
        )
        t.odmitneSql(
            "prostredi trzby neodpovida databazi",
            t.insert(
                "trzba",
                t.trzbaRadek() + ("prostredi" to "'PRODUKCE'"),
            ),
            "trzba",
        )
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
        t.odmitneSql(
            "prostredi trzby neodpovida databazi",
            t.insert(
                "trzba",
                t.trzbaRadek() + ("prostredi" to "'PLAYGROUND'"),
            ),
            "trzba",
        )
        t.vloz("trzba", t.trzbaRadek())
        assertEquals("PRODUKCE", t.d.dotazString("SELECT prostredi FROM trzba"))
    }

    /** R22: DB jen pro ověření nemá tržby. */
    @Test
    fun jenOvereniBezTrzeb() = sDb(rezim = RezimDb.JEN_OVERENI) { t ->
        // číslo v JEN_OVERENI nevznikne (cislo_jen_plny, docs/25 kap. 2.5): tržba k neexistujícímu číslu, bez shody
        t.sql("DROP TRIGGER trzba_shoda_cisla")
        t.odmitneSql("databaze jen pro overeni", t.insert("trzba", t.trzbaRadek("2700000001")), "trzba")
    }

    @Test
    fun bezDbInfo() = sDbBezDbInfo { t ->
        // bez db_info selže už na prostředí a režimu (fail-closed)
        t.selze(t.insert("trzba", t.trzbaRadek("2700000001")), "trzba")
    }

    @Test
    fun check() = sDb { t ->
        // data_xml odpovídá sloupcům (dataXml), mění se jen jedna vlastnost
        val dlouha = { porad: String, delka: Int ->
            val x = dataXml(porad, 10_000)
            x.replaceFirst("<v4:Data ", "<v4:Data " + " ".repeat(delka - x.length))
        }
        for (radek in listOf(
            t.trzbaRadek() + ("castka_qr" to "1"),
            t.trzbaRadek(celkem = 0),
            t.trzbaRadek() + mapOf("castka_hotove" to "10001", "castka_qr" to "-1"),
            t.trzbaRadek() + ("puvodni_trzba_id" to "1"),
            t.trzbaRadek(celkem = 10_000_000_000),
            t.trzbaRadek() + ("data_xml" to lit("<v4:Data/>")),
            t.cislo().let { t.trzbaRadek(it) + ("data_xml" to lit(dlouha(it, 2049))) },
        )) {
            t.odmitneSql(chk, t.insert("trzba", radek), "trzba")
        }
        t.cislo().let { t.vloz("trzba", t.trzbaRadek(it) + ("data_xml" to lit(dlouha(it, 2048)))) }
        t.vloz("trzba", t.trzbaRadek(celkem = 9_999_999_999))
        val id = t.maxId("trzba")
        // pok ⇔ dat_prij a stav ⇔ pok (bez potvrzení)
        t.odmitneSql(chk, "UPDATE trzba SET dat_prij = 1 WHERE id = $id", "trzba")
        t.odmitneSql(chk, "UPDATE trzba SET pok = '${pok(UUID36)}', dat_prij = 1 WHERE id = $id", "trzba")
        // POK délky 38: pokus ho nepřijme (CHECK pokusu); CHECK tržby jako druhá vrstva bez triggeru
        val p = t.pokus(id)
        val kratky = pok(t.uuid(p)).dropLast(1)
        t.odmitne(chk, "pokus_odeslani") { t.ukonci(p, StavPokusu.PRIJATO, pok = kratky, datPrij = t.cas) }
        t.sql("DROP TRIGGER trzba_potvrzeni")
        t.odmitne(chk, "trzba") { t.db.trzbaQueries.potvrdit(kratky, t.cas, id) }
    }

    /** Bod 8 (kontrolor): data_xml musí obsahovat eic_popl, id_jednotky, id_pokl, porad_cis a celk_trzba sloupců. */
    @Test
    fun dataXmlOdpovidaSloupcum() = sDb { t ->
        val jine = listOf<(String) -> String>(
            { dataXml(it, 10_000, eic = "CZ00000027") },
            { dataXml(it, 10_000, idJednotky = 2) },
            { dataXml(it, 10_000, idPokl = "pokl-2") },
            { dataXml(poradCis(ROK, 0, 9_999_999), 10_000) },
            { dataXml(it, 10_001) },
            { dataXml(it, -10_000) },
            { dataXml(it, 10_000).replace(" porad_cis=", " xporad_cis=") },
        )
        for (f in jine) {
            val porad = t.cislo()
            t.odmitneSql(chk, t.insert("trzba", t.trzbaRadek(porad) + ("data_xml" to lit(f(porad)))), "trzba")
        }
        // celk_trzba s haléři a záporná (storno) projdou
        t.vloz("trzba", t.trzbaRadek(celkem = 1))
        val prodej = t.maxId("trzba")
        t.storno(prodej, -1)
        t.vloz("trzba", t.trzbaRadek(celkem = 12_345))
        assertEquals(3L, t.pocet("trzba"))
    }

    @Test
    fun dataNemenna() = sDb { t ->
        val id = t.trzba()
        for (s in listOf(
            "prostredi", "typ", "porad_cis", "eic_popl", "id_jednotky", "id_pokl", "dat_trzby", "celk_trzba",
            "data_xml", "puvodni_trzba_id", "vytvoreno",
        )) {
            t.odmitneSql("data trzby jsou nemenna", "UPDATE trzba SET $s = $s WHERE id = $id", "trzba")
        }
        for (s in listOf("id", "rowid", "_rowid_", "oid")) {
            t.odmitneSql("id trzby je nemenne", "UPDATE trzba SET $s = 99 WHERE id = $id", "trzba")
        }
    }

    @Test
    fun opravaRozpaduAStavy() = sDb { t ->
        val id = t.trzba(celkem = 10_000)
        // docs/35 Q2 A: rozpad platby je neměnný (trzba_platba_oprava) – i když by CHECK součtu prošel
        val platba = "zpusob platby nelze zmenit"
        t.odmitneSql(platba, "UPDATE trzba SET castka_hotove = 4000, castka_qr = 6000 WHERE id = $id", "trzba")
        t.odmitneSql(platba, "UPDATE trzba SET castka_hotove = 4001 WHERE id = $id", "trzba")
        t.odmitneSql(platba, "UPDATE trzba SET castka_hotove = -1, castka_qr = 10001 WHERE id = $id", "trzba")
        t.odmitni(id)
        t.zasahOdmitnuta(t.auditTrzby(id))
        t.sql("UPDATE trzba SET stav_eet = 'CEKA', dalsi_pokus_po = 5 WHERE id = $id")
        assertEquals(
            listOf("10000|0|CEKA|5"),
            t.d.radky("SELECT castka_hotove, castka_qr, stav_eet, dalsi_pokus_po FROM trzba", 4),
        )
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
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pok(UUID36), t.cas, a) }
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pokA, t.cas + 1, a) }
        // z ODMITNUTA (raw UPDATE; label potvrdit má WHERE stav_eet = 'CEKA'); do ODMITNUTA jen po pokusu ODMITNUTO
        t.odmitni(a)
        // bez auditu reaguje i trzba_znovu_audit (pořadí triggerů není dané)
        t.odmitneNekterou(
            listOf(msg, "znovuzarazeni bez auditu"),
            "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$pokA', dat_prij = ${t.cas} WHERE id = $a",
            "trzba",
        )
        t.db.trzbaQueries.potvrdit(pokA, t.cas, a)
        assertEquals("ODMITNUTA", t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $a"))
        t.znovuZarad(a)
        t.db.trzbaQueries.potvrdit(pokA, t.cas, a)
        assertEquals(
            listOf("POTVRZENA|$pokA|${t.cas}"),
            t.d.radky("SELECT stav_eet, pok, dat_prij FROM trzba WHERE id = $a", 3),
        )
    }

    @Test
    fun potvrzenaJeKonecna() = sDb { t ->
        val id = t.trzba()
        t.potvrd(id)
        val msg = "potvrzena trzba je konecna"
        t.odmitneSql(msg, "UPDATE trzba SET stav_eet = 'CEKA', pok = NULL, dat_prij = NULL WHERE id = $id", "trzba")
        // do ODMITNUTA reaguje i trzba_odmitnuti (pořadí triggerů není dané)
        t.odmitneNekterou(
            listOf(msg, "odmitnuti bez odmitnuteho pokusu"),
            "UPDATE trzba SET stav_eet = 'ODMITNUTA', pok = NULL, dat_prij = NULL WHERE id = $id",
            "trzba",
        )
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
        t.odmitni(odm)
        val pot = t.trzba()
        t.potvrd(pot)
        val starsi = t.trzba(porad = t.cislo(rok = STARSI))
        t.potvrd(starsi)
        for (id in listOf(cek, odm, pot, starsi)) {
            t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba WHERE id = $id", "trzba", "pokus_odeslani")
        }
        t.odmitneSql("trzbu nelze smazat", "DELETE FROM trzba", "trzba", "pokus_odeslani")
    }

    /** Kontrolor bod 5: potvrzení jen s odpovědí, jejíž `test` a koncovka POK odpovídají prostředí DB. */
    @Test
    fun potvrzeniPodleProstredi() {
        val msg = "potvrzeni bez prijateho pokusu"
        // (POK z uuid, test) → projde?
        val pripady = mapOf(
            EetEnvironment.PLAYGROUND to listOf(
                Triple({ u: String -> pok(u) }, 1L, true),
                Triple({ u: String -> pok(u).dropLast(2) + "FF" }, 1L, true),
                Triple({ u: String -> pok(u) }, null, false),
                Triple({ u: String -> pok(u) }, 0L, false),
                Triple({ u: String -> pokProdukce(u) }, 1L, false),
            ),
            EetEnvironment.PRODUKCE to listOf(
                Triple({ u: String -> pokProdukce(u) }, 0L, true),
                Triple({ u: String -> pokProdukce(u) }, null, false),
                Triple({ u: String -> pokProdukce(u) }, 1L, false),
                Triple({ u: String -> pok(u) }, null, false),
                Triple({ u: String -> pok(u).dropLast(2) + "FF" }, 0L, false),
            ),
        )
        for ((prostredi, seznam) in pripady) {
            sDb(prostredi) { t ->
                for ((f, test, projde) in seznam) {
                    val id = t.trzba()
                    val p = t.pokus(id)
                    val pk = f(t.uuid(p))
                    if (test == null) {
                        // PRIJATO bez příznaku test nevznikne (parser: chybějící test = false)
                        t.odmitne("CHECK constraint failed", "pokus_odeslani") {
                            t.ukonci(p, StavPokusu.PRIJATO, pok = pk, datPrij = t.cas, test = null)
                        }
                        continue
                    }
                    t.ukonci(p, StavPokusu.PRIJATO, pok = pk, datPrij = t.cas, test = test)
                    if (projde) {
                        t.db.trzbaQueries.potvrdit(pk, t.cas, id)
                        assertEquals(
                            "POTVRZENA",
                            t.d.dotazString("SELECT stav_eet FROM trzba WHERE id = $id"),
                            "$prostredi $pk $test",
                        )
                    } else {
                        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pk, t.cas, id) }
                    }
                }
            }
        }
    }

    /** Fail-closed: bez db_info se potvrzení odmítne i se správným pokusem. */
    @Test
    fun potvrzeniBezDbInfo() = sDb { t ->
        val id = t.trzba()
        val p = t.pokus(id)
        val pk = pok(t.uuid(p))
        t.ukonci(p, StavPokusu.PRIJATO, pok = pk, datPrij = t.cas)
        t.sql("DROP TRIGGER db_info_nemazat")
        t.sql("DELETE FROM db_info")
        t.odmitne("potvrzeni bez prijateho pokusu", "trzba") { t.db.trzbaQueries.potvrdit(pk, t.cas, id) }
    }

    /** Kontrolor bod 1: jedno číslo = jedna tržba přes index trzba_porad_cis. */
    @Test
    fun jednoCisloJednaTrzba() = sDb { t ->
        val porad = t.cislo()
        t.vloz("trzba", t.trzbaRadek(porad))
        t.odmitneSql("UNIQUE constraint failed: trzba.porad_cis", t.insert("trzba", t.trzbaRadek(porad)), "trzba")
    }

    /** CHECK celk_trzba v data_xml (printf v SQL) = skutečné EetFormat.amount, i haléře a záporné částky. */
    @Test
    fun castkaDataXmlJakoEetFormat() = sDb { t ->
        val kladne = listOf(1L, 99L, 100L, 12_345L, 9_999_999_999L)
        val zaporne = listOf(-1L, -5L, -100L, -12_345L, -9_999_999_999L)
        for (v in kladne) {
            val porad = t.cislo()
            t.odmitneSql(
                chk,
                t.insert("trzba", t.trzbaRadek(porad, v) + ("data_xml" to lit(dataXml(porad, v + 1)))),
                "trzba",
            )
            t.vloz(
                "trzba",
                t.trzbaRadek(porad, v) + (
                    "data_xml" to lit(
                        dataXml(porad, v).also {
                            assertTrue(" celk_trzba=\"${EetFormat.amount(v)}\"" in it)
                        },
                    )
                    ),
            )
        }
        for (v in zaporne) {
            val prodej = t.trzba(celkem = -v)
            val porad = t.cislo(UcelCisla.STORNO)
            val radek = t.trzbaRadek(porad, v) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej") +
                ("puvodni_porad_cis" to lit(t.poradTrzby(prodej)))
            t.odmitneSql(chk, t.insert("trzba", radek + ("data_xml" to lit(dataXml(porad, -v)))), "trzba")
            t.vloz("trzba", radek + ("data_xml" to lit(dataXml(porad, v))))
        }
        assertEquals(15L, t.pocet("trzba"))
        assertEquals(
            listOf("-0.01", "-0.05", "-1.00", "0.01", "0.99", "1.00", "123.45", "99999999.99"),
            listOf(-1L, -5L, -100L, 1L, 99L, 100L, 12_345L, 9_999_999_999L).map { EetFormat.amount(it) },
        )
    }

    private companion object {
        const val UUID36 = "00000000-0000-4000-8000-000000000000"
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
        t.odmitneSql(
            msg,
            "UPDATE trzba SET stav_eet = 'POTVRZENA', pok = '$pokA', dat_prij = NULL WHERE id = $a",
            "trzba",
        )
        // POK a dat_prij z pokusu jiného stavu (NEPLATNA_ODPOVED nemá POK) – POK cizí tržby se stejným dat_prij
        val b = t.trzba()
        val q = t.pokus(b)
        t.ukonci(q, StavPokusu.NEPLATNA_ODPOVED, DuvodPokusu.POK_NEPLATNY)
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pok(t.uuid(q)), t.cas, b) }
        t.odmitne(msg, "trzba") { t.db.trzbaQueries.potvrdit(pokA, t.cas, b) }
        // OR REPLACE nic nemění
        t.odmitneSql(
            msg,
            "UPDATE OR REPLACE trzba SET stav_eet = 'POTVRZENA', pok = '${pok(UUID36)}', " +
                "dat_prij = ${t.cas} WHERE id = $a",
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
        t.odmitne("potvrzeni bez prijateho pokusu", "trzba") { t.db.trzbaQueries.potvrdit(pok(UUID36), t.cas, storno) }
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
        t.db.trzbaQueries.potvrdit(pok(UUID36), t.cas, a)
        assertEquals(pred, t.tabulka("trzba"))
    }
}
