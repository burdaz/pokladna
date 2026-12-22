package cz.ok3nko.pokladna.core.mazani

import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.DUMPY_SCHEMATU
import cz.ok3nko.pokladna.core.db.DumpSchematu
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.ID_POKL
import cz.ok3nko.pokladna.core.db.OTISKY
import cz.ok3nko.pokladna.core.db.ParametryDb
import cz.ok3nko.pokladna.core.db.Snimek
import cz.ok3nko.pokladna.core.db.Snimkovac
import cz.ok3nko.pokladna.core.db.SpravaSchematu
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.ZalozeniDb
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.kodDb
import cz.ok3nko.pokladna.core.db.otevriDb
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pokladnaDb
import cz.ok3nko.pokladna.core.db.pouzij
import cz.ok3nko.pokladna.core.db.vAdresari
import cz.ok3nko.pokladna.core.db.vTransakci
import cz.ok3nko.pokladna.core.export.audit
import cz.ok3nko.pokladna.core.export.cisloV
import cz.ok3nko.pokladna.core.export.trzbaV
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky

// Fixtury ročního mazání (docs/48): vydaná DB v1 s daty, skutečná migrace a tok mazání surovým SQL.

internal const val DEN = 86_400L
private const val ROK_ZAKLADU = 2027
private const val ZACATEK_ROKU_ZAKLADU = 1_798_758_000L // 1. 1. 2027 0:00 v Praze

/** 1. 1. [rok] 0:00 v Praze (vždy zimní čas), epoch s. */
internal fun zacatekRoku(rok: Int): Long {
    fun dni(r: Int) = if (r % 4 == 0) 366L else 365L
    var c = ZACATEK_ROKU_ZAKLADU
    for (r in ROK_ZAKLADU until rok) c += dni(r) * DEN
    for (r in rok until ROK_ZAKLADU) c -= dni(r) * DEN
    return c
}

/** Správa, která DB založí ve schématu vydané v1 (dump `1.sql` = `1.db`) i s `db_info` a `user_version = 1`. */
private class ZalozeniV1(private val p: ParametryDb) : SpravaSchematu {
    override val verze = 1L
    override val prostredi get() = p.prostredi
    override fun predMigraci(driver: SqlDriver, z: Long, na: Long) = Unit
    override fun zaloz(driver: SqlDriver) {
        DumpSchematu.vytvor(driver, DumpSchematu.parse(DUMPY_SCHEMATU.getValue(1)))
        pokladnaDb(driver).dbInfoQueries.vlozit(p.prostredi.kodDb, p.rezim.kod, p.instalace, p.vytvoreno)
    }
    override fun migruj(driver: SqlDriver, z: Long, na: Long) = error("nečekaná migrace")
    override fun novejsi(z: Long, na: Long): Nothing = error("nečekaná novější verze")
}

/** Založí vydanou v1 v [adresar], naplní ji blokem a zavře. */
internal fun zalozV1(adresar: String, p: ParametryDb, napln: (TestDb) -> Unit) =
    otevriDb(platforma.tovarna(adresar), p.soubor, ZalozeniV1(p)).pouzij { napln(TestDb(it, p.prostredi)) }

/** Otevře DB produkční cestou migrace: otisk vydané v1, snímek před migrací, `1.sqm`, audit MIGRACE. */
internal fun otevriSMigraci(adresar: String, p: ParametryDb): SqlDriver {
    val snimkovac = Snimkovac(platforma.uloziste(adresar), p.soubor) { false }
    return otevriDb(
        platforma.tovarna(adresar),
        p.soubor,
        ZalozeniDb(p, kryti = Snimek.PredMigraci(snimkovac), otisky = OTISKY),
    )
}

/** Vydaná v1 s daty z [napln] → migrace → [blok] nad v2. */
internal fun poMigraciV1(
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    napln: (TestDb) -> Unit,
    blok: (TestDb) -> Unit,
) = vAdresari { adresar ->
    val p = parametry(prostredi)
    zalozV1(adresar, p, napln)
    otevriSMigraci(adresar, p).pouzij { blok(TestDb(it, prostredi)) }
}

// --- data ---

internal fun TestDb.prodejV(rok: Int, cas: Long, celkem: Long = 10_000): Long = trzbaV(cisloV(rok, cas), cas, celkem)

/** Pokus PRIJATO s [datPrij] a potvrzení tržby; [podpis] `null` = neověřený (tržba v PRODUKCI zůstane CEKA). */
internal fun TestDb.potvrdV(id: Long, datPrij: Long, podpis: Long? = 1) {
    val p = pokus(id)
    val pok = pokProstredi(uuid(p))
    ukonci(p, StavPokusu.PRIJATO, pok = pok, datPrij = datPrij, podpisOveren = podpis)
    if (podpis != null) db.trzbaQueries.potvrdit(pok, datPrij, id)
}

