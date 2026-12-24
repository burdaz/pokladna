@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.pokladna.core.db

import cnames.structs.sqlite3
import cnames.structs.sqlite3_stmt
import co.touchlab.sqliter.sqlite3.SQLITE_NULL
import co.touchlab.sqliter.sqlite3.SQLITE_OK
import co.touchlab.sqliter.sqlite3.SQLITE_OPEN_READONLY
import co.touchlab.sqliter.sqlite3.SQLITE_ROW
import co.touchlab.sqliter.sqlite3.sqlite3_bind_int64
import co.touchlab.sqliter.sqlite3.sqlite3_close_v2
import co.touchlab.sqliter.sqlite3.sqlite3_column_count
import co.touchlab.sqliter.sqlite3.sqlite3_column_text
import co.touchlab.sqliter.sqlite3.sqlite3_column_type
import co.touchlab.sqliter.sqlite3.sqlite3_extended_errcode
import co.touchlab.sqliter.sqlite3.sqlite3_finalize
import co.touchlab.sqliter.sqlite3.sqlite3_open_v2
import co.touchlab.sqliter.sqlite3.sqlite3_prepare_v2
import co.touchlab.sqliter.sqlite3.sqlite3_step
import co.touchlab.sqliter.sqlite3.sqlite3_system_errno
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.cstr
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import platform.Foundation.NSData
import platform.Foundation.NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSDataWritingWithoutOverwriting
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSFileSize
import platform.Foundation.NSFileSystemFreeSize
import platform.Foundation.NSFileType
import platform.Foundation.NSFileTypeDirectory
import platform.Foundation.NSFileTypeRegular
import platform.Foundation.NSNumber
import platform.Foundation.create
import platform.Foundation.writeToFile
import platform.posix.EINTR
import platform.posix.F_FULLFSYNC
import platform.posix.O_CREAT
import platform.posix.O_EXCL
import platform.posix.O_NOFOLLOW
import platform.posix.O_WRONLY
import platform.posix.close
import platform.posix.errno
import platform.posix.fcntl
import platform.posix.fsync
import platform.posix.open
import platform.posix.rename
import platform.posix.unlink
import platform.posix.write

/**
 * [UpravySouboruDb] nad Foundation a POSIX (docs/22 kap. 6.2). Jediný produkční soubor iOS, kde smí
 * být mazání ([smaz]) a přepis ([nahradPriznak], `rename(2)`) – kontrola SQL Z12. Nové soubory
 * (příznak, `.tmp`) i adresář výslovně s třídou ochrany `CompleteUntilFirstUserAuthentication`
 * (třída `Complete` by BG tasku vracela `EPERM`, bz S6).
 */
internal class UpravySouboruIos(private val adresar: String) : UpravySouboruDb {
    private val fm = NSFileManager.defaultManager

    private fun cesta(n: NazevSouboru) = "$adresar/${n.nazev}"

    override fun stavAdresare(): StavAdresare = try {
        val a = atributy(adresar)
        when {
            a == null -> StavAdresare.Neexistuje

            a[NSFileType] != NSFileTypeDirectory -> StavAdresare.Necitelny(ENOTDIR, ChybaSouboruException.POSIX, false)

            else -> {
                vypis()
                StavAdresare.Citelny
            }
        }
    } catch (e: ChybaSouboruException) {
        StavAdresare.Necitelny(e.kod, e.domena, e.pristup)
    }

