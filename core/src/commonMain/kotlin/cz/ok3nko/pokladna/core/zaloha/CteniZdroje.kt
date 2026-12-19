package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.CteciSpojeni
import cz.ok3nko.pokladna.core.db.NazevSouboru

/**
 * Pravidla [ValidatorEvidence] čtená SQL dotazem v [ZdrojDb.porusena]: výsledek je počet porušení, `0` = v pořádku.
 * [kod] jde do logu a do výsledku, nikdy hodnota z cizího souboru.
 */
internal enum class PravidloValidatoru(val kod: String) {
    TYPEOF_TRZBA("typeof_trzba"),
    TYPEOF_CISLO("typeof_cislo"),
    TYPEOF_POKUS("typeof_pokus"),
    TYPEOF_OSTATNI("typeof_ostatni"),
    DB_INFO("db_info"),
    POKLADNA_JEDNA("pokladna_jedna"),
    PROSTREDI_TRZBA("prostredi_trzba"),
    Z_TRZBA("z_trzba"),
    Z_RADY("z_rady"),
    CASY_TRZBA("casy_trzba"),
    CASY_POKUS("casy_pokus"),
    CASY_UDALOST("casy_udalost"),
    CASY_CISLO("casy_cislo"),
    CASY_OSTATNI("casy_ostatni"),
    DAT_PRIJ("dat_prij"),
    RADA_BEZ_MEZER("rada_bez_mezer"),
    REZERVACE_QR("rezervace_qr"),
    REZERVACE_POLOZKY("rezervace_polozky"),
    TRZBA_CISLO("trzba_cislo"),
    TRZBA_SHODA("trzba_shoda"),
    STORNO_VAZBA("storno_vazba"),
    STORNO_SOUCET("storno_soucet"),
    TRZBA_POTVRZENA("trzba_potvrzena"),
    TRZBA_ODMITNUTA("trzba_odmitnuta"),
    POKUS_VYSLEDEK("pokus_vysledek"),
    POKUS_SPOUSTEC("pokus_spoustec"),
    POKUS_PRVNI("pokus_prvni"),
    POKUS_CERTIFIKAT("pokus_certifikat"),
    CERTIFIKAT_AKTIVNI("certifikat_aktivni"),
    CERTIFIKAT_ALIAS("certifikat_alias"),
    UZAVERKA_NAVAZNOST("uzaverka_navaznost"),
    VYDANA_PORADI("vydana_poradi"),
    VYDANA_POPIS("vydana_popis"),

    // čtená a porovnávaná v Kotlinu (výčty, DER, Data), ne SQL počtem
    CISLO_PROPADNUTI("cislo_propadnuti"),
    UDALOST_TYP("udalost_typ"),
    CERTIFIKAT_DER("certifikat_der"),
    DATA_XML("data_xml"),
    TRZBA_PROSTREDI_Z("trzba_prostredi_z"),
    ;

    /** Pravidla s časovou mezí: dotaz dostane [ZdrojDb.porusena] mez dvakrát (`?` = `CAST(? AS INTEGER)`). */
    val sMezi: Boolean
        get() = this in setOf(CASY_TRZBA, CASY_POKUS, CASY_UDALOST, CASY_CISLO, CASY_OSTATNI)
}

/** Řádek `trzba` pro znovusestavení Dat (kap. 2.7); hodnoty prošly pravidly `typeof_*`. */
internal class RadekTrzby(
    val id: Long,
    val prostredi: String,
    val poradCis: String,
    val eic: String,
    val idJednotky: String,
    val idPokl: String,
    val datTrzby: Long,
    val celkTrzba: Long,
    val dataXml: String,
) {
    override fun toString(): String = "RadekTrzby($id)"
}

/** Údaje zálohy pro náhled (docs/43 kap. 2.8); `toString` nesmí vypsat IBAN ani EIČ. */
internal class UdajeZdroje(
    val prodejce: Prodejce?,
    val pokladna: PokladnaZdroje?,
    val pocetTrzeb: Long,
    val posledniCislo: String?,
    val posledniCas: Long?,
    val ceka: Long,
    val odmitnuto: Long,
    val qr: QrZdroje?,
    val pocetPredvoleb: Long,
    val pocetNastaveni: Long,
    val pocetCertifikatu: Long,
) {
    override fun toString(): String = "UdajeZdroje(trzeb=$pocetTrzeb)"
}

