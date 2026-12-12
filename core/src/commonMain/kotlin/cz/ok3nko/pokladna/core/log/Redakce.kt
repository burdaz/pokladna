package cz.ok3nko.pokladna.core.log

/**
 * Redakce textu logu – POJISTKA. Hlavní ochrana je nelogovat citlivá data vůbec (docs/16 D-3,
 * CLAUDE.md: nelogovat hesla, klíče, e-maily). Pořadí: tvrdý limit vstupu 16 kB → pravidla →
 * escapování řídicích znaků → ořez (zpráva 8 kB, stacktrace 16 kB).
 *
 * Pravidla (v tomto pořadí): PEM → XML do konce řádku → base64 ≥ 64 znaků (vč. URL-safe; ne hex
 * do 128 znaků a ne cesty) → e-mail → IBAN → EIČ/DIČ → rodné číslo s lomítkem → tuzemské číslo
 * účtu → `heslo=…` a podobné (i jako součást identifikátoru: `p12Heslo=`, `storePassword:`).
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

    private const val MIN_BASE64 = 64
    private const val MAX_HEX = 128

    // Vlastní náhrady nesmí znovu chytit pravidlo XML (export rediguje podruhé).
    private const val NAHRADY = "xml odstraněno|pem|email|iban|eic|rc|ucet|skryto|base64 \\d+|hex \\d+"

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
    // kód země bez ohledu na velikost (`cz65…`), skupiny jen velkými – jinak by pohltily i další slovo
    private val reIban = Regex("(?<![A-Za-z0-9])(?i:[A-Z]{2})\\d{2}(?: ?[A-Z0-9]{4}){3,7}(?: ?[A-Z0-9]{1,4})?(?![A-Za-z0-9])")
    private val reEic = Regex("(?i)(?<![A-Za-z0-9])CZ\\d{8,10}(?![0-9])")
    private val reRc = Regex("(?<![\\w/.-])\\d{6}/\\d{3,4}(?![\\w/])")

    // Základ účtu aspoň 4 číslice (datum 12/2026 zůstane); ne uvnitř cesty (`/2026/1234`).
    private val reUcet = Regex("(?<![\\w/.-])(?:\\d{1,6}-)?\\d{4,10}/\\d{4}(?![\\w/])")
    private val reHesloKlic = Regex("(?i)heslo|passphrase|password|passwd|pwd|pass|pin|token|secret|kl[ií][čc]|apikey")
    private val reKonecRadku = Regex("\\r\\n|\\r|\\n")

    /** Jen pravidla redakce (bez limitů a escapování). */
    fun redaguj(text: String): String {
        if (!potrebujeRedakci(text)) return text
        var t = text
        t = rePem.replace(t, PEM)
        t = reXml.replace(t, XML)
        t = reBase64.replace(t, ::nahradBase64)
        t = reEmail.replace(t, EMAIL)
        t = reIban.replace(t) { m -> if (jeHexMalymi(m.value)) m.value else IBAN }
        t = reEic.replace(t, EIC)
        t = reRc.replace(t, RC)
        t = reUcet.replace(t, UCET)
        t = skryjHesla(t)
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
        return useky.size >= 3 && useky.all { reUsekCesty.matches(it) }
    }

    /** Malými písmeny psaný hex (gtid, otisk) není IBAN, i když tvarem vyhoví. */
    private fun jeHexMalymi(s: String): Boolean =
        s.any { it in 'a'..'f' } && s.all { it in '0'..'9' || it in 'a'..'f' || it == ' ' }

    /**
     * `identifikátor s klíčovým slovem` + volitelně uvozovka + `=`/`:` + hodnota → `identifikátor=<skryto>`.
     * Ruční průchod místo regexu s `[\w]*…[\w]*` (ten je na dlouhých slovech kvadratický).
     * Hodnota: `"…"`, `'…'` (do konce řádku), jinak do mezery, `,`, `)`, `}`, `]`.
     */
    private fun skryjHesla(text: String): String {
        var vysledek: StringBuilder? = null
        var zkopirovano = 0
        var hledejOd = 0
        while (true) {
            val klic = reHesloKlic.find(text, hledejOd) ?: break
            var zacatek = klic.range.first
            while (zacatek > 0 && jeZnakId(text[zacatek - 1])) zacatek--
            var i = klic.range.last + 1
            while (i < text.length && jeZnakId(text[i])) i++
            val konecId = i
            i = preskocMezery(text, i)
            if (i < text.length && (text[i] == '"' || text[i] == '\'')) i = preskocMezery(text, i + 1)
            if (i >= text.length || (text[i] != '=' && text[i] != ':') || zacatek < zkopirovano) {
                hledejOd = maxOf(konecId, klic.range.last + 1)
                continue
            }
            i = preskocMezery(text, i + 1)
            val konecHodnoty = konecHodnoty(text, i)
            if (konecHodnoty == i) { // prázdná hodnota (`klíč:` na konci řádku) – není co skrýt
                hledejOd = maxOf(konecId, klic.range.last + 1)
                continue
            }
            val sb = vysledek ?: StringBuilder(text.length).also { vysledek = it }
            sb.append(text, zkopirovano, zacatek).append(text, zacatek, konecId).append('=').append(SKRYTO)
            zkopirovano = konecHodnoty
            hledejOd = maxOf(konecHodnoty, konecId)
            if (hledejOd >= text.length) break
        }
        val sb = vysledek ?: return text
        sb.append(text, zkopirovano, text.length)
        return sb.toString()
    }

    private fun jeZnakId(c: Char) = c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '_' || c == 'í' || c == 'č' || c == 'Í' || c == 'Č'

    private fun preskocMezery(text: String, od: Int): Int {
        var i = od
        while (i < text.length && (text[i] == ' ' || text[i] == '\t')) i++
        return i
    }

    private fun konecHodnoty(text: String, od: Int): Int {
        if (od >= text.length) return od
        val c = text[od]
        if (c == '"' || c == '\'') {
            var i = od + 1
            while (i < text.length && text[i] != c && text[i] != '\n' && text[i] != '\r') i++
            return if (i < text.length && text[i] == c) i + 1 else i
        }
        var i = od
        while (i < text.length && !text[i].isWhitespace() && text[i] !in ",)}]") i++
        return i
    }

    /**
     * Rychlá cesta: text bez `<`, `@`, `=`, `:`, `/`, `-----`, bez dvojice písmen následované
     * číslicí (IBAN, EIČ) a bez běhu ≥ 64 znaků base64 nemůže nic z pravidel obsahovat.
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
            if (c in '0'..'9' && i >= 2 && jePismenoAscii(text[i - 1]) && jePismenoAscii(text[i - 2])) return true
        }
        return text.contains("-----")
    }

    private fun jePismenoAscii(c: Char) = c in 'A'..'Z' || c in 'a'..'z'
}
