package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment

/**
 * Přístup trezoru iOS ke Keychainu (docs/52 kap. 2.1, Q3 A). Rozhraní je v `core`, aby testy `core` mohly podvrhnout
 * chybové kódy (fake); systémovou implementaci dává most [KeychainTrezoruSystem] nad zúženým adaptérem
 * `PolozkyKeychainu` v `eet` (jediné místo, kde se nastavují atributy Keychainu). Odložené účty vznikají jen přes
 * [odlozStav]. Mazání rozhraní nemá.
 */
internal interface KeychainTrezoru {
    enum class Ucet { ZNACKA, STAV }

    sealed interface Cteni {
        /** Delší než `maxBajtu` = nejvýš `maxBajtu + 1` bajtů (volající pozná překročení). */
        class Data(val bajty: ByteArray) : Cteni {
            override fun toString(): String = "Data(${bajty.size} B)"
        }

        data object Chybi : Cteni

        data class Chyba(val osStatus: Int) : Cteni
    }

    fun cti(p: EetEnvironment, ucet: Ucet, maxBajtu: Int): Cteni

    /** OSStatus (0 = zapsáno a atributy ověřené). */
    fun zapis(p: EetEnvironment, ucet: Ucet, data: ByteArray): Int

    /** `stav` → první volný `stav.vadny-<s>`, `-1` … `-1000`; kolize řeší jen adaptér, výsledek jeden. */
    fun odlozStav(p: EetEnvironment, epochS: Long): Odlozeni

    sealed interface Odlozeni {
        data object Ok : Odlozeni

        data object VsechnaJmenaObsazena : Odlozeni

        data class Chyba(val osStatus: Int) : Odlozeni
    }
}
