package cz.ok3nko.pokladna.core.db

import co.touchlab.sqliter.interop.Logger

/**
 * Logger SQLiteru, který nevypisuje nic (`NoneLogger` v SQLiteru je `internal`).
 * Výjimky se z driveru vyhazují dál; skrývá se jen výpis. Důvody v [IosDriverFactory].
 */
internal object TichyLoggerSqliteru : Logger {
    override val eActive: Boolean = false
    override val vActive: Boolean = false

    override fun eWrite(message: String, exception: Throwable?) = Unit

    override fun vWrite(message: String) = Unit

    override fun trace(message: String) = Unit
}