internal class Prodejce(val jmeno: String, val ico: String?, val adresa: String, val iban: String?) {
    override fun toString(): String = "Prodejce"
}

internal class PokladnaZdroje(val eic: String, val idJednotky: String, val idPokl: String, val z: Int) {
    override fun toString(): String = "PokladnaZdroje"
}

internal class QrZdroje(val poradCis: String, val castkaQr: Long, val celkem: Long) {
    override fun toString(): String = "QrZdroje"
}

/**
 * Čtení cizí DB ze zálohy přes **zpevněné spojení** (`UlozisteDb.otevriNeduveryhodnou`, docs/24 kap. 5.3, docs/43
 * kap. 2.7): jen pro čtení, `trusted_schema=OFF`, limity délky hodnoty a SQL, časový rozpočet (výchozí [ROZPOCET_MS]).
 * **Veškeré SQL nad cizím souborem je tady** jako literály (kontrola Z14a/Z14b); hodnoty jdou jen jako parametry
 * `dotaz(sql, od, doo)`. Nic se nezapisuje, výjimky nesou jen typ.
 */
internal class CteniZdroje(private val u: UlozisteDb) {
    /** Otevře zpevněné spojení nad [n], předá [blok] a spojení zavře. */
    fun <T> otevri(
        n: NazevSouboru.Smazatelny.ObnovaTmp,
        immutable: Boolean,
        rozpocetMs: Long = ROZPOCET_MS,
        blok: (ZdrojDb) -> T,
    ): T = u.otevriNeduveryhodnou(n, immutable, rozpocetMs).use { blok(ZdrojDb(it)) }

    companion object {
        /** Časový rozpočet čtení jednoho zdroje (docs/43 kap. 2.7 [D]). */
        const val ROZPOCET_MS = 60_000L
    }
}

/** Čtení jednoho otevřeného zdroje; viz [CteniZdroje]. */
@Suppress("LargeClass", "TooManyFunctions") // veškeré SQL nad cizím souborem je v jednom souboru (Z14a)
internal class ZdrojDb(private val c: CteciSpojeni) {
    /** `PRAGMA user_version`; `null` = nečitelné. */
    fun verze(): Long? = c.dotaz("PRAGMA user_version").singleOrNull()?.singleOrNull()?.toLongOrNull()

    /** Objekty schématu `(type, name, tbl_name, sql)`; více než [MAX_OBJEKTU] řádků nebo dlouhé `sql` = `null`. */
    fun schema(): List<List<String?>>? {
        val r = c.dotaz(
            "SELECT substr(type, 1, 16), substr(name, 1, 128), substr(tbl_name, 1, 128), substr(sql, 1, 16384), " +
                "coalesce(length(sql) > 16384, 0) FROM sqlite_master ORDER BY type, name LIMIT 500",
        )
        if (r.size >= MAX_OBJEKTU || r.any { it.size != SLOUPCU_SCHEMATU || it[PRIZNAK_DLOUHE] != "0" }) return null
        return r.map { it.take(PRIZNAK_DLOUHE) }
    }

    /** `(prostredi, rezim)` z `db_info`; `null` = ne právě jeden řádek. */
    fun dbInfo(): Pair<String?, String?>? {
        val r = c.dotaz("SELECT substr(prostredi, 1, 16), substr(rezim, 1, 16) FROM db_info LIMIT 2")
        return r.singleOrNull()?.let { it[0] to it[1] }
    }

