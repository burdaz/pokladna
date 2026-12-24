@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.zaloha

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.free
import kotlinx.cinterop.nativeHeap
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import platform.posix.memset
import platform.zlib.ZLIB_VERSION
import platform.zlib.Z_BUF_ERROR
import platform.zlib.Z_DEFAULT_STRATEGY
import platform.zlib.Z_DEFLATED
import platform.zlib.Z_FINISH
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.crc32
import platform.zlib.deflate
import platform.zlib.deflateEnd
import platform.zlib.deflateInit2_
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2_
import platform.zlib.z_stream

/**
 * Raw DEFLATE přes systémovou zlib (`platform.zlib`, `windowBits` −15) pro [BaleniZipKontejner] (docs/53 kap. 4.2).
 * Chyby zlib (`Z_DATA_ERROR`, `Z_MEM_ERROR`, `Z_NEED_DICT`, `Z_STREAM_ERROR`, …) = [ZalohaZipException] `poskozeny`;
 * `Z_BUF_ERROR` (bez postupu) vrací krok bez postupu, který kontejner odmítne jako useknutý proud.
 */
internal object KompreseZlibIos : KompreseZip {
    override fun deflator(uroven: Int): ProudKomprese = ProudZlib(komprimuje = true, uroven = uroven)

    override fun inflator(): ProudKomprese = ProudZlib(komprimuje = false, uroven = 0)

    override fun crc32(crc: Long, b: ByteArray, od: Int, delka: Int): Long {
        if (delka == 0) return crc
        require(od >= 0 && delka > 0 && od + delka <= b.size)
        return b.usePinned { pin ->
            crc32(crc.convert(), pin.addressOf(od).reinterpret<UByteVar>(), delka.convert()).toLong()
        }
    }
}

/**
 * Jeden proud zlib. `z_stream` je v `nativeHeap` a vlastní ho proud (vnitřní stav alokuje zlib); pole Kotlinu se
 * připnou jen na dobu jednoho volání (`usePinned`) a `next_in`/`next_out` se hned po návratu vynulují, takže
 * v `z_stream` nikdy nezůstane visící ukazatel. [close] = `deflateEnd`/`inflateEnd` + uvolnění, idempotentní.
 */
private class ProudZlib(private val komprimuje: Boolean, uroven: Int) : ProudKomprese {
    private val strm = nativeHeap.alloc<z_stream>()
    private var otevreno = false
    private var zavreno = false

    init {
        memset(strm.ptr, 0, sizeOf<z_stream>().convert())
        val rc = if (komprimuje) {
            deflateInit2_(
                strm.ptr,
                uroven,
                Z_DEFLATED,
                RAW_DEFLATE,
                MEM_LEVEL,
                Z_DEFAULT_STRATEGY,
                ZLIB_VERSION,
                sizeOf<z_stream>().toInt(),
            )
        } else {
            inflateInit2_(strm.ptr, RAW_DEFLATE, ZLIB_VERSION, sizeOf<z_stream>().toInt())
        }
        if (rc != Z_OK) {
            nativeHeap.free(strm)
            zavreno = true
            throw ZalohaZipException("poskozeny")
        }
        otevreno = true
    }

    override fun zpracuj(vstup: ByteArray, od: Int, delka: Int, vystup: ByteArray, dokoncit: Boolean): Krok {
        check(!zavreno) { "Proud komprese je zavřený" }
        require(od >= 0 && delka >= 0 && od + delka <= vstup.size)
        if (vystup.isEmpty()) return Krok(0, 0, false)
        val flush = if (komprimuje && dokoncit) Z_FINISH else Z_NO_FLUSH
        val rc = vstup.usePinned { pinVstup ->
            vystup.usePinned { pinVystup ->
                strm.next_in = if (delka > 0) pinVstup.addressOf(od).reinterpret() else null
                strm.avail_in = delka.convert()
                strm.next_out = pinVystup.addressOf(0).reinterpret()
                strm.avail_out = vystup.size.convert()
                try {
                    if (komprimuje) deflate(strm.ptr, flush) else inflate(strm.ptr, flush)
                } finally {
                    strm.next_in = null
                    strm.next_out = null
                }
            }
        }
        val spotrebovano = delka - strm.avail_in.toInt()
        val vyrobeno = vystup.size - strm.avail_out.toInt()
        strm.avail_in = 0u
        strm.avail_out = 0u
        return when (rc) {
            Z_OK, Z_BUF_ERROR -> Krok(spotrebovano, vyrobeno, konec = false)
            Z_STREAM_END -> Krok(spotrebovano, vyrobeno, konec = true)
            else -> throw ZalohaZipException("poskozeny") // Z_DATA_ERROR, Z_MEM_ERROR, Z_NEED_DICT, Z_STREAM_ERROR
        }
    }

    override fun close() {
        if (zavreno) return
        zavreno = true
        if (otevreno) {
            if (komprimuje) deflateEnd(strm.ptr) else inflateEnd(strm.ptr)
        }
        nativeHeap.free(strm)
    }

    private companion object {
        /** Záporné `windowBits` = raw DEFLATE bez hlavičky zlib (ZIP), okno 32 KiB. */
        const val RAW_DEFLATE = -15
        const val MEM_LEVEL = 8
    }
}
