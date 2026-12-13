package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/**
 * Zpětné čtení pragmat (docs/16 3.5 krok 3, N8, D-e). Čte se vždy **uvnitř transakce**, tedy na
 * spojení, které zapisuje (Android primární, iOS spojení pro zápis, JVM spojení připnuté k vláknu).
 * Čtecí spojení zapisovat nemohou, proto se nekontrolují.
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

    /** Neshody proti [OCEKAVANE]; prázdný seznam = v pořádku. */
    fun over(driver: SqlDriver): List<NeshodaPragmy> = vTransakci(driver) { porovnejNaSpojeni(driver) }

    /** Jako [over], ale **bez vlastní transakce** – volající je v zápisové transakci (D2 = B1, `ZapisDb`). */
    fun porovnejNaSpojeni(driver: SqlDriver): List<NeshodaPragmy> =
        porovnej(OCEKAVANE, OCEKAVANE.keys.associateWith { cti(driver, it) })

    /** Čistá funkce: `journal_mode` bez ohledu na velikost písmen, chybějící hodnota = neshoda. */
    fun porovnej(ocekavane: Map<String, String>, skutecne: Map<String, String?>): List<NeshodaPragmy> =
        ocekavane.mapNotNull { (pragma, ocekavano) ->
            val s = skutecne[pragma]
            if (s != null && s.equals(ocekavano, ignoreCase = true)) null else NeshodaPragmy(pragma, ocekavano, s)
        }

    /** Jen klíče z [OCEKAVANE] – do SQL se nedostane libovolný řetězec (B7). */
    private fun cti(driver: SqlDriver, pragma: String): String? {
        require(pragma in OCEKAVANE) { "Nepovolená pragma" }
        return driver.executeQuery(
            identifier = null,
            sql = "PRAGMA $pragma",
            mapper = { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) },
            parameters = 0,
        ).value
    }
}
