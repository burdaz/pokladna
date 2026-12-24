package cz.ok3nko.pokladna.core.db

/** Cíl proudového zápisu souboru ([UpravySouboruDb.zapisProudove]). */
internal fun interface ProudovyZapis {
    fun zapis(bajty: ByteArray, od: Int, delka: Int)
}

/** Stav adresáře DB (krok 1b). Symbolický odkaz = [Necitelny] (bz N-c). */
internal sealed interface StavAdresare {
    data object Citelny : StavAdresare
    data object Neexistuje : StavAdresare
    data class Necitelny(val kod: Int, val domena: String, val pristup: Boolean) : StavAdresare
}

/**
 * Zápis souborů v adresáři DB (docs/22 kap. 6.2) – jediné úzké, typované rozhraní; [SouboryDb]
 * zůstává jen pro čtení. **Nic se nemaže** kromě [NazevSouboru.Smazatelny] a **nic se nepřepisuje**:
 * [presun] cíl nikdy nepřepíše (Android/JVM `Files.move` bez `REPLACE_EXISTING` i `ATOMIC_MOVE`,
 * iOS `moveItemAtPath`); jediná výjimka je [nahradPriznak] (přechod `ZJISTENO → ODKLADANI`).
 * Chyby = [ChybaSouboruException]. Implementace jsou jediné soubory produkčního `core`, kde smí být
 * mazání a přepis (statická kontrola Z12 v `tools/ci/kontrola-sql.pl`).
 */
internal interface UpravySouboruDb {
    fun stavAdresare(): StavAdresare

    /** Založí adresář DB (iOS s ochranou `CompleteUntilFirstUserAuthentication`, bz S6). */
    fun zalozAdresar()

    /** Názvy souborů v adresáři (jen názvy, pro [SouborDb.odlozeneZVypisu]). */
    fun vypis(): List<String>

    /** lstat: `false` jen při ENOENT; symbolický odkaz → výjimka (bz N-c). */
    fun existuje(n: NazevSouboru): Boolean

    /**
     * Obsah příznaku nebo záznamu neshody schématu, nejvýš [MAX_CTENI] B (delší = neplatný); `null` = soubor
     * neexistuje; existující neregulární soubor (FIFO, adresář, zařízení) = [ChybaSouboruException.neniSoubor],
     * čtení se nikdy nezablokuje, odkaz = výjimka. Obsah je nedůvěryhodný (parsuje ho volající).
     */
    fun ctiSmazatelny(n: NazevSouboru.Smazatelny.Cteny): ByteArray?

    /**
     * Založí [n] s `CREATE_NEW` (existuje-li → výjimka), zapíše [obsah] a provede fsync.
     * iOS výslovně s třídou ochrany `CompleteUntilFirstUserAuthentication` (bz S6).
     */
    fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray)

    /** Atomicky přejmenuje `.tmp` na příznak **s přepsáním** – jen pro přechod `ZJISTENO → ODKLADANI` (kap. 6.3). */
    fun nahradPriznak(tmp: NazevSouboru.Smazatelny.PriznakTmp, cil: NazevSouboru.Smazatelny.Priznak)

    /**
     * Založí [n] s `CREATE_NEW` (existuje-li → výjimka) a předá [blok] proudový zápis; po návratu fsync. Pro
     * rozbalení DB ze zálohy při obnově (docs/43 kap. 2.3) bez celého obsahu v paměti. Při výjimce soubor zůstane
     * (maže ho volající přes [smaz]). iOS s třídou ochrany `CompleteUntilFirstUserAuthentication`.
     */
    fun <T> zapisProudove(n: NazevSouboru.Smazatelny.ObnovaTmp, blok: (ProudovyZapis) -> T): T

    /** Smaže jen typově smazatelný soubor; neexistující = nic. */
    fun smaz(n: NazevSouboru.Smazatelny)

    /** Přesun **bez přepsání**: `false` = zdroj neexistuje; cíl existuje → výjimka. */
    fun presun(z: NazevSouboru, na: NazevSouboru): Boolean

    fun fsyncSouboru(n: NazevSouboru)

    fun fsyncAdresare()

    /** Volné místo pro aplikaci v bajtech (bz N-g). */
    fun volneMisto(): Long

    /**
     * Snímek `.tmp` po `VACUUM INTO` (soubor zakládá SQLite; iOS systémová SQLite odmítá i prázdný
     * existující cíl): iOS nastaví třídu ochrany `CompleteUntilFirstUserAuthentication` (bz S6),
     * jinde nic.
     */
    fun ochranSnimek(n: NazevSouboru.Smazatelny.CilVacuum)

    /** Absolutní cesta jen pro `VACUUM INTO ?` (nikdy do logu ani výsledku). */
    fun cestaProSqlite(n: NazevSouboru.Smazatelny.CilVacuum): String

    /**
     * Velikost souboru bez následování odkazu (lstat; docs/24 kap. 5.3): `null` = neexistuje,
     * [NENI_REGULARNI] = symbolický odkaz, adresář nebo jiný typ. Chyba čtení = [ChybaSouboruException].
     */
    fun velikostRegularniho(n: NazevSouboru): Long?

    companion object {
        const val MAX_CTENI = 257
        const val NENI_REGULARNI = -1L
    }
}

/**
 * Spojení jen pro čtení **bez správy schématu a bez zápisu** (docs/22 kap. 2.1): Android
 * `OPEN_READONLY | NO_LOCALIZED_COLLATORS` s prázdným `DatabaseErrorHandler`, iOS `sqlite3_open_v2`
 * s `SQLITE_OPEN_READONLY`, JVM xerial `open_mode` = READONLY. Chyby nesou kód SQLite ([sqliteKod]).
 */
