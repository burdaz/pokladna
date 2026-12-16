package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.crypto.Sha256
import kotlin.io.encoding.Base64

/**
 * Kotvy pro ověření certifikátu podpisu odpovědi FS (docs/37 kap. 6.1, R1): přibalené mezilehlé CA I.CA,
 * každá pinovaná otiskem SHA-256 DER. Certifikát FS musí být podepsaný klíčem jedné z nich (cesta délky 1,
 * kontroluje [KontrolaCertifikatuFs]).
 *
 * Konstruktor je `internal` (vzor [ZnameCa], bz d7): jiné kotvy jen v testech `eet`. V konstruktoru se kotva,
 * jejíž DER nejde přečíst nebo nesedí s pinem, tiše vynechá (fail-closed, jen pro testy). [VYCHOZI] je přísné:
 * nenačtená vestavěná kotva je chyba programu a vyhodí výjimku (ověření ji převede na `Neoveren(INTERNI)`).
 *
 * Výměna vydavatele (docs/37 kap. 6.6): novou mezilehlou doplnit sem hned po zveřejnění v PG-CZ/PR-CZ kap. 3.3
 * a do docs/02 (AIA URL + pin; DER lokálně mimo git, .gitignore `*.der`); kotvy platí ještě ≥ 12 měsíců
 * (checklist `21`).
 *
 * @param kotvy dvojice (pin = SHA-256 DER malá hex, DER).
 * @param zakazaneOtisky otisky SHA-256 certifikátů FS, které se odmítnou (nouzová cesta bez revokace, R7); hex
 *   s velkými i malými písmeny, volitelně s dvojtečkami – normalizuje se na malá hex bez oddělovačů. Jiný formát
 *   (ne 64 hex číslic) → [IllegalArgumentException], aby nouzová cesta nemohla tiše selhat.
 */
class KotvyFs internal constructor(kotvy: List<Pair<String, ByteArray>>, zakazaneOtisky: Set<String>) {

    /** Kotvy, které prošly pinem a parserem (nemodifikovatelné). */
    val kotvy: List<X509Udaje> = NemennySeznam(
        kotvy.mapNotNull { (pin, der) ->
            val u = (DerCteni.certifikat(der, MAX_DER_CA_B) as? VysledekDer.Ok)?.udaje
            u?.takeIf { it.otiskSha256 == pin && Sha256.digest(der).naHex() == pin }
        },
    )

    internal val zakazaneOtisky: Set<String> = NemennaMnozina(zakazaneOtisky.map { normalizujOtisk(it) })

    override fun toString(): String = "KotvyFs(${kotvy.size})"

