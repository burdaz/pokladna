package cz.ok3nko.eet.crypto

/** Fakta z `android.security.KeyStoreException` (API 33+); sbírá `PodpisChyby.android.kt`. */
internal class KeystoreFakta(
    val transient: Boolean,
    val klicNeexistuje: Boolean,
    /** `numericErrorCode` pro [EetPodpisException.platformniKod]. */
    val kod: Long? = null,
)

/**
 * Čistá klasifikace chyb podpisu podle platformních faktů (docs/20 kap. 3.3, D-f).
 * „Dočasně nedostupný“ jen pro výslovně vyjmenované případy; vše ostatní je [DruhChybyPodpisu.PODPIS].
 */
internal object KlasifikacePodpisu {

    /** iOS OSStatus `errSecInteractionNotAllowed` (Keychain zamčený, AfterFirstUnlock před prvním odemčením). */
    const val ERR_SEC_INTERACTION_NOT_ALLOWED = -25308L

    /** iOS OSStatus `errSecItemNotFound`. */
    const val ERR_SEC_ITEM_NOT_FOUND = -25300L

    fun android(sdkInt: Int, fakta: KeystoreFakta?, klicNenalezen: Boolean): DruhChybyPodpisu = when {
        klicNenalezen || fakta?.klicNeexistuje == true -> DruhChybyPodpisu.KLIC_CHYBI
        sdkInt >= 33 && fakta?.transient == true -> DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY
        else -> DruhChybyPodpisu.PODPIS // vč. requiresUserAuthentication (O8) a API 31–32
    }

    fun ios(osStatus: Long?, chranenaDataNedostupna: Boolean?): DruhChybyPodpisu = when {
        // vždy, bez ohledu na kód (B6)
        chranenaDataNedostupna == true -> DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY

        osStatus == ERR_SEC_INTERACTION_NOT_ALLOWED -> DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY

        osStatus == ERR_SEC_ITEM_NOT_FOUND -> DruhChybyPodpisu.KLIC_CHYBI

        else -> DruhChybyPodpisu.PODPIS
    }
}
