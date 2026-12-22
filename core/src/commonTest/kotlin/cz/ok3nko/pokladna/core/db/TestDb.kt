package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/*
 * Fixture testů invariantů schématu (návrh PR 2 kap. 10). Data jsou syntetická (nic z docs/zdroje).
 * Negativní případ mění jednu vlastnost platného řádku: řádky jako mapy sloupec → SQL literál
 * (`*Radek`), přepis přes `+`.
 */

internal const val ROK = 2027
internal const val STARSI = 2026
internal const val EIC = "CZ00000019"
internal const val ID_POKL = "pokl-1"

/** Konec detailu auditu změny Z z fixture [TestDb.pokladna] – `udalosti()` ho vynechá. */
internal const val ZNACKA_FIXTURE = ";test=fixture"

/** Částka v Datech: skutečné EetFormat.amount; mimo rozsah EET (jen testy hranic CHECK) stejný tvar ručně. */
internal fun castkaXml(halere: Long): String {
    if (halere > -10_000_000_000L && halere < 10_000_000_000L) return EetFormat.amount(halere)
    val abs = if (halere < 0) -halere else halere
    return (if (halere < 0) "-" else "") + (abs / 100) + "." + (abs % 100).toString().padStart(2, '0')
}

/**
 * `<v4:Data>` skutečnou serializací `EetXml.dataElement` (řazení atributů, escapování), konzistentní
 * se sloupci tržby (CHECK shody data_xml, PR 2).
 */
internal fun dataXml(
    porad: String,
    celkem: Long,
    eic: String = EIC,
    idJednotky: Long = 1,
    idPokl: String = ID_POKL,
    datTrzby: Long = 1_800_000_000L,
): String = EetXml.dataElement(
    mapOf(
        "eic_popl" to eic,
        "id_jednotky" to "$idJednotky",
        "id_pokl" to idPokl,
        "porad_cis" to porad,
        "dat_trzby" to EetFormat.dateTime(datTrzby),
        "celk_trzba" to castkaXml(celkem),
    ),
)

/** Syntetický POK z playgroundu: délka 39 (36 znaků UUID + „-ff“). */
internal fun pok(uuid: String) = "$uuid-ff"

/** Syntetický POK z produkce (nekončí „-ff“). */
internal fun pokProdukce(uuid: String) = "$uuid-01"

internal fun lit(s: String?) = if (s == null) "NULL" else "'" + s.replace("'", "''") + "'"

internal fun poradCis(rok: Int, z: Int, poradi: Long) =
    (rok % 100).toString().padStart(2, '0') + z + poradi.toString().padStart(7, '0')

/**
 * Testy nad `PokladnaCore` (driver bez [TestDb]): tržbu převede do ODMITNUTA tak, jak to pustí trigger
 * trzba_odmitnuti – aktivní certifikát (případně založí), pokus ODMITNUTO s kódem 3, pak UPDATE.
 */
