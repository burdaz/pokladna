package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.TransacterImpl
import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.TypUdalosti

/**
 * Správa verze schématu nezávislá na platformě (D1 A). iOS a JVM ji volají přes [SpravaVerze],
 * Android přes `SupportSQLiteOpenHelper.Callback` (helper verzi vynucuje sám).
 */
internal interface SpravaSchematu {
    /** Verze schématu v kódu (`PokladnaDb.Schema.version`). */
    val verze: Long

    /** Prostředí, pro které správa zakládá `db_info`; `null` = správa bez `db_info` (jen testy). */
    val prostredi: EetEnvironment?

    /**
     * Háček před migrací (snímek `VACUUM INTO`), **mimo transakci**, jen pro `0 < z < na`.
     * MUSÍ být idempotentní: Android ho při opakovaném otevření může volat 2× (O5).
     */
    fun predMigraci(driver: SqlDriver, z: Long, na: Long)

    /** Založení prázdné DB; volá se uvnitř transakce volajícího po [overPrazdneSchema]. */
    fun zaloz(driver: SqlDriver)

    /** Migrace; volá se uvnitř transakce volajícího. */
    fun migruj(driver: SqlDriver, z: Long, na: Long)

    /** DB má novější schéma, než zná kód. */
    fun novejsi(z: Long, na: Long): Nothing

    /**
     * Identita DB **před** migrací a snímkem (docs/22 kap. 3.3, op V5): jen čtení `db_info`.
     * Volá se pro `user_version ≥ 1` (iOS/JVM [SpravaVerze], Android `onConfigure`) a znovu po otevření.
     */
    fun overIdentitu(driver: SqlDriver) = Unit
}

/** Proběhlá migrace (pro upozornění `Migrace`). */
internal class ProvedenaMigrace(val z: Long, val na: Long, val snimek: String)

/** Čím je krytá migrace: bez snímku se nemigruje (docs/22 kap. 7, docs/48 kap. 4.1). */
internal sealed interface Snimek {
    /** Provozní DB: snímek `VACUUM INTO` těsně před migrací. */
    class PredMigraci(val snimkovac: Snimkovac) : Snimek

    /**
     * Dočasná kopie ze zálohy: snímkem je sama záloha, žádný soubor nevzniká. **Smí ho předat jen
     * [PripravaObnovy]** (hlídá `SnimekZeZalohyJvmTest`), provozní DB by migrovala bez kopie.
     */
    data object ZeZalohy : Snimek
}

/** Schéma, které zná kód: aktuální [verze], [migrace] na ni a povolené [otisky]; testy podstrčí falešnou verzi. */
internal class SchemaKodu(
    val verze: Long = PokladnaDb.Schema.version,
    val otisky: Map<Long, Map<String, Set<String>>> = OTISKY,
    val migrace: (SqlDriver, Long, Long) -> Unit = { d, z, na -> PokladnaDb.Schema.migrate(d, z, na).value },
)

/**
 * Založení, identita a migrace DB (docs/22 kap. 3.3, 7). `db_info` vzniká ze stejného prostředí jako
 * název souboru (O3). [povolitZalozeni] = `false` → [zaloz] hodí [ZalozeniZakazanoException]
 * (produkce se nezakládá potichu, op S3); [zalozeno] se odvozuje ze skutečného volání.
 *
 * @param ocekavanyRezim [Q2 A]: plná shoda režimu (`null` = nekontrolovat, jen testy schématu)
 * @param kryti snímek před migrací; bez něj migrace selže (`MigraceSelhala`)
 * @param ted čas auditu `udalost(MIGRACE)` (epoch s)
 * @param migrace testovací háček (verze 2 bez skutečné v2, docs/22 kap. 7)
 */
