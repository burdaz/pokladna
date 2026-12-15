package cz.ok3nko.eet.crypto

/** Druh chyby podpisu (docs/20 kap. 3.3, docs/16 D-f, N14). */
enum class DruhChybyPodpisu {
    /** Klíč je dočasně nedostupný (iOS −25308 / chráněná data nedostupná, Android `isTransientFailure` na API 33+). */
    KLIC_DOCASNE_NEDOSTUPNY,

    /** Klíč v úložišti chybí (alias, −25300, `ERROR_KEY_DOES_NOT_EXIST`). Nic se nemaže, jen blokuje (PR 4). */
    KLIC_CHYBI,

    /** Jiná chyba podpisu. */
    PODPIS,
}

/**
 * Typovaná chyba podpisu (docs/20 kap. 2, 3.3). Jediná výjimka, kterou smí vyhodit [EetSigner.sign].
 *
 * Text nikdy neobsahuje klíč, heslo, certifikát, SignedInfo, Data, EIČ, alias ani `message` cizí výjimky;
 * `cause` je vždy null (O7 A).
 *
 * @param platformniKod OSStatus (iOS) nebo `numericErrorCode` (Android 33+), jinak null.
 * @param puvod `simpleName` řetězce příčin; uloží se po masce [PuvodChyby.maska].
 */
class EetPodpisException(val druh: DruhChybyPodpisu, val platformniKod: Long?, puvod: String) :
    Exception("Podpis: $druh, kód ${platformniKod ?: "-"}, ${PuvodChyby.maska(puvod)}") {
    /** `simpleName` řetězce příčin, jen znaky `[A-Za-z0-9_$<.]`, max. 120 znaků. */
    val puvod: String = PuvodChyby.maska(puvod)
}

/**
 * Bezpečný popis původu výjimky bez `message` (docs/20 kap. 2, 3.2 `popisSite`, 3.3). Veřejný od PR 4b: výpisy
 * chyb v `shared` (diagnostika) jen přes [z], nikdy `message` (docs/31 kap. 4.5, CI `kontrola-klice.sh` pravidlo 4).
 */
object PuvodChyby {
    const val MAX_UROVNI = 3
    const val MAX_DELKA = 120

    /** Ponechá jen znaky `[A-Za-z0-9_$<.]` a zkrátí na [MAX_DELKA]. */
    fun maska(s: String): String = buildString(minOf(s.length, MAX_DELKA)) {
        for (c in s) {
            if (length >= MAX_DELKA) break
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '_' || c == '$' || c == '<' || c == '.') {
                append(c)
            }
        }
    }

    /** Výjimka a nejvýš [MAX_UROVNI] − 1 příčin (počet úrovní chrání i proti cyklu v `cause`). */
    fun retez(e: Throwable): List<Throwable> {
        val out = ArrayList<Throwable>(MAX_UROVNI)
        var t: Throwable? = e
        while (t != null && out.size < MAX_UROVNI) {
            out += t
            t = t.cause
        }
        return out
    }

    /** `simpleName` řetězce příčin oddělené `<` (např. `IOException<SocketException`), po masce. */
    fun z(e: Throwable): String = maska(retez(e).joinToString("<") { it::class.simpleName ?: "Anonymni" })
}
