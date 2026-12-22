package cz.ok3nko.pokladna.core.log

/**
 * Redakce textu logu – POJISTKA. Hlavní ochrana je nelogovat citlivá data vůbec (docs/16 D-3,
 * CLAUDE.md: nelogovat hesla, klíče, e-maily). Pořadí: tvrdý limit vstupu 16 kB → pravidla →
 * escapování řídicích znaků → ořez (zpráva 8 kB, stacktrace 16 kB).
 *
 * Pravidla (v tomto pořadí): PEM → XML do konce řádku → base64 ≥ 64 znaků (vč. URL-safe; ne hex
 * do 128 znaků a ne cesty) → e-mail → Bluetooth MAC adresa (6 dvojic hex s `:`) → IBAN → EIČ/DIČ
 * → rodné číslo s lomítkem → tuzemské číslo účtu → `heslo=…` a podobné (i jako součást identifikátoru:
 * `p12Heslo=`, `storePassword:`).
 * Ponechává se: `porad_cis`, BKP, FIK/POK, X-Global-Transaction-Id, UUID, `trzba.id`, hex otisk,
 * datum `12/2026`, cesty a URL, rámce stacktrace (`<init>`, generika).
 *
 * Výkon: všechny kvantifikátory jsou omezené nebo bez zpětného navracení (ReDoS – nepřátelský
 * vstup o maximální délce se zpracuje v řádu milisekund), hesla se hledají ručním průchodem.
 *
 * Export logu rediguje znovu po řádcích ([radekExportu]), takže nová pravidla platí i pro staré logy.
 */
object Redakce {
    const val LIMIT_VSTUPU = 16 * 1024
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
    const val UCET = "<ucet>"
    const val SKRYTO = "<skryto>"
    const val MAC = "<mac>"

    internal const val MIN_BASE64 = 64
    private const val MAX_HEX = 128
    private const val MIN_USEKU_CESTY = 3
    private const val HEX_RADIX = 16
    private const val SIRKA_UNICODE_ESCAPE = 4
    private const val REZERVA_ESCAPOVANI = 16

    // Vlastní náhrady nesmí znovu chytit pravidlo XML (export rediguje podruhé).
    private const val NAHRADY = "xml odstraněno|pem|email|mac|iban|eic|rc|ucet|skryto|base64 \\d+|hex \\d+"

    // Názvy ze stacktrace JVM / Kotlin/Native, které nejsou XML (`at <anonymous>`).
    private const val RAMCE = "init|clinit|anonymous|lambda"

    private val rePem = Regex("-----BEGIN [A-Z0-9 ]{1,40}-----[\\s\\S]*?(?:-----END [A-Z0-9 ]{1,40}-----|$)")

    /**
     * XML: `<?xml`, jméno s prefixem (`<soap:`) kdekoli; jméno bez prefixu jen tam, kde nenavazuje
     * na identifikátor (`List<String>`, `Foo.<init>`, `kfun:…#<init>`, `$<anonymous>` zůstanou).
     */
    private val reXml = Regex(
        "(?:<(?!(?:$NAHRADY)>)(?:\\?xml|[A-Za-z_][\\w.-]{0,63}:[\\w.-]{1,64})" +
            "|(?<![\\w\$.#])<(?!(?:$NAHRADY|$RAMCE)>)[A-Za-z_])[^\\r\\n]*",
    )
    private val reBase64 = Regex("[A-Za-z0-9+/_-]{$MIN_BASE64,}={0,2}")
    private val reHex = Regex("[0-9A-Fa-f-]+")

    // Cesta: úsek = hex/UUID nebo slovo (malá písmena; velké jen na začátku části: CoreSimulator).
    private val reUsekCesty = Regex("[0-9A-Fa-f-]+|[A-Za-z][a-z0-9_]*(?:[A-Z][a-z0-9_]+)*")
    private val reEmail = Regex("[A-Za-z0-9._%+-]{1,64}@[A-Za-z0-9.-]{1,253}\\.[A-Za-z]{2,24}")