internal fun SqlDriver.odmitniTrzbu(id: Long) {
    val cert = dotazLong("SELECT id FROM certifikat WHERE aktivni = 1") ?: run {
        val p = if (dotazString("SELECT prostredi FROM db_info WHERE id = 1") == "PRODUKCE") "prod" else "pg"
        // alias = prefix + otisk16 (certifikat_alias_presny, docs/35 kap. 3.7)
        val alias = "eet-$p-${"b".repeat(16)}"
        exec(
            "INSERT INTO certifikat (alias, der, otisk_sha256, subjekt, vydavatel, platny_od, platny_do, importovan, " +
                "aktivni) VALUES ('$alias', zeroblob(400), '${"b".repeat(64)}', 'CN=Test', 'CN=Vydavatel', " +
                "1700000000, 4000000000, 0, 0)",
        )
        val c = dotazLong("SELECT id FROM certifikat WHERE alias = '$alias'")!!
        // aktivace s auditem (certifikat_aktivace_audit, docs/31 kap. 5.2)
        exec(
            "INSERT INTO udalost (cas, typ, detail) VALUES (0, 'CERTIFIKAT_AKTIVACE', " +
                "'id=$c;predchozi=-;zmena=NOVY;pokus=' || (SELECT coalesce(max(id), 0) FROM pokus_odeslani))",
        )
        exec("UPDATE certifikat SET aktivni = 1 WHERE id = $c")
        c
    }
    val prvni = dotazLong("SELECT count(*) FROM pokus_odeslani WHERE trzba_id = $id AND stav != 'LOKALNI_CHYBA'") == 0L
    val cas = dotazLong("SELECT dat_trzby FROM trzba WHERE id = $id")!!
    exec(
        "INSERT INTO pokus_odeslani (trzba_id, uuid_zpravy, prvni_zaslani, dat_odesl, spoustec, certifikat_id, stav) " +
            "VALUES ($id, '${Uuid.random()}', ${if (prvni) 1 else 0}, $cas, 'RUCNE', $cert, 'PROBIHA')",
    )
    exec(
        "UPDATE pokus_odeslani SET stav = 'ODMITNUTO', kod_chyby = 3, ukonceno = $cas " +
            "WHERE trzba_id = $id AND stav = 'PROBIHA'",
    )
    exec("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $id")
}

/** Čerstvá DB daného prostředí a režimu (soubor, WAL, pragmy jako v aplikaci). */
internal fun sDb(
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    rezim: RezimDb = RezimDb.PLNY,
    blok: (TestDb) -> Unit,
) = vAdresari { adresar ->
    otevriDb(platforma.tovarna(adresar), parametry(prostredi, rezim)).pouzij { d -> blok(TestDb(d, prostredi)) }
}

/** Schéma bez řádku `db_info` (fail-closed stráže). */
internal fun sDbBezDbInfo(blok: (TestDb) -> Unit) = vAdresari { adresar ->
    otevriDb(platforma.tovarna(adresar), parametry().soubor, JenSchema).pouzij { d -> blok(TestDb(d, null)) }
}

internal class TestDb(val d: SqlDriver, val prostredi: EetEnvironment?) {
    val db = pokladnaDb(d)
    val zVychozi: Int = if (prostredi == EetEnvironment.PRODUKCE) 1 else 0
    val cas: Long = 1_800_000_000L
    private var poradiCert = 0

    /**
     * Certifikát pro pokusy (certifikat_id je povinné): aktivní certifikát DB, jinak vznikne při prvním pokusu
     * (aktivní – stráž certifikátu v `pokus_vznik`, docs/28 kap. 3.2).
     */
    val certPokusu: Long by lazy {
        d.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1") ?: certifikat(aktivni = true)
    }

    /** POK a příznak `test` odpovídající prostředí DB (docs/18 kap. 4). */
    fun pokProstredi(uuid: String) = if (prostredi == EetEnvironment.PRODUKCE) pokProdukce(uuid) else pok(uuid)
    val testProstredi: Long get() = if (prostredi == EetEnvironment.PRODUKCE) 0 else 1
    private var poradiPolozky = 0L

    fun sql(s: String) = d.exec(s)

    fun pocet(tabulka: String, kde: String = "1 = 1"): Long = d.dotazLong("SELECT count(*) FROM $tabulka WHERE $kde")!!

    fun maxId(tabulka: String): Long = d.dotazLong("SELECT max(id) FROM $tabulka")!!

    fun vloz(tabulka: String, radek: Map<String, String>) = sql(insert(tabulka, radek))

    fun insert(tabulka: String, radek: Map<String, String>, prikaz: String = "INSERT") =
        "$prikaz INTO $tabulka (${radek.keys.joinToString()}) VALUES (${radek.values.joinToString()})"

