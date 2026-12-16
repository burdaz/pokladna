package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Doplňky testera ke schémovému PR (docs/28 kap. 3.2–3.3, docs/16 kap. 13 O10, O12, N11): obejití nových
 * a přesunutých triggerů přes `OR REPLACE`, `OR IGNORE`, `REPLACE INTO` a UPSERT, N11 v dalších kombinacích,
 * hranice detailu O12 a auditu `trzba_znovu_audit`, certifikát deaktivovaný po vzniku pokusu.
 */
class SchemaV1DoplnekTest {

    private val odmitnuti = "odmitnuti bez odmitnuteho pokusu"
    private val bezAuditu = "znovuzarazeni bez auditu"
    private val nemenna = "data trzby jsou nemenna"
    private val cert = "pokus jen s aktivnim certifikatem platnym po odeslani"
    private val neplatny = "overeni spojeni: neplatny detail"
    private val vazba = "storno ma bud vazbu na prodej, nebo duvod bez vazby"
    private val prevysuje = "storno prevysuje puvodni trzbu"
    private val vDb = "storno bez vazby k prodeji v databazi"
    private val prevod = "puvodni_trzba_id = NULL, duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY'"
    private val pr = "pokus_odeslani"
    private val uuid = "0123abcd-4567-89ef-0123-456789abcdef"

    private fun TestDb.porad(id: Long) = d.dotazString("SELECT porad_cis FROM trzba WHERE id = $id")!!

    private fun TestDb.stav(id: Long) = d.dotazString("SELECT stav_eet FROM trzba WHERE id = $id")

    /** Audit ročního mazání (oprávnění N11): 'rok=<Y>;trzba_max=<max id tržby>'. */
    private fun TestDb.rocniMazani(rok: Int) =
        db.udalostQueries.zapsat(cas, TypUdalosti.ROCNI_MAZANI, "rok=$rok;trzba_max=${maxId("trzba")}")

    /** Storno s vazbou na [prodej] a s jeho číslem v puvodni_porad_cis (předpoklad N11). */
    private fun TestDb.stornoSCislem(prodej: Long, castka: Long = -10, rok: Int = ROK): Long {
        vloz(
            "trzba",
            stornoRadek(castka, rok) + ("puvodni_trzba_id" to "$prodej") + ("puvodni_porad_cis" to lit(porad(prodej))),
        )
        return maxId("trzba")
    }

    /** trzba_odmitnuti a trzba_znovu_audit nejdou obejít konfliktní klauzulí ani UPSERTem (DO UPDATE). */
    @Test
    fun stavTrzbyOrReplaceAUpsert() = sDb { t ->
        val a = t.trzba()
        for (k in listOf("UPDATE", "UPDATE OR REPLACE", "UPDATE OR IGNORE", "UPDATE OR FAIL", "UPDATE OR ROLLBACK")) {
            t.odmitneSql(odmitnuti, "$k trzba SET stav_eet = 'ODMITNUTA' WHERE id = $a", "trzba")
        }
        // SET rowid = rowid (UPDATE OF stav_eet pořád v SET)
        val sRowid = "UPDATE OR REPLACE trzba SET rowid = rowid, stav_eet = 'ODMITNUTA' WHERE id = $a"
        t.odmitneSql(odmitnuti, sRowid, "trzba")
        // UPSERT: BEFORE INSERT projde (číslo POUZITO, tržba k číslu už je), konflikt → DO UPDATE → stráž
        val upsert = t.insert("trzba", t.trzbaRadek(t.porad(a))) + " ON CONFLICT (porad_cis) DO UPDATE SET "
        t.odmitneSql(odmitnuti, upsert + "stav_eet = 'ODMITNUTA'", "trzba")
        // vznik rovnou jako ODMITNUTA (obejití trzba_odmitnuti přes INSERT) ne
        for (k in listOf("INSERT", "INSERT OR REPLACE", "REPLACE")) {
            t.odmitneSql(
                "trzba vznika jen jako CEKA",
                t.insert("trzba", t.trzbaRadek() + ("stav_eet" to "'ODMITNUTA'"), k),
                "trzba",
            )
        }
        assertEquals("CEKA", t.stav(a))

        // ODMITNUTA → CEKA bez auditu ani přes OR IGNORE / UPSERT
        t.odmitni(a)
        for (k in listOf("UPDATE OR REPLACE", "UPDATE OR IGNORE")) {
            t.odmitneSql(bezAuditu, "$k trzba SET stav_eet = 'CEKA' WHERE id = $a", "trzba")
        }
        t.odmitneSql(bezAuditu, upsert + "stav_eet = 'CEKA'", "trzba")
        // s auditem UPSERT projde (stejná pravidla jako UPDATE)
        t.zasahOdmitnuta(t.auditTrzby(a))
        t.sql(upsert + "stav_eet = 'CEKA'")
        assertEquals("CEKA", t.stav(a))
        // rozpad platby u ODMITNUTA: docs/35 Q2 A – neměnný (trzba_platba_oprava), stav se nemění
        val b = t.trzba(celkem = 100)
        t.odmitni(b)
        val platba = "UPDATE trzba SET castka_hotove = 40, castka_qr = 60 WHERE id = $b"
        t.odmitneSql("zpusob platby nelze zmenit", platba, "trzba")
        // dalsi_pokus_po (jiný sloupec) stav_eet ani rozpad neřeší → bez auditu projde
        t.sql("UPDATE trzba SET dalsi_pokus_po = 7 WHERE id = $b")
        assertEquals("ODMITNUTA", t.stav(b))
    }

