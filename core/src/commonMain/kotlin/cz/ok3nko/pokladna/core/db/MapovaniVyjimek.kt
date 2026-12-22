@file:Suppress("TooManyFunctions") // malé čisté funkce nad jedním řetězcem příčin

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.coroutines.cancellation.CancellationException

/**
 * Kód SQLite z platformní výjimky (docs/22 kap. 4.2); `null` = výjimka kód nenese (např. holá Android
 * `SQLiteException` bez `(code N)` – v řetězci příčin se přeskočí). Může být rozšířený (267, 8458 …).
 */
internal expect fun sqliteKodPlatformy(t: Throwable): Int?

internal fun sqliteKod(t: Throwable): Int? = (t as? SqliteKodException)?.kod ?: sqliteKodPlatformy(t)

private val KOD_VE_ZPRAVE = Regex("""\(code (\d{1,5})\b""")

/** Záloha: kód ze zprávy ve tvaru Android/SQLiter `(code N …)`. */
internal fun kodZeZpravy(zprava: String?): Int? =
    zprava?.let { KOD_VE_ZPRAVE.find(it)?.groupValues?.get(1)?.toIntOrNull() }

/** Primární kódy SQLite použité v mapování. */
internal object KodSqlite {
    const val ERROR = 1
    const val PERM = 3
    const val BUSY = 5
    const val READONLY = 8
    const val IOERR = 10
    const val CORRUPT = 11
    const val FULL = 13
    const val CANTOPEN = 14
    const val CONSTRAINT = 19
    const val MISUSE = 21
    const val AUTH = 23
    const val RANGE = 25
    const val NOTADB = 26

    /** I/O ve smyslu Q9 (iOS: bez ochrany dat → `NedostupnaDoOdemceni`). */
    val IO = setOf(IOERR, CANTOPEN, PERM, AUTH, READONLY)

    /** Příčiny `MigraceException`, které zůstanou `ChybaIo` (I/O, plný disk, přechodné BUSY); jinak `MigraceSelhala`. */
    val MIGRACE_IO = IO + setOf(FULL, BUSY)

    /** Rozšířené READONLY, které spojení jen pro čtení nepřekoná (op N5): CANTINIT, DIRECTORY, DBMOVED. */
    val TRVALE_CTENI = setOf(1288, 1544, 1032)

    /** Chyba programu ([Q10 A] → `NeocekavanaChyba`). */
    val PROGRAM = setOf(CONSTRAINT, MISUSE, RANGE)
}

/** Výsledek mapování výjimky při otevření (docs/22 kap. 4.1). */
internal sealed interface Mapovani {
    data class ChybaIo(val kod: Int) : Mapovani
    data object NedostupnaDoOdemceni : Mapovani
    data class Odlozit(val duvod: DuvodPoskozeni) : Mapovani

    /** `ZalozeniZakazanoException` → `Chybi(odlozene, prazdnySouborExistoval = true)`. */
    data object ChybiPrazdny : Mapovani
    data class NovejsiSchema(val verze: Long) : Mapovani
    data class MigraceSelhala(val z: Long, val na: Long) : Mapovani
    data class NesouladProstredi(val vDb: EetEnvironment) : Mapovani
    data class NesouladRezimu(val vDb: RezimDb) : Mapovani
    data class NevhodnaPlatforma(val neshody: List<NeshodaPragmy>) : Mapovani

    /** Otisk schématu nesedí, `quick_check` prošel (neprošel → [Odlozit] `KONTROLA`); PG/PRODUKCI rozhodne volající. */
    data class SchemaNeodpovida(val neshoda: Neshoda, val verze: Long) : Mapovani
    data class NeocekavanaChyba(val typ: String) : Mapovani
}