    /** Celá tabulka (včetně `rowid`) jako text pro „beze změny“. */
    fun tabulka(tabulka: String): String = radek(tabulka, "1 = 1")

    /** Snímek řádků podle podmínky [klic] (všechny sloupce + `rowid`, `quote`). */
    fun radek(tabulka: String, klic: String): String {
        val sloupce = listOf("rowid") + d.pragma("PRAGMA table_info($tabulka)", 6).map { it.split("|")[1] }
        check(sloupce.size > 1) { "table_info($tabulka) je prázdné" } // jinak by snímek porovnával jen rowid
        val vyraz = sloupce.joinToString(" || '|' || ") { "quote($it)" }
        return d.radky("SELECT $vyraz FROM $tabulka WHERE $klic ORDER BY rowid", 1).joinToString("\n")
    }

    /** Příkaz selže s [podretezec] (RAISE nebo text omezení) a [tabulky] zůstanou beze změny. */
    fun odmitne(podretezec: String, vararg tabulky: String, blok: () -> Unit) {
        val pred = tabulky.map { tabulka(it) }
        ocekavejChybu(podretezec, blok)
        assertEquals(pred, tabulky.map { tabulka(it) }, "tabulky ${tabulky.toList()} se změnily")
    }

    fun odmitneSql(podretezec: String, sql: String, vararg tabulky: String) = odmitne(podretezec, *tabulky) { sql(sql) }

    /**
     * Jako [odmitneSql], ale stačí kterýkoli z [podretezce]: když na tutéž událost reaguje víc
     * triggerů, pořadí jejich spuštění SQLite nezaručuje (S8).
     */
    fun odmitneNekterou(podretezce: List<String>, sql: String, vararg tabulky: String) {
        val pred = tabulky.map { tabulka(it) }
        val z = assertFails { sql(sql) }.zpravy()
        assertTrue(podretezce.any { z.contains(it, ignoreCase = true) }, "Čekáno některé z $podretezce, bylo: $z")
        assertEquals(pred, tabulky.map { tabulka(it) }, "tabulky ${tabulky.toList()} se změnily")
    }

    /** Selže (libovolné porušení, ne chyba syntaxe) a [tabulky] zůstanou beze změny. */
    fun selze(sql: String, vararg tabulky: String) {
        val pred = tabulky.map { tabulka(it) }
        val t = assertFails { sql(sql) }
        val z = t.zpravy()
        assertTrue(!z.contains("syntax", true) && !z.contains("no such", true), "chyba SQL místo odmítnutí: $z")
        assertEquals(pred, tabulky.map { tabulka(it) }, "tabulky ${tabulky.toList()} se změnily")
    }

    // --- konfigurace ---

    fun pokladnaRadek(z: Int = zVychozi) = mapOf(
        "id" to "1",
        "eic_popl" to lit(EIC),
        "id_jednotky" to "1",
        "id_pokl" to lit("pokl-1"),
        "cislo_zarizeni" to "$z",
        "mezni_doba_ms" to "2000",
        "zmeneno" to "$cas",
    )

    /**
     * Pokladna jako po volbě Z (docs/25 kap. 2.5): nejdřív audit (`prvni;z=-><b>` / `zmena;z=<a>-><b>`) se stejným
     * časem, pak zápis – jinak triggery `pokladna_z_audit(_insert)` zápis odmítnou.
     */
    fun pokladna(z: Int = zVychozi, mezniDobaMs: Long = 2000) {
        val stare = d.dotazLong("SELECT cislo_zarizeni FROM pokladna WHERE id = 1")
        if (stare == null) {
            auditZ("prvni;z=->$z$ZNACKA_FIXTURE")
            db.konfiguraceQueries.zalozitPokladnu(EIC, 1, "pokl-1", z.toLong(), mezniDobaMs, cas)
        } else {
            if (stare != z.toLong()) auditZ("zmena;z=$stare->$z$ZNACKA_FIXTURE")
            db.konfiguraceQueries.upravitPokladnu(EIC, 1, "pokl-1", mezniDobaMs, cas)
            db.konfiguraceQueries.zmenitZarizeni(z.toLong(), "pokl-1", cas)
        }
    }

