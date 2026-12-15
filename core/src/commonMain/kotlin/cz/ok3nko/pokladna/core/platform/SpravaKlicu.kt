package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.OverenyCertifikat
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.crypto.OvereniKlice
import cz.ok3nko.eet.crypto.UlozeniKlice

/**
 * Úložiště klíčů pro import certifikátu (docs/31 kap. 5.1 [C1 A]): implementuje `shared`
 * (`SpravaKlicuPlatforma` nad `KlicoveUloziste` z `eet`), `core` volání obalí ([cz.ok3nko.pokladna.core.konfigurace]).
 *
 * Metody jsou BLOKUJÍCÍ (AndroidKeyStore = IPC, Keychain) – `core` je volá na `Dispatchers.IO`. Výsledky nesou jen
 * druh a kód chyby, nikdy obsah výjimky (docs/31 kap. 4.5).
 */
interface SpravaKlicu {
    /** Uloží klíč z [p12] pod [OverenyCertifikat.alias] (docs/31 kap. 4.1.1); [p12] zavírá volající. */
    fun uloz(overeny: OverenyCertifikat, p12: NactenyP12, instalace: String): UlozeniKlice

    /** Uložený klíč pod [alias] odpovídá [certifikatDer] a podepisuje (n, e + zkušební podpis); nic nemaže. */
    fun overUlozeny(prostredi: EetEnvironment, alias: String, certifikatDer: ByteArray): OvereniKlice

    /** Smaže klíč pod [alias] (idempotentní); `false` = nesmazáno. */
    fun smaz(prostredi: EetEnvironment, alias: String): Boolean

    /**
     * Aliasy zapsané v tomto běhu procesu: úklid klíčů je nikdy nemaže (docs/31 kap. 5.2 krok 7, kap. 14;
     * [ODCHYLKA docs/31 kap. 5.1] rozhraní je o tuto metodu rozšířené, úklid [C8 A] ji potřebuje).
     */
    fun zapsaneVTomtoBehu(): Set<String>
}
