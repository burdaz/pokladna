package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment

/**
 * Alias klíče certifikátu v AndroidKeyStore / iOS Keychain: přesně `eet-pg-{otisk16}` v playgroundu,
 * `eet-prod-{otisk16}` v produkci; `otisk16` = prvních 16 znaků SHA-256 DER malou hex (docs/16 kap. 5.10 bod 4,
 * D12; docs/31 kap. 0.1). Literály prefixů jsou jen tady (CI pravidlo 6, PR 4b).
 */
object AliasKlice {

    private const val DELKA_OTISKU = 64
    private const val DELKA_OTISK16 = 16
    private val OTISK = Regex("[0-9a-f]{$DELKA_OTISKU}")
    private val OTISK16 = Regex("[0-9a-f]{$DELKA_OTISK16}")

    /** @param otiskSha256 64 znaků malé hex ([X509Udaje.otiskSha256]); jiný tvar = chyba volajícího. */
    fun pro(p: EetEnvironment, otiskSha256: String): String {
        require(OTISK.matches(otiskSha256)) { "otisk musí být 64 znaků malé hex" }
        return prefix(p) + otiskSha256.substring(0, DELKA_OTISK16)
    }

    /** Alias má přesný tvar pro prostředí [p] (jiné prostředí nebo tvar → false). */
    fun platny(p: EetEnvironment, alias: String): Boolean {
        val prefix = prefix(p)
        return alias.startsWith(prefix) && OTISK16.matches(alias.substring(prefix.length))
    }

    private fun prefix(p: EetEnvironment): String = when (p) {
        EetEnvironment.PLAYGROUND -> "eet-pg-"
        EetEnvironment.PRODUKCE -> "eet-prod-"
    }
}