    /** Audit změny Z těsně před zápisem (poslední záznam `udalost`, čas = `zmeneno`). */
    fun auditZ(detail: String, typ: TypUdalosti = TypUdalosti.ZMENA_POKLADNY, kdy: Long = cas) =
        db.udalostQueries.zapsat(kdy, typ, detail)

    /**
     * Dočasně zruší [triggery], provede [blok] a vrátí je v původním znění – fixture obejde stráž schématu, ale otisk
     * schématu DB (PR 7b) při otevření zůstane shodný.
     */
    fun bezTriggeru(vararg triggery: String, blok: () -> Unit) {
        val puvodni = triggery.map { n ->
            d.dotazString("SELECT sql FROM sqlite_master WHERE type = 'trigger' AND name = '$n'")!!
        }
        triggery.forEach { sql("DROP TRIGGER $it") }
        blok()
        puvodni.forEach { sql(it) }
    }

    /**
     * Audit ročního mazání, který by `udalost_rocni_mazani` odmítl (docs/48 kap. 3.2): testy řádkových stráží nad
     * podvrženým auditem.
     */
    fun podvrzeneMazani(detail: String?) =
        bezTriggeru("udalost_rocni_mazani") { db.udalostQueries.zapsat(cas, TypUdalosti.ROCNI_MAZANI, detail) }

    /** Testy CHECK a Z ↔ prostředí přímým SQL: zruší triggery auditu změny Z, které by je zakryly. */
    fun bezAudituZ() {
        sql("DROP TRIGGER pokladna_z_audit")
        sql("DROP TRIGGER pokladna_z_audit_insert")
    }

    fun prodejceRadek() = mapOf(
        "id" to "1",
        "jmeno" to lit("Prodejce"),
        "ico" to "NULL",
        "adresa" to lit("Ulice 1, Obec"),
        "iban" to "NULL",
        "qr_zprava" to "NULL",
        "zmeneno" to "$cas",
    )

    // --- certifikát ---

    fun aliasProstredi(): String {
        poradiCert++
        val p = if (prostredi == EetEnvironment.PRODUKCE) "prod" else "pg"
        return "eet-$p-" + poradiCert.toString().padStart(16, '0')
    }

    /**
     * Otisk fixture: začíná otiskem16 z aliasu, takže alias = `AliasKlice.pro(prostredi, otisk)` (fronta T4 váže
     * alias na otisk certifikátu, review po merge PR 6).
     */
    fun otiskFixture(alias: String): String = alias.takeLast(16).padEnd(64, 'a')

    fun certifikatRadek(alias: String = aliasProstredi(), aktivni: Boolean = false) = mapOf(
        "alias" to lit(alias), "der" to "zeroblob(400)",
        "otisk_sha256" to lit(otiskFixture(alias)), "subjekt" to lit("CN=Test"),
        "vydavatel" to lit("CN=Vydavatel"), "platny_od" to "1700000000", "platny_do" to "1900000000",
        "importovan" to "$cas", "aktivni" to if (aktivni) "1" else "0",
    )

    /** Certifikát jako import (docs/31 kap. 5.2): vznikne neaktivní, [aktivni] = aktivace s auditem. */
    fun certifikat(alias: String = aliasProstredi(), aktivni: Boolean = true): Long {
        db.certifikatQueries.vlozit(
            alias, ByteArray(400) { it.toByte() }, otiskFixture(alias), "CN=Test", null,
            "CN=Vydavatel", null, null, null, 1_700_000_000, 1_900_000_000, cas, 0,
        )
        val id = d.dotazLong("SELECT id FROM certifikat WHERE alias = ${lit(alias)}")!!
        if (aktivni) aktivujCertifikat(id)
        return id
    }

