package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.CteciSpojeni
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.model.KOD_TYPU_QR_RESTART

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
    CASY_ROK("casy_rok"),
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
    SEKVENCE("sekvence"),
    NEVEROHODNY_CAS_ID("neverohodny_cas_id"),
    POK_SHODA("pok_shoda"),
    TEXTY_ZNAKY("texty_znaky"),
    EXPORT_MAXIMA("export_maxima"),
    UZAVERKA_NAVAZNOST("uzaverka_navaznost"),
    VYDANA_PORADI("vydana_poradi"),
    VYDANA_POPIS("vydana_popis"),

    // čtená a porovnávaná v Kotlinu (výčty, DER, Data), ne SQL počtem
    CISLO_PROPADNUTI("cislo_propadnuti"),
    UDALOST_TYP("udalost_typ"),
    CERTIFIKAT_DER("certifikat_der"),
    CERTIFIKAT_ALIAS("certifikat_alias"),
    CISLO_ROK("cislo_rok"),
    DATA_XML("data_xml"),
    TRZBA_ID("trzba_id"),
    CISLO_BEZ_TRZBY("cislo_bez_trzby"),
    TRZBA_PRIJATO("trzba_prijato"),
    STORNO_TVAR("storno_tvar"),
    UDALOST_CERT_REZ("udalost_cert_rez"),
    QR_RESTART_VAZBA("qr_restart_vazba"),
    ROCNI_MAZANI("rocni_mazani"),
}

/** Záznam `ROCNI_MAZANI` ze zálohy (docs/48 kap. 3.2). */
internal class AuditMazaniZdroje(val id: Long, val cas: Long, val detail: String) {
    override fun toString(): String = "AuditMazaniZdroje($id)"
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
    /** Součty a období čekajících tržeb; `null` právě když [ceka] = 0. */
    val cekajici: CekajiciZdroje?,
    val qr: QrZdroje?,
    val pocetPredvoleb: Long,
    val pocetNastaveni: Long,
    val pocetCertifikatu: Long,
    /** Řady `(rok, Z)` s Z > 0 z `ciselna_rada` zálohy. */
    val rady: List<Pair<Int, Int>>,
) {
    override fun toString(): String = "UdajeZdroje(trzeb=$pocetTrzeb)"
}

/** Tržby `CEKA`: součet kladných a záporných `celk_trzba` (haléře), nejmenší a největší `dat_trzby`. */
internal class CekajiciZdroje(val kladne: Long, val zaporne: Long, val od: Long, val doo: Long) {
    override fun toString(): String = "CekajiciZdroje"
}

internal class Prodejce(val jmeno: String, val ico: String?, val adresa: String, val iban: String?) {
    override fun toString(): String = "Prodejce"
}

internal class PokladnaZdroje(val eic: String, val idJednotky: String, val idPokl: String, val z: Int) {
    override fun toString(): String = "PokladnaZdroje"
}

/** Certifikát ze zálohy: [derHex] = `hex(der)`. */
internal class CertZdroje(val alias: String, val otisk: String, val derHex: String) {
    override fun toString(): String = "CertZdroje"
}

/** Otevřená QR platba; částky jsou `null`, když záznam rezervace chybí (číslo `REZERVOVANO` se přesto ukáže). */
internal class QrZdroje(val poradCis: String, val castkaQr: Long?, val celkem: Long?) {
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
    fun <T> otevri(n: NazevSouboru, immutable: Boolean, rozpocetMs: Long = ROZPOCET_MS, blok: (ZdrojDb) -> T): T =
        u.otevriNeduveryhodnou(n, immutable, rozpocetMs).use { blok(ZdrojDb(it)) }

