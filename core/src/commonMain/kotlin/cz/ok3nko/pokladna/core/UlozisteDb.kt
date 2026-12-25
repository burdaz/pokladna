package cz.ok3nko.pokladna.core

import cz.ok3nko.pokladna.core.db.CteciSpojeni
import cz.ok3nko.pokladna.core.db.DriverFactory
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.SouboryDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb
import cz.ok3nko.pokladna.core.zaloha.BaleniZalohy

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

    /**
     * Zpevněné spojení pro **nedůvěryhodný** odložený soubor (docs/24 kap. 5.3): jen pro čtení, bez
     * následování odkazu (iOS, JVM), `trusted_schema=OFF` (ověřeno zpětným čtením), `cell_size_check=ON`,
     * `mmap_size=0`, iOS navíc `DEFENSIVE`; [immutable] = URI `immutable=1` (iOS, JVM; jen bez rámců WAL
     * a bez žurnálu – rozhodne volající). Dotazy po [rozpocetMs] od otevření skončí
     * [cz.ok3nko.pokladna.core.db.CasovyLimitCteniException]. Volá jen `CteniZarizeni` (odložené DB) a
     * `zaloha/CteniZdroje` (kopie DB ze zálohy [NazevSouboru.Smazatelny.ObnovaTmp]; kontrola SQL Z14d).
     */
    internal abstract fun otevriNeduveryhodnou(n: NazevSouboru, immutable: Boolean, rozpocetMs: Long): CteciSpojeni

    /**
     * Totéž **pro zápis** (`SQLITE_OPEN_READWRITE`, bez zakládání souboru), jen pro `integrity_check` privátní
     * dočasné kopie obnovy: SQLite u databáze jen pro čtení omezení CHECK nenačte, takže je `integrity_check` na
     * takovém spojení nehlásí. Volající nic nezapisuje a po kontrole ověří SHA-256 souboru. Android otevírá s
     * `journal_mode=TRUNCATE` (`OpenParams`), aby výchozí WAL nepřepsal hlavičku souboru bez WAL; JVM a iOS žurnál
     * nemění. Prázdný `DatabaseErrorHandler` (Android) nic nemaže. Typ parametru zužuje použití na dočasnou kopii
     * obnovy. Volá jen `zaloha/CteniZdroje`.
     */
    internal open fun otevriNeduveryhodnouZapis(n: NazevSouboru.Smazatelny.ObnovaTmp, rozpocetMs: Long): CteciSpojeni =
        throw UnsupportedOperationException()

    internal abstract val jeIos: Boolean

    /** Balení zálohy (docs/41 kap. 6.4): JVM a Android `java.util.zip`, iOS ZIP kontejner nad zlib (docs/53). */
    internal abstract val baleni: BaleniZalohy

    /**
     * Adresář DB nejde vyloučit ze zálohy telefonu (docs/54 kap. 7.3, R-Z2): iOS vyloučení znovu nastaví a přečte
     * zpět, `true` = ani potom neplatí. Android a JVM `false` (Android zálohu vypíná v manifestu). Nehází.
     */
    internal open fun dbVZalozeTelefonu(): Boolean = false

    override fun toString(): String = "UlozisteDb"
}

internal class UlozisteDbImpl(
    override val klic: String,
    override val tovarna: DriverFactory,
    override val upravy: UpravySouboruDb,
    private val cteni: (NazevSouboru) -> CteciSpojeni,
    override val jeIos: Boolean,
    override val baleni: BaleniZalohy = BaleniZalohy.Nepodporovano,
    private val neduveryhodneZapis: ((NazevSouboru.Smazatelny.ObnovaTmp, Long) -> CteciSpojeni)? = null,
    private val vZalozeTelefonu: () -> Boolean = { false },
    private val neduveryhodne: (NazevSouboru, Boolean, Long) -> CteciSpojeni,
) : UlozisteDb() {
    override fun dbVZalozeTelefonu(): Boolean = vZalozeTelefonu()


    override fun otevriNeduveryhodnouZapis(n: NazevSouboru.Smazatelny.ObnovaTmp, rozpocetMs: Long): CteciSpojeni =
        (neduveryhodneZapis ?: throw UnsupportedOperationException())(n, rozpocetMs)

    override fun otevriJenProCteni(n: NazevSouboru): CteciSpojeni = cteni(n)

    override fun otevriNeduveryhodnou(n: NazevSouboru, immutable: Boolean, rozpocetMs: Long): CteciSpojeni =
        neduveryhodne(n, immutable, rozpocetMs)
}
