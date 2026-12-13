package cz.ok3nko.pokladna.core.log

/**
 * Hesla a tokeny: `identifikátor` + volitelně uvozovka + oddělovač + hodnota → `identifikátor=<skryto>`.
 * Ruční lineární průchod (regex `[\w]*…[\w]*` je na dlouhých slovech kvadratický). Součást [Redakce].
 *
 * - Identifikátor = písmena (i s diakritikou), číslice, `_`, `.`. Klíčové slovo ([KLICOVA_SLOVA],
 *   bez ohledu na velikost i s diakritikou) musí ležet na hranici části: začíná na začátku
 *   identifikátoru, za `_`/`.` nebo velkým písmenem; končí na konci, před `_` nebo před velkým
 *   písmenem; a to v posledním úseku za tečkou (`db.password` ano, `PinEntryScreen.kt:12` ne).
 *   Projde `p12Heslo`, `storePassword`, `heslo_p12`, `hesloP12`, `PIN`, `apiKey`;
 *   neprojde `Sleeping`, `Mapping`, `Bypass`, `passed`, `isPinned`.
 * - Oddělovač `=`, `:`, plnošířkové `＝`/`：`, i `:=` a `==`; mezery kolem přes `isWhitespace()`
 *   (vč. NBSP), ale jen v rámci řádku.
 * - Hodnota v uvozovkách: do uzavírací uvozovky (i přes řádky, `\x` se přeskakuje), bez ní do konce
 *   textu. Bez uvozovek: do bílého znaku; `,` `)` `}` `]` ukončí jen před mezerou, koncem nebo
 *   dalším uzavíracím znakem (`toString()` data class), jinak patří k hodnotě (`ab,cd`, `Pa$$)w0rd`).
 * - Za `Bearer`/`Basic`/`Digest` se skryje i následující token (`Authorization: Bearer abc`).
 *
 * Známá mez: hodnota bez uvozovek s mezerou (`p12Heslo=žluťoučký kůň`) – skryje se jen první slovo.
 */
// Ruční parser rozdělený na malé pojmenované kroky (lineární průchod, viz doc); počet funkcí je záměr.
@Suppress("TooManyFunctions")
internal object SkryvaniHesel {
    private const val UZAVIRACI = ",)}]"

    /** Klíčová slova malými písmeny; delší dřív (`password` před `pass`). */
    private val KLICOVA_SLOVA = listOf(
        "authorization", "passphrase", "password", "passwd", "apikey", "bearer", "cookie", "secret",
        "heslo", "token", "pass", "klíč", "klič", "klíc", "klic", "pwd", "pin",
    )
    private val PREFIXY_TOKENU = setOf("bearer", "basic", "digest")

    fun skryj(text: String): String {
        var vysledek: StringBuilder? = null
        var zkopirovano = 0
        var i = 0
        while (i < text.length) {
            val konecId = konecIdentifikatoru(text, i)
            if (konecId == i) {
                i++
                continue
            }
            val konec = konecSkryteHodnoty(text, i, konecId)
            if (konec == null) {
                i = konecId
            } else {
                val sb = vysledek ?: StringBuilder(text.length).also { vysledek = it }
                sb.append(text, zkopirovano, konecId).append('=').append(Redakce.SKRYTO)
                zkopirovano = konec
                i = konec
            }
        }
        val sb = vysledek ?: return text
        sb.append(text, zkopirovano, text.length)
        return sb.toString()
    }

    /** Konec identifikátoru začínajícího na [od]; `od`, pokud tam identifikátor nezačíná. */
    private fun konecIdentifikatoru(text: String, od: Int): Int {
        var i = od
        while (i < text.length && jeZnakId(text[i])) i++
        return i
    }

    /**
     * Konec skrývané hodnoty identifikátoru `<zacatek, konecId)`, nebo `null`, když se nic neskrývá
     * (bez klíčového slova, bez oddělovače, nebo prázdná hodnota – `klíč:` na konci řádku).
     */
    private fun konecSkryteHodnoty(text: String, zacatek: Int, konecId: Int): Int? {
        if (!obsahujeKlicoveSlovo(text, zacatek, konecId)) return null
        val zacatekHodnoty = zaOddelovacem(text, konecId)
        val konec = if (zacatekHodnoty == null) null else konecHodnoty(text, zacatekHodnoty)
        return if (konec != null && konec != zacatekHodnoty) konec else null
    }

    /** Jen v posledním úseku za tečkou: `db.password` ano, `PinEntryScreen.kt` (rámec stacktrace) ne. */
    private fun obsahujeKlicoveSlovo(text: String, od: Int, doKonce: Int): Boolean {
        var posledni = od
        for (k in od until doKonce) if (text[k] == '.') posledni = k + 1
        return (posledni until doKonce).any { p ->
            jeZacatekCasti(text, p, posledni) && KLICOVA_SLOVA.any { slovoNaHranici(text, p, it, doKonce) }
        }
    }

    private fun jeZacatekCasti(text: String, p: Int, zacatekUseku: Int) =
        p == zacatekUseku || text[p - 1] == '_' || text[p].isUpperCase()