    /** trzba_storno (O10) a N11 v trzba_data_nemenna přes OR REPLACE, REPLACE INTO a UPSERT. */
    @Test
    fun stornoOrReplaceAUpsert() = sDb { t ->
        val prodej = t.trzba(celkem = 1000, porad = t.cislo(rok = STARSI))
        val porad = t.porad(prodej)
        for (k in listOf("INSERT OR REPLACE", "REPLACE", "INSERT OR IGNORE")) {
            t.odmitneSql(
                "duvod storna bez vazby mimo vycet",
                t.insert("trzba", t.stornoRadek(-10) + ("duvod_bez_vazby" to "'JINY'"), k),
                "trzba",
            )
            t.odmitneSql(
                vazba,
                t.insert(
                    "trzba",
                    t.stornoRadek(-10) + ("puvodni_trzba_id" to "$prodej") + ("duvod_bez_vazby" to "'JINE_ZARIZENI'"),
                    k,
                ),
                "trzba",
            )
            t.odmitneSql(
                vDb,
                t.insert(
                    "trzba",
                    t.stornoRadek(-10) + ("duvod_bez_vazby" to "'JINE_ZARIZENI'") + ("puvodni_porad_cis" to lit(porad)),
                    k,
                ),
                "trzba",
            )
        }
        val s = t.stornoSCislem(prodej)
        // N11 bez auditu ani přes OR REPLACE / UPSERT
        t.odmitneSql(nemenna, "UPDATE OR REPLACE trzba SET $prevod WHERE id = $s", "trzba")
        t.odmitneSql(nemenna, "UPDATE OR IGNORE trzba SET $prevod WHERE id = $s", "trzba")
        val upsert = t.insert(
            "trzba",
            t.trzbaRadek(t.porad(s), celkem = -10) + mapOf(
                "typ" to "'STORNO'",
                "puvodni_trzba_id" to "$prodej",
                "puvodni_porad_cis" to lit(porad),
            ),
        ) + " ON CONFLICT (porad_cis) DO UPDATE SET $prevod"
        t.odmitneSql(nemenna, upsert, "trzba")
        // s auditem: UPDATE OR REPLACE se chová jako UPDATE
        t.rocniMazani(STARSI)
        t.sql("UPDATE OR REPLACE trzba SET $prevod WHERE id = $s")
        assertEquals(
            listOf("∅|PRODEJ_NEDOSTUPNY|$porad"),
            t.d.radky("SELECT puvodni_trzba_id, duvod_bez_vazby, puvodni_porad_cis FROM trzba WHERE id = $s", 3),
        )
    }