    /** Řádek certifikátu přímým SQL; „aktivni“ = 1 znamená vložit neaktivní a pak aktivovat s auditem. */
    fun vlozCertifikat(radek: Map<String, String>): Long {
        vloz("certifikat", radek + ("aktivni" to "0"))
        val id = d.dotazLong("SELECT id FROM certifikat WHERE alias = ${radek.getValue("alias")}")!!
        if (radek["aktivni"] == "1") aktivujCertifikat(id)
        return id
    }

    /** Audit aktivace (docs/31 kap. 5.5): 'id=<id>;predchozi=<aktivní>|-;zmena=NOVY;pokus=<max id pokusu>'. */
    fun auditAktivace(id: Long): String {
        val pred = d.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1 AND id != $id")?.toString() ?: "-"
        val pokus = d.dotazLong("SELECT coalesce(max(id), 0) FROM pokus_odeslani")
        return "id=$id;predchozi=$pred;zmena=NOVY;pokus=$pokus"
    }

    /** Aktivace jako import (certifikat_aktivace_audit): audit CERTIFIKAT_AKTIVACE jako poslední záznam, pak UPDATE. */
    fun aktivujCertifikat(id: Long) {
        db.udalostQueries.zapsat(cas, TypUdalosti.CERTIFIKAT_AKTIVACE, auditAktivace(id))
        sql("UPDATE certifikat SET aktivni = 1 WHERE id = $id")
    }

    // --- číselná řada ---

    fun rada(rok: Int = ROK, z: Int = zVychozi) = db.ciselnaRadaQueries.zalozitRadu(rok.toLong(), z.toLong())

    /** Další pořadí v řadě (rada se založí); jako zvysitRadu + posledniVRade v PR 6. */
    fun dalsiPoradi(rok: Int = ROK, z: Int = zVychozi): Long {
        rada(rok, z)
        sql("UPDATE ciselna_rada SET posledni = posledni + 1 WHERE rok = $rok AND zarizeni = $z")
        return d.dotazLong("SELECT posledni FROM ciselna_rada WHERE rok = $rok AND zarizeni = $z")!!
    }

    fun cisloRadek(
        rok: Int = ROK,
        z: Int = zVychozi,
        poradi: Long = dalsiPoradi(rok, z),
        ucel: String = "HOTOVE",
        stav: String = "POUZITO",
    ) = mapOf(
        "porad_cis" to lit(poradCis(rok, z, poradi)),
        "rok" to "$rok",
        "zarizeni" to "$z",
        "poradi" to "$poradi",
        "ucel" to lit(ucel),
        "stav" to lit(stav),
        "pridelen" to "$cas",
        "uzavren" to if (stav == "REZERVOVANO") "NULL" else "$cas",
    )

    /** Číslo dokladu; `PROPADLO` vzniká jako v aplikaci: rezervace (QR) → propadnout. */
    fun cislo(
        ucel: UcelCisla = UcelCisla.HOTOVE,
        stav: StavCisla = StavCisla.POUZITO,
        rok: Int = ROK,
        z: Int = zVychozi,
    ): String {
        val n = dalsiPoradi(rok, z)
        val porad = poradCis(rok, z, n)
        val vznik = if (stav == StavCisla.PROPADLO) StavCisla.REZERVOVANO else stav
        db.ciselnaRadaQueries.vlozitCislo(
            porad,
            rok.toLong(),
            z.toLong(),
            n,
            ucel,
            vznik,
            cas,
            if (vznik == StavCisla.REZERVOVANO) null else cas,
        )
        if (stav == StavCisla.PROPADLO) db.ciselnaRadaQueries.propadnout(cas, DuvodPropadnuti.ZRUSENO, porad)
        return porad
    }

