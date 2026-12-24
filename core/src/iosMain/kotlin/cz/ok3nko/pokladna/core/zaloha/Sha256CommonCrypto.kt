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
import kotlinx.cinterop.usePinned
import platform.CoreCrypto.CC_SHA256_CTX
import platform.CoreCrypto.CC_SHA256_DIGEST_LENGTH
import platform.CoreCrypto.CC_SHA256_Final
import platform.CoreCrypto.CC_SHA256_Init
import platform.CoreCrypto.CC_SHA256_Update

/**
 * Proudový SHA-256 přes CommonCrypto (`libSystem`, bez dalšího příznaku linkeru) pro [BaleniZipKontejner]. Kontext je
 * v `nativeHeap`, pole se připne jen na dobu jednoho volání; [close] kontext uvolní a je idempotentní.
 */
internal class Sha256CommonCrypto : ProudovySha256 {
    private val ctx = nativeHeap.alloc<CC_SHA256_CTX>()
    private var vysledek: String? = null
    private var zavreno = false

    init {
        CC_SHA256_Init(ctx.ptr)
    }

    override fun update(b: ByteArray, od: Int, delka: Int) {
        check(!zavreno && vysledek == null) { "SHA-256 je uzavřený" }
        require(od >= 0 && delka >= 0 && od + delka <= b.size)
        if (delka == 0) return
        b.usePinned { pin -> CC_SHA256_Update(ctx.ptr, pin.addressOf(od), delka.convert()) }
    }

    override fun hex(): String {
        vysledek?.let { return it }
        check(!zavreno) { "SHA-256 je zavřený" }
        val otisk = ByteArray(CC_SHA256_DIGEST_LENGTH)
        otisk.usePinned { pin -> CC_SHA256_Final(pin.addressOf(0).reinterpret<UByteVar>(), ctx.ptr) }
        return otisk.joinToString("") { (it.toInt() and BAJT).toString(HEX).padStart(2, '0') }.also { vysledek = it }
    }

    override fun close() {
        if (zavreno) return
        zavreno = true
        nativeHeap.free(ctx)
    }

    private companion object {
        const val BAJT = 0xFF
        const val HEX = 16
    }
}
