package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment

/** Režim DB (docs/16 kap. 7, R22): `JEN_OVERENI` jen v playgroundu, bez prodeje. */
internal enum class RezimDb { PLNY, JEN_OVERENI }

/**
 * Jediný zdroj prostředí a režimu DB (O3): název souboru ([soubor]) i řádek `db_info`
 * vznikají z téhož objektu. `instalace` (UUID) a `vytvoreno` (epoch s) dodá volající.
 * Záměrně ne `data class`: `toString()` nesmí vypsat `instalace` (B7).
 */
internal class ParametryDb(
    val prostredi: EetEnvironment,
    val rezim: RezimDb,
    val instalace: String,
    val vytvoreno: Long,
) {
    init {
        // zrcadlí CHECK (rezim = 'PLNY' OR prostredi = 'PLAYGROUND') v db_info
        require(rezim == RezimDb.PLNY || prostredi == EetEnvironment.PLAYGROUND) {
            "Režim $rezim je povolený jen v prostředí ${EetEnvironment.PLAYGROUND}"
        }
    }

    val soubor: SouborDb get() = SouborDb(prostredi)
}

/**
 * Soubor DB jednoho prostředí. Název vzniká jen z enumu (B5), nikdy ze vstupu:
 * `pokladna-playground.db`, `pokladna-produkce.db`. Snímky před migrací, odložené poškozené
 * soubory a příznak poškození (PR 2b) leží ve stejném adresáři (B3).
 */
internal class SouborDb(val prostredi: EetEnvironment) {
    val nazev: String get() = "pokladna-${prostredi.name.lowercase()}.db"
}
