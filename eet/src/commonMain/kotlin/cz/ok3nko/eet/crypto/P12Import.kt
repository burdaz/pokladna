package cz.ok3nko.eet.crypto

/**
 * Nejvyšší přijatá velikost `.p12` (docs/31 kap. 4.2): omezí jen velikost struktur. **Počet iterací PKCS#12
 * (PBKDF, CVE-2026-13586) neomezuje** – import proto běží mimo hlavní vlákno; neomezený počet iterací je
 * přijaté riziko.
 */
const val MAX_P12_B: Int = 64 * 1024

/**
 * Načtení pokladního `.p12` (docs/31 kap. 4.1, E9). CA EET vydává legacy PKCS#12 (RC2-40 + 3DES).
 *
 * - BLOKUJÍCÍ a výpočetně náročné (iterace PBKDF): volat mimo hlavní vlákno (`Dispatchers.Default`);
 * - [heslo] se po použití **vynuluje** (i při chybě) – volající si ho nesmí dál držet;
 * - nad [MAX_P12_B] → [ChybaP12.PRILIS_VELKY] bez otevření;
 * - právě jeden privátní klíč, jinak [ChybaP12.BEZ_KLICE] / [ChybaP12.VICE_KLICU];
 * - chyby bez obsahu (docs/31 kap. 4.5): jen druh, platformní kód a [PuvodChyby.z].
 */
expect object P12Import {
    fun nacti(p12: ByteArray, heslo: CharArray): VysledekNacteni
}

/** Výsledek [P12Import.nacti]. */
sealed interface VysledekNacteni {
    /** Načteno; volající [NactenyP12] zavře ([NactenyP12.close]). */
    class Ok(val p12: NactenyP12) : VysledekNacteni {
        override fun toString(): String = "Ok($p12)"
    }

    /**
     * @param platformniKod OSStatus (iOS), jinak null.
     * @param puvod `simpleName` řetězce příčin ([PuvodChyby.z]), bez `message`.
     */
    data class Chyba(val druh: ChybaP12, val platformniKod: Long?, val puvod: String) : VysledekNacteni
}

/** Druh chyby načtení `.p12` (docs/31 kap. 7). */
enum class ChybaP12 {
    PRILIS_VELKY,

    /** Špatné heslo nebo soubor, který není PKCS#12 (Android/JVM je neodliší; iOS −25293/−25264). */
    HESLO_NEBO_SOUBOR,

    /** Poškozený soubor (iOS −26275). */
    POSKOZENY,
    BEZ_KLICE,
    VICE_KLICU,
    BEZ_CERTIFIKATU,

    /** Jiná chyba platformy. */
    PLATFORMA,
}

/** Rozdělí certifikáty `.p12` na ostatní bez leaf a bez duplicit (pořadí zachová). */
internal fun ostatniBezLeaf(leaf: ByteArray, vsechny: List<ByteArray>): List<ByteArray> {
    val out = ArrayList<ByteArray>(vsechny.size)
    for (c in vsechny) {
        if (c.contentEquals(leaf) || out.any { it.contentEquals(c) }) continue
        out += c.copyOf()
    }
    return out
}