    /**
     * `SnimekZalohy.over` (integrita, cizí klíče, prostředí, režim) nad **zpevněným** spojením s vlastním rozpočtem
     * [rozpocetMs]; nespotřebuje rozpočet validátoru (docs/43 kap. 2.7). [overenaVerze] = verze zálohy po shodě
     * s manifestem a otiskem, smí být starší než verze kódu (docs/48 kap. 4.1).
     */
    fun overSnimek(
        n: NazevSouboru.Smazatelny.ObnovaTmp,
        prostredi: cz.ok3nko.eet.api.EetEnvironment,
        rozpocetMs: Long,
        overenaVerze: Long,
        otisky: Map<Long, Map<String, Set<String>>>,
    ) = cz.ok3nko.pokladna.core.db.SnimekZalohy.over(
        u,
        n,
        prostredi,
        cz.ok3nko.pokladna.core.db.RezimDb.PLNY,
        null,
        overenaVerze,
        otisky,
    ) { _ -> u.otevriNeduveryhodnouZapis(n, rozpocetMs) }

    companion object {
        /** Nejmenší časový rozpočet čtení jednoho zdroje (docs/43 kap. 2.7 [D]). */
        const val ROZPOCET_MS = 60_000L

        /** Jedno místo pro rozpočet: minimum [ROZPOCET_MS] + 0,5 s na každý MiB DB (512 MiB ≈ 5 min). */
        fun rozpocet(dbBajtu: Long): Long = ROZPOCET_MS + dbBajtu / MIB * POL_SEKUNDY_MS

        private const val MIB = 1024L * 1024
        private const val POL_SEKUNDY_MS = 500L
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

    /**
     * Časy po [mez] (mez = čas zálohy + 5 min): počet záznamů s pozdějším časem vzniku, odeslání nebo auditu a s
     * `dat_prij` víc než 24 h po pokusu, a nejpozdější z těchto časů. Jen **varování** (docs/43 kap. 2.7).
     */
    fun casyPoZaloze(mez: Long): VarovaniCasuZalohy? {
        val r = c.dotaz(
            "WITH lim(m, d) AS (SELECT CAST(? AS INTEGER), CAST(? AS INTEGER)) " +
                "SELECT count(*), max(t) FROM (" +
                "SELECT max(dat_trzby, vytvoreno) AS t FROM trzba, lim WHERE max(dat_trzby, vytvoreno) > lim.m " +
                "UNION ALL SELECT max(dat_odesl, coalesce(ukonceno, 0)) FROM pokus_odeslani, lim " +
                "WHERE max(dat_odesl, coalesce(ukonceno, 0)) > lim.m " +
                "UNION ALL SELECT cas FROM udalost, lim WHERE cas > lim.m " +
                "UNION ALL SELECT max(pridelen, coalesce(uzavren, 0)) FROM cislo_dokladu, lim " +
                "WHERE max(pridelen, coalesce(uzavren, 0)) > lim.m " +
                "UNION ALL SELECT dat_prij FROM pokus_odeslani WHERE dat_prij IS NOT NULL " +
                "AND dat_prij > coalesce(ukonceno, dat_odesl) + 86400)",
            mez,
            mez,
        ).singleOrNull()
        val pocet = r?.get(0)?.toLongOrNull()
        val nejpozdeji = r?.get(1)?.toLongOrNull()
        return if (pocet != null && pocet > 0 && nejpozdeji != null) VarovaniCasuZalohy(pocet, nejpozdeji) else null
    }

    /** Počet porušení pravidla [p] (`0` = v pořádku; nečitelný výsledek = nejvyšší hodnota). */
    @Suppress("CyclomaticComplexMethod", "LongMethod") // jeden dotaz na pravidlo
    fun porusena(p: PravidloValidatoru): Long {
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
                    "OR typeof(nazev) != 'text' OR typeof(mnozstvi_tisicin) != 'integer' " +
                    "OR typeof(cena_jednotkova) != 'integer' OR typeof(cena_celkem) != 'integer') " +
                    "+ (SELECT count(*) FROM polozka WHERE typeof(trzba_id) != 'integer' " +
                    "OR typeof(poradi) != 'integer' OR typeof(nazev) != 'text' " +
                    "OR typeof(mnozstvi_tisicin) != 'integer' OR typeof(cena_jednotkova) != 'integer' " +
                    "OR typeof(cena_celkem) != 'integer' " +
                    "OR (predvolba_id IS NOT NULL AND typeof(predvolba_id) != 'integer'))",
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

            // jediné odmítnutí podle času: rok mimo 2026–2099 (2026-01-01 až 2099-12-31 UTC); ostatní časy jen varují
            PravidloValidatoru.CASY_ROK -> c.dotaz(
                "SELECT (SELECT count(*) FROM trzba WHERE dat_trzby NOT BETWEEN 1767225600 AND 4102444799 " +
                    "OR vytvoreno NOT BETWEEN 1767225600 AND 4102444799) " +
                    "+ (SELECT count(*) FROM pokus_odeslani WHERE dat_odesl NOT BETWEEN 1767225600 AND 4102444799) " +
                    // `udalost.cas`, `pokus.ukonceno` a `cislo_dokladu.uzavren` jen varují (rozhodnutí 19. 12. 2026)
                    "+ (SELECT count(*) FROM cislo_dokladu WHERE pridelen NOT BETWEEN 1767225600 AND 4102444799)",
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
                    // storno bez vazby vzniklo až po prodeji (id je větší), jinak by se nemohlo na prodej odvolávat
                    "AND s.typ = 'STORNO' AND s.puvodni_porad_cis = p.porad_cis AND s.id > p.id) < 0",
            )

            PravidloValidatoru.TRZBA_ID -> c.dotaz("SELECT count(*) FROM trzba WHERE id < 1")

            // platí i po ročním mazání: tržby se mažou s čísly, nejvyšší id zůstává (docs/48 kap. 2 bod 3 a 4)
            PravidloValidatoru.CISLO_BEZ_TRZBY -> c.dotaz(
                "SELECT count(*) FROM cislo_dokladu c WHERE c.stav = 'POUZITO' " +
                    "AND NOT EXISTS (SELECT 1 FROM trzba t WHERE t.porad_cis = c.porad_cis)",
            )

            PravidloValidatoru.TRZBA_PRIJATO -> c.dotaz(
                "SELECT count(*) FROM trzba t WHERE t.stav_eet != 'POTVRZENA' AND EXISTS (SELECT 1 " +
                    "FROM pokus_odeslani p WHERE p.trzba_id = t.id AND p.stav = 'PRIJATO')",
            )

            PravidloValidatoru.STORNO_TVAR -> c.dotaz(
                "SELECT count(*) FROM trzba t WHERE t.typ = 'STORNO' AND t.puvodni_trzba_id IS NULL " +
                    "AND t.duvod_bez_vazby IS NOT NULL AND t.puvodni_porad_cis IS NOT NULL AND NOT (" +
                    "length(CAST(t.puvodni_porad_cis AS BLOB)) = length(t.puvodni_porad_cis) AND " +
                    "((t.duvod_bez_vazby = 'JINE_ZARIZENI' AND length(t.puvodni_porad_cis) BETWEEN 1 AND 25 " +
                    "AND t.puvodni_porad_cis NOT GLOB '*[^0-9a-zA-Z.,:;/#_ -]*' " +
                    "AND t.puvodni_porad_cis != t.porad_cis " +
                    // jen dřívější číslo (rowid čísla vratky je vyšší): číslo, které tento telefon po pozdější volbě Z
                    // vydá sám, je pro starší vratku z jiného zařízení platné
                    "AND NOT EXISTS (SELECT 1 FROM cislo_dokladu k WHERE k.porad_cis = t.puvodni_porad_cis " +
                    "AND k.rowid < (SELECT s.rowid FROM cislo_dokladu s WHERE s.porad_cis = t.porad_cis))) " +
                    "OR (t.duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY' AND length(t.puvodni_porad_cis) = 10 " +
                    "AND t.puvodni_porad_cis NOT GLOB '*[^0-9]*' AND t.puvodni_porad_cis != t.porad_cis)) " +
                    // číslo z téže DB s existující tržbou nesmí být „bez vazby“ (po ročním mazání tržba chybí)
                    "AND NOT EXISTS (SELECT 1 FROM trzba x WHERE x.porad_cis = t.puvodni_porad_cis AND x.id < t.id))",
            )

            PravidloValidatoru.UDALOST_CERT_REZ -> c.dotaz(
                // řez `pokus=` (aktivace, opakovaný import, zásah u blokace i odmítnuté tržby) ≤ max(id) pokusů
                "SELECT count(*) FROM udalost u WHERE (u.typ IN ('CERTIFIKAT_AKTIVACE', 'ZASAH_BLOKACE', " +
                    "'ZASAH_ODMITNUTA') OR (u.typ = 'CERTIFIKAT_IMPORT' " +
                    "AND instr(u.detail, ';opakovany=1;') > 0)) AND NOT coalesce(instr(u.detail, ';pokus=') > 0 " +
                    "AND CAST(substr(u.detail, instr(u.detail, ';pokus=') + 7) AS INTEGER) " +
                    "<= (SELECT coalesce(max(id), 0) FROM pokus_odeslani), 0)",
            )

            // typ se porovnává v Kotlinu (jediné místo typu: Vycty.kt, kontrola SQL Z17), viz [qrRestartPorusena]
            PravidloValidatoru.QR_RESTART_VAZBA -> return qrRestartPorusena()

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

            PravidloValidatoru.SEKVENCE -> c.dotaz(
                // čítač AUTOINCREMENT smí být nejvýš o rezervu (1 000 000) nad největším id: v běžné DB je roven
                // max(id) (řádky se nemažou, rollback čítač nevrací); jinak by po obnově nešlo prodávat
                "SELECT (SELECT count(*) FROM sqlite_sequence WHERE name = 'trzba' AND (typeof(seq) != 'integer' " +
                    "OR seq > (SELECT coalesce(max(id), 0) FROM trzba) + 1000000)) " +
                    "+ (SELECT count(*) FROM sqlite_sequence WHERE name = 'pokus_odeslani' AND " +
                    "(typeof(seq) != 'integer' OR seq > " +
                    "(SELECT coalesce(max(id), 0) FROM pokus_odeslani) + 1000000)) " +
                    "+ (SELECT count(*) FROM sqlite_sequence WHERE name = 'udalost' AND " +
                    "(typeof(seq) != 'integer' OR seq > (SELECT coalesce(max(id), 0) FROM udalost) + 1000000)) " +
                    "+ (SELECT count(*) FROM sqlite_sequence WHERE name = 'certifikat' AND " +
                    "(typeof(seq) != 'integer' OR seq > (SELECT coalesce(max(id), 0) FROM certifikat) + 1000000)) " +
                    "+ (SELECT count(*) FROM sqlite_sequence WHERE name = 'uzaverka' AND " +
                    "(typeof(seq) != 'integer' OR seq > (SELECT coalesce(max(id), 0) FROM uzaverka) + 1000000)) " +
                    "+ (SELECT count(*) FROM sqlite_sequence WHERE name = 'vydana_uctenka' AND " +
                    "(typeof(seq) != 'integer' OR seq > " +
                    "(SELECT coalesce(max(id), 0) FROM vydana_uctenka) + 1000000)) " +
                    "+ (SELECT count(*) FROM sqlite_sequence WHERE name = 'export_dat' AND " +
                    "(typeof(seq) != 'integer' OR seq > (SELECT coalesce(max(id), 0) FROM export_dat) + 1000000)) " +
                    "+ (SELECT count(*) FROM sqlite_sequence WHERE name = 'polozka' AND " +
                    "(typeof(seq) != 'integer' OR seq > (SELECT coalesce(max(id), 0) FROM polozka) + 1000000)) " +
                    "+ (SELECT count(*) FROM sqlite_sequence WHERE name = 'predvolba' AND " +
                    "(typeof(seq) != 'integer' OR seq > (SELECT coalesce(max(id), 0) FROM predvolba) + 1000000))",
            )

            PravidloValidatoru.NEVEROHODNY_CAS_ID -> c.dotaz(
                "SELECT count(*) FROM udalost u WHERE u.typ = 'NEVEROHODNY_CAS' AND u.detail GLOB 'potvrzeno;*' AND (" +
                    "instr(u.detail, ';idT=') = 0 OR instr(u.detail, ';idC=') = 0 " +
                    "OR CAST(substr(u.detail, instr(u.detail, ';idT=') + 5) AS INTEGER) " +
                    "> (SELECT coalesce(max(id), 0) FROM trzba) " +
                    "OR CAST(substr(u.detail, instr(u.detail, ';idC=') + 5) AS INTEGER) " +
                    "> (SELECT coalesce(max(rowid), 0) FROM cislo_dokladu))",
            )

            PravidloValidatoru.POK_SHODA -> c.dotaz(
                "SELECT (SELECT count(*) FROM pokus_odeslani p JOIN trzba t ON t.id = p.trzba_id " +
                    "WHERE p.stav = 'PRIJATO' AND p.pok IS NOT t.pok) " +
                    "+ (SELECT count(*) FROM (SELECT pok FROM trzba WHERE pok IS NOT NULL GROUP BY pok " +
                    "HAVING count(*) > 1)) " +
                    "+ (SELECT count(*) FROM (SELECT pok FROM pokus_odeslani WHERE pok IS NOT NULL GROUP BY pok " +
                    "HAVING count(DISTINCT trzba_id) > 1))",
            )

            PravidloValidatoru.TEXTY_ZNAKY -> c.dotaz(
                "SELECT count(*) FROM (SELECT nazev AS x FROM polozka UNION ALL SELECT nazev FROM rezervace_polozka " +
                    "UNION ALL SELECT nazev FROM predvolba UNION ALL SELECT jmeno FROM prodejce " +
                    "UNION ALL SELECT adresa FROM prodejce UNION ALL SELECT provozovna FROM prodejce " +
                    "UNION ALL SELECT text_paticka FROM prodejce UNION ALL SELECT vychozi_popis FROM prodejce " +
                    "UNION ALL SELECT qr_zprava FROM prodejce UNION ALL SELECT popis_sortimentu FROM vydana_uctenka " +
                    "UNION ALL SELECT id_pokl FROM trzba UNION ALL SELECT id_pokl FROM pokladna) " +
                    "WHERE x IS NOT NULL AND (instr(CAST(x AS BLOB), zeroblob(1)) > 0 " +
                    "OR x GLOB '*[' || char(1) || '-' || char(31) || char(127) || ']*')",
            )

            PravidloValidatoru.EXPORT_MAXIMA -> c.dotaz(
                // jen události (audit se nemaže); `trzba_max` smí být nad evidencí po ročním smazání tržeb
                "SELECT count(*) FROM export_dat WHERE udalost_max > (SELECT coalesce(max(id), 0) FROM udalost)",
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

    /**
     * Audit QR po restartu řady: každý záznam tohoto typu má jeden ze tří tvarů s vazbou na čísla a nejvýš jeden závěr
     * (`porad=…;puvodni=…` nebo `odmitnuto;…`) na původní číslo. Dotaz je bez typu (strana po `id`); typ porovnává
     * Kotlin s [KOD_TYPU_QR_RESTART]. U čísel s rokem do posledního smazaného roku ([smazanyRok]) se existence
     * nevyžaduje (docs/48 kap. 4.2), tvar a jediný závěr ano. Vrací počet porušení.
     */
    private fun qrRestartPorusena(): Long {
        var vadne = 0L
        val zavery = HashMap<String, Int>()
        var po = 0L
        val smazany = smazanyRok()
        do {
            val strana = c.dotaz(
                "WITH lim(smazany) AS (SELECT CAST(? AS INTEGER)) " +
                    // length(), substr() i GLOB končí na NUL: délka v bajtech odmítne text za ním
                    "SELECT u.id, u.typ, substr(u.detail, 1, 40), coalesce(" +
                    "length(CAST(u.detail AS BLOB)) = length(u.detail) AND (" +
                    // zaplaceno;porad=<10 číslic>: číslo existuje a je QR
                    "(length(u.detail) = 26 AND u.detail GLOB 'zaplaceno;porad=' || '[0-9][0-9][0-9][0-9][0-9]" +
                    "[0-9][0-9][0-9][0-9][0-9]' " +
                    "AND (2000 + CAST(substr(u.detail, 17, 2) AS INTEGER) <= (SELECT smazany FROM lim) " +
                    "OR EXISTS (SELECT 1 FROM cislo_dokladu c " +
                    "WHERE c.porad_cis = substr(u.detail, 17) AND c.ucel = 'QR'))) " +
                    // porad=<10>;puvodni=<10>: porad je POUZITO s tržbou, puvodni je propadlé QR (NEDOKONCENO)
                    "OR (length(u.detail) = 35 AND u.detail GLOB 'porad=' || '[0-9][0-9][0-9][0-9][0-9]" +
                    "[0-9][0-9][0-9][0-9][0-9]' || ';puvodni=' || " +
                    "'[0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9][0-9]' " +
                    "AND (2000 + CAST(substr(u.detail, 7, 2) AS INTEGER) <= (SELECT smazany FROM lim) " +
                    "OR (EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.porad_cis = substr(u.detail, 7, 10) " +
                    "AND c.stav = 'POUZITO') " +
                    "AND EXISTS (SELECT 1 FROM trzba t WHERE t.porad_cis = substr(u.detail, 7, 10)))) " +
                    "AND (2000 + CAST(substr(u.detail, -10, 2) AS INTEGER) <= (SELECT smazany FROM lim) " +
                    "OR EXISTS (SELECT 1 FROM cislo_dokladu c WHERE c.porad_cis = substr(u.detail, -10) " +
                    "AND c.ucel = 'QR' AND c.stav = 'PROPADLO' AND c.duvod_propadnuti = 'NEDOKONCENO'))) " +
                    // odmitnuto;puvodni=<10>
                    "OR (length(u.detail) = 28 AND u.detail GLOB 'odmitnuto;puvodni=' || '[0-9][0-9][0-9][0-9][0-9]" +
                    "[0-9][0-9][0-9][0-9][0-9]' " +
                    "AND (2000 + CAST(substr(u.detail, -10, 2) AS INTEGER) <= (SELECT smazany FROM lim) " +
                    "OR EXISTS (SELECT 1 FROM cislo_dokladu c " +
                    "WHERE c.porad_cis = substr(u.detail, -10) AND c.ucel = 'QR' AND c.stav = 'PROPADLO' " +
                    "AND c.duvod_propadnuti = 'NEDOKONCENO')))), 0) " +
                    "FROM udalost u WHERE u.id > CAST(? AS INTEGER) ORDER BY u.id LIMIT 2000",
                smazany,
                po,
            )
            for (r in strana) {
                val (id, typ, kratky) = r
                po = id?.toLongOrNull() ?: return Long.MAX_VALUE
                if (typ != KOD_TYPU_QR_RESTART) continue
                if (r.last() != "1") vadne++
                val detail = kratky.orEmpty()
                if (detail.startsWith("porad=") || detail.startsWith("odmitnuto;")) {
                    val k = detail.takeLast(DELKA_CISLA)
                    zavery[k] = (zavery[k] ?: 0) + 1
                }
            }
        } while (strana.isNotEmpty())
        return vadne + zavery.values.count { it > 1 }
    }

    /** Poslední rok smazaný podle auditu zdroje (0 = nemazalo se); platnost auditu ověřuje `ROCNI_MAZANI`. */
    private fun smazanyRok(): Long = c.dotaz(
        "SELECT coalesce(max(CAST(substr(detail, 12, 4) AS INTEGER)), 0) FROM udalost " +
            "WHERE typ = 'ROCNI_MAZANI' AND substr(detail, 1, 11) = 'hotovo;rok='",
    ).single().single()!!.toLong()

    /** Audity ročního mazání podle `id`; `null` = nečitelné, příliš dlouhé nebo víc než 200. */
    fun audityMazani(): List<AuditMazaniZdroje>? {
        val r = c.dotaz(
            "SELECT id, cas, substr(detail, 1, 200), coalesce(typeof(detail) = 'text' AND length(detail) <= 200 " +
                "AND length(CAST(detail AS BLOB)) = length(detail), 0) " +
                "FROM udalost WHERE typ = 'ROCNI_MAZANI' ORDER BY id LIMIT 201",
        )
        if (r.size > MAX_AUDITU_MAZANI || r.any { it.last() != "1" }) return null
        return r.map { v ->
            val (id, cas, detail) = v
            AuditMazaniZdroje(id!!.toLong(), cas!!.toLong(), detail!!)
        }
    }

    /**
     * Stav evidence po smazání roků do [rok] (docs/48 kap. 4.2, body 5 a 6): žádná řada ani číslo s rokem ≤ [rok],
     * existuje řada s vyšším rokem a FS přijala tržbu pozdějšího roku s `dat_prij` ≥ [od] (začátek roku po [rok]);
     * v ostrém prostředí s ověřeným podpisem.
     */
    fun poMazaniSedi(rok: Long, od: Long): Boolean = c.dotaz(
        "WITH lim(rok, od) AS (SELECT CAST(? AS INTEGER), CAST(? AS INTEGER)) SELECT coalesce(" +
            "NOT EXISTS (SELECT 1 FROM ciselna_rada r, lim WHERE r.rok <= lim.rok) " +
            "AND NOT EXISTS (SELECT 1 FROM cislo_dokladu c, lim WHERE c.rok <= lim.rok) " +
            "AND EXISTS (SELECT 1 FROM ciselna_rada r, lim WHERE r.rok > lim.rok) " +
            "AND EXISTS (SELECT 1 FROM lim, pokus_odeslani p JOIN trzba t ON t.id = p.trzba_id " +
            "JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis " +
            "WHERE p.stav = 'PRIJATO' AND c.rok > lim.rok AND p.dat_prij >= lim.od " +
            "AND (p.podpis_overen IS 1 OR (SELECT prostredi FROM db_info WHERE id = 1) = 'PLAYGROUND')), 0)",
        rok,
        od,
    ).single().single() == "1"

    /** Různé důvody propadnutí čísel (nejvýš 20); `null` = nečitelné. */
    fun duvodyPropadnuti(): List<String>? = c.dotaz(
        "SELECT DISTINCT substr(duvod_propadnuti, 1, 32) FROM cislo_dokladu WHERE duvod_propadnuti IS NOT NULL " +
            "LIMIT 20",
    ).map { it.singleOrNull() ?: return null }

    /** Různé typy událostí (nejvýš 100). */
    fun typyUdalosti(): List<String>? = c.dotaz("SELECT DISTINCT substr(typ, 1, 32) FROM udalost LIMIT 100")
        .map { it.singleOrNull() ?: return null }

    /** Certifikáty `(alias, otisk_sha256, hex(DER))`; DER 300 až 8192 B (CHECK), tedy hex nejvýš 16 KiB. */
    fun certifikaty(): List<CertZdroje>? {
        val r = c.dotaz(
            "SELECT substr(alias, 1, 40), substr(otisk_sha256, 1, 64), substr(hex(der), 1, 16400) " +
                "FROM certifikat LIMIT 51",
        )
        // 51 řádků = víc než povoleno; chybějící hodnota (NULL) řádek zahodí, takže počet nesedí
        val certy = r.mapNotNull { v ->
            val sloupce = v.filterNotNull()
            if (sloupce.size == POCET_SLOUPCU_CERT) CertZdroje(sloupce[0], sloupce[1], sloupce[2]) else null
        }
        return certy.takeIf { r.size <= MAX_CERTIFIKATU && it.size == r.size }
    }

    /** Roky čísel dokladů s nejdřívějším časem přidělení `(rok, min)`; nejvýš 100 roků, `null` = nečitelné. */
    fun rokyCisel(): List<Pair<Long, Long>>? {
        val r = c.dotaz("SELECT rok, min(pridelen) FROM cislo_dokladu GROUP BY rok LIMIT 100")
        val roky = r.mapNotNull { v ->
            val rok = v.getOrNull(0)?.toLongOrNull()
            val od = v.getOrNull(1)?.toLongOrNull()
            if (rok != null && od != null) rok to od else null
        }
        return roky.takeIf { it.size == r.size }
    }

    /** Počet všech tržeb (porovnává se s počtem skutečně zkontrolovaných). */
    fun pocetTrzeb(): Long = c.dotaz("SELECT count(*) FROM trzba").single().single()!!.toLong()

    /** Řady `(rok, Z)` s Z > 0 z `ciselna_rada` zálohy (nejvýš 100). */
    fun rady(): List<Pair<Int, Int>>? = c.dotaz(
        "SELECT rok, zarizeni FROM ciselna_rada WHERE zarizeni > 0 ORDER BY rok, zarizeni LIMIT 100",
    ).map { (it.getOrNull(0)?.toIntOrNull() ?: return null) to (it.getOrNull(1)?.toIntOrNull() ?: return null) }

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

    /** Součty a období čekajících tržeb; volat jen je-li aspoň jedna (jinak jsou `min` a `max` `NULL`). */
    private fun cekajici(): CekajiciZdroje {
        val i = c.dotaz(
            "SELECT coalesce(sum(CASE WHEN celk_trzba > 0 THEN celk_trzba END), 0), " +
                "coalesce(sum(CASE WHEN celk_trzba < 0 THEN celk_trzba END), 0), min(dat_trzby), max(dat_trzby) " +
                "FROM trzba WHERE stav_eet = 'CEKA'",
        ).single().iterator() // sloupce v pořadí dotazu
        return CekajiciZdroje(
            kladne = i.next()!!.toLong(),
            zaporne = i.next()!!.toLong(),
            od = i.next()!!.toLong(),
            doo = i.next()!!.toLong(),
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
        val ceka = stavy[1]!!.toLong()
        val qr = c.dotaz(
            "SELECT c.porad_cis, r.castka_qr, r.celkem FROM cislo_dokladu c LEFT JOIN rezervace_qr r " +
                "ON r.porad_cis = c.porad_cis WHERE c.stav = 'REZERVOVANO' LIMIT 2",
        ).singleOrNull()?.let { QrZdroje(it[0]!!, it[1]?.toLongOrNull(), it[2]?.toLongOrNull()) }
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
            ceka = ceka,
            odmitnuto = stavy[2]!!.toLong(),
            cekajici = if (ceka > 0) cekajici() else null,
            qr = qr,
            pocetPredvoleb = pocty[0]!!.toLong(),
            pocetNastaveni = pocty[1]!!.toLong(),
            pocetCertifikatu = pocty[2]!!.toLong(),
            rady = checkNotNull(rady()) { "řady ciselna_rada" },
        )
    }

    companion object {
        /** Nejvýš tolik objektů schématu (dnes 18 tabulek, 16 indexů, 89 triggerů a automatické indexy). */
        const val MAX_OBJEKTU = 500

        /** Nejvýš tolik auditů ročního mazání (dva na rok, roky 2026–2099). */
        private const val MAX_AUDITU_MAZANI = 200

        /** Velikost stránky čtení tržeb (rozsah id). */
        const val STRANKA = 2_000L

        /** Nejvýš tolik certifikátů (jinak zdroj odmítnut). */
        const val MAX_CERTIFIKATU = 50
        private const val POCET_SLOUPCU_CERT = 3
        private const val DELKA_CISLA = 10

        /** Sloupce řádku schématu: `type, name, tbl_name, sql` a příznak příliš dlouhého `sql`. */
        private const val SLOUPCU_SCHEMATU = 5
        private const val PRIZNAK_DLOUHE = 4
    }
}