    override fun zalozAdresar() = sChybou { e ->
        fm.createDirectoryAtPath(
            adresar,
            withIntermediateDirectories = true,
            attributes = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication),
            error = e,
        )
    }

    override fun vypis(): List<String> = memScoped {
        val e = alloc<ObjCObjectVar<NSError?>>()
        val v = fm.contentsOfDirectoryAtPath(adresar, e.ptr) ?: throw e.value.naChybuSouboru()
        v.map { it as String }
    }

    override fun existuje(n: NazevSouboru): Boolean = atributy(cesta(n)) != null

    /** `open(O_NOFOLLOW)` + `fstat` jen regulární soubor (bz 4: bez TOCTOU po lstat). */
    override fun ctiSmazatelny(n: NazevSouboru.Smazatelny.Cteny): ByteArray? =
        ctiRegularni(cesta(n), UpravySouboruDb.MAX_CTENI)

    /**
     * Kopie DB ze zálohy (docs/53 kap. 4.2): `open(O_CREAT | O_EXCL | O_WRONLY | O_NOFOLLOW, 0600)` (existující soubor
     * ani podstrčený odkaz se neotevře), hned třída ochrany `CompleteUntilFirstUserAuthentication` (přejmenování na DB
     * ji zachová), `write` celého bloku s opakováním po `EINTR`, na konci `F_FULLFSYNC` (záložně `fsync`); `close`
     * vždy. Při výjimce soubor zůstane (smaže ho volající).
     */
    override fun <T> zapisProudove(n: NazevSouboru.Smazatelny.ObnovaTmp, blok: (ProudovyZapis) -> T): T {
        val c = cesta(n)
        var fd: Int
        do {
            fd = open(c, O_CREAT or O_EXCL or O_WRONLY or O_NOFOLLOW, PRAVA_0600)
            val e = if (fd < 0) errno else 0
            if (fd < 0 && e != EINTR) throw posixChyba(e)
        } while (fd < 0)
        try {
            // společný helper iOS-A (docs/52 kap. 10.1): CUFUA hned po vytvoření, před prvním zápisem
            OchranaSouboruIos.nastavTridu(c)
            val v = blok { b, od, delka -> zapisCely(fd, b, od, delka) }
            if (fcntl(fd, F_FULLFSYNC) != 0 && fsync(fd) != 0) throw posixChyba(errno)
            return v
        } finally {
            close(fd)
        }
    }

    /**
     * `write` až do zapsání celého bloku (částečný zápis pokračuje, `EINTR` se opakuje); `write` bez postupu
     * (0 B u neprázdného bloku) = `EIO`, ne nekonečná smyčka.
     */
    private fun zapisCely(fd: Int, b: ByteArray, od: Int, delka: Int) {
        require(od >= 0 && delka >= 0 && od + delka <= b.size)
        if (delka == 0) return
        b.usePinned { pin ->
            var i = 0
            while (i < delka) {
                val r = write(fd, pin.addressOf(od + i), (delka - i).convert()).toInt()
                val e = if (r < 0) errno else 0
                when {
                    r > 0 -> i += r
                    r == 0 -> throw posixChyba(ChybaSouboruException.EIO)
                    e != EINTR -> throw posixChyba(e)
                }
            }
        }
    }

    private fun posixChyba(e: Int) = ChybaSouboruException(e, ChybaSouboruException.POSIX, e in PRISTUP)

    override fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray) {
        val data = if (obsah.isEmpty()) {
            NSData()
        } else {
            obsah.usePinned {
                NSData.create(bytes = it.addressOf(0), length = obsah.size.toULong())
            }
        }
        sChybou { e ->
            data.writeToFile(
                cesta(n),
                options =
                NSDataWritingWithoutOverwriting or NSDataWritingFileProtectionCompleteUntilFirstUserAuthentication,
                error = e,
            )
        }
        fsyncSouboru(n)
    }

    // rename(2): atomická náhrada cíle; jen přechod ZJISTENO → ODKLADANI (Odkladani.zapisAtomicky)
    override fun nahradPriznak(tmp: NazevSouboru.Smazatelny.PriznakTmp, cil: NazevSouboru.Smazatelny.Priznak) {
        if (rename(cesta(tmp), cesta(cil)) != 0) {
            throw ChybaSouboruException(errno, ChybaSouboruException.POSIX, errno in PRISTUP)
        }
    }

    /** Jen regulární soubor přes `unlink(2)` (bz 4): adresář se nikdy nemaže rekurzivně; neexistuje = nic. */
    override fun smaz(n: NazevSouboru.Smazatelny) {
        val a = atributy(cesta(n)) ?: return
        if (a[NSFileType] != NSFileTypeRegular) throw ChybaSouboruException.neniSoubor()
        if (unlink(cesta(n)) != 0) {
            val e = errno
            if (e != ChybaSouboruException.ENOENT) {
                throw ChybaSouboruException(e, ChybaSouboruException.POSIX, e in PRISTUP)
            }
        }
    }

    override fun presun(z: NazevSouboru, na: NazevSouboru): Boolean {
        if (atributy(cesta(z)) == null) return false
        if (atributy(cesta(na)) != null) {
            throw ChybaSouboruException(ChybaSouboruException.EEXIST, ChybaSouboruException.POSIX, false)
        }
        sChybou { e -> fm.moveItemAtPath(cesta(z), toPath = cesta(na), error = e) } // cíl nikdy nepřepíše
        return true
    }

    override fun fsyncSouboru(n: NazevSouboru) = fsyncCesty(cesta(n), adresar = false)

    override fun fsyncAdresare() = fsyncCesty(adresar, adresar = true)

    override fun volneMisto(): Long = memScoped {
        val e = alloc<ObjCObjectVar<NSError?>>()
        val a = fm.attributesOfFileSystemForPath(adresar, e.ptr) ?: throw e.value.naChybuSouboru()
        (a[NSFileSystemFreeSize] as NSNumber).longLongValue
    }

    override fun ochranSnimek(n: NazevSouboru.Smazatelny.CilVacuum) = sChybou { e ->
        fm.setAttributes(
            mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication),
            ofItemAtPath = cesta(n),
            error = e,
        )
    }

    override fun cestaProSqlite(n: NazevSouboru.Smazatelny.CilVacuum): String = cesta(n)

    // attributesOfItemAtPath koncový odkaz nenásleduje (lstat)
    override fun velikostRegularniho(n: NazevSouboru): Long? = memScoped {
        val e = alloc<ObjCObjectVar<NSError?>>()
        val a = fm.attributesOfItemAtPath(cesta(n), e.ptr)
        if (a == null) {
            val chyba = e.value
            if (chyba.neexistuje()) return null
            throw chyba.naChybuSouboru()
        }
        if (a[NSFileType] != NSFileTypeRegular) {
            UpravySouboruDb.NENI_REGULARNI
        } else {
            (a[NSFileSize] as NSNumber).longLongValue
        }
    }

    /**
     * `F_FULLFSYNC` (zápis až na médium); kde ho souborový systém neumí (adresář), záložně `fsync`.
     * `open(O_NOFOLLOW)` + `fstat`: jen regulární soubor, resp. adresář (bz 4).
     */
    private fun fsyncCesty(c: String, adresar: Boolean) {
        val fd = checkNotNull(otevriBezOdkazu(c, ocekavanyTyp = if (adresar) S_IFDIR_ else S_IFREG_))
        try {
            if (fcntl(fd, F_FULLFSYNC) != 0 && fsync(fd) != 0) {
                throw ChybaSouboruException(errno, ChybaSouboruException.POSIX, false)
            }
        } finally {
            close(fd)
        }
    }

    private inline fun sChybou(blok: (kotlinx.cinterop.CPointer<ObjCObjectVar<NSError?>>) -> Boolean) = memScoped {
        val e = alloc<ObjCObjectVar<NSError?>>()
        if (!blok(e.ptr)) throw e.value.naChybuSouboru()
    }

    private companion object {
        const val ENOTDIR = 20
        const val PRAVA_0600 = 0x180 // 0600: jen vlastník, čtení a zápis
        val PRISTUP = setOf(ChybaSouboruException.EPERM, ChybaSouboruException.EACCES)
    }
}