    companion object {
        /** `I.CA Public CA/RSA 06/2022`, SN 100001063 (`5F5E527`), 20. 6. 2022 – 17. 6. 2032 (docs/37 kap. 6.1). */
        internal const val PIN_ICA_PUBLIC_RSA_06_2022 =
            "df5baf6d7e1a7d14e9911c5b8c676ec6ebcad9354a74f4ac7314e133e07a94de"

        /** Zakázané certifikáty FS (prázdné; doplnit aktualizací aplikace při kompromitaci, docs/37 kap. 6.5). */
        internal val ZAKAZANE_OTISKY: Set<String> = emptySet()

        /**
         * DER z AIA `http://s.ica.cz/pca22_rsa.cer` a `https://www.ica.cz/…/pca22_rsa.der` (bajtově shodné,
         * 16. 12. 2026); AIA URL + pin; DER lokálně mimo git (.gitignore `*.der`).
         */
        private const val ICA_PUBLIC_RSA_06_2022 =
            "MIIHGDCCBQCgAwIBAgIEBfXlJzANBgkqhkiG9w0BAQsFADB4MSEwHwYDVQQDDBhJLkNBIFJvb3QgQ0EvUlNBIDA1LzIwMjIxLTAr" +
                "BgNVBAoMJFBydm7DrSBjZXJ0aWZpa2HEjW7DrSBhdXRvcml0YSwgYS5zLjEXMBUGA1UEYQwOTlRSQ1otMjY0MzkzOTUxCzAJBgNV" +
                "BAYTAkNaMB4XDTIyMDYyMDEyMDAyMloXDTMyMDYxNzEyMDAyMlowejEjMCEGA1UEAwwaSS5DQSBQdWJsaWMgQ0EvUlNBIDA2LzIw" +
                "MjIxLTArBgNVBAoMJFBydm7DrSBjZXJ0aWZpa2HEjW7DrSBhdXRvcml0YSwgYS5zLjEXMBUGA1UEYQwOTlRSQ1otMjY0MzkzOTUx" +
                "CzAJBgNVBAYTAkNaMIICIjANBgkqhkiG9w0BAQEFAAOCAg8AMIICCgKCAgEA0Rx1NU5khYSCByOeB4ugDclXTyL8RHQWZsoTMP3H" +
                "KJ+27ugjg2DSrsjFMgsZM7nfsGJgM53PWjhcnUSkNNX+BMQlQx8xvmy9QjOlgGvkLhMyqCnGmGmnhyiwpBqwZIG5mcffOSfdA8zf" +
                "KJFLWQwjtoZcn7rIFWHsrDg6Na8Wm2+lt3fEqKBOz3UyoD86RrAjw9vsVbdSngwSv5CkxhJnnIesKAkfKSvzKFgvSoiNezvKf+K4" +
                "fROjitiBmh7jTt4SKK9NROnuPy72vrS6VMYPP0Y8TS86j6awU88BoIqUD7+ssL5l0kqkMMxivKRLzwid1M1XPjOcfYnhIAXdHTda" +
                "KUoe3oSmjWE2cdqf810VhCES9ZU52vhxK0VoCQLy0lb8ZHu+TVwR/43NwXQ/pEcNsYosrHBud+NhO/VajXHnUOv5CYr6Xvg1rRa/" +
                "qTkt1HdZLaahmWS/djLEQLe86M5CxdqYOx8LTF0CkLiWclZKESY1K/CAGG5uGWCWgv+5TRCAu4zhqVQjRSP4XHQaMWeiZYYV2Guj" +
                "P3u+oTV+7awC2ONKG4GgG61yWcAnbgD9DtBgKPIPOiCgMFPfIo7XdBGq4vgO0XVmNcps2tXbC47TyGGpKpX3NTNnonA+iEL++n00" +
                "nkKSG9x+rHb4/VU1/zdoWK5deSK6v+6QLCAdUtiUd3ECAwEAAaOCAaYwggGiMBEGA1UdIAQKMAgwBgYEVR0gADASBgNVHRMBAf8E" +
                "CDAGAQH/AgEAMA4GA1UdDwEB/wQEAwIBBjAdBgNVHQ4EFgQUX0rtVQRvqQRvkBDTqs4RPal5WgowHwYDVR0jBBgwFoAU+87+8S3h" +
                "iIuKF0aIaqm67qoibOcwgYwGA1UdHwSBhDCBgTApoCegJYYjaHR0cDovL3FjcmxkcDEuaWNhLmN6L3JjYTIyX3JzYS5jcmwwKaAn" +
                "oCWGI2h0dHA6Ly9xY3JsZHAyLmljYS5jei9yY2EyMl9yc2EuY3JsMCmgJ6AlhiNodHRwOi8vcWNybGRwMy5pY2EuY3ovcmNhMjJf" +
                "cnNhLmNybDBjBggrBgEFBQcBAQRXMFUwKQYIKwYBBQUHMAKGHWh0dHA6Ly9yLmljYS5jei9yY2EyMl9yc2EuY2VyMCgGCCsGAQUF" +
                "BzABhhxodHRwOi8vb2NzcC5pY2EuY3ovcmNhMjJfcnNhMDUGA1UdJQQuMCwGCCsGAQUFBwMEBgorBgEEAYI3CgMMBgorBgEEAYI3" +
                "FAICBggrBgEFBQcDAjANBgkqhkiG9w0BAQsFAAOCAgEAZkDVhHYJPo7TDB6kaEv4YzdieIk7tAMTMUpaO5L+Vce+t0faX0hBqhTm" +
                "PJjs1iusoK9Vbn+jQiAmgyVPyP0fjiGlMEUjRaG1aFCEw3GFALn8x82f39KOsyeotyo1M51yHePBseVhsMSK2ql8rwF/69OJjreL" +
                "IeA/rZGedjf0b7DewIbSUM9w4LmCBJbEGa8uDmSyeKzH5FleUZAu5vrr5ScCrg25hiR7JdpULAZ3UUgKzkLFriW+3pUBiH74y17J" +
                "MQ8lssiP719EeYVU/BvA48OM+ajeOALnenJvxKG9oammTh9mRYQCEq4vwB6wI6m8j0uhdGhJV3l02BrVw5LlBmT6GtczhR8w0dNI" +
                "G7LTbx1HB/6X2H+j6C216bq1+fRIAtDS0UgaSoQES5ZrEivGp2n3tANCtg4WR81qnXmkl8MvPJwkPDbZyQvzGffU5zMlw4WiqrJJ" +
                "XBsTthV3N6gZ/Gb89qNkjKfDNflzFZNOIbAfAaKhfGoNRISJOY3yab0REipASvzCM2yXzG93L9Mqe2tXRSl7NJandlticjpozPYJ" +
                "DR14H4qvROE989jpSUK6AVKWvjbOtEWbgTgfL9yqDiCkt+MBxcoHExK1fJ4MOzQq7s33FOt458gmfPbWVxeB3LWtyIaNnG8N+4rk" +
                "cOqG9wgw7R9oTlTVHzkD7JPr9pY="

        /**
         * Vestavěné kotvy. Přístup vyhodí [IllegalStateException], když se kterákoli vestavěná kotva nenačte
         * (pin, parser), a [IllegalArgumentException] při vadném formátu [ZAKAZANE_OTISKY] – chyba programu, ne
         * odpovědi; `OvereniOdpovediFs.over` ji převede na `Neoveren(INTERNI)`.
         */
        val VYCHOZI: KotvyFs by lazy {
            val vestavene = listOf(PIN_ICA_PUBLIC_RSA_06_2022 to Base64.decode(ICA_PUBLIC_RSA_06_2022))
            val k = KotvyFs(vestavene, ZAKAZANE_OTISKY)
            check(k.kotvy.size == vestavene.size) { "vestavěná kotva FS se nenačetla" }
            k
        }

        private const val DELKA_OTISKU = 64
        private val HEX = Regex("[0-9a-f]+")

        /** Malá hex bez dvojteček; jiný formát než 64 hex číslic → [IllegalArgumentException]. */
        private fun normalizujOtisk(otisk: String): String {
            val n = otisk.replace(":", "").lowercase()
            require(n.length == DELKA_OTISKU && HEX.matches(n)) { "zakázaný otisk není SHA-256 hex" }
            return n
        }
    }
}
