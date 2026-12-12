package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver

/** Platformní továrna driveru (D1 A); adresář DB je povinný parametr platformní třídy (B3). */
internal interface DriverFactory {
    /**
     * Otevře nebo založí [soubor] v adresáři továrny. Pragmy nastaví na každém novém spojení.
     * Verzi řeší podle [sprava]; při výjimce driver zavře (O6). Na Androidu se DB skutečně
     * otevírá až při prvním přístupu.
     */
    fun otevri(soubor: SouborDb, sprava: SpravaSchematu): SqlDriver
}

/**
 * Otevření DB (docs/16 3.5 krok 3; z něj v PR 2b vznikne `OtevreniDb`). PR 1 zakládá vždy:
 * kontrola `Chybi` (PR 2b) musí proběhnout **před** [DriverFactory.otevri], protože helper
 * i SQLiter soubor vytvoří. Nesoulad `db_info.prostredi` je krok 6 (PR 2b).
 */
internal fun otevriDb(f: DriverFactory, p: ParametryDb): SqlDriver = otevriDb(f, p.soubor, ZalozeniDb(p))

/** Jádro [otevriDb] s libovolnou správou schématu (testy s fake správou). */
internal fun otevriDb(f: DriverFactory, soubor: SouborDb, sprava: SpravaSchematu): SqlDriver =
    f.otevri(soubor, sprava).zavritPriChybe { d ->
        try {
            val neshody = PragmyDb.over(d) // na Androidu první přístup = skutečné otevření a callbacky
            if (neshody.isNotEmpty()) throw NeshodaPragmatException(neshody)
            d
        } catch (t: Throwable) {
            // Android: androidx může výjimku z callbacku vrátit jako cause
            throw t.najdi<NovejsiSchemaException>() ?: t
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