/**
 * Fail-closed mapování (docs/22 kap. 4.1). Průchod řetězcem příčin (hloubka 16):
 * 1. první typovaná výjimka shora; 2. jinak první výjimka s konkrétním kódem SQLite ≠ 1
 * (holá výjimka bez kódu se přeskočí); 3. kód 1 jen jako poslední záloha; 4. jinak `NeocekavanaChyba`.
 * `Odlozit` jen pro `PoskozenaDbException` a CORRUPT/NOTADB – I/O, zamčení, plný disk ani neznámé chyby nikdy.
 *
 * @param jeIos iOS a [chranenaDataDostupna] ≠ `true` → I/O je `NedostupnaDoOdemceni` ([Q9 A])
 * @throws CancellationException vždy propaguje
 */
internal fun mapuj(t: Throwable, jeIos: Boolean, chranenaDataDostupna: () -> Boolean?): Mapovani {
    if (t is CancellationException) throw t
    retezec(t).forEach { x -> typovana(x, jeIos, chranenaDataDostupna)?.let { return it } }
    var error: Throwable? = null
    for (x in retezec(t)) {
        val k = sqliteKod(x) ?: continue
        if (k == 0) continue
        if (k and 0xFF == KodSqlite.ERROR) {
            if (error == null) error = x
            continue
        }
        return podleKodu(k, x, jeIos, chranenaDataDostupna)
    }
    error?.let { return podleKodu(KodSqlite.ERROR, it, jeIos, chranenaDataDostupna) }
    return Mapovani.NeocekavanaChyba(typ(t))
}

private fun retezec(t: Throwable): Sequence<Throwable> = generateSequence(t) { it.cause }.take(16)

private fun typ(t: Throwable): String = t::class.simpleName ?: "Throwable"

private fun typovana(x: Throwable, jeIos: Boolean, chranena: () -> Boolean?): Mapovani? = when (x) {
    is PoskozenaDbException -> Mapovani.Odlozit(x.duvod)

    is NovejsiSchemaException -> Mapovani.NovejsiSchema(x.verzeVDb)

    is NesouladProstrediException -> Mapovani.NesouladProstredi(x.vDb)

    is NesouladRezimuException -> Mapovani.NesouladRezimu(x.vDb)

    is NeshodaPragmatException -> Mapovani.NevhodnaPlatforma(x.neshody)

    is NeshodaPragmatZapisException -> Mapovani.NevhodnaPlatforma(x.neshody)

    is ZalozeniZakazanoException -> Mapovani.ChybiPrazdny

    is SchemaNeodpovidaException ->
        if (x.integritaOk) Mapovani.SchemaNeodpovida(x.neshoda, x.verze) else Mapovani.Odlozit(DuvodPoskozeni.KONTROLA)

    is ChybaSouboruException -> io(if (x.pristup) KodSqlite.PERM else KodSqlite.IOERR, jeIos, chranena)

    is ChybaMistaException -> Mapovani.ChybaIo(KodSqlite.FULL)

    is MigraceException -> {
        // rozhoduje příčina (docs/22 kap. 4.1, tester 1): I/O, FULL a BUSY (přechodné) → ChybaIo,
        // CORRUPT → odložit; chyba SQL (ERROR), LOCKED a ostatní → MigraceSelhala
        when (val m = x.cause?.let { mapuj(it, jeIos, chranena) }) {
            is Mapovani.ChybaIo -> if (m.kod in KodSqlite.MIGRACE_IO) m else Mapovani.MigraceSelhala(x.z, x.na)
            Mapovani.NedostupnaDoOdemceni, is Mapovani.Odlozit -> m
            else -> Mapovani.MigraceSelhala(x.z, x.na)
        }
    }

    else -> null
}

