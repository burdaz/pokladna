package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.certifikat.AliasKlice
import cz.ok3nko.eet.transport.OVERENI_PODPISU_ODPOVEDI
import cz.ok3nko.pokladna.core.db.RezimDb

/**
 * Brána B-2, 3. vrstva v `core` (docs/28 kap. 10, [F6]): vyhodnotí se před T4, bez I/O. Při zavřené bráně `core`
 * nikdy nezavolá `vytvor(PRODUKCE)` ani podepisovač. Fáze 5 (docs/37 kap. 13) přepnula obě konstanty; produkce
 * má skutečný `ZdrojOvereniPodpisu` (tripwire `BranaB2Test.otevrenaBranaVyzadujeSkutecnyZdroj`).
 */
internal object PolitikaProstredi {
    /** [F6] Vlastní konstanta `core`; přepíná se jen spolu s `eet` (`OVERENI_PODPISU_ODPOVEDI`), fáze 5 = `true`. */
    internal const val OSTRY_PROVOZ_CORE = true

    /**
     * Produkční volání – bez parametrů brány (bz 8; Z18: `vyhodnotPro` volají jen testy), tj. **vždy bez třetího
     * parametru**. [otevrenaTest] je jen pro testy, a to výhradně přes `NastaveniFronty.branaB2OtevrenaTest`
     * (docs/37 kap. 10.3; obdoba `bezBrany` u [prodejZakazan]): kontrola Z18 zakazuje `NastaveniFronty(` s argumenty
     * mimo testy, takže produkční fronta má vždy `false`. Vlastní pravidlo CI pro tento parametr není (ke D2, op 2).
     */
    fun vyhodnot(prostredi: EetEnvironment, rezim: RezimDb, otevrenaTest: Boolean = false): Blokace? =
        vyhodnotPro(prostredi, rezim, OVERENI_PODPISU_ODPOVEDI || otevrenaTest, OSTRY_PROVOZ_CORE || otevrenaTest)

    /**
     * REQ U10-1: prodej v PRODUKCI zakázán (stejný predikát jako fronta); PLAYGROUND nikdy. [bezBrany] jen testy
     * (`HakyOtevreni.prodejBezBranyB2`), produkce vždy `false`.
     */
    fun prodejZakazan(prostredi: EetEnvironment, rezim: RezimDb, bezBrany: Boolean): Boolean =
        prostredi == EetEnvironment.PRODUKCE && !bezBrany && vyhodnot(prostredi, rezim) != null

    /** Fail-closed: jiný režim než `PLNY` a PRODUKCE bez obou bran → `PROSTREDI_NEPOVOLENO`. */
    internal fun vyhodnotPro(
        prostredi: EetEnvironment,
        rezim: RezimDb,
        branaEet: Boolean,
        branaCore: Boolean,
    ): Blokace? = when {
        rezim != RezimDb.PLNY -> Blokace.PROSTREDI_NEPOVOLENO
        prostredi == EetEnvironment.PRODUKCE && !(branaEet && branaCore) -> Blokace.PROSTREDI_NEPOVOLENO
        else -> null
    }

    /**
     * B-2 pro ověřovací zprávu (`overeni=true`, docs/20 O14 A, docs/37 Q2 A): platí stejně jako pro ostrou – při
     * zavřené bráně se v PRODUKCI `eet` nevolá vůbec; od fáze 5 smí. PLAYGROUND smí v obou režimech (`JEN_OVERENI` je
     * právě pro ověřovací zprávy, R22). Vývojářský režim ve vydané aplikaci je zrušený (docs/45): `shared` už
     * `JEN_OVERENI` nepovoluje, tady zůstává kvůli schématu a testům `core`.
     */
    fun overeniPovoleno(prostredi: EetEnvironment): Boolean =
        overeniPovolenoPro(prostredi, OVERENI_PODPISU_ODPOVEDI, OSTRY_PROVOZ_CORE)

    /** Jen testy (viz [vyhodnotPro]). */
    internal fun overeniPovolenoPro(prostredi: EetEnvironment, branaEet: Boolean, branaCore: Boolean): Boolean =
        prostredi != EetEnvironment.PRODUKCE || (branaEet && branaCore)

    /**
     * QR platba v PRODUKCI: zapnutá rozhodnutím autora 19. 12. 2026 (po ručním skenu v bankovní aplikaci, docs/36
     * kap. 1.1, docs/12). Konstanta zůstává jako vypínač: při `false` nová rezervace v PRODUKCI skončí
     * `ProstrediNepovoleno` (UI pak ukáže `NedostupnaVProdukci`).
     */
    internal const val QR_V_PRODUKCI = true

    /**
     * Nová QR rezervace v [prostredi] zakázána (jen při vypnutém [QR_V_PRODUKCI]) → `rezervujQr` vrátí
     * `ProstrediNepovoleno`, nic se nezapíše. PLAYGROUND nikdy. Existující rezervace (Zaplaceno, zaevidování propadlé
     * QR, zrušení, odmítnutí) se zákaz netýká – vypnutí QR nesmí zablokovat zaplacenou platbu.
     * [qrVProdukci] jen testy (`HakyOtevreni.qrVProdukci`), produkce vždy `null` = hodnota [QR_V_PRODUKCI].
     */
    fun qrZakazano(prostredi: EetEnvironment, qrVProdukci: Boolean? = null): Boolean =
        qrZakazanoPro(prostredi, qrVProdukci ?: QR_V_PRODUKCI)

    /** Jen testy (viz [qrZakazano]). */
    internal fun qrZakazanoPro(prostredi: EetEnvironment, qrVProdukci: Boolean): Boolean =
        prostredi == EetEnvironment.PRODUKCE && !qrVProdukci

    /**
     * Alias certifikátu odpovídá prostředí DB a certifikátu (D12, bz 6; review po merge PR 6): přesný tvar
     * `AliasKlice` (prefix prostředí + otisk16) svázaný s otiskem certifikátu, `alias == AliasKlice.pro(prostredi,
     * otisk)`. Literály prefixů jen v `AliasKlice.kt` (kontrola-klice K6). Otisk mimo tvar 64 malé hex → `false`
     * (fail-closed; schéma ho jinak nepustí).
     */
    fun aliasOdpovida(alias: String, otiskSha256: String, prostredi: EetEnvironment): Boolean =
        OTISK.matches(otiskSha256) && alias == AliasKlice.pro(prostredi, otiskSha256)

    private val OTISK = Regex("[0-9a-f]{64}")
}