    private fun slovoNaHranici(text: String, p: Int, slovo: String, doKonce: Int): Boolean {
        val q = p + slovo.length
        return q <= doKonce && shodaBezVelikosti(text, p, slovo) && jeKonecCasti(text, q, doKonce)
    }

    private fun jeKonecCasti(text: String, q: Int, doKonce: Int) =
        q == doKonce || text[q] == '_' || text[q].isUpperCase()

    private fun shodaBezVelikosti(text: String, od: Int, slovo: String): Boolean {
        for (k in slovo.indices) if (text[od + k].lowercaseChar() != slovo[k]) return false
        return true
    }

    /** Index začátku hodnoty za oddělovačem, nebo `null`, když za identifikátorem oddělovač není. */
    private fun zaOddelovacem(text: String, konecId: Int): Int? {
        var i = preskocMezery(text, konecId)
        if (i < text.length && (text[i] == '"' || text[i] == '\'')) i = preskocMezery(text, i + 1)
        if (i >= text.length || !jeOddelovac(text[i])) return null
        i++
        if (i < text.length && (text[i] == '=' || text[i] == '＝')) i++ // `:=`, `==`
        return preskocMezery(text, i)
    }

    private fun jeOddelovac(c: Char) = c == '=' || c == ':' || c == '＝' || c == '：'

    private fun jeZnakId(c: Char) = c.isLetterOrDigit() || c == '_' || c == '.'

    /** Bílé znaky (i NBSP) v rámci řádku – hodnota se nehledá na dalším řádku. */
    private fun preskocMezery(text: String, od: Int): Int {
        var i = od
        while (i < text.length && jeMezeraVRadku(text[i])) i++
        return i
    }

    private fun jeMezeraVRadku(c: Char) = c.isWhitespace() && c != '\n' && c != '\r'

    private fun konecHodnoty(text: String, od: Int): Int = when {
        od >= text.length -> od
        text[od] == '"' || text[od] == '\'' -> konecVUvozovkach(text, od)
        else -> konecBezUvozovek(text, od)
    }

    private fun konecVUvozovkach(text: String, od: Int): Int {
        val uvozovka = text[od]
        var i = od + 1
        while (i < text.length && text[i] != uvozovka) i += if (text[i] == '\\') 2 else 1
        return minOf(i + 1, text.length)
    }

    private fun konecBezUvozovek(text: String, od: Int): Int {
        val konec = konecSlova(text, od)
        if (text.substring(od, konec).lowercase() !in PREFIXY_TOKENU) return konec
        val token = preskocMezery(text, konec)
        return if (token < text.length && !text[token].isWhitespace()) konecSlova(text, token) else konec
    }

    /** Konec hodnoty bez uvozovek: bílý znak, nebo `,)}]` před mezerou/koncem/dalším uzavíracím znakem. */
    private fun konecSlova(text: String, od: Int): Int {
        var i = od
        while (i < text.length && !konciHodnotu(text, i)) i++
        return i
    }

    private fun konciHodnotu(text: String, i: Int): Boolean {
        val c = text[i]
        if (c.isWhitespace()) return true
        return c in UZAVIRACI && jeKonecZaUzaviracim(text.getOrNull(i + 1))
    }

    private fun jeKonecZaUzaviracim(dalsi: Char?) = dalsi == null || dalsi.isWhitespace() || dalsi in UZAVIRACI
}

/** Rychlá cesta redakce: levný test, zda text vůbec může obsahovat něco, co pravidla [Redakce] skrývají. */
internal object RychlaCesta {
    private const val ASCII_LIMIT = 0x80
    private const val SPOUSTECE = "<@=:/＝："
    private const val ZNAKY_BASE64 = "+-_"
    private const val MIN_INDEX_CISLICE = 2

    /**
     * Text bez `<`, `@`, `=`, `:` (i plnošířkových), `/`, `-----`, bez dvojice písmen následované
     * číslicí (IBAN, EIČ) a bez běhu ≥ 64 znaků base64 nemůže nic z pravidel obsahovat.
     */
    fun potrebujeRedakci(text: String): Boolean {
        var beh = 0
        for (i in text.indices) {
            val c = text[i]
            beh = if (jeZnakBase64(c)) beh + 1 else 0
            if (c in SPOUSTECE || beh >= Redakce.MIN_BASE64 || jeCislicePoDvouPismenech(text, i)) return true
        }
        return text.contains("-----")
    }

    private fun jeZnakBase64(c: Char) = (c.isLetterOrDigit() && c.code < ASCII_LIMIT) || c in ZNAKY_BASE64

    private fun jeCislicePoDvouPismenech(text: String, i: Int) =
        text[i] in '0'..'9' && i >= MIN_INDEX_CISLICE && jsouDvaPismenaPred(text, i)

    private fun jsouDvaPismenaPred(text: String, i: Int) = jePismenoAscii(text[i - 1]) && jePismenoAscii(text[i - 2])

    private fun jePismenoAscii(c: Char) = c in 'A'..'Z' || c in 'a'..'z'
}
