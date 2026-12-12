package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.assertFails
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

internal val platforma: TestPlatforma by lazy { testovaciPlatforma() }

internal const val VYTVORENO = 1_765_000_000L

internal fun parametry(
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    rezim: RezimDb = RezimDb.PLNY,
) = ParametryDb(prostredi, rezim, Uuid.random().toString(), VYTVORENO)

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

internal fun SqlDriver.userVersion(): Long = SpravaVerze.userVersion(this)

internal fun SqlDriver.dbInfo() = PokladnaDb(this).dbInfoQueries.nacist().executeAsOne()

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
    override fun predMigraci(driver: SqlDriver, z: Long, na: Long) = Unit
    override fun zaloz(driver: SqlDriver) {
        PokladnaDb.Schema.create(driver)
    }
    override fun migruj(driver: SqlDriver, z: Long, na: Long) = error("nečekaná migrace")
    override fun novejsi(z: Long, na: Long): Nothing = throw NovejsiSchemaException(z, na)
}

internal fun cesta(adresar: String, nazev: String) = "$adresar/$nazev"

/** user_version z hlavičky souboru (offset 60, big-endian). */
internal fun userVersionZHlavicky(bajty: ByteArray): Long = beInt(bajty, 60).toLong()

/** Velikost stránky z hlavičky (offset 16; hodnota 1 = 65536). */
internal fun velikostStranky(bajty: ByteArray): Int {
    val v = ((bajty[16].toInt() and 0xFF) shl 8) or (bajty[17].toInt() and 0xFF)
    return if (v == 1) 65536 else v
}

private fun beInt(b: ByteArray, o: Int): Int =
    ((b[o].toInt() and 0xFF) shl 24) or ((b[o + 1].toInt() and 0xFF) shl 16) or
        ((b[o + 2].toInt() and 0xFF) shl 8) or (b[o + 3].toInt() and 0xFF)

/** Deterministické „nesmyslné“ bajty (LCG), nezačínají hlavičkou SQLite. */
internal fun deterministickeBajty(velikost: Int, seed: Long): ByteArray {
    var x = seed
    return ByteArray(velikost) {
        x = x * 6364136223846793005L + 1442695040888963407L
        (x ushr 56).toByte()
    }
}
