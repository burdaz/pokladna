package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

internal val platforma: TestPlatforma by lazy { testovaciPlatforma() }

internal const val VYTVORENO = 1_765_000_000L

/** Verze schématu v kódu: v té zakládají DB pomůcky testů. */
internal val VERZE_KODU: Long = PokladnaDb.Schema.version

/** Falešná verze o jednu vyšší, na kterou testy migrují; přežije každou skutečnou novou verzi schématu. */
internal val FALESNA_VERZE: Long = VERZE_KODU + 1

/** Otevření s falešnou migrací, která jen přidá tabulku `test_v2`; otisk se nekontroluje. */
internal fun hakyFalesneMigrace() = HakyOtevreni(
    verze = FALESNA_VERZE,
    migrace = { d, _, _ -> d.exec("CREATE TABLE test_v2 (a INTEGER)") },
)

/** Řádky `sqlite_master` čtených tabulek tak, jak je dostane [cz.ok3nko.pokladna.core.zarizeni.CteniZarizeni]. */
internal fun SqlDriver.schemaCtenychTabulek(): List<List<String?>> = executeQuery(
    null,
    "SELECT type, name, tbl_name, sql FROM sqlite_master WHERE tbl_name IN " +
        "('db_info', 'pokladna', 'ciselna_rada', 'cislo_dokladu', 'trzba')",
    { c ->
        val v = mutableListOf<List<String?>>()
        while (c.next().value) v += (0..3).map { c.getString(it) } + "0"
        QueryResult.Value(v)
    },
    0,
).value

internal fun parametry(prostredi: EetEnvironment = EetEnvironment.PLAYGROUND, rezim: RezimDb = RezimDb.PLNY) =
    ParametryDb(prostredi, rezim, Uuid.random().toString(), VYTVORENO)

/** Čerstvý adresář pro jeden test, po testu uklizený. */
internal fun vAdresari(blok: (String) -> Unit) {
    val adresar = platforma.novyAdresar()
    try {
        blok(adresar)
    } finally {
        platforma.smaz(adresar)
    }
}

internal fun <T> SqlDriver.pouzij(blok: (SqlDriver) -> T): T = try {
    blok(this)
} finally {
    close()
}

internal fun SqlDriver.exec(sql: String) {
    execute(null, sql, 0)
}

internal fun SqlDriver.dotazString(sql: String): String? =
    executeQuery(null, sql, { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) }, 0).value

internal fun SqlDriver.dotazLong(sql: String): Long? =
    executeQuery(null, sql, { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) }, 0).value

/**
 * Objekty schématu (`typ:název`) ze `sqlite_master` bez tabulek platformy
 * ([TestPlatforma.frameworkoveTabulky]); jediné místo pro testy `sqlite_master` (i PR 2).
 */
internal fun objektySchematu(d: SqlDriver): List<String> = d.executeQuery(
    null,
    "SELECT type, name FROM sqlite_master ORDER BY type, name",
    { c ->
        val v = mutableListOf<Pair<String, String>>()
        while (c.next().value) v += c.getString(0)!! to c.getString(1)!!
        QueryResult.Value(v)
    },
    0,
).value.filterNot { (typ, nazev) -> typ == "table" && nazev in platforma.frameworkoveTabulky }
    .map { (typ, nazev) -> "$typ:$nazev" }

/** Jeden objekt `sqlite_master`; [sql] normalizované ([normalizujSql]), [sqlSurove] beze změny. */
internal data class ObjektSchematu(val typ: String, val nazev: String, val tabulka: String, val sqlSurove: String?) {
    val klic: String get() = "$typ:$nazev:$tabulka"
    val sql: String? get() = sqlSurove?.let(::normalizujSql)
}

/**
 * SQL bez komentářů `--` a se sloučenými bílými znaky (jako VerifyMigrationTask, bez změny velikosti písmen).
 * Normalizuje se **jen mimo literály** `'…'` a `"…"` (zdvojená uvozovka = escape): obsah literálu zůstává beze změny,
 * takže rozdíl v bílých znacích nebo `--` uvnitř textu se při srovnání projeví.
 */
internal fun normalizujSql(sql: String): String {
    val v = StringBuilder()
    var mezera = false
    var i = 0
    while (i < sql.length) {
        val c = sql[i]
        val konec = when {
            c == '\'' || c == '"' -> konecLiteralu(sql, i)
            c == '-' && sql.startsWith("--", i) -> konecKomentare(sql, i)
            c.isWhitespace() -> i + 1
            else -> i + 1
        }
        if ((c == '-' && sql.startsWith("--", i)) || c.isWhitespace()) {
            mezera = true
        } else {
            if (mezera && v.isNotEmpty()) v.append(' ')
            mezera = false
            v.append(sql, i, konec)
        }
        i = konec
    }
    return v.toString()
}

