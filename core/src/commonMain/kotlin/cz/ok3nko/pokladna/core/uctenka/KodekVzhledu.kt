package cz.ok3nko.pokladna.core.uctenka

/**
 * Formát uložení vlastního textu účtenky v tabulce `nastaveni` (docs/51 kap. 4.2). **Totální**: [dekodujText] vrací
 * `null` pro cokoli, co není platná hodnota, a nikdy nehází; délka se ověří před jakýmkoli rozebíráním.
 *
 * Hodnota: `T1` a pro každý odstavec `;<V><B><Z><n>:<text>`, kde V ∈ `S M L`, B ∈ `0 1`, Z ∈ `L C R`, n = 1–3 číslice
 * bez znaménka a bez úvodní nuly (počet UTF-16 jednotek textu, nejvýš 200). `T1` bez odstavců = výslovně prázdný text.
 * Neznámá verze (`T2` …) se potichu zahodí. Text smí obsahovat jen [ZnakyUctenky] (i `;` a `:`, délku určuje n).
 */
object KodekVzhledu {
    /** Největší povolená délka hodnoty textu (UTF-16 jednotek). */
    const val MAX_DELKA_TEXTU = 2048

    private const val VERZE = "T1"
    private const val DELKA_CISLA = 3
    private const val MIN_ZA_STREDNIKEM = 5

    /** Zakóduje [odstavce]; volající je předem ověřil ([ValidaceVzhledu.odstavce]). */
    fun zakodujText(odstavce: List<OdstavecTextu>): String = buildString {
        append(VERZE)
        for (o in odstavce) {
            append(';')
            append(o.velikost.name)
            append(if (o.tucne) '1' else '0')
            append(
                when (o.zarovnani) {
                    Zarovnani.VLEVO -> 'L'
                    Zarovnani.STRED -> 'C'
                    Zarovnani.VPRAVO -> 'R'
                },
            )
            append(o.text.length)
            append(':')
            append(o.text)
        }
    }

    /** Odstavce z uložené hodnoty, nebo `null` (neplatná, příliš dlouhá, neznámá verze, mimo limity [misto]). */
    fun dekodujText(s: String, misto: MistoTextu = MistoTextu.KONEC): List<OdstavecTextu>? {
        if (s.length > MAX_DELKA_TEXTU) return null
        return try {
            dekoduj(s, misto)
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            null // pojistka: kodek nesmí shodit čtení účtenky (CancellationException tu nevzniká, kód nesuspenduje)
        }
    }

    @Suppress("ReturnCount", "CyclomaticComplexMethod") // rozebírání pevného formátu, každá odchylka = null
    private fun dekoduj(s: String, misto: MistoTextu): List<OdstavecTextu>? {
        if (!s.startsWith(VERZE)) return null
        val vysledek = mutableListOf<OdstavecTextu>()
        var i = VERZE.length
        while (i < s.length) {
            // za `;` musí být aspoň V, B, Z, jedna číslice a `:`
            if (s[i++] != ';' || i + MIN_ZA_STREDNIKEM > s.length) return null
            val velikost = when (s[i++]) {
                'S' -> VelikostTextu.S
                'M' -> VelikostTextu.M
                'L' -> VelikostTextu.L
                else -> return null
            }
            val tucne = when (s[i++]) {
                '0' -> false
                '1' -> true
                else -> return null
            }
            val zarovnani = when (s[i++]) {
                'L' -> Zarovnani.VLEVO
                'C' -> Zarovnani.STRED
                'R' -> Zarovnani.VPRAVO
                else -> return null
            }
            val zacatek = i
            while (i < s.length && s[i] in '0'..'9' && i - zacatek < DELKA_CISLA) i++
            if (i == zacatek || s[zacatek] == '0') return null
            if (i >= s.length || s[i] != ':') return null
            val n = s.substring(zacatek, i).toInt()
            i++ // ':'
            if (n > ChybaVzhledu.MAX_ODSTAVEC || i + n > s.length) return null
            val text = s.substring(i, i + n)
            i += n
            if (!text.all { ZnakyUctenky.povolen(it.code) } || ValidaceVzhledu.normalizujText(text) != text) return null
            vysledek += OdstavecTextu(text, velikost, tucne, zarovnani)
            if (vysledek.size > misto.maxOdstavcu) return null
        }
        return vysledek.takeIf { ValidaceVzhledu.limityOk(it, misto) }
    }
}
