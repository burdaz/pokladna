package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.transport.OVERENI_PODPISU_ODPOVEDI
import cz.ok3nko.pokladna.core.db.RezimDb

/**
 * Brána B-2, 3. vrstva v `core` (docs/28 kap. 10, [F6]): vyhodnotí se před T4, bez I/O. `core` nikdy nezavolá
 * `vytvor(PRODUKCE)` ani podepisovač, dokud je brána zavřená. Fáze 5 přepíná obě konstanty a dodá skutečný
 * `ZdrojOvereniPodpisu` (tripwire `BranaB2VazbaTest`).
 */
internal object PolitikaProstredi {
    /** [F6] Vlastní konstanta `core`; fáze 5 přepíná spolu s `eet` (`OVERENI_PODPISU_ODPOVEDI`). */
    internal const val OSTRY_PROVOZ_CORE = false

    /** Produkční volání – bez parametrů brány (bz 8; Z18: `vyhodnotPro` volají jen testy). */
    fun vyhodnot(prostredi: EetEnvironment, rezim: RezimDb): Blokace? =
        vyhodnotPro(prostredi, rezim, OVERENI_PODPISU_ODPOVEDI, OSTRY_PROVOZ_CORE)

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

    /** Prefix aliasu certifikátu podle prostředí DB (D12, bz 6). */
    fun aliasOdpovida(alias: String, prostredi: EetEnvironment): Boolean = when (prostredi) {
        EetEnvironment.PLAYGROUND -> alias.startsWith("eet-pg-")
        EetEnvironment.PRODUKCE -> alias.startsWith("eet-prod-")
    }
}