/** Index za koncem literálu začínajícího uvozovkou na [zacatek] (zdvojená uvozovka = escape); nedokončený = konec. */
private fun konecLiteralu(sql: String, zacatek: Int): Int {
    val q = sql[zacatek]
    var i = zacatek + 1
    while (i < sql.length) {
        if (sql[i] == q && !(i + 1 < sql.length && sql[i + 1] == q)) return i + 1
        i += if (sql[i] == q) 2 else 1
    }
    return sql.length
}

/** Index konce řádkového komentáře `--` (na znaku `\n` nebo konec textu). */
private fun konecKomentare(sql: String, zacatek: Int): Int {
    val i = sql.indexOf('\n', zacatek)
    return if (i < 0) sql.length else i
}

/**
 * Snímek schématu (PR 2, docs/16 kap. 9): `type, name, tbl_name, sql` ze `sqlite_master`
 * bez interních objektů `sqlite_%` a bez tabulek platformy, `ORDER BY type, name`.
 */
internal fun snimekSchematu(d: SqlDriver): List<ObjektSchematu> = d.executeQuery(
    null,
    "SELECT type, name, tbl_name, sql FROM sqlite_master WHERE name NOT LIKE 'sqlite\\_%' ESCAPE '\\' ORDER BY type, name",
    { c ->
        val v = mutableListOf<ObjektSchematu>()
        while (c.next().value) v += ObjektSchematu(c.getString(0)!!, c.getString(1)!!, c.getString(2)!!, c.getString(3))
        QueryResult.Value(v)
    },
    0,
).value.filterNot { it.typ == "table" && it.nazev in platforma.frameworkoveTabulky }

/**
 * Řádky dotazu jako seznam řetězců (sloupce oddělené `|`, NULL = `∅`); [sloupcu] = počet sloupců.
 * Pragmy nad schématem jen přes [pragma].
 */
internal fun SqlDriver.radky(sql: String, sloupcu: Int): List<String> {
    require(!SCHEMATOVA_PRAGMA.containsMatchIn(sql)) { "pragma nad schématem jen přes pragma(): $sql" }
    return radkyBezKontroly(sql, sloupcu)
}

private val SCHEMATOVA_PRAGMA = Regex("""^\s*PRAGMA\s+(table_|index_|foreign_key)""", RegexOption.IGNORE_CASE)

private fun SqlDriver.radkyBezKontroly(sql: String, sloupcu: Int): List<String> = executeQuery(
    null,
    sql,
    { c ->
        val v = mutableListOf<String>()
        while (c.next().value) v += (0 until sloupcu).joinToString("|") { c.getString(it) ?: "∅" }
        QueryResult.Value(v)
    },
    0,
).value

/**
 * Výsledek `PRAGMA` jako [radky], ale **uvnitř transakce** – na spojení, které zapisuje (jako [PragmyDb]).
 * Pragmy nad schématem (`table_info`, `index_list`, `foreign_key_list`, `foreign_key_check` …)
 * vrací na Androidu 12 (SQLite 3.32) po DDL na primárním spojení (založení v `onCreate`, DDL
 * v testu; stejně zřejmě i migrace) na čtecím spojení poolu výsledek podle zastaralého schématu,
 * dokud na tom spojení neproběhne běžný dotaz: po založení prázdný (`foreign_key_check` falešně
 * „v pořádku“), po `ALTER TABLE` by chyběly nové sloupce. V transakci i přes
 * `SELECT … FROM pragma_table_info('t')` je výsledek správný. Ověřeno na AVD `Pokladna_API_31`;
 * na API 35, JVM a iOS testy procházejí i bez toho. Deleguje na produkční [PragmySchematu] (pravidlo #26).
 */
internal fun SqlDriver.pragma(sql: String, sloupcu: Int): List<String> {
    require(sql.startsWith("PRAGMA ")) { "jen PRAGMA: $sql" }
    return PragmySchematu.radky(this, sql, sloupcu).map { r -> r.joinToString("|") { it ?: "∅" } }
}

internal fun SqlDriver.userVersion(): Long = SpravaVerze.userVersion(this)

internal fun SqlDriver.dbInfo() = pokladnaDb(this).dbInfoQueries.nacist().executeAsOne()

/** Všechny zprávy v řetězci příčin (formát se liší podle platformy, porovnává se podřetězec). */
internal fun Throwable.zpravy(): String =
    generateSequence(this) { it.cause }.take(16).joinToString(" | ") { it.toString() }

internal fun ocekavejChybu(podretezec: String, blok: () -> Unit): Throwable {
    val t = assertFails(blok)
    assertTrue(t.zpravy().contains(podretezec, ignoreCase = true), "Čekáno „$podretezec“, bylo: ${t.zpravy()}")
    return t
}