internal class ZalozeniDb(
    private val p: ParametryDb,
    private val povolitZalozeni: Boolean = true,
    private val ocekavanyRezim: RezimDb? = p.rezim,
    private val kryti: Snimek? = null,
    private val ted: () -> Long = { p.vytvoreno },
    override val verze: Long = PokladnaDb.Schema.version,
    private val migrace: (SqlDriver, Long, Long) -> Unit = { d, z, na -> PokladnaDb.Schema.migrate(d, z, na).value },
    /** Otisky schématu před migrací (docs/32 kap. 5.3); `null` = bez kontroly (testy, falešná verze). */
    private val otisky: Map<Long, Map<String, Set<String>>>? = null,
) : SpravaSchematu {
    override val prostredi: EetEnvironment get() = p.prostredi

    var zalozeno = false
        private set
    var provedena: ProvedenaMigrace? = null
        private set

    /** Hodnota `snimek=` pro audit: název souboru, nebo [SNIMEK_ZALOHA]; `null` = migrace nekrytá. */
    private var snimek: String? = null

    override fun overIdentitu(driver: SqlDriver) {
        val tabulka = driver.executeQuery(
            null,
            "SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'db_info'",
            { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) },
            0,
        ).value
        if (tabulka != 1L) throw PoskozenaDbException(DuvodPoskozeni.DB_INFO_CHYBI)
        val r = pokladnaDb(driver).dbInfoQueries.nacist().executeAsOneOrNull()
            ?: throw PoskozenaDbException(DuvodPoskozeni.DB_INFO_CHYBI)
        val vDb = EetEnvironment.entries.firstOrNull { it.kodDb == r.prostredi }
            ?: throw PoskozenaDbException(DuvodPoskozeni.DB_INFO_NEPLATNE)
        val rezim =
            RezimDb.entries.firstOrNull { it.kod == r.rezim }
                ?: throw PoskozenaDbException(DuvodPoskozeni.DB_INFO_NEPLATNE)
        if (vDb != p.prostredi) throw NesouladProstrediException(vDb)
        if (ocekavanyRezim != null && rezim != ocekavanyRezim) throw NesouladRezimuException(rezim)
    }

    // mimo transakci, idempotentní (Android ho může volat 2×, O5): existující vyhovující snímek se použije znovu
    // – i bez nového fsync adresáře, pokud ten v prvním pokusu selhal (tester 2, docs/22 kap. 13 R15)
    override fun predMigraci(driver: SqlDriver, z: Long, na: Long) {
        // otisk zmrazené vydané verze před snímkem a migrací (docs/32 kap. 5.3); driver je stále otevřený.
        // Android helper při selhání `onConfigure` háček opakuje (O5) → kontrola proběhne 2× (výsledek stejný)
        val sOtiskem = otisky != null && z in otisky
        if (otisky != null && sOtiskem) OtiskSchematu.vynut(driver, z, otisky)
        snimek = when (kryti) {
            null -> throw MigraceException(z, na, IllegalStateException("Migrace bez snímku"))

            is Snimek.PredMigraci -> kryti.snimkovac.snimek(driver, z).nazev

            // cizí soubor: bez otisku výchozí verze se nemigruje (kontrola se nesmí přeskočit)
            Snimek.ZeZalohy -> if (sOtiskem) SNIMEK_ZALOHA else throw bezOtisku(z, na)
        }
    }

    private fun bezOtisku(z: Long, na: Long) =
        MigraceException(z, na, IllegalStateException("Migrace zálohy bez otisku verze"))

    override fun zaloz(driver: SqlDriver) {
        if (!povolitZalozeni) throw ZalozeniZakazanoException()
        PokladnaDb.Schema.create(driver)
        pokladnaDb(driver).dbInfoQueries.vlozit(p.prostredi.kodDb, p.rezim.kod, p.instalace, p.vytvoreno)
        zalozeno = true
    }

    // v transakci volajícího: migrace + udalost(MIGRACE) + značka R5 atomicky
    override fun migruj(driver: SqlDriver, z: Long, na: Long) {
        val sn = snimek ?: throw MigraceException(z, na, IllegalStateException("Migrace bez snímku"))
        try {
            migrace(driver, z, na)
        } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
            // jakákoli chyba migrace → MigraceException s příčinou
            throw MigraceException(z, na, t)
        }
        val db = pokladnaDb(driver)
        db.udalostQueries.zapsat(ted(), TypUdalosti.MIGRACE, "z=$z;na=$na;snimek=$sn")
        db.konfiguraceQueries.ulozitNastaveni(KONTROLA_PO_MIGRACI, "$na")
        provedena = ProvedenaMigrace(z, na, sn)
    }

    override fun novejsi(z: Long, na: Long): Nothing = throw NovejsiSchemaException(z, na)

    companion object {
        /** Klíč v `nastaveni`: ≠ "0" = kontrola integrity po migraci ještě neproběhla (R5). */
        const val KONTROLA_PO_MIGRACI = "kontrola_po_migraci"

        /** `snimek=` v auditu migrace kopie ze zálohy (soubor snímku neexistuje). */
        const val SNIMEK_ZALOHA = "zaloha"
    }
}

