package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.prostredi.Provoz

// Výběr platformních služeb podle provozu (docs/45 kap. 3.1, 3.2) jako čistá funkce, aby šla testovat na hostiteli
// bez Androidu; `platformaPozadi` podle ní jen vytvoří skutečné objekty.

/** Adresář DB v `noBackupFilesDir`: ostrá evidence `pokladna`, zkouška `zkouska`. */
internal enum class AdresarDb { POKLADNA, ZKOUSKA }

/** Trezor: skutečný trezor zařízení (jen hlavní proces), nebo náhrada bez podpory (zkouška). */
internal enum class VolbaTrezoru { ZARIZENI_V_HLAVNIM_PROCESU, NEPODPOROVANY }

/** Plánovač práce na pozadí: WorkManager, nebo jen log bez práce (zkouška). */
internal enum class VolbaPlanovace { WORK_MANAGER, LOG }

/** Zdroj stavu popředí: `ProcessLifecycleOwner` (hlavní proces), nebo Activity zkoušky. */
internal enum class VolbaPopredi { PROCESS_LIFECYCLE, ACTIVITY }

internal data class VolbaPlatformy(
    val adresarDb: AdresarDb,
    val trezor: VolbaTrezoru,
    val planovac: VolbaPlanovace,
    val popredi: VolbaPopredi,
    val produkcePovolena: Boolean,
)

/** Vyčerpávající `when`: nový provoz bez výběru se nepřeloží. PRODUKCE se povolí jen v ostrém provozu. */
internal fun volbaPlatformy(provoz: Provoz): VolbaPlatformy = when (provoz) {
    Provoz.VYVOJ, Provoz.OSTRY -> VolbaPlatformy(
        adresarDb = AdresarDb.POKLADNA,
        trezor = VolbaTrezoru.ZARIZENI_V_HLAVNIM_PROCESU,
        planovac = VolbaPlanovace.WORK_MANAGER,
        popredi = VolbaPopredi.PROCESS_LIFECYCLE,
        produkcePovolena = provoz == Provoz.OSTRY,
    )

    Provoz.ZKUSEBNI -> VolbaPlatformy(
        adresarDb = AdresarDb.ZKOUSKA,
        trezor = VolbaTrezoru.NEPODPOROVANY,
        planovac = VolbaPlanovace.LOG,
        popredi = VolbaPopredi.ACTIVITY,
        produkcePovolena = false,
    )
}
