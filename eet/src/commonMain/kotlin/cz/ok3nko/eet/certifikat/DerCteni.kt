package cz.ok3nko.eet.certifikat

/**
 * Nejvyšší délka DER pokladního (leaf) certifikátu v B (docs/31 kap. 2.3). Base64 certifikátu jde do
 * `wsse:BinarySecurityToken`; s režií obálky (≈ 3 154 B) a Daty se zpráva vejde do limitu 12 000 B
 * (`LimitDerObalkyTest`).
 */
const val MAX_DER_CERTIFIKATU_B: Int = 6_000

/** Nejvyšší délka DER certifikátu z řetězce `.p12` (CA) v B; shodně s CHECK `certifikat.der` v DB. */
const val MAX_DER_CA_B: Int = 8_192

/**
 * Strukturální parser X.509 v DER (E7, docs/31 kap. 2). Čistý Kotlin, stejné chování na všech platformách.
 *
 * Kontroluje jen strukturu DER a RFC 5280 (kap. 2.2), pro leaf i CA stejně. Pravidla pokladního certifikátu
 * (RSA a velikost klíče, keyUsage, basicConstraints, neznámá kritická rozšíření) kontroluje [KontrolaLeaf],
 * podpisy řetězce ani čas vůči hodinám se nekontrolují.
 */
object DerCteni {

    /**
     * Přečte certifikát. **Nikdy nehází:** typovaná chyba s offsetem, chyba vlastního kódu (každá `Exception`)
     * → [ChybaDer.INTERNI]. `Error` propadne (OOM a podobně).
     *
     * @param max nejvyšší přijatá délka (typicky [MAX_DER_CERTIFIKATU_B] nebo [MAX_DER_CA_B]); `max` nad
     *   [MAX_DER_CA_B] → [ChybaDer.PRILIS_VELKY].
     */
    fun certifikat(der: ByteArray, max: Int): VysledekDer = try {
        when {
            der.isEmpty() -> VysledekDer.Chyba(ChybaDer.PRAZDNY, 0)
            max > MAX_DER_CA_B || der.size > max -> VysledekDer.Chyba(ChybaDer.PRILIS_VELKY, 0)
            else -> VysledekDer.Ok(CteniX509(der.copyOf()).precti())
        }
    } catch (e: DerVyjimka) {
        VysledekDer.Chyba(e.chyba, e.offset)
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        // Pojistka: chyba parseru (index mimo rozsah a podobně) nesmí vyletět ven; testy INTERNI zakazují.
        // Výjimka se nikam nevypisuje (mohla by nést část vstupu).
        VysledekDer.Chyba(ChybaDer.INTERNI, -1)
    }
}

/** Výsledek [DerCteni.certifikat]. */
sealed interface VysledekDer {
    class Ok(val udaje: X509Udaje) : VysledekDer {
        override fun toString(): String = "Ok($udaje)"
    }

    /** @param offset pozice v DER, kde chyba nastala (−1 u [ChybaDer.INTERNI]). Smí se logovat. */
    data class Chyba(val duvod: ChybaDer, val offset: Int) : VysledekDer
}

/** Důvod odmítnutí DER (docs/31 kap. 2.2). */
enum class ChybaDer {
    PRAZDNY,
    PRILIS_VELKY,
    ORIZNUTY,
    NADBYTECNA_DATA,
    NENI_DER,
    NEOCEKAVANY_TAG,
    HLOUBKA,
    LIMIT_POCTU,
    VERZE,
    OID,
    CAS,
    RETEZEC,
    ROZSIRENI_DUPLICITNI,
    ALGORITMUS_NESHODA,

    /** Chyba parseru, ne vstupu (pojistka). Testy ji zakazují. */
    INTERNI,
}
