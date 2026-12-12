package cz.ok3nko.pokladna.core.log

/**
 * Redakce textu logu – POJISTKA. Hlavní ochrana je nelogovat citlivá data vůbec (docs/16 D-3,
 * CLAUDE.md: nelogovat hesla, klíče, e-maily). Pořadí: tvrdý limit vstupu 64 kB → pravidla →
 * escapování řídicích znaků → ořez (zpráva 8 kB, stacktrace 16 kB).
 *
 * Pravidla (v tomto pořadí): PEM → XML do konce řádku → base64 ≥ 64 znaků (vč. URL-safe, ne hex
 * a ne cesty) → e-mail → IBAN → EIČ/DIČ → rodné číslo s lomítkem → `heslo=…` a podobné.
 * Ponechává se: `porad_cis`, BKP, FIK/POK, X-Global-Transaction-Id, UUID, `trzba.id`, hex otisk.
 *
 * Export logu rediguje znovu po řádcích ([radekExportu]), takže nová pravidla platí i pro staré logy.
 */
object Redakce {
    const val LIMIT_VSTUPU = 64 * 1024
    const val LIMIT_ZPRAVY = 8 * 1024
    const val LIMIT_STACKTRACE = 16 * 1024

    /** Pevná předpona každého řádku stacktrace (řádek logu nejde podvrhnout ani výjimkou). */
    const val PREDPONA_STACKTRACE = "\t| "

    const val XML = "<xml odstraněno>"
    const val PEM = "<pem>"
    const val EMAIL = "<email>"
    const val IBAN = "<iban>"
    const val EIC = "<eic>"
    const val RC = "<rc>"
    const val SKRYTO = "<skryto>"

    private const val MIN_BASE64 = 64

    // Vlastní náhrady nesmí znovu chytit pravidlo XML (export rediguje podruhé).
    private const val NAHRADY = "(?!(?:xml odstraněno|pem|email|iban|eic|rc|skryto|base64 \\d+)>)"

    private val rePem = Regex("-----BEGIN[^\\r\\n]*?-----[\\s\\S]*?(?:-----END[^\\r\\n]*?-----|$)")
    private val reXml = Regex("<$NAHRADY(?:\\?xml|[A-Za-z_][\\w.-]*(?::[\\w.-]+)?)[^\\r\\n]*")
    private val reBase64 = Regex("[A-Za-z0-9+/_-]{$MIN_BASE64,}={0,2}")
    private val reHex = Regex("[0-9A-Fa-f-]+")
    private val reEmail = Regex("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}")
    private val reIban = Regex("\\b[A-Z]{2}\\d{2}(?: ?[A-Z0-9]{4}){3,7}(?: ?[A-Z0-9]{1,4})?\\b")
    private val reEic = Regex("\\bCZ\\d{8,10}\\b")
    private val reRc = Regex("\\b\\d{6}/\\d{3,4}\\b")
    private val reHeslo = Regex(
        "(?i)(?<![A-Za-z0-9_])(heslo|password|passwd|pass|pin|token|secret|klic)(?![A-Za-z0-9_])" +
            "\\s*[\"']?\\s*[=:]\\s*(\"[^\"]*\"|'[^']*'|\\S+)",
    )
    private val reKonecRadku = Regex("\\r\\n|\\r|\\n")

    /** Jen pravidla redakce (bez limitů a escapování). */
    fun redaguj(text: String): String {
        if (!potrebujeRedakci(text)) return text
        var t = text
        t = rePem.replace(t, PEM)
        t = reXml.replace(t, XML)
        t = reBase64.replace(t) { m -> if (jeVyjimkaBase64(m.value)) m.value else "<base64 ${m.value.length}>" }
        t = reEmail.replace(t, EMAIL)
        t = reIban.replace(t, IBAN)
        t = reEic.replace(t, EIC)
        t = reRc.replace(t, RC)
        t = reHeslo.replace(t) { m -> "${m.groupValues[1]}=$SKRYTO" }
        return t
    }

