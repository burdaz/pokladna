package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver

/** Platformní továrna driveru (D1 A); adresář DB je povinný parametr platformní třídy (B3). */
internal interface DriverFactory {
    /** Čtení souborů v adresáři továrny pro [PredkontrolaDb]. */
    val soubory: SouboryDb

    /**
     * Pragmy, které továrna nastaví na každém spojení a [PragmyDb] zpětně čte (R15): společné [PragmyDb.OCEKAVANE],
     * iOS navíc [PragmyDb.FULLFSYNC] (docs/16 O4).
     */
    val ocekavanePragmy: Map<String, String> get() = PragmyDb.OCEKAVANE

    /**
     * Otevře nebo založí [soubor] v adresáři továrny. Pragmy nastaví na každém novém spojení
     * a verzi řeší podle [sprava]. Předkontrolu souborů ani zavření driveru při každé chybě
     * nezaručuje: Android otevírá DB a hlásí chyby callbacků až při prvním přístupu k driveru.
     * Obojí zaručuje až [otevriDb] – mimo testy otevírat jen přes něj (v aplikaci přes `OtevreniDb`).
     *
     * @param priPoskozeni Android `onCorruption` (docs/22 kap. 6.4): jen hlásí, nikdy nemaže ani nezavírá
     */
    fun otevri(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit = {}): SqlDriver

    /**
     * Totéž nad dočasnou kopií obnovy `soubor.obnovaTmp` (docs/43 kap. 2.4, krok 5): stejné pragmy a správa verze,
     * `onCorruption` jen hlásí. Soubor musí existovat (nezakládá se). iOS jediným spojením (`DriverObnovyIos`).
     */
    fun otevriObnovu(soubor: SouborDb, sprava: SpravaSchematu, priPoskozeni: () -> Unit = {}): SqlDriver =
        throw UnsupportedOperationException()

    /**
     * D2 = B1 (docs/22 kap. 10): obnoví pragmy zapisujícího spojení po zjištěné neshodě. Android
     * `execPerConnectionSQL` (každé volání přidá příkaz pro všechna budoucí spojení – volat nejvýš 1×
     * za život driveru), iOS a JVM `PRAGMA …` mimo transakci.
     */
    fun obnovPragmy(driver: SqlDriver)

    /**
     * Po zápisu do dočasné kopie obnovy ([otevriObnovu]): všechna data musí být v hlavním souboru a žurnál zpět v
     * režimu bez WAL, aby po zavření nezůstal `-wal` ani `-shm` (docs/43 kap. 2.6 a). Kontrolní bod se **čte**
     * (`busy` musí být 0), výsledný režim se ověřuje; chyba se nespolkne (obnova selže a kopie se zahodí). Výchozí
     * implementace (JVM, iOS) přes `PRAGMA`; Android přepíná žurnál přes framework (pooled WAL spojení `PRAGMA
     * journal_mode` odmítnou jako `locked`).
     */
    fun vratZurnalDoZakladu(driver: SqlDriver) {
        val busy = driver.executeQuery(
            null,
            "PRAGMA wal_checkpoint(TRUNCATE)",
            { c -> QueryResult.Value(if (c.next().value) c.getLong(0) else null) },
            0,
        ).value
        check(busy == null || busy == 0L) { "Příprava obnovy: kontrolní bod nedoběhl" }
        val rezim = driver.executeQuery(
            null,
            "PRAGMA journal_mode = DELETE",
            { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) },
            0,
        ).value?.lowercase()
        check(rezim == "delete") { "Příprava obnovy: žurnál $rezim" }
    }
}

/**
 * Otevření DB pro testy schématu a nástroje (bez registru): předkontrola souborů bez zápisu,
 * otevření, zpětné čtení pragmat; při chybě driver zavře (O6). V aplikaci se otevírá jen přes
 * `PokladnaCore.otevri` (`OtevreniDb`: příznak, `Chybi` před otevřením, registr se zámkem pro každý
 * soubor, který uzavírá okno mezi předkontrolou a otevřením – docs/22 kap. 3, 5).
 */
internal fun otevriDb(f: DriverFactory, p: ParametryDb): SqlDriver = otevriDb(f, p.soubor, ZalozeniDb(p))

/**
 * Jádro [otevriDb]. Správa s `prostredi = null` (bez `db_info`) je **jen pro testy**; správa
 * s prostředím musí odpovídat souboru (O3).
 */
internal fun otevriDb(
    f: DriverFactory,
    soubor: SouborDb,
    sprava: SpravaSchematu,
    priPoskozeni: () -> Unit = {},
): SqlDriver {
    sprava.prostredi?.let { require(it == soubor.prostredi) { "Prostředí správy neodpovídá souboru DB" } }
    PredkontrolaDb.proved(f.soubory, soubor, sprava.verze)
    return otevriBezPredkontroly(f, soubor, sprava, priPoskozeni)
}

/** Otevření a zpětné čtení pragmat (krok 3); předkontrolu provedl volající. */
internal fun otevriBezPredkontroly(
    f: DriverFactory,
    soubor: SouborDb,
    sprava: SpravaSchematu,
    priPoskozeni: () -> Unit,
): SqlDriver = f.otevri(soubor, sprava, priPoskozeni).zavritPriChybe { d ->
    try {
        val neshody = PragmyDb.over(d, f.ocekavanePragmy) // na Androidu první přístup = skutečné otevření a callbacky
        if (neshody.isNotEmpty()) throw NeshodaPragmatException(neshody)
        d
    } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
        // Android: androidx může výjimku z callbacku vrátit jako cause; typované mají přednost
        throw t.najdi<NovejsiSchemaException>() ?: t.najdi<PoskozenaDbException>() ?: t
    }
}

/** Při výjimce z [blok] driver zavře; chybu zavření připojí jako potlačenou (O6). */
internal inline fun <T> SqlDriver.zavritPriChybe(blok: (SqlDriver) -> T): T = try {
    blok(this)
} catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
    runCatching { close() }.exceptionOrNull()?.let(t::addSuppressed)
    throw t
}

internal inline fun <reified T : Throwable> Throwable.najdi(): T? {
    var t: Throwable? = this
    var hloubka = 0
    while (t != null && hloubka++ < 16) {
        if (t is T) return t
        t = t.cause
    }
    return null
}