/** Rezervovaná QR s položkou. */
internal fun TestDb.rezervaceV(rok: Int, cas: Long, celkem: Long = 10_000): String {
    val porad = cisloV(rok, cas, UcelCisla.QR, StavCisla.REZERVOVANO)
    db.ciselnaRadaQueries.vlozitRezervaci(porad, celkem, celkem)
    db.ciselnaRadaQueries.vlozitRezervacniPolozku(porad, 1, "Položka", 1000, celkem, celkem, null)
    return porad
}

/** QR zaplacená v [zaplaceno] (= `dat_trzby`); vrací (číslo, id tržby). */
internal fun TestDb.qrProdejV(rok: Int, cas: Long, zaplaceno: Long = cas + 60): Pair<String, Long> {
    val porad = rezervaceV(rok, cas)
    db.ciselnaRadaQueries.pouzitRezervaci(zaplaceno, porad)
    return porad to trzbaV(porad, zaplaceno, hotove = 0)
}

/** Storno prodeje [puvodni] (`null` = vratka bez vazby) s číslem roku [rok]. */
internal fun TestDb.stornoV(puvodni: Long?, castka: Long, rok: Int, cas: Long): Long {
    val porad = cisloV(rok, cas, UcelCisla.STORNO)
    db.trzbaQueries.vlozit(
        prostredi!!, TypTrzby.STORNO, porad, EIC, 1, ID_POKL, cas, castka, castka, 0,
        dataXml(porad, castka, datTrzby = cas), puvodni,
        if (puvodni == null) DuvodBezVazby.JINE_ZARIZENI else null, puvodni?.let { poradTrzby(it) }, cas,
    )
    return maxId("trzba")
}

/** QR zaplacená před restartem řady, zatím nevyřízená; vrací propadlé číslo. */
internal fun TestDb.nevyrizenaQrV(rok: Int, cas: Long): String {
    val p = rezervaceV(rok, cas)
    audit(TypUdalosti.QR_PO_RESTARTU, "zaplaceno;porad=$p")
    audit(TypUdalosti.CISLO_PROPADLO, "porad=$p;duvod=NEDOKONCENO;restart=1")
    audit(TypUdalosti.RESTART_RADY, "situace=${"a".repeat(16)};duvod=TEST")
    db.ciselnaRadaQueries.propadnout(cas + 1, DuvodPropadnuti.NEDOKONCENO, p)
    return p
}

/**
 * Celý potvrzený rok [rok]: prodeje se vším, co visí na tržbě (položky, vydané účtenky, neúspěšné pokusy, varování),
 * storno v témže roce, vratka bez vazby, QR zaplacená, zrušená i propadlá po restartu a zaevidovaná znovu.
 * Vrací id prodeje, který v roce nemá storno (pro storno z pozdějšího roku).
 */
internal fun TestDb.celyRok(rok: Int): Long {
    var c = zacatekRoku(rok) + 200 * DEN
    fun cas(): Long {
        c += 600
        return c
    }
    if (pocet("pokladna") == 0L) pokladna()
    val predvolba = predvolba(nazev = "Káva $rok")
    val a = prodejV(rok, cas())
    polozka(a, 1, predvolba)
    polozka(a, 2)
    db.vydanaUctenkaQueries.vlozit(a, 1, KanalUctenky.DISPLEJ, c, null)
    db.vydanaUctenkaQueries.vlozit(a, 2, KanalUctenky.PDF, c, null)
    lokalniChyba(pokus(a), DuvodPokusu.PODPIS)
    prerus(pokus(a))
    potvrdV(a, c)
    varovani(maxId("pokus_odeslani"), 1)
    varovani(maxId("pokus_odeslani"), 2)
    potvrdV(stornoV(a, -4_000, rok, cas()), c)
    val b = prodejV(rok, cas())
    polozka(b, 1)
    potvrdV(b, c)
    potvrdV(stornoV(null, -500, rok, cas()), c)
    potvrdV(qrProdejV(rok, cas()).second, c + 60)
    val zrusena = rezervaceV(rok, cas())
    db.ciselnaRadaQueries.propadnout(c + 60, DuvodPropadnuti.ZRUSENO, zrusena)
    val stare = nevyrizenaQrV(rok, cas())
    val (nove, t) = qrProdejV(rok, cas())
    audit(TypUdalosti.QR_PO_RESTARTU, "porad=$nove;puvodni=$stare")
    potvrdV(t, c + 60)
    return b
}

