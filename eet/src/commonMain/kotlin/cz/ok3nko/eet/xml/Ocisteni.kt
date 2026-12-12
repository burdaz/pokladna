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
     * 1. řídicí znaky (C0, DEL, C1), bidi a formátovací znaky (Cf, včetně tagových U+E0000–E007F),
     *    U+2028/2029, U+FEFF a osamocené surrogáty nahradí mezerou;
     * 2. sloučí běhy mezer a ořízne okraje;
     * 3. zkrátí na [limit] kódových bodů (pár surrogátů nikdy nerozdělí); výsledek nekončí mezerou.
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
            val nahradit = if (par) tagovyZnak(c, s[i + 1]) else nahraditMezerou(c)
            i += if (par) 2 else 1
            if (nahradit || c == ' ') {
                mezera = sb.isNotEmpty()
                continue
            }
            if (mezera) {
                // mezera jen tehdy, když se za ni vejde ještě tento znak
                if (kodoveBody + 2 > limit) break
                sb.append(' ')
                kodoveBody++
                mezera = false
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

    /**
     * Explicitní rozsahy místo `CharCategory.FORMAT`, aby chování nezáviselo na verzi Unicode
     * v JVM a K/N: C0, DEL, C1, U+00AD, U+061C, U+180E, U+200B–200F, U+2028–202E, U+2060–206F,
     * U+FEFF, U+FFF9–FFFB a osamocené surrogáty (pár se ošetří v [tagovyZnak]).
     */
    private fun nahraditMezerou(c: Char): Boolean {
        val k = c.code
        return k < 0x20 || k in 0x7F..0x9F ||
            k == 0x00AD || k == 0x061C || k == 0x180E ||
            k in 0x200B..0x200F || k in 0x2028..0x202E || k in 0x2060..0x206F ||
            k == 0xFEFF || k in 0xFFF9..0xFFFB ||
            c.isSurrogate()
    }

    /** Tagové znaky U+E0000–E007F (Cf), zapsané párem surrogátů U+DB40 U+DC00–DC7F. */
    private fun tagovyZnak(high: Char, low: Char): Boolean = high.code == 0xDB40 && low.code in 0xDC00..0xDC7F
}