/**
 * Čtení jen pro čtení přímo přes C API SQLite (cinterop SQLiteru): `SQLITE_OPEN_READONLY`, bez
 * správy schématu a pragmat (SQLiter by při otevření nastavoval `journal_mode`). Chyby =
 * [SqliteKodException] s rozšířeným kódem.
 */
internal class CteciSpojeniIos(
    /** Otevřené spojení (i zpevněné, [CteciSpojeniIosNeduveryhodne]); [close] ho zavře. */
    private val db: CPointer<sqlite3>,
) : CteciSpojeni {
    constructor(cesta: String) : this(otevri(cesta))

    private companion object {
        fun otevri(cesta: String): CPointer<sqlite3> = memScoped {
            val pp = alloc<CPointerVar<sqlite3>>()
            val rc = sqlite3_open_v2(cesta, pp.ptr, SQLITE_OPEN_READONLY, null)
            val d = pp.value
            if (rc != SQLITE_OK || d == null) {
                val kod = if (d != null) sqlite3_extended_errcode(d) else rc
                val chyba = if (d != null) sqlite3_system_errno(d) else null
                sqlite3_close_v2(d)
                throw SqliteKodException(kod, errno = chyba) // errno pro jeTrvalaChybaCteni (op N5), 0 = bez chyby OS
            }
            d
        }
    }

    override fun dotaz(sql: String): List<List<String?>> = dotazS(sql, null)

    override fun dotaz(sql: String, od: Long, doo: Long): List<List<String?>> = dotazS(sql, od to doo)

    private fun dotazS(sql: String, parametry: Pair<Long, Long>?): List<List<String?>> = memScoped {
        val st = alloc<CPointerVar<sqlite3_stmt>>()
        if (sqlite3_prepare_v2(db, sql.cstr.ptr, -1, st.ptr, null) != SQLITE_OK) {
            throw chyba()
        }
        val s = st.value
        try {
            if (parametry != null) {
                sqlite3_bind_int64(s, 1, parametry.first)
                sqlite3_bind_int64(s, 2, parametry.second)
            }
            val radky = mutableListOf<List<String?>>()
            while (true) {
                val rc = sqlite3_step(s)
                if (rc != SQLITE_ROW) {
                    if (rc != co.touchlab.sqliter.sqlite3.SQLITE_DONE) {
                        throw chyba()
                    }
                    break
                }
                radky += (0 until sqlite3_column_count(s)).map { i ->
                    if (sqlite3_column_type(s, i) == SQLITE_NULL) {
                        null
                    } else {
                        sqlite3_column_text(s, i)?.reinterpret<ByteVar>()?.toKString()
                    }
                }
            }
            radky
        } finally {
            sqlite3_finalize(s)
        }
    }

    override fun close() {
        sqlite3_close_v2(db)
    }

    /** Kód a `errno` poslední chyby spojení (0 = bez chyby OS; RO spojení bez `-wal` → ENOENT). */
    private fun chyba() = SqliteKodException(sqlite3_extended_errcode(db), errno = sqlite3_system_errno(db))
}
