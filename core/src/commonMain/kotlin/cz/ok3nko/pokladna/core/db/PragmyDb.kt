package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/**
 * Zpětné čtení pragmat (docs/16 3.5 krok 3, N8, D-e). Čte se vždy **uvnitř transakce**, tedy na
 * spojení, které zapisuje (Android primární, iOS spojení pro zápis, JVM spojení připnuté k vláknu).
 * Čtecí spojení zapisovat nemohou, proto se nekontrolují. Očekávané hodnoty dává továrna
 * ([DriverFactory.ocekavanePragmy]): společné [OCEKAVANE], iOS navíc [FULLFSYNC].
 */
internal object PragmyDb {
    /**
     * Očekávané hodnoty, jak je vrací `PRAGMA <název>` (synchronous 2 = FULL).
     * `ignore_check_constraints` se jen čte (výchozí 0): zapnutá by vypnula CHECK evidence (S5).
     */
    val OCEKAVANE: Map<String, String> = linkedMapOf(
        "foreign_keys" to "1",
        "journal_mode" to "wal",
        "synchronous" to "2",
        "recursive_triggers" to "1",
        "ignore_check_constraints" to "0",
    )

    /**
     * iOS (docs/16 O4, R15; docs/52 Q21 B): `F_FULLFSYNC` při commitu i kontrolním bodu WAL, jinak `fsync` nemusí
     * vyprázdnit cache disku a výpadek napájení může vrátit potvrzený zápis.
     */
    val FULLFSYNC: Map<String, String> = linkedMapOf(
        "fullfsync" to "1",
        "checkpoint_fullfsync" to "1",
    )

    /** Jen tyto názvy smějí do SQL (B7). */
    private val ZNAME: Set<String> = OCEKAVANE.keys + FULLFSYNC.keys

    /** Neshody proti [ocekavane]; prázdný seznam = v pořádku. */
    fun over(driver: SqlDriver, ocekavane: Map<String, String> = OCEKAVANE): List<NeshodaPragmy> =
        vTransakci(driver) { porovnejNaSpojeni(driver, ocekavane) }

    /** Jako [over], ale **bez vlastní transakce** – volající je v zápisové transakci (D2 = B1, `ZapisDb`). */
    fun porovnejNaSpojeni(driver: SqlDriver, ocekavane: Map<String, String> = OCEKAVANE): List<NeshodaPragmy> =
        porovnej(ocekavane, ocekavane.keys.associateWith { cti(driver, it) })

    /** Kontrola pro `ZapisDb`: pragmy továrny [f] na zapisujícím spojení. */
    fun kontrola(f: DriverFactory): (SqlDriver) -> List<NeshodaPragmy> = { porovnejNaSpojeni(it, f.ocekavanePragmy) }

    /** Čistá funkce: `journal_mode` bez ohledu na velikost písmen, chybějící hodnota = neshoda. */
    fun porovnej(ocekavane: Map<String, String>, skutecne: Map<String, String?>): List<NeshodaPragmy> =
        ocekavane.mapNotNull { (pragma, ocekavano) ->
            val s = skutecne[pragma]
            if (s != null && s.equals(ocekavano, ignoreCase = true)) null else NeshodaPragmy(pragma, ocekavano, s)
        }

    /** Jen klíče ze [ZNAME] – do SQL se nedostane libovolný řetězec (B7). */
    private fun cti(driver: SqlDriver, pragma: String): String? {
        require(pragma in ZNAME) { "Nepovolená pragma" }
        return driver.executeQuery(
            identifier = null,
            sql = "PRAGMA $pragma",
            mapper = { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) },
            parameters = 0,
        ).value
    }
}