    /** Přesunuté výčty (udalost, pokus, číslo) a stráž certifikátu přes OR REPLACE / REPLACE INTO. */
    @Test
    fun vyctyAPokusOrReplace() = sDb { t ->
        val c = t.certifikat(aktivni = false)
        for (k in listOf("INSERT OR REPLACE", "REPLACE", "INSERT OR IGNORE")) {
            t.odmitneSql(
                neplatny,
                "$k INTO udalost (cas, typ, detail) VALUES (1, 'OVERENI_SPOJENI', 'vysledek=OK;kod=0;cert=$c;x')",
                "udalost",
            )
            t.odmitneSql("typ udalosti mimo vycet", "$k INTO udalost (cas, typ) VALUES (1, 'JINY')", "udalost")
            t.odmitneSql("typ udalosti mimo vycet", "$k INTO udalost (cas, typ) VALUES (1, NULL)", "udalost")
        }
        val tr = t.trzba()
        // neaktivní certifikát (pokusRadek založí aktivní certPokusu, pokus ale odkazuje na c)
        val sNeaktivnim = t.pokusRadek(tr) + ("certifikat_id" to "$c")
        for (k in listOf("INSERT OR REPLACE", "REPLACE", "INSERT OR IGNORE")) {
            t.odmitneSql(cert, t.insert(pr, sNeaktivnim, k), pr)
        }
        // od teď aktivní certifikát (TestDb.certPokusu)
        for (k in listOf("INSERT OR REPLACE", "REPLACE", "INSERT OR IGNORE")) {
            t.odmitneSql("spoustec pokusu mimo vycet", t.insert(pr, t.pokusRadek(tr) + ("spoustec" to "'JINY'"), k), pr)
            t.odmitneSql("spoustec pokusu mimo vycet", t.insert(pr, t.pokusRadek(tr) + ("spoustec" to "NULL"), k), pr)
            t.odmitneSql("duvod pokusu mimo vycet", t.insert(pr, t.pokusRadek(tr) + ("duvod" to "'JINY'"), k), pr)
        }
        val p = t.pokus(tr)
        t.odmitneNekterou(
            listOf("duvod pokusu mimo vycet", "vysledek pokusu je nekonzistentni"),
            "UPDATE OR REPLACE $pr SET stav = 'LOKALNI_CHYBA', duvod = 'JINY', ukonceno = 1 WHERE id = $p",
            pr,
        )
        t.odmitneNekterou(
            listOf("vysledek pokusu je nekonzistentni"),
            "UPDATE OR IGNORE $pr SET stav = 'LOKALNI_CHYBA', duvod = NULL, ukonceno = 1 WHERE id = $p",
            pr,
        )
        t.odmitneNekterou(
            listOf("spoustec pokusu mimo vycet", "hlavicka pokusu je nemenna"),
            "UPDATE OR REPLACE $pr SET spoustec = 'JINY' WHERE id = $p",
            pr,
        )
        // číslo: propadnutí rezervace s důvodem mimo výčet
        t.cislo(UcelCisla.QR, StavCisla.REZERVOVANO)
        for (k in listOf("UPDATE OR REPLACE", "UPDATE OR IGNORE")) {
            t.odmitneSql(
                "duvod propadnuti mimo vycet",
                "$k cislo_dokladu SET stav = 'PROPADLO', uzavren = 1, duvod_propadnuti = 'JINY' " +
                    "WHERE stav = 'REZERVOVANO'",
                "cislo_dokladu",
            )
        }
        assertEquals(1L, t.pocet(pr))
    }

    /**
     * Stráž certifikátu platí jen při vzniku pokusu: běžící pokus po deaktivaci certifikátu (výměna certifikátu)
     * jde ukončit i potvrdit, nový pokus bez aktivního certifikátu ne.
     */
    @Test
    fun certifikatDeaktivovanyPoVznikuPokusu() = sDb { t ->
        val a = t.trzba()
        val b = t.trzba()
        val pa = t.pokus(a)
        val pb = t.pokus(b)
        t.sql("UPDATE certifikat SET aktivni = 0 WHERE id = ${t.certPokusu}")
        val pk = t.pokProstredi(t.uuid(pa))
        t.ukonci(pa, StavPokusu.PRIJATO, pok = pk, datPrij = t.cas)
        t.db.trzbaQueries.potvrdit(pk, t.cas, a)
        assertEquals("POTVRZENA", t.stav(a))
        t.lokalniChyba(pb, DuvodPokusu.PRED_ODESLANIM)
        assertEquals("LOKALNI_CHYBA", t.d.dotazString("SELECT stav FROM $pr WHERE id = $pb"))
        t.odmitne(cert, pr) { t.pokus(b) }
        // nový aktivní certifikát: pokus po LOKALNI_CHYBA je opět první (R24)
        val novy = t.certifikat(aktivni = true)
        t.vloz(pr, t.pokusRadek(b, prvni = true) + ("certifikat_id" to "$novy"))
        assertEquals(1L, t.pocet(pr, "trzba_id = $b AND stav = 'PROBIHA' AND certifikat_id = $novy"))
    }

