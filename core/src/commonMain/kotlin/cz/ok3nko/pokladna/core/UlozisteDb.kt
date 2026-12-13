package cz.ok3nko.pokladna.core

import cz.ok3nko.pokladna.core.db.CteciSpojeni
import cz.ok3nko.pokladna.core.db.DriverFactory
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.SouboryDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb

/**
 * Úložiště DB (docs/22 kap. 2.1, bz N-l): neprůhledný typ. Adresář si odvodí platforma v `core`,
 * zvenku se nepřijímá – Android `ulozisteDb(context)` (`noBackupFilesDir/pokladna`), iOS
 * `ulozisteDb()` (`Application Support/pokladna`). `toString` bez cesty.
 */
abstract class UlozisteDb internal constructor() {
    /** Kanonická cesta adresáře (klíč registru; nikdy do logu). */
    internal abstract val klic: String
    internal abstract val tovarna: DriverFactory
    internal val soubory: SouboryDb get() = tovarna.soubory
    internal abstract val upravy: UpravySouboruDb
    internal abstract fun otevriJenProCteni(n: NazevSouboru): CteciSpojeni
    internal abstract val jeIos: Boolean

    override fun toString(): String = "UlozisteDb"
}

internal class UlozisteDbImpl(
    override val klic: String,
    override val tovarna: DriverFactory,
    override val upravy: UpravySouboruDb,
    private val cteni: (NazevSouboru) -> CteciSpojeni,
    override val jeIos: Boolean,
) : UlozisteDb() {
    override fun otevriJenProCteni(n: NazevSouboru): CteciSpojeni = cteni(n)
}