internal interface CteciSpojeni : AutoCloseable {
    /** Řádky dotazu jako řetězce (NULL = `null`). */
    fun dotaz(sql: String): List<List<String?>>

    /**
     * Dotaz se dvěma celočíselnými parametry `?` (rozsah id `od`–`doo` nebo časová mez, docs/43 kap. 5): hodnoty se
     * nikdy neskládají do SQL. Jen zpevněná spojení ([UlozisteDb.otevriNeduveryhodnou]); jinde není podporováno.
     */
    fun dotaz(sql: String, od: Long, doo: Long): List<List<String?>> =
        throw UnsupportedOperationException("Parametrizovaný dotaz není podporován")
}

/** Ze `db_info` jen to, co potřebuje ověření snímku (docs/22 kap. 7). `toString` bez instalace. */
internal class DbInfoCteni(val prostredi: String, val rezim: String, val instalace: String) {
    override fun toString(): String = "DbInfoCteni($prostredi, $rezim)"
}

/** Čtení DB přes [CteciSpojeni] (kontrola po příznaku, ověření existujícího snímku). */
internal class CteciDb(private val s: CteciSpojeni) : AutoCloseable {
    fun userVersion(): Long = s.dotaz("PRAGMA user_version").single().single()!!.toLong()

    fun dbInfo(): DbInfoCteni? {
        val tabulka = s.dotaz("SELECT count(*) FROM sqlite_master WHERE type = 'table' AND name = 'db_info'")
        if (tabulka.single().single() == "0") return null
        return s.dotaz("SELECT prostredi, rezim, instalace FROM db_info WHERE id = 1").singleOrNull()
            ?.let { DbInfoCteni(it[0]!!, it[1]!!, it[2]!!) }
    }

    fun otiskObsahu(): String = otiskObsahu { sql -> s.dotaz(sql).single().joinToString("/") { it ?: "-" } }

    /**
     * `PRAGMA integrity_check` = jediný řádek `ok` ([Q1 A]; úplnější než `quick_check`). **Bez transakce**:
     * výjimka z pravidla docs/16 kap. 3.5 krok 4 – rozhodnutí autora 13. 12. 2026 (oponent V1). Důvod:
     * na spojení jen pro čtení by Android < 35 transakci začal `BEGIN EXCLUSIVE` → READONLY; spojení je
     * vždy čerstvé (zastaralá cache schématu nevzniká) a `integrity_check` ověřuje schema cookie.
     */
    fun integrityCheck(): Boolean = s.dotaz("PRAGMA integrity_check(10)").map { it.firstOrNull() } == listOf("ok")

    override fun close() = s.close()
}

/**
 * Otisk obsahu pro ověření snímku (docs/22 kap. 7, [D]): `max(rowid)` a `count(*)` tabulek
 * `trzba`, `pokus_odeslani`, `udalost`, `cislo_dokladu`. [dotaz] vrátí jeden řádek jako řetězec.
 */
internal fun otiskObsahu(dotaz: (String) -> String): String =
    listOf("trzba", "pokus_odeslani", "udalost", "cislo_dokladu")
        .joinToString(";") { t -> "$t=" + dotaz("SELECT max(rowid), count(*) FROM $t") }

/** Zpevněné čtení vyčerpalo časový rozpočet (docs/24 kap. 5.3) → `CASOVY_LIMIT`. */
internal class CasovyLimitCteniException : Exception("Časový limit čtení odložené DB")

/** Pragmy zpevněného spojení (docs/24 kap. 5.3, bz N-b): před prvním dotazem, který čte schéma. */
internal val PRAGMY_NEDUVERYHODNE = listOf(
    "PRAGMA trusted_schema=OFF",
    "PRAGMA cell_size_check=ON",
    "PRAGMA mmap_size=0",
)

/**
 * Limity zpevněného spojení (bz 2: DoS pamětí podvrženou hodnotou nebo SQL): `SQLITE_LIMIT_LENGTH` 1 MiB,
 * `SQLITE_LIMIT_SQL_LENGTH` 64 KiB (iOS `sqlite3_limit`, JVM xerial `limit_*`; Android framework je nevystavuje).
 */
internal const val MAX_DELKA_HODNOTY: Int = 1 shl 20
internal const val MAX_DELKA_SQL: Int = 64 * 1024

/** Zpětné čtení `trusted_schema` (musí být `0`, jinak chyba čtení). */
internal const val PRAGMA_TRUSTED_SCHEMA = "PRAGMA trusted_schema"

/**
 * URI `file:…?immutable=1` (iOS, JVM; docs/24 kap. 5.3): cesta procentově kódovaná (mezera v
 * `Application Support`, `?`, `#`, `%`); necháno jen `A–Z a–z 0–9 / . _ ~ -`.
 */
internal fun uriImmutable(cesta: String): String = buildString {
    append("file:")
    for (b in cesta.encodeToByteArray()) {
        val c = b.toInt() and 0xFF
        val ch = c.toChar()
        if (ch in 'A'..'Z' || ch in 'a'..'z' || ch in '0'..'9' || ch in "/._~-") {
            append(ch)
        } else {
            append('%')
            append(HEX[c shr 4])
            append(HEX[c and 0xF])
        }
    }
    append("?immutable=1")
}

private const val HEX = "0123456789ABCDEF"
