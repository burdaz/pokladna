package cz.ok3nko.pokladna.di

import cz.ok3nko.pokladna.core.db.chranenaDataDostupnaIos
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.core.platform.zarizeniTrezor
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.pozadi.Popredi
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.zkouska.PrepinacNedostupny
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// TODO PR D (docs/52 kap. 8): skutečná verze z CFBundleShortVersionString; do té doby konstanta (produkce na iOS je
// zakázaná, PG verzi používá jen pro uvolnění blokací).
private const val VERZE_APLIKACE_IOS = 1

/** iOS do PR B (docs/52 kap. 4.3): vždy v popředí a odemčeno; plánuje jen časovač v popředí. */
private object StavPoprediIos : StavPopredi {
    override val stav: StateFlow<Popredi> = MutableStateFlow(Popredi(viditelne = true, odemceno = true))
}

/**
 * Platformní vstupy relace na iOS (docs/32 kap. 8, docs/52 kap. 6.1, 10.1 ř. 1): trezor v Keychainu
 * (`zarizeniTrezor()`, `produkcni = true`), sonda chráněných dat pro otevření DB. **PRODUKCI na iOS drží zavřenou
 * jen `produkcePovolena = false`** (B3, BZ-16; povolí až PR C) – hlídá `PlatformaPozadiIosTest`.
 */
internal fun platformaPozadi(): PlatformaPozadi = PlatformaPozadi(
    ulozisteDb = { ulozisteDb() },
    trezor = { zarizeniTrezor() },
    hodiny = systemoveHodiny(),
    stavPopredi = StavPoprediIos,
    pozadi = PlanovacPozadiLog(),
    verzeAplikace = { VERZE_APLIKACE_IOS },
    produkcePovolena = false,
    prepinacZkousky = PrepinacNedostupny,
    chranenaDataDostupna = { chranenaDataDostupnaIos() },
)