private fun podleKodu(kod: Int, x: Throwable, jeIos: Boolean, chranena: () -> Boolean?): Mapovani =
    when (val p = kod and 0xFF) {
        KodSqlite.CORRUPT, KodSqlite.NOTADB -> Mapovani.Odlozit(DuvodPoskozeni.SQLITE_CORRUPT)
        in KodSqlite.IO -> io(p, jeIos, chranena)
        in KodSqlite.PROGRAM -> Mapovani.NeocekavanaChyba(typ(x))
        else -> Mapovani.ChybaIo(p) // FULL, BUSY, LOCKED, NOMEM, INTERRUPT, PROTOCOL, ERROR, jiný kód
    }

/** [Q9 A]: na iOS je I/O `ChybaIo` jen tehdy, když `shared` výslovně hlásí dostupná chráněná data. */
private fun io(kod: Int, jeIos: Boolean, chranena: () -> Boolean?): Mapovani =
    if (jeIos && chranena() != true) Mapovani.NedostupnaDoOdemceni else Mapovani.ChybaIo(kod)

/** CORRUPT / NOTADB kdekoli v řetězci příčin (poškození za běhu, kontrola jen pro čtení). */
internal fun jeKorupce(t: Throwable): Boolean = retezec(t).any {
    it is PoskozenaDbException ||
        sqliteKod(it)?.let { k -> (k and 0xFF) in setOf(KodSqlite.CORRUPT, KodSqlite.NOTADB) } == true
}

/** Zápis se nevešel do úložiště (primární kód `SQLITE_FULL` kdekoli v řetězci příčin). */
internal fun jePlneUloziste(t: Throwable): Boolean =
    retezec(t).any { sqliteKod(it)?.let { k -> k and 0xFF == KodSqlite.FULL } == true }

/**
 * Trvalá chyba čtení jen pro čtení (docs/22 kap. 2.1, op S2 2. kola, zúženo op N5) = „nelze potvrdit“,
 * ne přechodné I/O. Jen ověřené případy, které spojení jen pro čtení nepřekoná:
 * - rozšířené `READONLY_CANTINIT` (1288), `READONLY_DIRECTORY` (1544), `READONLY_DBMOVED` (1032);
 * - `CANTOPEN` u existujícího souboru (volající existenci ověřil) jen se známým `errno`, které není
 *   vyčerpání prostředků ani oprávnění (`EMFILE`, `ENFILE`, `EPERM`, `EACCES` …) – `errno` zná jen iOS
 *   (`sqlite3_system_errno`). Ověřený případ: iOS, DB v režimu WAL bez souboru `-wal` → spojení jen pro
 *   čtení `-wal` nezaloží, `CANTOPEN` s `errno` `ENOENT` (iOS simulátor; JVM a Android API 31 i 35 `-wal` i `-shm` založí).
 * Prosté `READONLY`, `READONLY_RECOVERY`, `READONLY_CANTLOCK` a `CANTOPEN` bez `errno` jsou přechodné
 * (mapování kap. 4, příznak zůstane). WAL bez `-shm` trvalou chybou není: spojení jen pro čtení `-shm`
 * založí (ověřeno JVM, iOS simulátor, Android API 31 a 35). Na iOS bez dostupných chráněných dat ([Q9 A])
 * nikdy trvalá – rozhodne mapování (`NedostupnaDoOdemceni`).
 */
internal fun jeTrvalaChybaCteni(t: Throwable, jeIos: Boolean, chranenaDataDostupna: () -> Boolean?): Boolean {
    if (jeIos && chranenaDataDostupna() != true) return false
    return retezec(t).any { x ->
        val k = sqliteKod(x) ?: return@any false
        val errno = (x as? SqliteKodException)?.errno
        k in KodSqlite.TRVALE_CTENI ||
            (k and 0xFF == KodSqlite.CANTOPEN && errno != null && errno !in PRECHODNE_ERRNO)
    }
}

/** `errno` (Darwin), u kterých `CANTOPEN` není trvalé: EPERM, EINTR, EIO, ENOMEM, EACCES, ENFILE, EMFILE, EAGAIN. */
private val PRECHODNE_ERRNO = setOf(1, 4, 5, 12, 13, 23, 24, 35)