/**
 * Společná správa `user_version` pro iOS (`NO_VERSION_CHECK`) a JVM.
 *
 * `user_version` se čte mimo transakci (rozhodnutí o snímku před migrací) a **znovu uvnitř
 * transakce**, kde se zakládá nebo migruje. Transakce driverů jsou `BEGIN` (DEFERRED; SQLiter ani
 * `JdbcSqliteDriver` jiný režim pro jednu transakci nenabízí). Ve WAL to stačí: čtení uvnitř
 * transakce určí snímek a pokud mezitím jiné spojení zapsalo, první zápis skončí
 * `SQLITE_BUSY_SNAPSHOT` – souběžné otevření tedy DB nezaloží dvakrát, nanejvýš selže.
 */
internal object SpravaVerze {
    fun proved(driver: SqlDriver, s: SpravaSchematu) {
        val z = userVersion(driver)
        over(z, s)
        if (z >= 1L) s.overIdentitu(driver) // před snímkem a migrací (docs/22 kap. 3.3)
        if (z == s.verze) return
        if (z > 0L) s.predMigraci(driver, z, s.verze) // mimo transakci (VACUUM INTO), jen 0 < z < na
        vTransakci(driver) {
            val zt = userVersion(driver)
            over(zt, s)
            when {
                // mezitím založilo nebo migrovalo jiné spojení
                zt == s.verze -> Unit

                zt == 0L -> {
                    overPrazdneSchema(driver)
                    s.zaloz(driver)
                    nastavUserVersion(driver, s.verze)
                }

                else -> {
                    s.migruj(driver, zt, s.verze)
                    nastavUserVersion(driver, s.verze)
                }
            }
        }
    }

    private fun over(z: Long, s: SpravaSchematu) {
        if (z < 0L) throw PoskozenaDbException(DuvodPoskozeni.ZAPORNA_VERZE)
        if (z > s.verze) s.novejsi(z, s.verze)
    }

    fun userVersion(driver: SqlDriver): Long = driver.executeQuery(
        identifier = null,
        sql = "PRAGMA user_version",
        mapper = { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) },
        parameters = 0,
    ).value ?: error("PRAGMA user_version nevrátila hodnotu")

    private fun nastavUserVersion(driver: SqlDriver, verze: Long) {
        driver.execute(identifier = null, sql = "PRAGMA user_version = $verze", parameters = 0)
    }
}

/**
 * Před založením (`user_version = 0`) musí být `sqlite_master` prázdné, kromě `android_metadata`
 * (zakládá ji Android framework při otevření). Jinak jde o cizí soubor nebo vynulovanou verzi.
 */
internal fun overPrazdneSchema(driver: SqlDriver) {
    val objektu = driver.executeQuery(
        identifier = null,
        sql = "SELECT count(*) FROM sqlite_master WHERE NOT (type = 'table' AND name = 'android_metadata')",
        mapper = { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) },
        parameters = 0,
    ).value ?: 0L
    if (objektu > 0L) throw PoskozenaDbException(DuvodPoskozeni.NEPRAZDNE_SCHEMA)
}

/** Blok v transakci driveru (výjimka = ROLLBACK a předání dál). */
internal fun <T> vTransakci(driver: SqlDriver, blok: () -> T): T =
    object : TransacterImpl(driver) {}.transactionWithResult { blok() }