    /** QR rezervace (T2): číslo REZERVOVANO + rezervace_qr + položky. */
    fun rezervace(
        castkaQr: Long = 10_000,
        celkem: Long = castkaQr,
        polozek: Int = 1,
        rok: Int = ROK,
        predvolbaId: Long? = null,
    ): String {
        val porad = cislo(UcelCisla.QR, StavCisla.REZERVOVANO, rok)
        db.ciselnaRadaQueries.vlozitRezervaci(porad, castkaQr, celkem)
        for (i in 1..polozek) {
            db.ciselnaRadaQueries.vlozitRezervacniPolozku(
                porad,
                i.toLong(),
                "Položka $i",
                1000,
                celkem,
                celkem,
                predvolbaId,
            )
        }
        return porad
    }

    // --- tržba ---

    fun trzbaRadek(porad: String = cislo(), celkem: Long = 10_000) = mapOf(
        "prostredi" to lit(prostredi?.kodDb ?: "PLAYGROUND"), "typ" to lit("PRODEJ"), "porad_cis" to lit(porad),
        "eic_popl" to lit(EIC), "id_jednotky" to "1", "id_pokl" to lit(ID_POKL), "dat_trzby" to "$cas",
        "celk_trzba" to "$celkem", "castka_hotove" to "$celkem", "castka_qr" to "0",
        "data_xml" to lit(dataXml(porad, celkem)), "puvodni_trzba_id" to "NULL", "vytvoreno" to "$cas",
    )

    fun trzba(celkem: Long = 10_000, hotove: Long = celkem, qr: Long = 0, porad: String = cislo()): Long {
        db.trzbaQueries.vlozit(
            prostredi!!, TypTrzby.PRODEJ, porad, EIC, 1, ID_POKL, cas, celkem, hotove, qr,
            dataXml(porad, celkem), null, null, null, cas,
        )
        return maxId("trzba")
    }

    /** Číslo tržby [id] (null, pokud neexistuje). */
    fun poradTrzby(id: Long): String? = d.dotazString("SELECT porad_cis FROM trzba WHERE id = $id")

    /** Storno s vazbou jako ProdejService: puvodni_porad_cis = číslo [puvodni] (O10). */
    fun storno(puvodni: Long, castka: Long, rok: Int = ROK): Long {
        val porad = cislo(UcelCisla.STORNO, rok = rok)
        db.trzbaQueries.vlozit(
            prostredi!!, TypTrzby.STORNO, porad, EIC, 1, ID_POKL, cas, castka, castka, 0,
            dataXml(porad, castka), puvodni, null, poradTrzby(puvodni), cas,
        )
        return maxId("trzba")
    }

    /** Řádek storna (vlastní číslo STORNO) pro přímé SQL; vazbu a sloupce O10 doplní volající. */
    fun stornoRadek(castka: Long, rok: Int = ROK) =
        trzbaRadek(cislo(UcelCisla.STORNO, rok = rok), celkem = castka) + ("typ" to "'STORNO'")

    /** Řádek storna s vazbou na [puvodni] a jeho číslem v puvodni_porad_cis (O10) pro přímé SQL. */
    fun stornoSVazbouRadek(puvodni: Long, castka: Long, rok: Int = ROK) = stornoRadek(castka, rok) +
        ("puvodni_trzba_id" to "$puvodni") + ("puvodni_porad_cis" to lit(poradTrzby(puvodni)))

    /** Storno bez vazby (O10): duvod_bez_vazby [duvod] (kód, i cizí), volitelně [puvodniPoradCis]. */
    fun stornoBezVazby(castka: Long, duvod: String, puvodniPoradCis: String? = null): Long {
        vloz(
            "trzba",
            stornoRadek(castka) + ("duvod_bez_vazby" to lit(duvod)) + ("puvodni_porad_cis" to lit(puvodniPoradCis)),
        )
        return maxId("trzba")
    }