    // Hranice na písmenu a číslici: adresa se chytí i po `adresa:` nebo `device:` (`ce` uvnitř slova začátek není).
    // Delší řada (6 a víc dvojic) se skryje celá, aby nezůstal kus adresy.
    private val reMac = Regex("(?<![0-9A-Za-z])(?:[0-9A-Fa-f]{2}:){5,63}[0-9A-Fa-f]{2}(?![0-9A-Za-z])")

    // kód země bez ohledu na velikost (`cz65…`), skupiny jen velkými – jinak by pohltily i další slovo
    private val reIban = Regex(
        "(?<![A-Za-z0-9])(?i:[A-Z]{2})\\d{2}(?: ?[A-Z0-9]{4}){3,7}(?: ?[A-Z0-9]{1,4})?(?![A-Za-z0-9])",
    )
    private val reEic = Regex("(?i)(?<![A-Za-z0-9])CZ\\d{8,10}(?![0-9])")
    private val reRc = Regex("(?<![\\w/.-])\\d{6}/\\d{3,4}(?![\\w/])")

    // Základ účtu aspoň 4 číslice (datum 12/2026 zůstane); ne uvnitř cesty (`/2026/1234`).
    private val reUcet = Regex("(?<![\\w/.-])(?:\\d{1,6}-)?\\d{4,10}/\\d{4}(?![\\w/])")
    private val reKonecRadku = Regex("\\r\\n|\\r|\\n")

    /** Jen pravidla redakce (bez limitů a escapování). */
    fun redaguj(text: String): String {
        if (!RychlaCesta.potrebujeRedakci(text)) return text
        var t = text
        t = rePem.replace(t, PEM)
        t = reXml.replace(t, XML)
        t = reBase64.replace(t, ::nahradBase64)
        t = reEmail.replace(t, EMAIL)
        t = reMac.replace(t, MAC)
        t = reIban.replace(t) { m -> if (jeHexMalymi(m.value)) m.value else IBAN }
        t = reEic.replace(t, EIC)
        t = reRc.replace(t, RC)
        t = reUcet.replace(t, UCET)
        t = SkryvaniHesel.skryj(t)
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
        return buildString(text.length + REZERVA_ESCAPOVANI) {
            for (c in text) {
                when {
                    !jeRidici(c) -> append(c)
                    c == '\n' -> append("\\n")
                    c == '\r' -> append("\\r")
                    else -> append("\\u").append(c.code.toString(HEX_RADIX).padStart(SIRKA_UNICODE_ESCAPE, '0'))
                }
            }
        }
    }

    // Kódové body Unicode (C0/C1, oddělovače řádků, bidi) – pojmenování každého by čitelnost zhoršilo.
    @Suppress("MagicNumber")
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

    private fun nahradBase64(m: MatchResult): String {
        val beh = m.value
        return when {
            reHex.matches(beh) -> if (beh.length <= MAX_HEX) beh else "<hex ${beh.length}>"
            jeCesta(beh) -> beh
            else -> "<base64 ${beh.length}>"
        }
    }

    /**
     * Cesta (`/var/mobile/Containers/Data/Application/<UUID>/Library`): začíná `/`, má aspoň 3 úseky
     * a každý je hex/UUID nebo slovo. Náhodné base64 tímto testem neprojde (test s pevným seedem).
     */
    private fun jeCesta(beh: String): Boolean {
        if (!beh.startsWith('/') || '+' in beh || '=' in beh) return false
        val useky = beh.split('/').filter { it.isNotEmpty() }
        return useky.size >= MIN_USEKU_CESTY && useky.all { reUsekCesty.matches(it) }
    }

    /** Malými písmeny psaný hex (gtid, otisk) není IBAN, i když tvarem vyhoví. */
    private fun jeHexMalymi(s: String): Boolean =
        s.any { it in 'a'..'f' } && s.all { it in '0'..'9' || it in 'a'..'f' || it == ' ' }
}
