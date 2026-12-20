package cz.ok3nko.pokladna.core.konfigurace

/**
 * Stav klíče aktivního certifikátu v tomto telefonu (`PokladnaCore.stavKliceCertifikatu`): jen čtení trezoru
 * (`existujeAlias`, bez načtení klíče); nic se nepodepisuje ani nezapisuje.
 */
enum class StavKlice {
    /** Klíč pod aliasem aktivního certifikátu v trezoru tohoto telefonu je (a patří této instalaci). */
    POUZITELNY,

    /** Záznam aktivního certifikátu v DB je, klíč v trezoru tohoto telefonu ne (běžné po obnově na novém telefonu). */
    CHYBI,

    /** V DB není žádný aktivní certifikát. */
    BEZ_CERTIFIKATU,

    /** Trezor ani DB se nepodařilo přečíst: stav klíče není znám (nic se z toho nesmí vyvozovat). */
    NEZJISTENO,

    /** Platforma trezor nemá (iOS do fáze „iOS release“, zkušební proces): stav se nezjišťuje a nic se nehlásí. */
    NEPODPOROVANO,
}