    /** Audit zásahu u odmítnuté tržby (oprávnění trzba_znovu_audit), detail beze změny. */
    fun zasahOdmitnuta(detail: String) = db.udalostQueries.zapsat(cas, TypUdalosti.ZASAH_ODMITNUTA, detail)

    /** Poslední ukončený pokus tržby (0 bez pokusu) – část `pokus=` auditu zásahu. */
    fun posledniPokus(trzbaId: Long): Long =
        d.dotazLong("SELECT coalesce(max(id), 0) FROM pokus_odeslani WHERE trzba_id = $trzbaId AND stav != 'PROBIHA'")!!

    /** Detail auditu zásahu jedné tržby: 'trzba=<id>;pokus=<poslední ukončený pokus>'. */
    fun auditTrzby(trzbaId: Long) = "trzba=$trzbaId;pokus=${posledniPokus(trzbaId)}"

    /** Detail hromadného zásahu: 'vse;do=<t>;pokus=<max id pokusu>'. */
    fun auditVse(doId: Long) = "vse;do=$doId;pokus=${d.dotazLong("SELECT coalesce(max(id), 0) FROM pokus_odeslani")}"

    fun polozka(trzbaId: Long, poradi: Long = ++poradiPolozky, predvolbaId: Long? = null): Long {
        db.polozkaQueries.vlozit(trzbaId, poradi, "Káva", 1000, 5000, 5000, predvolbaId)
        return maxId("polozka")
    }

    /** Předvolba (docs/35 kap. 3.2) přes label `vlozit`; vrací id (vlozenoId platí jen v téže transakci). */
    fun predvolba(nazev: String = "Káva", cena: Long = 5000, poradi: Long = 0): Long {
        db.predvolbaQueries.vlozit(nazev, cena, poradi, cas, cas)
        return maxId("predvolba")
    }

    // --- pokusy ---

    /** Zabrání (T4): prvni_zaslani podle historie (D6, R24). */
    fun pokus(trzbaId: Long, spoustec: Spoustec = Spoustec.PRODEJ, priBlokaci: Boolean = false): Long {
        db.pokusQueries.zahajit(
            trzbaId,
            Uuid.random().toString(),
            if (prvniOcekavane(trzbaId)) 1 else 0,
            cas,
            spoustec,
            if (priBlokaci) 1 else 0,
            certPokusu,
        )
        return maxId("pokus_odeslani")
    }

    fun prvniOcekavane(trzbaId: Long): Boolean =
        pocet("pokus_odeslani", "trzba_id = $trzbaId AND stav != 'LOKALNI_CHYBA'") == 0L

    fun pokusRadek(trzbaId: Long, prvni: Boolean = prvniOcekavane(trzbaId)) = mapOf(
        "trzba_id" to "$trzbaId",
        "uuid_zpravy" to lit(Uuid.random().toString()),
        "prvni_zaslani" to if (prvni) "1" else "0",
        "dat_odesl" to "$cas",
        "spoustec" to lit("PRODEJ"),
        "pri_blokaci" to "0",
        "certifikat_id" to "$certPokusu",
        "stav" to lit("PROBIHA"),
    )

    fun ukonci(
        pokusId: Long,
        stav: StavPokusu,
        duvod: DuvodPokusu? = null,
        pok: String? = null,
        datPrij: Long? = null,
        text: String? = null,
        transactionId: String? = null,
        kodChyby: Long? = vychoziKod(stav, duvod),
        test: Long? = if (stav == StavPokusu.PRIJATO) testProstredi else null,
        // přijatý pokus s ověřeným podpisem FS (potvrzení mimo PLAYGROUND ho vyžaduje, trzba_potvrzeni_podpis)
        podpisOveren: Long? = if (stav == StavPokusu.PRIJATO) 1 else null,
        // PR 8: odchylka z platného měření prvního zaslání (> 0 = hodiny napřed), jinak NULL
        odchylkaCasuS: Long? = null,
    ) = db.pokusQueries.ukoncit(
        stav = stav, duvod = duvod, kodChyby = kodChyby, text = text, pok = pok, datPrij = datPrij, test = test,
        httpStatus = null, transactionId = transactionId, trvaniMs = null, velikostB = null,
        odchylkaCasuS = odchylkaCasuS,
        podpisOveren = podpisOveren, ukonceno = cas, id = pokusId,
    )

