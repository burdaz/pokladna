@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.mazani

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CFunction
import kotlinx.cinterop.COpaquePointer
import kotlinx.cinterop.COpaquePointerVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.cstr
import kotlinx.cinterop.invoke
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import platform.posix.RTLD_NOW
import platform.posix.dlopen
import platform.posix.dlsym

/**
 * Surové SQL nad **zavřenou** testovací DB systémovou knihovnou SQLite: `shared` driver `core` nevidí a odpověď FS se
 * bez sítě a certifikátu jinak zapsat nedá. Triggery schématu platí, data tedy musí být konzistentní.
 */
internal fun sqlDoZavreneDb(cesta: String, prikazy: List<String>) {
    val knihovna = checkNotNull(dlopen("/usr/lib/libsqlite3.dylib", RTLD_NOW)) { "libsqlite3" }
    fun symbol(nazev: String): COpaquePointer = checkNotNull(dlsym(knihovna, nazev)) { nazev }
    val otevri = symbol("sqlite3_open")
        .reinterpret<CFunction<(CPointer<ByteVar>?, CPointer<COpaquePointerVar>?) -> Int>>()
    val zavri = symbol("sqlite3_close").reinterpret<CFunction<(COpaquePointer?) -> Int>>()
    val proved = symbol("sqlite3_exec").reinterpret<
        CFunction<
            (
                COpaquePointer?,
                CPointer<ByteVar>?,
                COpaquePointer?,
                COpaquePointer?,
                CPointer<CPointerVar<ByteVar>>?,
            ) -> Int,
            >,
        >()
    memScoped {
        val db = alloc<COpaquePointerVar>()
        check(otevri(cesta.cstr.ptr, db.ptr) == 0) { "sqlite3_open" }
        try {
            for (sql in prikazy) {
                val chyba = alloc<CPointerVar<ByteVar>>()
                val rc = proved(db.value, sql.cstr.ptr, null, null, chyba.ptr)
                check(rc == 0) { "$rc ${chyba.value?.toKString()}: $sql" }
            }
        } finally {
            zavri(db.value)
        }
    }
}