    /** Zpráva logu: jeden řádek (CR/LF a další řídicí znaky escapované), nejvýš [LIMIT_ZPRAVY]. */
    fun zprava(text: String): String = orizni(escapuj(redaguj(orizni(text, LIMIT_VSTUPU))), LIMIT_ZPRAVY)

    /**
     * Stacktrace (výstup `Throwable.stackTraceToString()`): redakce nad celým textem, pak každý
     * řádek escapovaný a s předponou [PREDPONA_STACKTRACE]; celkem nejvýš [LIMIT_STACKTRACE].
     */
    fun stacktrace(text: String): String {
        val redigovano = redaguj(orizni(text, LIMIT_VSTUPU))
        val radky = redigovano.trimEnd('\r', '\n').split(reKonecRadku)
        return orizni(radky.joinToString("\n") { PREDPONA_STACKTRACE + escapuj(it) }, LIMIT_STACKTRACE)
    }

    /** Opakovaná redakce jednoho řádku souboru při exportu (řádek bez konce řádku). */
    fun radekExportu(radek: String): String = escapuj(redaguj(orizni(radek, LIMIT_VSTUPU)))

    /**
     * Escapuje řídicí znaky C0 (kromě TAB), DEL a C1 (vč. U+0085), oddělovače řádků U+2028/2029
     * a bidi znaky (U+061C, U+200E/200F, U+202A–202E, U+2066–2069): `\n`, `\r`, jinak `\uXXXX`.
     * Zpětné lomítko se neescapuje – cílem je, aby nešlo podvrhnout řádek ani obrátit text.
     */
    fun escapuj(text: String): String {
        if (text.none { jeRidici(it) }) return text
        return buildString(text.length + 16) {
            for (c in text) {
                when {
                    !jeRidici(c) -> append(c)
                    c == '\n' -> append("\\n")
                    c == '\r' -> append("\\r")
                    else -> append("\\u").append(c.code.toString(16).padStart(4, '0'))
                }
            }
        }
    }

    private fun jeRidici(c: Char): Boolean {
        val k = c.code
        return (k < 0x20 && c != '\t') ||
            k in 0x7F..0x9F ||
            k == 0x061C || k == 0x200E || k == 0x200F ||
            k in 0x2028..0x202E ||
            k in 0x2066..0x2069
    }

    /** Ořízne na [limit] znaků (nerozdělí náhradní pár) a připojí značku s počtem vynechaných. */
    internal fun orizni(text: String, limit: Int): String {
        if (text.length <= limit) return text
        var konec = limit
        if (text[konec - 1].isHighSurrogate()) konec--
        return text.substring(0, konec) + "…[oříznuto ${text.length - konec} znaků]"
    }

    /**
     * Hex (otisk SHA-256, gtid, UUID se spojovníky) a cesty (`/` s krátkými úseky, bez `+`)
     * nejsou base64. Náhodné base64 má `/` v průměru jednou za 64 znaků; cesta mnohem častěji.
     */
    private fun jeVyjimkaBase64(beh: String): Boolean {
        if (reHex.matches(beh)) return true
        if ('/' !in beh || '+' in beh || beh.endsWith('=')) return false
        val useky = beh.split('/').filter { it.isNotEmpty() }
        if (useky.isEmpty()) return true
        return useky.sumOf { it.length } / useky.size < 24
    }

    /**
     * Rychlá cesta: text bez `<`, `@`, `=`, `:`, `/`, `-----`, bez dvojice velkých písmen
     * následované číslicí (IBAN, EIČ) a bez běhu ≥ 64 znaků base64 nemůže nic z pravidel obsahovat.
     */
    private fun potrebujeRedakci(text: String): Boolean {
        var beh = 0
        for (i in text.indices) {
            val c = text[i]
            when (c) {
                '<', '@', '=', ':', '/' -> return true
            }
            if (c.isLetterOrDigit() && c.code < 0x80 || c == '+' || c == '-' || c == '_') {
                beh++
                if (beh >= MIN_BASE64) return true
            } else {
                beh = 0
            }
            if (c in '0'..'9' && i >= 2 && text[i - 1] in 'A'..'Z' && text[i - 2] in 'A'..'Z') return true
        }
        return text.contains("-----")
    }
}