    /** Důvod konzistentní se stavem (CHECK pokusu, docs/16 kap. 5.2): skupina podle stavu. */
    fun vychoziDuvod(stav: StavPokusu): DuvodPokusu? = when (stav) {
        StavPokusu.LOKALNI_CHYBA -> DuvodPokusu.PODPIS
        StavPokusu.NEPLATNA_ODPOVED -> DuvodPokusu.POK_NEPLATNY
        StavPokusu.NEDORUCENO -> DuvodPokusu.TIMEOUT
        else -> null
    }

    /** Kód chyby konzistentní se stavem (CHECK pokusu): ODMITNUTO 3, DOCASNA_CHYBA −1; s Faultem bez kódu. */
    fun vychoziKod(stav: StavPokusu, duvod: DuvodPokusu?): Long? = when {
        duvod == DuvodPokusu.FAULT_CLIENT || duvod == DuvodPokusu.FAULT_SERVER -> null
        stav == StavPokusu.ODMITNUTO -> 3
        stav == StavPokusu.DOCASNA_CHYBA -> -1
        else -> null
    }

    /** CEKA → ODMITNUTA tak, jak to pustí trigger trzba_odmitnuti: nejdřív pokus ODMITNUTO s kódem [kod]. */
    fun odmitni(trzbaId: Long, kod: Long = 3) {
        ukonci(pokus(trzbaId, Spoustec.RUCNE), StavPokusu.ODMITNUTO, kodChyby = kod)
        sql("UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = $trzbaId")
    }

    /** ODMITNUTA → CEKA s auditem 'trzba=<id>;pokus=<p>' (trigger trzba_znovu_audit). */
    fun znovuZarad(trzbaId: Long) {
        zasahOdmitnuta(auditTrzby(trzbaId))
        sql("UPDATE trzba SET stav_eet = 'CEKA' WHERE id = $trzbaId")
    }

    fun lokalniChyba(pokusId: Long, duvod: DuvodPokusu) = db.pokusQueries.naLokalniChybu(duvod, null, cas, pokusId)

    fun prerus(pokusId: Long) = db.pokusQueries.prerusit(cas, pokusId)

    fun uuid(pokusId: Long): String = d.dotazString("SELECT uuid_zpravy FROM pokus_odeslani WHERE id = $pokusId")!!

    /**
     * Pokus → PRIJATO (pok, dat_prij) → potvrdit (T5). Vrací POK. [odchylkaCasuS] ≠ null = platné měření času
     * (PR 8: jen takový pokus počítá label `datPrijOvereny`).
     */
    fun potvrd(trzbaId: Long, odchylkaCasuS: Long? = null): String {
        val p = pokus(trzbaId)
        val pok = pokProstredi(uuid(p))
        ukonci(p, StavPokusu.PRIJATO, pok = pok, datPrij = cas, odchylkaCasuS = odchylkaCasuS)
        db.trzbaQueries.potvrdit(pok, cas, trzbaId)
        assertEquals("POTVRZENA", d.dotazString("SELECT stav_eet FROM trzba WHERE id = $trzbaId"))
        return pok
    }

    fun varovani(pokusId: Long, poradi: Long = 1) = db.pokusQueries.vlozitVarovani(pokusId, poradi, 1, "Varování")

    fun udalost(typ: TypUdalosti = TypUdalosti.MIGRACE): Long {
        db.udalostQueries.zapsat(cas, typ, null)
        return maxId("udalost")
    }
}
