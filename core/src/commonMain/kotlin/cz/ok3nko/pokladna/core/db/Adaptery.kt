@file:Suppress("MatchingDeclarationName") // adaptéry výčtů + pokladnaDb, ne jen KodAdapter

package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.ColumnAdapter
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.KodDb
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky

/**
 * Adaptér výčtu přes výslovný [KodDb.kod], ne `name` (proto ne `EnumColumnAdapter`).
 * Neznámý kód v DB je porušení invariantu (CHECK) – [IllegalStateException], nikdy tichý výchozí stav.
 */
internal class KodAdapter<E>(hodnoty: List<E>) : ColumnAdapter<E, String> where E : Enum<E>, E : KodDb {
    private val podleKodu: Map<String, E> = hodnoty.associateBy { it.kod }

    init {
        require(podleKodu.size == hodnoty.size) { "Kódy výčtu nejsou jedinečné" }
    }

    override fun decode(databaseValue: String): E =
        podleKodu[databaseValue] ?: throw IllegalStateException("Neznámý kód výčtu v DB")

    override fun encode(value: E): String = value.kod
}

/** `trzba.prostredi`: stejné výslovné mapování jako `db_info` a název souboru ([kodDb]). */
internal val prostrediAdapter: ColumnAdapter<EetEnvironment, String> = object : ColumnAdapter<EetEnvironment, String> {
    private val podleKodu = EetEnvironment.entries.associateBy { it.kodDb }

    override fun decode(databaseValue: String): EetEnvironment =
        podleKodu[databaseValue] ?: throw IllegalStateException("Neznámé prostředí v DB")

    override fun encode(value: EetEnvironment): String = value.kodDb
}

/** Jediné místo, kde vzniká [PokladnaDb] s adaptéry výčtů. */
internal fun pokladnaDb(driver: SqlDriver): PokladnaDb = PokladnaDb(
    driver = driver,
    cislo_dokladuAdapter = Cislo_dokladu.Adapter(
        ucelAdapter = KodAdapter(UcelCisla.entries),
        stavAdapter = KodAdapter(StavCisla.entries),
        duvod_propadnutiAdapter = KodAdapter(DuvodPropadnuti.entries),
    ),
    pokus_odeslaniAdapter = Pokus_odeslani.Adapter(
        spoustecAdapter = KodAdapter(Spoustec.entries),
        stavAdapter = KodAdapter(StavPokusu.entries),
        duvodAdapter = KodAdapter(DuvodPokusu.entries),
    ),
    trzbaAdapter = Trzba.Adapter(
        prostrediAdapter = prostrediAdapter,
        typAdapter = KodAdapter(TypTrzby.entries),
        duvod_bez_vazbyAdapter = KodAdapter(DuvodBezVazby.entries),
        stav_eetAdapter = KodAdapter(StavEet.entries),
    ),
    udalostAdapter = Udalost.Adapter(
        typAdapter = KodAdapter(TypUdalosti.entries),
    ),
    vydana_uctenkaAdapter = Vydana_uctenka.Adapter(
        kanalAdapter = KodAdapter(KanalUctenky.entries),
    ),
)
