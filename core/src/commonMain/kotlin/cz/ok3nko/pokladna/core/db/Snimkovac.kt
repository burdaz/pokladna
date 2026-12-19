package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.QueryResult
import app.cash.sqldelight.db.SqlDriver
import cz.ok3nko.pokladna.core.UlozisteDb

/**
 * Snímek před migrací (docs/22 kap. 7): existující snímek `v<z>[-n]` se použije jen tehdy, když
 * odpovídá zdroji (`user_version`, `instalace`, otisk obsahu; bz S3) – jinak (nebo při trvalé chybě
 * čtení) vznikne nový s dalším `n`. Nový: kontrola `synchronous = FULL` a volného místa (bz N-g),
 * `VACUUM INTO` do `.tmp` (iOS pak třída ochrany), fsync `.tmp`, přejmenování bez přepsání,
 * fsync adresáře (op V3) – existence snímku = úplný a trvalý. Snímky se v 2b nikdy nemažou.
 */
internal class Snimkovac(
    private val u: UlozisteDb,
    private val s: SouborDb,
    /** Trvalá chyba čtení jen pro čtení ([jeTrvalaChybaCteni] s platformou a Q9). */
    private val trvalaChybaCteni: (Throwable) -> Boolean,
) {
    fun snimek(d: SqlDriver, z: Long): NazevSouboru.Snimek {
        val instalace = d.jedenString("SELECT instalace FROM db_info WHERE id = 1")
        val otisk = otiskObsahu { sql -> d.radek(sql) }
        var n = 1
        while (n <= SouborDb.MAX_N) {
            val kandidat = s.snimek(z, n)
            if (!u.upravy.existuje(kandidat)) break
            if (vyhovuje(kandidat, z, instalace, otisk)) return kandidat
            n++
        }
        if (n > SouborDb.MAX_N) {
            throw ChybaSouboruException(ChybaSouboruException.EEXIST, ChybaSouboruException.POSIX, false)
        }
        val sync = d.jedenString("PRAGMA synchronous")
        if (sync != "2") throw NeshodaPragmatException(listOf(NeshodaPragmy("synchronous", "2", sync)))
        val velikost = (u.soubory.velikost(s.nazev) ?: 0L) + (u.soubory.velikost("${s.nazev}-wal") ?: 0L)
        if (u.upravy.volneMisto() < 2 * velikost + REZERVA) throw ChybaMistaException()
        val tmp = s.snimekTmp(z, n)
        val cil = s.snimek(z, n)
        u.upravy.smaz(tmp) // zbytek po pádu, není evidence
        d.execute(null, "VACUUM INTO ?", 1) { bindString(0, u.upravy.cestaProSqlite(tmp)) }
        u.upravy.ochranSnimek(tmp)
        u.upravy.fsyncSouboru(tmp)
        if (!u.upravy.presun(tmp, cil)) {
            throw ChybaSouboruException(ChybaSouboruException.ENOENT, ChybaSouboruException.POSIX, false)
        }
        u.upravy.fsyncAdresare()
        return cil
    }

    private fun vyhovuje(kandidat: NazevSouboru.Snimek, z: Long, instalace: String?, otisk: String): Boolean = try {
        CteciDb(u.otevriJenProCteni(kandidat)).use { c ->
            c.userVersion() == z && c.dbInfo()?.instalace == instalace && c.otiskObsahu() == otisk
        }
    } catch (@Suppress("TooGenericExceptionCaught") t: Exception) {
        // neznámá chyba se předá dál
        if (trvalaChybaCteni(t) || jeKorupce(t)) false else throw t
    }

    private companion object {
        const val REZERVA = 10L * 1024 * 1024
    }
}

/**
 * Snímek běžící DB pro zálohu (docs/41 kap. 3.1 krok 3): `VACUUM INTO` do [cil] **mimo transakci** (VACUUM
 * v transakci SQLite odmítne) – volá jen [SnimekZalohy] na `zapis.dispatcher` uvnitř operace brány.
 * `VACUUM INTO` zůstává jen v tomto souboru (kontrola Z21). Cíl nesmí existovat.
 */
internal fun vacuumDoZalohy(d: SqlDriver, u: UlozisteDb, cil: NazevSouboru.Smazatelny.SnimekZalohy) {
    check(d.currentTransaction() == null) { "Snímek zálohy nesmí vzniknout v transakci" }
    d.execute(null, "VACUUM INTO ?", 1) { bindString(0, u.upravy.cestaProSqlite(cil)) }
    u.upravy.ochranSnimek(cil)
}

/** `quick_check` (krok 4, docs/22 kap. 3.4): jediný řádek `ok`. */
internal object KontrolaIntegrity {
    /**
     * Kontrola **na pozadí** (`PokladnaCore.spustKontroluNaPozadi`) na čtecím spojení, **mimo transakci**:
     * výjimka z pravidla docs/16 kap. 3.5 krok 4 – rozhodnutí autora 13. 12. 2026 (oponent V1). Důvod:
     * transakce by na Androidu držela zápisový zámek primárního spojení po celou kontrolu a blokovala
     * prodej; `quick_check` ověřuje schema cookie a při změně schématu se připraví znovu.
     */
    fun quickCheckOk(d: SqlDriver): Boolean = d.executeQuery(
        null,
        "PRAGMA quick_check(10)",
        { c ->
            val v = mutableListOf<String?>()
            while (c.next().value) v += c.getString(0)
            QueryResult.Value(v)
        },
        0,
    ).value == listOf("ok")

    /** Synchronní kontrola (po migraci, R5, `VZDY_SYNCHRONNE`) přes [PragmySchematu] v transakci; ≠ `ok` → [PoskozenaDbException]. */
    fun quickCheck(d: SqlDriver) {
        if (!PragmySchematu.quickCheckOk(d)) throw PoskozenaDbException(DuvodPoskozeni.KONTROLA)
    }
}

internal fun SqlDriver.jedenString(sql: String): String? =
    executeQuery(null, sql, { c -> QueryResult.Value(if (c.next().value) c.getString(0) else null) }, 0).value

/** První řádek se dvěma sloupci jako `a/b` (NULL = `-`), stejný tvar jako [CteciDb.otiskObsahu]. */
internal fun SqlDriver.radek(sql: String): String = executeQuery(
    null,
    sql,
    { c -> QueryResult.Value(if (c.next().value) "${c.getString(0) ?: "-"}/${c.getString(1) ?: "-"}" else "") },
    0,
).value