    /** N11: změna kteréhokoli dalšího neměnného sloupce, opačné pořadí roků, tvar auditu, opakovaný převod. */
    @Test
    fun rocniMazaniDalsiKombinace() = sDb { t ->
        val prodej = t.trzba(celkem = 1000, porad = t.cislo(rok = STARSI))
        val s = t.stornoSCislem(prodej)
        t.rocniMazani(STARSI)
        // dat_trzby a vytvoreno nemají CHECK: odmítne nevyměnitelný trzba_data_nemenna
        for (z in listOf("dat_trzby = dat_trzby + 1", "vytvoreno = vytvoreno + 1", "celk_trzba = celk_trzba")) {
            t.odmitneSql(nemenna, "UPDATE trzba SET $prevod, $z WHERE id = $s", "trzba")
        }
        // ostatní sloupce (odmítne trigger, nebo CHECK shody data_xml / typu)
        for (z in listOf(
            "prostredi = 'PRODUKCE'",
            "typ = 'PRODEJ'",
            "porad_cis = '${poradCis(ROK, t.zVychozi, 9_999_999)}'",
            "eic_popl = 'CZ00000027'",
            "id_jednotky = 2",
            "id_pokl = 'pokl-2'",
        )) {
            t.selze("UPDATE trzba SET $prevod, $z WHERE id = $s", "trzba")
        }
        // tvar auditu: jen přesně 'rok=<Y>;trzba_max=<n>'
        val m = ";trzba_max=${t.maxId("trzba")}"
        for (detail in listOf(
            "rok=${STARSI % 100}$m",
            "rok= $STARSI$m",
            "ROK=$STARSI$m",
            "rok=$STARSI $m",
            "rok=0$STARSI$m",
            "rok=$STARSI",
            "rok=$STARSI$m ",
            "rok=$STARSI;TRZBA_MAX=${t.maxId("trzba")}",
        )) {
            t.db.udalostQueries.zapsat(t.cas, TypUdalosti.ROCNI_MAZANI, detail)
            t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        }
        // audit bez detailu
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.ROCNI_MAZANI, null)
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")

        // storno ze staršího roku než prodej (cs.rok < cp.rok) ani s auditem roku prodeje
        val novyProdej = t.trzba(celkem = 1000)
        val stareStorno = t.stornoSCislem(novyProdej, rok = STARSI)
        t.rocniMazani(ROK)
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $stareStorno", "trzba")