    /** Počet porušení pravidla [p]; [mez] = časová mez pro [PravidloValidatoru.sMezi]. */
    @Suppress("CyclomaticComplexMethod", "LongMethod") // jeden dotaz na pravidlo
    fun porusena(p: PravidloValidatoru, mez: Long = 0): Long {
        val r = when (p) {
            PravidloValidatoru.TYPEOF_TRZBA -> c.dotaz(
                "SELECT count(*) FROM trzba WHERE typeof(id) != 'integer' OR typeof(prostredi) != 'text' " +
                    "OR typeof(typ) != 'text' OR typeof(porad_cis) != 'text' OR typeof(eic_popl) != 'text' " +
                    "OR typeof(id_jednotky) != 'integer' OR typeof(id_pokl) != 'text' " +
                    "OR typeof(dat_trzby) != 'integer' OR typeof(celk_trzba) != 'integer' " +
                    "OR typeof(castka_hotove) != 'integer' OR typeof(castka_qr) != 'integer' " +
                    "OR typeof(data_xml) != 'text' OR typeof(stav_eet) != 'text' OR typeof(vytvoreno) != 'integer' " +
                    "OR (puvodni_trzba_id IS NOT NULL AND typeof(puvodni_trzba_id) != 'integer') " +
                    "OR (dat_prij IS NOT NULL AND typeof(dat_prij) != 'integer') " +
                    "OR (pok IS NOT NULL AND typeof(pok) != 'text') " +
                    "OR (dalsi_pokus_po IS NOT NULL AND typeof(dalsi_pokus_po) != 'integer')",
            )

            PravidloValidatoru.TYPEOF_CISLO -> c.dotaz(
                "SELECT (SELECT count(*) FROM cislo_dokladu WHERE typeof(porad_cis) != 'text' " +
                    "OR typeof(rok) != 'integer' OR typeof(zarizeni) != 'integer' OR typeof(poradi) != 'integer' " +
                    "OR typeof(ucel) != 'text' OR typeof(stav) != 'text' OR typeof(pridelen) != 'integer' " +
                    "OR (uzavren IS NOT NULL AND typeof(uzavren) != 'integer') " +
                    "OR (duvod_propadnuti IS NOT NULL AND typeof(duvod_propadnuti) != 'text')) " +
                    "+ (SELECT count(*) FROM ciselna_rada WHERE typeof(rok) != 'integer' " +
                    "OR typeof(zarizeni) != 'integer' OR typeof(posledni) != 'integer')",
            )

            PravidloValidatoru.TYPEOF_POKUS -> c.dotaz(
                "SELECT count(*) FROM pokus_odeslani WHERE typeof(id) != 'integer' OR typeof(trzba_id) != 'integer' " +
                    "OR typeof(uuid_zpravy) != 'text' OR typeof(prvni_zaslani) != 'integer' " +
                    "OR typeof(dat_odesl) != 'integer' OR typeof(spoustec) != 'text' " +
                    "OR typeof(pri_blokaci) != 'integer' OR typeof(certifikat_id) != 'integer' " +
                    "OR typeof(stav) != 'text' OR (duvod IS NOT NULL AND typeof(duvod) != 'text') " +
                    "OR (kod_chyby IS NOT NULL AND typeof(kod_chyby) != 'integer') " +
                    "OR (pok IS NOT NULL AND typeof(pok) != 'text') " +
                    "OR (dat_prij IS NOT NULL AND typeof(dat_prij) != 'integer') " +
                    "OR (test IS NOT NULL AND typeof(test) != 'integer') " +
                    "OR (ukonceno IS NOT NULL AND typeof(ukonceno) != 'integer') " +
                    "OR (podpis_overen IS NOT NULL AND typeof(podpis_overen) != 'integer')",
            )

            PravidloValidatoru.TYPEOF_OSTATNI -> c.dotaz(
                "SELECT (SELECT count(*) FROM udalost WHERE typeof(id) != 'integer' OR typeof(cas) != 'integer' " +
                    "OR typeof(typ) != 'text') " +
                    "+ (SELECT count(*) FROM certifikat WHERE typeof(id) != 'integer' " +
                    "OR typeof(platny_od) != 'integer' OR typeof(platny_do) != 'integer' " +
                    "OR typeof(importovan) != 'integer' OR typeof(aktivni) != 'integer' " +
                    "OR typeof(alias) != 'text' OR typeof(otisk_sha256) != 'text' OR typeof(der) != 'blob') " +
                    "+ (SELECT count(*) FROM pokladna WHERE typeof(cislo_zarizeni) != 'integer' " +
                    "OR typeof(id_jednotky) != 'integer' OR typeof(eic_popl) != 'text' OR typeof(id_pokl) != 'text') " +
                    "+ (SELECT count(*) FROM uzaverka WHERE typeof(vytvoreno) != 'integer' " +
                    "OR typeof(trzba_po) != 'integer' OR typeof(trzba_do) != 'integer') " +
                    "+ (SELECT count(*) FROM vydana_uctenka WHERE typeof(trzba_id) != 'integer' " +
                    "OR typeof(poradi) != 'integer' OR typeof(cas) != 'integer') " +
                    "+ (SELECT count(*) FROM rezervace_qr WHERE typeof(castka_qr) != 'integer' " +
                    "OR typeof(celkem) != 'integer') " +
                    "+ (SELECT count(*) FROM rezervace_polozka WHERE typeof(poradi) != 'integer' " +
                    "OR typeof(nazev) != 'text' OR typeof(mnozstvi_tisicin) != 'integer')",
            )

            PravidloValidatoru.DB_INFO -> c.dotaz(
                "SELECT CASE WHEN (SELECT count(*) FROM db_info) = 1 " +
                    "AND (SELECT count(*) FROM db_info WHERE id = 1 AND rezim = 'PLNY') = 1 THEN 0 ELSE 1 END",
            )

            PravidloValidatoru.POKLADNA_JEDNA -> c.dotaz(
                "SELECT CASE WHEN (SELECT count(*) FROM pokladna) <= 1 THEN 0 ELSE 1 END",
            )

            PravidloValidatoru.PROSTREDI_TRZBA -> c.dotaz(
                "SELECT count(*) FROM trzba WHERE prostredi IS NOT (SELECT prostredi FROM db_info WHERE id = 1)",
            )

            PravidloValidatoru.Z_TRZBA -> c.dotaz(
                "SELECT count(*) FROM trzba WHERE NOT (" +
                    "((SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND' AND substr(porad_cis, 3, 1) = '0') " +
                    "OR ((SELECT prostredi FROM db_info WHERE id = 1) = 'PRODUKCE' " +
                    "AND substr(porad_cis, 3, 1) GLOB '[1-9]'))",
            )

            PravidloValidatoru.Z_RADY -> c.dotaz(
                "SELECT (SELECT count(*) FROM ciselna_rada WHERE (zarizeni = 0) " +
                    "IS NOT ((SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND')) " +
                    "+ (SELECT count(*) FROM cislo_dokladu WHERE (zarizeni = 0) " +
                    "IS NOT ((SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND')) " +
                    "+ (SELECT count(*) FROM pokladna WHERE (cislo_zarizeni = 0) " +
                    "IS NOT ((SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND'))",
            )

            PravidloValidatoru.CASY_TRZBA -> c.dotaz(
                "SELECT count(*) FROM trzba WHERE dat_trzby > CAST(? AS INTEGER) OR vytvoreno > CAST(? AS INTEGER)",
                mez,
                mez,
            )

            PravidloValidatoru.CASY_POKUS -> c.dotaz(
                "SELECT count(*) FROM pokus_odeslani WHERE dat_odesl > CAST(? AS INTEGER) " +
                    "OR coalesce(ukonceno, 0) > CAST(? AS INTEGER)",
                mez,
                mez,
            )

            PravidloValidatoru.CASY_UDALOST -> c.dotaz(
                "SELECT (SELECT count(*) FROM udalost WHERE cas > CAST(? AS INTEGER)) " +
                    "+ (SELECT count(*) FROM vydana_uctenka WHERE cas > CAST(? AS INTEGER))",
                mez,
                mez,
            )

            PravidloValidatoru.CASY_CISLO -> c.dotaz(
                "SELECT count(*) FROM cislo_dokladu WHERE pridelen > CAST(? AS INTEGER) " +
                    "OR coalesce(uzavren, 0) > CAST(? AS INTEGER)",
                mez,
                mez,
            )

            PravidloValidatoru.CASY_OSTATNI -> c.dotaz(
                "SELECT (SELECT count(*) FROM certifikat WHERE importovan > CAST(? AS INTEGER)) " +
                    "+ (SELECT count(*) FROM uzaverka WHERE vytvoreno > CAST(? AS INTEGER))",
                mez,
                mez,
            )

            PravidloValidatoru.DAT_PRIJ -> c.dotaz(
                "SELECT count(*) FROM pokus_odeslani WHERE dat_prij IS NOT NULL " +
                    "AND dat_prij > coalesce(ukonceno, dat_odesl) + 86400",
            )

            PravidloValidatoru.RADA_BEZ_MEZER -> c.dotaz(
                "SELECT count(*) FROM ciselna_rada r WHERE r.posledni != (SELECT count(*) FROM cislo_dokladu c " +
                    "WHERE c.rok = r.rok AND c.zarizeni = r.zarizeni) " +
                    "OR r.posledni != coalesce((SELECT max(c.poradi) FROM cislo_dokladu c " +
                    "WHERE c.rok = r.rok AND c.zarizeni = r.zarizeni), 0)",
            )

            PravidloValidatoru.REZERVACE_QR -> c.dotaz(
                "SELECT count(*) FROM rezervace_qr r WHERE NOT EXISTS (SELECT 1 FROM cislo_dokladu c " +
                    "WHERE c.porad_cis = r.porad_cis AND c.ucel = 'QR') " +
                    "OR (SELECT count(*) FROM cislo_dokladu WHERE stav = 'REZERVOVANO') > 1",
            )

            PravidloValidatoru.REZERVACE_POLOZKY -> c.dotaz(
                "SELECT count(*) FROM rezervace_polozka p WHERE NOT coalesce(length(p.nazev) BETWEEN 1 AND 100 " +
                    "AND instr(CAST(p.nazev AS BLOB), zeroblob(1)) = 0 AND p.mnozstvi_tisicin != 0, 0) " +
                    "OR NOT EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.porad_cis = p.porad_cis AND c.ucel = 'QR')",
            )

            PravidloValidatoru.TRZBA_CISLO -> c.dotaz(
                "SELECT count(*) FROM trzba t WHERE NOT EXISTS (SELECT 1 FROM cislo_dokladu c " +
                    "WHERE c.porad_cis = t.porad_cis AND c.stav = 'POUZITO' AND " +
                    "((t.typ = 'PRODEJ' AND c.ucel IN ('HOTOVE', 'QR')) OR (t.typ = 'STORNO' AND c.ucel = 'STORNO')))",
            )

            PravidloValidatoru.TRZBA_SHODA -> c.dotaz(
                "SELECT count(*) FROM trzba t WHERE NOT EXISTS (SELECT 1 FROM cislo_dokladu c " +
                    "LEFT JOIN rezervace_qr r ON r.porad_cis = c.porad_cis WHERE c.porad_cis = t.porad_cis AND " +
                    "((c.ucel IN ('HOTOVE', 'STORNO') AND c.pridelen = t.dat_trzby) " +
                    "OR (c.ucel = 'QR' AND c.uzavren = t.dat_trzby AND r.celkem = t.celk_trzba " +
                    "AND r.castka_qr = t.castka_qr)))",
            )

            PravidloValidatoru.STORNO_VAZBA -> c.dotaz(
                "SELECT count(*) FROM trzba t WHERE t.typ = 'STORNO' AND " +
                    "((t.puvodni_trzba_id IS NULL) = (t.duvod_bez_vazby IS NULL) " +
                    "OR (t.duvod_bez_vazby IS NOT NULL AND t.duvod_bez_vazby NOT IN ('JINE_ZARIZENI', " +
                    "'PRODEJ_NEDOSTUPNY')) " +
                    "OR (t.puvodni_trzba_id IS NOT NULL AND NOT EXISTS (SELECT 1 FROM trzba p " +
                    "WHERE p.id = t.puvodni_trzba_id AND p.typ = 'PRODEJ' AND p.porad_cis IS t.puvodni_porad_cis)))",
            )

            PravidloValidatoru.STORNO_SOUCET -> c.dotaz(
                "SELECT count(*) FROM trzba p WHERE p.typ = 'PRODEJ' AND p.celk_trzba " +
                    "+ (SELECT coalesce(sum(s.celk_trzba), 0) FROM trzba s WHERE s.puvodni_trzba_id = p.id) " +
                    "+ (SELECT coalesce(sum(s.celk_trzba), 0) FROM trzba s WHERE s.puvodni_trzba_id IS NULL " +
                    "AND s.typ = 'STORNO' AND s.puvodni_porad_cis = p.porad_cis) < 0",
            )

            PravidloValidatoru.TRZBA_POTVRZENA -> c.dotaz(
                "SELECT count(*) FROM trzba t WHERE t.stav_eet = 'POTVRZENA' AND NOT EXISTS (" +
                    "SELECT 1 FROM pokus_odeslani p, db_info i WHERE i.id = 1 AND p.trzba_id = t.id " +
                    // unární + vypíná index podle dat_prij (stejné časy by dělaly dotaz kvadratický)
                    "AND p.stav = 'PRIJATO' AND p.pok = t.pok AND +p.dat_prij IS t.dat_prij " +
                    "AND ((i.prostredi = 'PLAYGROUND' AND p.test IS 1 AND lower(substr(p.pok, -3)) = '-ff') " +
                    "OR (i.prostredi = 'PRODUKCE' AND p.test IS 0 AND lower(substr(p.pok, -3)) != '-ff' " +
                    "AND p.podpis_overen IS 1)))",
            )

            PravidloValidatoru.TRZBA_ODMITNUTA -> c.dotaz(
                "SELECT count(*) FROM trzba t WHERE t.stav_eet = 'ODMITNUTA' AND NOT EXISTS (" +
                    "SELECT 1 FROM pokus_odeslani p WHERE p.id = (SELECT max(q.id) FROM pokus_odeslani q " +
                    "WHERE q.trzba_id = t.id AND q.stav != 'PROBIHA') AND p.stav = 'ODMITNUTO' " +
                    "AND p.kod_chyby IS NOT 4)",
            )

            PravidloValidatoru.POKUS_VYSLEDEK -> c.dotaz(
                "SELECT count(*) FROM pokus_odeslani WHERE (duvod IS NOT NULL AND duvod NOT IN (" +
                    "'KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', 'PODPIS', 'VELIKOST', 'SESTAVENI', 'ZASTARALA', " +
                    "'PRED_ODESLANIM', 'POK_NEPLATNY', 'UUID_NESOUHLASI', 'TEST_PRIZNAK', 'OVERENI_V_OSTREM', " +
                    "'DAT_PRIJ_NEPLATNY', 'STRUKTURA', 'PODPIS_NEOVEREN', 'FAULT_SERVER', 'FAULT_CLIENT', " +
                    "'TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', 'NENI_XML', 'TELO_PRILIS_VELKE')) " +
                    "OR NOT coalesce((stav IN ('PROBIHA', 'PRERUSENO', 'PRIJATO') AND duvod IS NULL) " +
                    "OR (stav = 'ODMITNUTO' AND ((coalesce(kod_chyby > 0 AND kod_chyby != 8, 0) AND duvod IS NULL) " +
                    "OR (kod_chyby IS NULL AND duvod IS 'FAULT_CLIENT'))) " +
                    "OR (stav = 'DOCASNA_CHYBA' AND ((coalesce(kod_chyby BETWEEN -999 AND -1 OR kod_chyby = 8, 0) " +
                    "AND duvod IS NULL) OR (kod_chyby IS NULL AND duvod IS 'FAULT_SERVER'))) " +
                    "OR (stav = 'NEDORUCENO' AND coalesce(duvod IN ('TIMEOUT', 'SIT', 'HTTP', 'REDIRECT', " +
                    "'NENI_XML', 'TELO_PRILIS_VELKE'), 0)) " +
                    "OR (stav = 'LOKALNI_CHYBA' AND coalesce(duvod IN ('KLIC_DOCASNE_NEDOSTUPNY', 'KLIC_CHYBI', " +
                    "'PODPIS', 'VELIKOST', 'SESTAVENI', 'ZASTARALA', 'PRED_ODESLANIM'), 0)) " +
                    "OR (stav = 'NEPLATNA_ODPOVED' AND coalesce(duvod IN ('POK_NEPLATNY', 'DAT_PRIJ_NEPLATNY', " +
                    "'STRUKTURA', 'UUID_NESOUHLASI', 'TEST_PRIZNAK', 'OVERENI_V_OSTREM', 'PODPIS_NEOVEREN'), 0)), 0)",
            )

            PravidloValidatoru.POKUS_SPOUSTEC -> c.dotaz(
                "SELECT count(*) FROM pokus_odeslani WHERE spoustec NOT IN ('PRODEJ', 'SIT', 'START', 'POPREDI', " +
                    "'RUCNE', 'PLAN', 'POZADI', 'UZAVERKA', 'CERTIFIKAT')",
            )

            PravidloValidatoru.POKUS_PRVNI -> c.dotaz(
                "SELECT count(*) FROM pokus_odeslani p WHERE p.prvni_zaslani IS NOT (NOT EXISTS (" +
                    "SELECT 1 FROM pokus_odeslani q WHERE q.trzba_id = p.trzba_id AND q.id < p.id " +
                    "AND q.stav != 'LOKALNI_CHYBA'))",
            )

            PravidloValidatoru.POKUS_CERTIFIKAT -> c.dotaz(
                "SELECT count(*) FROM pokus_odeslani p WHERE NOT EXISTS (SELECT 1 FROM certifikat c " +
                    "WHERE c.id = p.certifikat_id AND c.platny_od <= p.dat_odesl AND c.platny_do > p.dat_odesl + 600)",
            )

            PravidloValidatoru.CERTIFIKAT_AKTIVNI -> c.dotaz(
                "SELECT CASE WHEN (SELECT count(*) FROM certifikat WHERE aktivni = 1) > 1 THEN 1 ELSE 0 END",
            )

            PravidloValidatoru.CERTIFIKAT_ALIAS -> c.dotaz(
                "SELECT count(*) FROM certifikat c WHERE NOT (" +
                    "(c.alias = 'eet-pg-' || substr(c.otisk_sha256, 1, 16) " +
                    "AND (SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND') " +
                    "OR (c.alias = 'eet-prod-' || substr(c.otisk_sha256, 1, 16) " +
                    "AND (SELECT prostredi FROM db_info WHERE id = 1) = 'PRODUKCE'))",
            )

            PravidloValidatoru.UZAVERKA_NAVAZNOST -> c.dotaz(
                "SELECT count(*) FROM uzaverka u WHERE u.trzba_po != coalesce((SELECT p.trzba_do FROM uzaverka p " +
                    "WHERE p.id = (SELECT max(w.id) FROM uzaverka w WHERE w.id < u.id)), 0) " +
                    "OR u.trzba_do > (SELECT coalesce(max(id), 0) FROM trzba)",
            )

            PravidloValidatoru.VYDANA_PORADI -> c.dotaz(
                "SELECT count(*) FROM vydana_uctenka v WHERE v.poradi > 1 AND NOT EXISTS (SELECT 1 " +
                    "FROM vydana_uctenka w WHERE w.trzba_id = v.trzba_id AND w.poradi = v.poradi - 1)",
            )

            PravidloValidatoru.VYDANA_POPIS -> c.dotaz(
                "SELECT count(*) FROM vydana_uctenka v WHERE (v.poradi != 1 AND v.popis_sortimentu IS NOT NULL) " +
                    "OR (v.poradi = 1 AND v.popis_sortimentu IS NULL " +
                    "AND NOT EXISTS (SELECT 1 FROM polozka WHERE trzba_id = v.trzba_id))",
            )

            else -> error("Pravidlo ${p.kod} se nečte počtem")
        }
        return r.singleOrNull()?.singleOrNull()?.toLongOrNull() ?: Long.MAX_VALUE
    }

