package cz.ok3nko.eet.crypto

import android.annotation.TargetApi
import android.os.Build

/**
 * Převod výjimky AndroidKeyStore / `Signature` na [EetPodpisException] (docs/20 kap. 3.3).
 * Fakta čte [Api33.fakta] (bezpečné na každém API). Text bez `message` cizí výjimky, bez aliasu; `cause` null.
 */
internal fun chybaPodpisuAndroid(e: Throwable): EetPodpisException {
    if (e is EetPodpisException) return e
    val fakta = Api33.fakta(e)
    return EetPodpisException(
        KlasifikacePodpisu.android(Build.VERSION.SDK_INT, fakta, klicNenalezen = false),
        fakta?.kod,
        PuvodChyby.z(e),
    )
}

/** `getKey` vrátil null: klíč pod aliasem chybí (PR 4: nic nemazat, jen blokovat). */
internal fun chybaKlicNenalezenAndroid(): EetPodpisException = EetPodpisException(
    KlasifikacePodpisu.android(Build.VERSION.SDK_INT, null, klicNenalezen = true),
    null,
    "getKeyNull",
)

/**
 * Veřejné `KeyStoreException.isTransientFailure` / `getNumericErrorCode` existují až od API 33; na API 31–32
 * jsou skryté → `NoSuchMethodError`. Jediný vstup [fakta] je proto bezpečný sám o sobě (guard podle verze
 * a `catch (LinkageError)` uvnitř), nezávisle na volajícím. `@RequiresApi` z androidx by byla nová závislost,
 * proto `@TargetApi` jen na privátní [najdi].
 */
private object Api33 {
    private const val MAX_PRICIN = 8

    /** Fakta z řetězce příčin; pod API 33 nebo při `LinkageError` null (klasifikace bez faktů). */
    fun fakta(e: Throwable): KeystoreFakta? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        return try {
            najdi(e)
        } catch (@Suppress("SwallowedException") _: LinkageError) {
            // API chybí → klasifikace bez faktů (viz KDoc)
            null
        }
    }

    /** První `android.security.KeyStoreException` v řetězci `cause` (max. 8 úrovní, ochrana proti cyklu). */
    @TargetApi(Build.VERSION_CODES.TIRAMISU)
    private fun najdi(e: Throwable): KeystoreFakta? {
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
