package cz.ok3nko.pokladna.potvrzeni

private const val MAX_TEXT_FS = 200

/**
 * Prostý text varování FS pro zobrazení: odstraní řídicí znaky (Cc) a formátovací znaky (Cf – např. bidi, nulové
 * šířky), konce řádků nahradí mezerou, sloučí mezery a zkrátí na 200 znaků. Text FS je nedůvěryhodný vstup.
 */
fun ocistiTextFs(text: String): String {
    val bezRidicich = buildString {
        for (ch in text) {
            when {
                ch == '\n' || ch == '\r' || ch == '\t' -> append(' ')
                ch.category == CharCategory.CONTROL || ch.category == CharCategory.FORMAT -> Unit
                else -> append(ch)
            }
        }
    }
    return bezRidicich.replace(Regex(" {2,}"), " ").trim().take(MAX_TEXT_FS)
}
