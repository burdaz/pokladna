@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)

package cz.ok3nko.eet.crypto

import cz.ok3nko.eet.certifikat.DerCtecka
import cz.ok3nko.eet.certifikat.DerTag
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSNumber
import platform.Foundation.numberWithInt
import platform.Security.SecKeyCopyExternalRepresentation
import platform.Security.SecKeyCopyPublicKey
import platform.Security.SecKeyCreateRandomKey
import platform.Security.SecKeyCreateWithData
import platform.Security.SecKeyRef
import platform.Security.kSecAttrKeyClass
import platform.Security.kSecAttrKeyClassPrivate
import platform.Security.kSecAttrKeySizeInBits
import platform.Security.kSecAttrKeyType
import platform.Security.kSecAttrKeyTypeECSECPrimeRandom
import platform.Security.kSecAttrKeyTypeRSA
import kotlin.test.fail

/** iOS: efemérní klíče `SecKeyCreateRandomKey` v paměti (bez `kSecAttrIsPermanent`, nic v Keychainu). */
internal actual object TestovaciKlice {

    actual fun rsa(): TestovaciPar {
        val klic = nahodny(kSecAttrKeyTypeRSA, 2048)
        val pub = SecKeyCopyPublicKey(klic) ?: fail("SecKeyCopyPublicKey")
        val pkcs1 = try {
            verejnyKlic(pub) ?: fail("verejnyKlic")
        } finally {
            CFRelease(pub)
        }
        val (n, e) = cisla(pkcs1, 2)
        return TestovaciPar(IosKlic(klic), n, e)
    }

    /** RSAPrivateKey (PKCS#1) s překlopeným nejnižším bitem `d` a `dP` → SecKeyCreateWithData. */
    actual fun poskozeny(par: TestovaciPar): KlicVPameti {
        val ref = (par.klic as IosKlic).ref ?: fail("klíč zahozen")
        val data = SecKeyCopyExternalRepresentation(ref, null) ?: fail("export testovacího klíče")
        val der = try {
            bajty(data)
        } finally {
            CFRelease(data)
        }
        // version, n, e, d, p, q, dP, dQ, qInv
        val konce = konceIntegeru(der)
        for (i in listOf(3, 6)) der[konce[i] - 1] = (der[konce[i] - 1].toInt() xor 1).toByte()
        return CfObor().use { cf ->
            val a = cf.slovnik()
            a.nastav(kSecAttrKeyType, kSecAttrKeyTypeRSA)
            a.nastav(kSecAttrKeyClass, kSecAttrKeyClassPrivate)
            val atributy: CFDictionaryRef = a
            IosKlic(SecKeyCreateWithData(cf.data(der), atributy, null) ?: fail("SecKeyCreateWithData poškozený"))
        }
    }

    actual fun ec(): KlicVPameti = IosKlic(nahodny(kSecAttrKeyTypeECSECPrimeRandom, 256))

    /** `SecKeyRef` RSA vždy dá veřejný klíč (n, e) – klíč bez exponentu na iOS není. */
    actual fun bezVerejnehoExponentu(par: TestovaciPar): KlicVPameti? = null

    private fun nahodny(typ: platform.CoreFoundation.CFStringRef?, bitu: Int): SecKeyRef = CfObor().use { cf ->
        val a = cf.slovnik()
        a.nastav(kSecAttrKeyType, typ)
        a.nastav(kSecAttrKeySizeInBits, cf.drz(CFBridgingRetain(NSNumber.numberWithInt(bitu))))
        val atributy: CFDictionaryRef = a
        SecKeyCreateRandomKey(atributy, null) ?: fail("SecKeyCreateRandomKey")
    }

    /** Prvních [pocet] INTEGER ze SEQUENCE (bez úvodní nuly). */
    private fun cisla(der: ByteArray, pocet: Int): Pair<ByteArray, ByteArray> {
        val c = DerCtecka(der, 0, der.size, 0)
        val r = c.uvnitr(c.dalsi(DerTag.SEQUENCE))
        val out = (0 until pocet).map {
            val t = r.dalsi(DerTag.INTEGER)
            der.copyOfRange(t.od, t.konec)
        }
        return out[0] to out[1]
    }

    /** Konce obsahu všech INTEGER v RSAPrivateKey. */
    private fun konceIntegeru(der: ByteArray): List<Int> {
        val c = DerCtecka(der, 0, der.size, 0)
        val r = c.uvnitr(c.dalsi(DerTag.SEQUENCE))
        val out = ArrayList<Int>()
        while (!r.jeKonec()) out += r.dalsi(DerTag.INTEGER).konec
        return out
    }
}
