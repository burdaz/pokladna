package cz.ok3nko.eet.crypto

import android.annotation.TargetApi
import android.os.Build

/**
 * Převod výjimky AndroidKeyStore / `Signature` na [EetPodpisException] (docs/20 kap. 3.3).
 * Fakta se čtou jen na API 33+ (veřejné `isTransientFailure` / `getNumericErrorCode`); na API 31–32
 * jsou metody skryté → `NoSuchMethodError`, proto guard podle verze a `catch (LinkageError)`.
 * Text bez `message` cizí výjimky, bez aliasu; `cause` null.
 */
internal fun chybaPodpisuAndroid(e: Throwable): EetPodpisException {
    if (e is EetPodpisException) return e
    val sdk = Build.VERSION.SDK_INT
    val fakta = if (sdk >= Build.VERSION_CODES.TIRAMISU) {
        try {
            Api33.fakta(e)
        } catch (_: LinkageError) {
            null
        }
    } else {
        null
    }
    return EetPodpisException(KlasifikacePodpisu.android(sdk, fakta, klicNenalezen = false), fakta?.kod, PuvodChyby.z(e))
}

/** `getKey` vrátil null: klíč pod aliasem chybí (PR 4: nic nemazat, jen blokovat). */
internal fun chybaKlicNenalezenAndroid(): EetPodpisException =
    EetPodpisException(KlasifikacePodpisu.android(Build.VERSION.SDK_INT, null, klicNenalezen = true), null, "getKeyNull")

/**
 * Jen API 33+ (volá se až po kontrole `SDK_INT`). `@RequiresApi` z androidx by byla nová závislost,
 * proto `@TargetApi` + explicitní guard u jediného volajícího.
 */
@TargetApi(Build.VERSION_CODES.TIRAMISU)
private object Api33 {
    private const val MAX_PRICIN = 8

    /** První `android.security.KeyStoreException` v řetězci `cause` (max. 8 úrovní, ochrana proti cyklu). */
    fun fakta(e: Throwable): KeystoreFakta? {
        var t: Throwable? = e
        var n = 0
        while (t != null && n < MAX_PRICIN) {
            if (t is android.security.KeyStoreException) {
                val kod = t.numericErrorCode
                return KeystoreFakta(
                    transient = t.isTransientFailure,
                    klicNeexistuje = kod == android.security.KeyStoreException.ERROR_KEY_DOES_NOT_EXIST,
                    kod = kod.toLong(),
                )
            }
            t = t.cause
            n++
        }
        return null
    }
}
