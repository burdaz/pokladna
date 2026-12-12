package cz.ok3nko.eet.xml

/**
 * Očištění textů ze sítě (faultstring, text Chyby a Varování, POK, UUID, transaction id)
 * před uložením a zobrazením – docs/18, kap. 3.6.
 */
internal object Ocisteni {

    const val LIMIT_TEXT = 300
    const val LIMIT_FAULTCODE = 100
    const val LIMIT_POPIS = 200
    const val LIMIT_ID = 64

    /**
     * Volný text (faultstring, text Chyby a Varování, popis):
     * 1. řídicí znaky (C0, DEL, C1), bidi a formátovací znaky, U+2028/2029, U+FEFF a osamocené
     *    surrogáty nahradí mezerou;
     * 2. sloučí běhy mezer a ořízne okraje;
     * 3. zkrátí na [limit] kódových bodů (pár surrogátů nikdy nerozdělí).
     *
     * Pro hodnoty, které se porovnávají (UUID, POK, transaction id), je [identifikator].
     */
    fun text(s: String, limit: Int): String {
        val sb = StringBuilder(minOf(s.length, limit * 2 + 2))
        var kodoveBody = 0
        var mezera = false
        var i = 0
        while (i < s.length && kodoveBody < limit) {
            val c = s[i]
            val par = c.isHighSurrogate() && i + 1 < s.length && s[i + 1].isLowSurrogate()
            val nahradit = if (par) false else nahraditMezerou(c)
            i += if (par) 2 else 1
            if (nahradit || c == ' ') {
                mezera = sb.isNotEmpty()
                continue
            }
            if (mezera) {
                sb.append(' ')
                kodoveBody++
                mezera = false
                if (kodoveBody >= limit) break
            }
            sb.append(c)
            if (par) sb.append(s[i - 1])
            kodoveBody++
        }
        return sb.toString()
    }

    /**
     * Identifikátor ze sítě (`uuid_zpravy`, POK, X-Global-Transaction-Id), docs/18, kap. 3.3 a 3.6.
     *
     * Hodnotu nesmí změnit tak, aby se shodovala s jinou (odeslaným UUID, platným POK): ořízne jen
     * XML whitespace `[ \t\r\n]` na okrajích, nic nezahazuje ani neslučuje a každý kódový bod mimo
     * tisknutelné ASCII (0x20–0x7E) nahradí znakem `?`. Pak zkrátí na [limit] znaků.
     */
    fun identifikator(s: String, limit: Int = LIMIT_ID): String {
        var od = 0
        var po = s.length
        while (od < po && isXmlWs(s[od])) od++
        while (po > od && isXmlWs(s[po - 1])) po--
        val sb = StringBuilder(minOf(po - od, limit))
        var i = od
        while (i < po && sb.length < limit) {
            val c = s[i]
            val par = c.isHighSurrogate() && i + 1 < po && s[i + 1].isLowSurrogate()
            sb.append(if (c.code in 0x20..0x7E) c else '?')
            i += if (par) 2 else 1
        }
        return sb.toString()
    }

    /** [identifikator]; null zůstane null a prázdný výsledek je null. */
    fun id(s: String?): String? = s?.let { identifikator(it) }?.ifEmpty { null }

    private fun isXmlWs(c: Char) = c == ' ' || c == '\t' || c == '\r' || c == '\n'

    private fun nahraditMezerou(c: Char): Boolean {
        val k = c.code
        return k < 0x20 || k in 0x7F..0x9F ||
            k == 0x061C || k in 0x200B..0x200F || k in 0x202A..0x202E || k in 0x2066..0x2069 ||
            k == 0x2028 || k == 0x2029 || k == 0xFEFF ||
            c.isSurrogate() // osamocený (pár se ošetří dřív)
    }
}