/** Prodej roku [rok], který FS přijala ([den] = den roku); poslední číslo, tržba i pokus DB. */
internal fun TestDb.prijatyProdej(rok: Int, den: Int = 10): Long {
    val cas = zacatekRoku(rok) + den * DEN
    val id = prodejV(rok, cas)
    polozka(id, 1)
    potvrdV(id, cas + 5)
    return id
}

/**
 * Rok 2026 celý, 2027 s přijatým prodejem, stornem k prodeji z 2026 (čeká) a posledním přijatým prodejem. Vrací id
 * čekajícího storna.
 */
internal fun TestDb.dvaRoky(): Long {
    val b = celyRok(2026)
    prijatyProdej(2027)
    val s = stornoV(b, -1_000, 2027, zacatekRoku(2027) + 11 * DEN)
    ukonci(pokus(s), StavPokusu.NEDORUCENO, DuvodPokusu.TIMEOUT)
    prijatyProdej(2027, den = 12)
    return s
}

/** Ověřený úplný export roku; [overeny] = `false` skončí otiskem. Vrací id. */
internal fun TestDb.exportRoku(rok: Int, overeny: Boolean = true): Long {
    val vytvoreno = zacatekRoku(rok + 1) + 20 * DEN
    db.exportQueries.vlozit(
        rok = rok.toLong(),
        verzeFormatu = 1,
        trzbaMax = maxId("trzba"),
        udalostMax = maxId("udalost"),
        pocetTrzeb = pocet("trzba", vRoce(rok)),
        pocetCisel = pocet("cislo_dokladu", "rok = $rok"),
        vytvoreno = vytvoreno,
    )
    val id = maxId("export_dat")
    db.exportQueries.doplnitOtisk("0a".repeat(32), id)
    if (overeny) db.exportQueries.overit(vytvoreno, id)
    return id
}

// --- tok mazání surovým SQL (docs/48 kap. 8) ---

/** Podmínka řádků tabulky s `porad_cis`, jejichž číslo patří do roku. */
internal fun vRoce(rok: Int) = "porad_cis IN (SELECT porad_cis FROM cislo_dokladu WHERE rok = $rok)"

internal fun TestDb.opravneniText(rok: Int) = "rok=$rok;trzba_max=${maxId("trzba")}"

/** Závěrečný audit podle posledního ověřeného exportu a řad roku. */
internal fun TestDb.hotovoText(rok: Int, rady: String = konceRad(rok)): String {
    val e = "FROM export_dat WHERE rok = $rok AND overeno IS NOT NULL ORDER BY id DESC LIMIT 1"
    return "hotovo;rok=$rok;" + d.radkaExportu(e) + ";rady=$rady"
}

private fun SqlDriver.radkaExportu(e: String): String =
    "trzeb=" + jeden("SELECT pocet_trzeb $e") + ";cisel=" + jeden("SELECT pocet_cisel $e")

private fun SqlDriver.jeden(sql: String): String = executeQuery(
    null,
    sql,
    { c -> app.cash.sqldelight.db.QueryResult.Value(if (c.next().value) c.getString(0) else null) },
    0,
).value ?: error("bez řádku: $sql")

internal fun TestDb.konceRad(rok: Int): String =
    d.jeden("SELECT group_concat(k) FROM (SELECT zarizeni || ':' || posledni AS k FROM ciselna_rada WHERE rok = $rok)")

/** Kroky toku v pořadí; [cas] = čas auditů. */
internal class TokMazani(private val t: TestDb, private val rok: Int, private val cas: Long) {
    fun opravneni(detail: String = t.opravneniText(rok)) = t.audit(TypUdalosti.ROCNI_MAZANI, detail, cas)
    fun prevedStorna() = t.sql(
        "UPDATE trzba SET puvodni_trzba_id = NULL, duvod_bez_vazby = 'PRODEJ_NEDOSTUPNY' " +
            "WHERE puvodni_trzba_id IN (SELECT id FROM trzba WHERE ${vRoce(rok)}) AND NOT ${vRoce(rok)}",
    )
    fun smazRezervace() = t.sql("DELETE FROM rezervace_qr WHERE ${vRoce(rok)}")
    fun smazTrzby() = t.sql("DELETE FROM trzba WHERE ${vRoce(rok)}")
    fun smazCisla() = t.sql("DELETE FROM cislo_dokladu WHERE rok = $rok")
    fun hotovo(detail: String = t.hotovoText(rok)) = t.audit(TypUdalosti.ROCNI_MAZANI, detail, cas)
    fun smazRady() = t.sql("DELETE FROM ciselna_rada WHERE rok = $rok")

    /** Vše před závěrečným auditem. */
    fun doHotovo() {
        opravneni()
        prevedStorna()
        smazRezervace()
        smazTrzby()
        smazCisla()
    }

    fun cele() = vTransakci(t.d) {
        doHotovo()
        hotovo()
        smazRady()
    }
}