    /** Různé důvody propadnutí čísel (nejvýš 20); `null` = nečitelné. */
    fun duvodyPropadnuti(): List<String>? = c.dotaz(
        "SELECT DISTINCT substr(duvod_propadnuti, 1, 32) FROM cislo_dokladu WHERE duvod_propadnuti IS NOT NULL " +
            "LIMIT 20",
    ).map { it.singleOrNull() ?: return null }

    /** Různé typy událostí (nejvýš 100). */
    fun typyUdalosti(): List<String>? = c.dotaz("SELECT DISTINCT substr(typ, 1, 32) FROM udalost LIMIT 100")
        .map { it.singleOrNull() ?: return null }

    /** Certifikáty `(otisk_sha256, hex(DER))`; DER 300 až 8192 B (CHECK), tedy hex nejvýš 16 KiB. */
    fun certifikaty(): List<Pair<String, String>>? = c.dotaz(
        "SELECT substr(otisk_sha256, 1, 64), substr(hex(der), 1, 16400) FROM certifikat LIMIT 50",
    ).map { r -> (r.getOrNull(0) ?: return null) to (r.getOrNull(1) ?: return null) }

    /** Největší `trzba.id` (0 bez tržeb). */
    fun maxIdTrzby(): Long = c.dotaz("SELECT coalesce(max(id), 0) FROM trzba").single().single()!!.toLong()

