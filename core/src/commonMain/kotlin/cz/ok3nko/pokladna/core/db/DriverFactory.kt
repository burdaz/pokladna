package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver

/** Platformní továrna driveru (D1 A); adresář DB je povinný parametr platformní třídy (B3). */
internal interface DriverFactory {
    /** Čtení souborů v adresáři továrny pro [PredkontrolaDb]. */
    val soubory: SouboryDb

    /**
     * Otevře nebo založí [soubor] v adresáři továrny. Pragmy nastaví na každém novém spojení
     * a verzi řeší podle [sprava]. Předkontrolu souborů ani zavření driveru při každé chybě
     * nezaručuje: Android otevírá DB a hlásí chyby callbacků až při prvním přístupu k driveru.
     * Obojí zaručuje až [otevriDb] – mimo testy otevírat jen přes něj.
     */
    fun otevri(soubor: SouborDb, sprava: SpravaSchematu): SqlDriver
}

/**
 * Otevření DB (docs/16 3.5 kroky 2 částečně a 3; z něj v PR 2b vznikne `OtevreniDb`):
 * předkontrola souborů bez zápisu, otevření, zpětné čtení pragmat; při chybě driver zavře (O6).
 * PR 1 zakládá vždy: kontrola `Chybi` (PR 2b) musí proběhnout **před** [DriverFactory.otevri],
 * protože helper i SQLiter soubor vytvoří. Nesoulad `db_info.prostredi` je krok 6 (PR 2b).
 * Okno mezi předkontrolou a otevřením (TOCTOU) uzavře v PR 2b serializace volání pro každý
 * soubor (mutex, jediný driver na soubor v procesu).
 */
internal fun otevriDb(f: DriverFactory, p: ParametryDb): SqlDriver = otevriDb(f, p.soubor, ZalozeniDb(p))

/**
 * Jádro [otevriDb]. Správa s `prostredi = null` (bez `db_info`) je **jen pro testy**; správa
 * s prostředím musí odpovídat souboru (O3).
 */
internal fun otevriDb(f: DriverFactory, soubor: SouborDb, sprava: SpravaSchematu): SqlDriver {
    sprava.prostredi?.let { require(it == soubor.prostredi) { "Prostředí správy neodpovídá souboru DB" } }
    PredkontrolaDb.proved(f.soubory, soubor, sprava.verze)
    return f.otevri(soubor, sprava).zavritPriChybe { d ->
        try {
            val neshody = PragmyDb.over(d) // na Androidu první přístup = skutečné otevření a callbacky
            if (neshody.isNotEmpty()) throw NeshodaPragmatException(neshody)
            d
        } catch (t: Throwable) {
            // Android: androidx může výjimku z callbacku vrátit jako cause
            throw t.najdi<NovejsiSchemaException>() ?: t.najdi<PoskozenaDbException>() ?: t
        }
    }
}

/** Při výjimce z [blok] driver zavře; chybu zavření připojí jako potlačenou (O6). */
internal inline fun <T> SqlDriver.zavritPriChybe(blok: (SqlDriver) -> T): T =
    try {
        blok(this)
    } catch (t: Throwable) {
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