        // povolený převod (jen sloupce vazby; neměnná Data v SET i se stejnou hodnotou odmítne trzba_data_nemenna),
        // pak opakovaný převod téhož storna (fáze 4 musí filtrovat puvodni_trzba_id IS NOT NULL)
        t.rocniMazani(STARSI)
        t.odmitneSql(
            nemenna,
            "UPDATE trzba SET $prevod, celk_trzba = celk_trzba, data_xml = data_xml WHERE id = $s",
            "trzba",
        )
        t.sql("UPDATE trzba SET $prevod WHERE id = $s")
        t.odmitneSql(nemenna, "UPDATE trzba SET $prevod WHERE id = $s", "trzba")
        // po převodu, dokud je prodej v DB, vratka bez vazby k němu dál ne
        t.odmitne(vDb, "trzba") { t.stornoBezVazby(-10, "PRODEJ_NEDOSTUPNY", t.porad(prodej)) }
    }

    /**
     * Nález testera 1 (opraveno): po převodu N11 (prodej ještě v DB) se storna převedená na „bez vazby“ počítají
     * do limitu `storno prevysuje puvodni trzbu` podle puvodni_porad_cis – nové storno s vazbou nevrátí celou
     * částku znovu (obejití zbytku, kterému má O10 bránit).
     */
    @Test
    fun poPrevoduN11NeniDvojiVratka() = sDb { t ->
        val prodej = t.trzba(celkem = 1000, porad = t.cislo(rok = STARSI))
        val s = t.stornoSCislem(prodej, castka = -1000)
        t.odmitne(prevysuje, "trzba") { t.storno(prodej, -1) }
        t.rocniMazani(STARSI)
        t.sql("UPDATE trzba SET $prevod WHERE id = $s")
        // očekávané: součet storen k prodeji (s vazbou i převedených podle puvodni_porad_cis) zůstává -1000
        t.odmitne(prevysuje, "trzba") { t.storno(prodej, -1000) }
    }

    /**
     * Nález testera 2 (opraveno): storno bez vazby nesmí mít v puvodni_porad_cis vlastní číslo – `EXISTS`
     * v trzba_storno běží před vložením řádku, proto trigger porovnává i s new.porad_cis.
     */
    @Test
    fun stornoBezVazbyNaVlastniCislo() = sDb { t ->
        val r = t.stornoRadek(-10)
        val vlastni = r.getValue("porad_cis")
        t.odmitneSql(
            vDb,
            t.insert("trzba", r + ("duvod_bez_vazby" to "'JINE_ZARIZENI'") + ("puvodni_porad_cis" to vlastni)),
            "trzba",
        )
    }

    /** O12: duplicitní klíče a nejdelší platný detail (19místné id certifikátu, kód −999, UUID). */
    @Test
    fun overeniSpojeniDuplicityADelka() = sDb { t ->
        val c = t.certifikat(aktivni = false)
        fun overeni(detail: String?) = t.db.udalostQueries.zapsat(t.cas, TypUdalosti.OVERENI_SPOJENI, detail)
        for (d in listOf(
            "vysledek=OK;vysledek=OK;kod=0;cert=$c",
            "vysledek=OK;kod=0;kod=1;cert=$c",
            "vysledek=OK;kod=0;cert=$c;cert=$c",
            "vysledek=OK;kod=0;cert=$c;uuid=$uuid;uuid=$uuid",
            "vysledek=OK;kod=0;cert=$c;kod=0",
            "vysledek=OK;kod=0;cert=$c;uuid=$uuid;kod=0",
            "vysledek=OK;kod=0;cert=$c\n",
            "vysledek=OK;kod=0;cert=$c;uuid=${uuid.dropLast(1)}\n",
            "vysledek=OK;kod=0;cert=-$c",
            "vysledek=OK;kod=0;cert=$c.0",
            "vysledek=OK;kod=0;cert=",
        )) {
            t.odmitne(neplatny, "udalost") { overeni(d) }
        }
        // nejdelší platný tvar: 101 znaků (limit 120 v triggeru je jen pojistka, platný tvar ho nedosáhne)
        val maxId = Long.MAX_VALUE
        t.vloz("certifikat", mapOf("id" to "$maxId") + t.certifikatRadek())
        val nejdelsi = "vysledek=NEPLATNA_ODPOVED;kod=-999;cert=$maxId;uuid=$uuid"
        assertEquals(101, nejdelsi.length)
        overeni(nejdelsi)
        assertEquals(listOf(nejdelsi), t.d.radky("SELECT detail FROM udalost WHERE typ = 'OVERENI_SPOJENI'", 1))
        // 120 a 121 znaků: s doplňkem tvar nesedí nikdy (kontrola délky se neuplatní samostatně)
        for (n in listOf(120, 121)) {
            val d = nejdelsi + ";" + "x".repeat(n - nejdelsi.length - 1)
            assertEquals(n, d.length)
            t.odmitne(neplatny, "udalost") { overeni(d) }
        }
    }

    /**
     * trzba_znovu_audit: 'vse;do=<t>' a 'pokus=<p>' nejvýš 18 číslic, úvodní nuly; 'trzba=' jen přesné id
     * (tvar s ';pokus=<p>', review op 2).
     */
    @Test
    fun znovuZarazeniHraniceAuditu() = sDb { t ->
        val zpet = "UPDATE trzba SET stav_eet = 'CEKA' WHERE id = "
        val a = t.trzba()
        t.odmitni(a)
        val p = ";pokus=${t.posledniPokus(a)}"
        // 19 číslic ne, i když je id menší
        for (detail in listOf(
            "vse;do=${Long.MAX_VALUE}$p",
            "vse;do=$a;pokus=${Long.MAX_VALUE}",
            "trzba=0$a$p",
            "trzba=$a $p",
            "trzba=$a$p ",
        )) {
            t.zasahOdmitnuta(detail)
            t.odmitneSql(bezAuditu, zpet + a, "trzba")
        }
        // 18 číslic projde
        val do18 = "9".repeat(18)
        t.zasahOdmitnuta("vse;do=$do18;pokus=$do18")
        t.sql(zpet + a)
        assertEquals("CEKA", t.stav(a))
        // úvodní nuly: CAST je přečte jako číslo (zdokumentované chování)
        t.odmitni(a)
        t.zasahOdmitnuta("vse;do=000$a;pokus=000${t.posledniPokus(a)}")
        t.sql(zpet + a)
        assertEquals("CEKA", t.stav(a))
    }
}
