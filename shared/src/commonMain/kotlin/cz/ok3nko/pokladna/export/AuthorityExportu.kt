package cz.ok3nko.pokladna.export

/**
 * Je [authority] URI cizí (smí být cílem nebo zdrojem exportu)? Část před posledním `@` je uživatel (`0@host`,
 * pracovní profil, i jako `0%40host`) a nerozhoduje; prázdný host se odmítne. Vlastní je [vlastni] (= `applicationId`)
 * i `<vlastni>.*` (FileKit provider).
 */
internal fun jeCiziAuthority(authority: String?, vlastni: String): Boolean {
    val host = authority?.replace("%40", "@", ignoreCase = true)?.substringAfterLast('@')?.takeIf { it.isNotEmpty() }
        ?: return false
    return host != vlastni && !host.startsWith("$vlastni.")
}
