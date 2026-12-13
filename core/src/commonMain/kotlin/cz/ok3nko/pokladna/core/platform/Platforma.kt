package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment

/**
 * Platformní rozhraní, která implementuje `shared` (docs/16 kap. 3.4, docs/22 kap. 2.2).
 * V PR 2b jen v rozsahu kroku 1a otevření; stav řady a aliasy přidá PR 2c (aditivně).
 */

/** Hodiny: [ted] = epoch sekundy (čas tržeb, auditu), [monotonicMs] = monotónní milisekundy (měření). */
interface Hodiny {
    fun ted(): Long
    fun monotonicMs(): Long
}

/** iOS `errSecInteractionNotAllowed`: Keychain před prvním odemčením (docs/16 kap. 3.5 krok 1, N-1). */
const val ERR_SEC_INTERACTION_NOT_ALLOWED: Int = -25308

/** Výsledek čtení z Keystore/Keychain (ThisDeviceOnly, mimo DB a zálohu, N-2). */
sealed interface Trezor<out T> {
    /** `toString` bez hodnoty: značka instalace ani alias nepatří do logu (docs/22 kap. 2.1, bz N-d). */
    data class Nalezeno<T>(val hodnota: T) : Trezor<T> {
        override fun toString(): String = "Nalezeno(***)"
    }

    data object Chybi : Trezor<Nothing>

    data class Nedostupny(val kod: Int) : Trezor<Nothing>
}

/**
 * Značka instalace pro prostředí (docs/16 kap. 6.6.1, docs/22 kap. 2.2). Smlouva pro PR 7:
 * - [znackaInstalace] při více aliasech vrátí nejnovější, nebo [Trezor.Chybi]; **nikdy výjimku**;
 *   iOS před prvním odemčením [Trezor.Nedostupny] s kódem [ERR_SEC_INTERACTION_NOT_ALLOWED];
 * - [ulozZnackuInstalace] **nahradí** předchozí značku prostředí (Android: založí
 *   `eet-instalace-{prostredi}-{uuid}`, ostatní `eet-instalace-{prostredi}-*` smaže); `false` = nezapsáno.
 *
 * PR 2b čte jen [znackaInstalace] (krok 1a: dostupnost). Zápis značky a stav řady (`stavyRady`,
 * `ulozStavRady`, `existujeAlias`, docs/22 kap. 2.2 [Q5 A]) přidá PR 2c s detekcí klonu.
 */
interface ZarizeniTrezor {
    fun znackaInstalace(prostredi: EetEnvironment): Trezor<String>
    fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean
}