/** Správa schématu, která počítá volání a jinak deleguje. */
internal open class CitaciSprava(private val d: SpravaSchematu) : SpravaSchematu {
    var predMigraciVolano = 0
    var zalozVolano = 0
    var migrujVolano = 0
    override val verze: Long get() = d.verze
    override val prostredi get() = d.prostredi
    override fun predMigraci(driver: SqlDriver, z: Long, na: Long) {
        predMigraciVolano++
        d.predMigraci(driver, z, na)
    }
    override fun zaloz(driver: SqlDriver) {
        zalozVolano++
        d.zaloz(driver)
    }
    override fun migruj(driver: SqlDriver, z: Long, na: Long) {
        migrujVolano++
        d.migruj(driver, z, na)
    }
    override fun novejsi(z: Long, na: Long): Nothing = d.novejsi(z, na)
}

/** Jen schéma bez řádku `db_info` (test CHECK). */
internal object JenSchema : SpravaSchematu {
    override val verze: Long get() = PokladnaDb.Schema.version
    override val prostredi: EetEnvironment? = null
    override fun predMigraci(driver: SqlDriver, z: Long, na: Long) = Unit
    override fun zaloz(driver: SqlDriver) {
        PokladnaDb.Schema.create(driver)
    }
    override fun migruj(driver: SqlDriver, z: Long, na: Long) = error("nečekaná migrace")
    override fun novejsi(z: Long, na: Long): Nothing = throw NovejsiSchemaException(z, na)
}

internal fun cesta(adresar: String, nazev: String) = "$adresar/$nazev"

internal inline fun <reified T : Throwable> ocekavejVyjimku(blok: () -> Unit): T {
    val t = assertFails(blok)
    return t.najdi<T>() ?: throw AssertionError("Čekáno ${T::class.simpleName}, bylo: ${t.zpravy()}", t)
}

/** Audit, po kterém trigger `db_info_instalace_audit` změnu instalace pustí (docs/25 kap. 2.5). */
internal const val AUDIT_OBNOVY = "INSERT INTO udalost (cas, typ, detail) VALUES (0, 'OBNOVA_ZALOHY', NULL)"

/**
 * DB v [zdroj] s potvrzenými rámci ve WAL (příkaz [zapis]) zkopíruje do [kopie] (`.db` a `-wal`, simulace pádu).
 * Čtecí kurzor druhého driveru drží snímek, aby zavření spojení zapisujícího driveru WAL
 * necheckpointovalo (JVM zavírá spojení po každém příkazu). [predem] se zapíše už při založení (do `.db`,
 * výchozí = audit pro změnu instalace). Vrací název souboru.
 */
internal fun kopieSWalem(
    zdroj: String,
    kopie: String,
    p: ParametryDb,
    zapis: String = "UPDATE db_info SET instalace = 'z-walu'",
    predem: String? = AUDIT_OBNOVY,
): String {
    val f = platforma.tovarna(zdroj)
    val nazev = p.soubor.nazev
    // založení checkpointem do .db (iOS drží spojení a WAL by obsahoval i založení)
    otevriDb(f, p).pouzij { d -> predem?.let { d.exec(it) } }
    otevriDb(f, p).pouzij { zapisujici ->
        otevriDb(f, p).pouzij { ctouci ->
            ctouci.executeQuery(null, "SELECT instalace FROM db_info", { c ->
                c.next()
                zapisujici.exec(zapis)
                for (n in listOf(nazev, "$nazev-wal")) platforma.zapis(cesta(kopie, n), platforma.cti(cesta(zdroj, n)))
                QueryResult.Unit
            }, 0)
        }
    }
    assertTrue(platforma.cti(cesta(kopie, "$nazev-wal")).isNotEmpty(), "WAL bez rámců – simulace pádu neplatí")
    return nazev
}

/** user_version z hlavičky souboru (offset 60, big-endian, se znaménkem). */
internal fun userVersionZHlavicky(bajty: ByteArray): Long = PredkontrolaDb.userVersionZHlavicky(bajty)

/** Velikost stránky z hlavičky (offset 16; hodnota 1 = 65536). */
internal fun velikostStranky(bajty: ByteArray): Int {
    val v = ((bajty[16].toInt() and 0xFF) shl 8) or (bajty[17].toInt() and 0xFF)
    return if (v == 1) 65536 else v
}

/** Deterministické „nesmyslné“ bajty (LCG), nezačínají hlavičkou SQLite. */
internal fun deterministickeBajty(velikost: Int, seed: Long): ByteArray {
    var x = seed
    return ByteArray(velikost) {
        x = x * 6364136223846793005L + 1442695040888963407L
        (x ushr 56).toByte()
    }
}
