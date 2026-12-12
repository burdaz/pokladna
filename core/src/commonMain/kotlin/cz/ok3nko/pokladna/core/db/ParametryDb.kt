package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment

/** Režim DB (docs/16 kap. 7, R22): `JEN_OVERENI` jen v playgroundu, bez prodeje. [kod] = hodnota v `db_info`. */
internal enum class RezimDb(val kod: String) {
    PLNY("PLNY"),
    JEN_OVERENI("JEN_OVERENI"),
}

/**
 * Hodnota `db_info.prostredi`. Výslovné mapování, ne `name`: přejmenování konstanty v `eet`
 * nesmí potichu změnit data ani název souboru (kontrolor-eet).
 */
internal val EetEnvironment.kodDb: String
    get() = when (this) {
        EetEnvironment.PLAYGROUND -> "PLAYGROUND"
        EetEnvironment.PRODUKCE -> "PRODUKCE"
    }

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
            "Režim ${rezim.kod} je povolený jen v prostředí PLAYGROUND"
        }
    }

    val soubor: SouborDb get() = SouborDb(prostredi)
}

/**
 * Soubor DB jednoho prostředí. Název vzniká jen výslovným mapováním z enumu (B5), nikdy ze vstupu.
 * Snímky před migrací, odložené poškozené soubory a příznak poškození (PR 2b) leží ve stejném
 * adresáři (B3).
 */
internal class SouborDb(val prostredi: EetEnvironment) {
    val nazev: String
        get() = when (prostredi) {
            EetEnvironment.PLAYGROUND -> "pokladna-playground.db"
            EetEnvironment.PRODUKCE -> "pokladna-produkce.db"
        }
}