    /** Tržby s `id` v rozsahu [od], [doo] (včetně), nejvýš [STRANKA] řádků. */
    fun trzby(od: Long, doo: Long): List<RadekTrzby> = c.dotaz(
        "SELECT id, prostredi, porad_cis, eic_popl, id_jednotky, id_pokl, dat_trzby, celk_trzba, data_xml " +
            "FROM trzba WHERE id BETWEEN CAST(? AS INTEGER) AND CAST(? AS INTEGER) ORDER BY id LIMIT 5000",
        od,
        doo,
    ).map { r ->
        val i = r.iterator() // sloupce v pořadí dotazu
        RadekTrzby(
            id = i.next()!!.toLong(),
            prostredi = i.next()!!,
            poradCis = i.next()!!,
            eic = i.next()!!,
            idJednotky = i.next()!!,
            idPokl = i.next()!!,
            datTrzby = i.next()!!.toLong(),
            celkTrzba = i.next()!!.toLong(),
            dataXml = i.next()!!,
        )
    }

    /** Údaje pro náhled (kap. 2.8). */
    fun udaje(): UdajeZdroje {
        val prodejce = c.dotaz(
            "SELECT substr(jmeno, 1, 100), substr(ico, 1, 8), substr(adresa, 1, 200), substr(iban, 1, 24) " +
                "FROM prodejce WHERE id = 1 LIMIT 2",
        ).singleOrNull()?.let { Prodejce(it[0].orEmpty(), it[1], it[2].orEmpty(), it[3]) }
        val pokladna = c.dotaz(
            "SELECT substr(eic_popl, 1, 12), id_jednotky, substr(id_pokl, 1, 20), cislo_zarizeni " +
                "FROM pokladna WHERE id = 1 LIMIT 2",
        ).singleOrNull()?.let { PokladnaZdroje(it[0].orEmpty(), it[1].orEmpty(), it[2].orEmpty(), it[3]!!.toInt()) }
        val posledni = c.dotaz("SELECT porad_cis, dat_trzby FROM trzba ORDER BY id DESC LIMIT 1").singleOrNull()
        val stavy = c.dotaz(
            "SELECT count(*), count(CASE WHEN stav_eet = 'CEKA' THEN 1 END), " +
                "count(CASE WHEN stav_eet = 'ODMITNUTA' THEN 1 END) FROM trzba",
        ).single()
        val qr = c.dotaz(
            "SELECT c.porad_cis, r.castka_qr, r.celkem FROM cislo_dokladu c JOIN rezervace_qr r " +
                "ON r.porad_cis = c.porad_cis WHERE c.stav = 'REZERVOVANO' LIMIT 2",
        ).singleOrNull()?.let { QrZdroje(it[0]!!, it[1]!!.toLong(), it[2]!!.toLong()) }
        val pocty = c.dotaz(
            "SELECT (SELECT count(*) FROM predvolba), (SELECT count(*) FROM nastaveni), " +
                "(SELECT count(*) FROM certifikat)",
        ).single()
        return UdajeZdroje(
            prodejce = prodejce,
            pokladna = pokladna,
            pocetTrzeb = stavy[0]!!.toLong(),
            posledniCislo = posledni?.get(0),
            posledniCas = posledni?.get(1)?.toLong(),
            ceka = stavy[1]!!.toLong(),
            odmitnuto = stavy[2]!!.toLong(),
            qr = qr,
            pocetPredvoleb = pocty[0]!!.toLong(),
            pocetNastaveni = pocty[1]!!.toLong(),
            pocetCertifikatu = pocty[2]!!.toLong(),
        )
    }

    companion object {
        /** Nejvýš tolik objektů schématu (dnes 18 tabulek, 16 indexů, 87 triggerů a automatické indexy). */
        const val MAX_OBJEKTU = 500

        /** Velikost stránky čtení tržeb (rozsah id). */
        const val STRANKA = 2_000L

        /** Sloupce řádku schématu: `type, name, tbl_name, sql` a příznak příliš dlouhého `sql`. */
        private const val SLOUPCU_SCHEMATU = 5
        private const val PRIZNAK_DLOUHE = 4
    }
}
