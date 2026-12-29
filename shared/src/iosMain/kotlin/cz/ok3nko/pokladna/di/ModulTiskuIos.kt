package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.pozadi.IdleTimerIos
import cz.ok3nko.pokladna.printing.BleTransport
import cz.ok3nko.pokladna.printing.CentralBluetooth
import cz.ok3nko.pokladna.printing.KreslicRastruIos
import cz.ok3nko.pokladna.printing.PlatformaBleIos
import cz.ok3nko.pokladna.printing.StavBluetoothIos
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.TransportTisku
import cz.ok3nko.pokladna.printing.UlozisteTiskarny
import cz.ok3nko.pokladna.printing.UlozisteTiskarnyIos
import cz.ok3nko.pokladna.printing.VydavatelTiskuJadro
import cz.ok3nko.pokladna.printing.ZamekTiskuIos
import cz.ok3nko.pokladna.printing.centralProcesu
import cz.ok3nko.pokladna.printing.nactiTextyZkusebniStranky
import cz.ok3nko.pokladna.printing.zamekTiskuProcesu
import cz.ok3nko.pokladna.uctenka.ZdrojTextuUctenky
import org.koin.core.module.Module
import org.koin.dsl.module
import platform.Foundation.NSBundle

/**
 * Tisk na iPhonu (docs/53 kap. 6.2): jen BLE, jen v grafu `Povoleno`. Sestavení CoreBluetooth nepoužije, centrál
 * vznikne až po akci obsluhy.
 */
internal fun modulTiskuIos(
    central: CentralBluetooth = centralProcesu,
    platforma: (Logger?) -> PlatformaBleIos = { PlatformaBleIos(central, it) },
    uloziste: (Logger?) -> UlozisteTiskarny = { UlozisteTiskarnyIos(logger = it) },
): Module = module {
    single {
        val logger = getOrNull<Logger>()
        val transporty = listOf<TransportTisku>(BleTransport(platforma(logger), logger))
        val ulozene = uloziste(logger)
        val jadro = get<ZdrojJadra>()
        val texty = get<ZdrojTextuUctenky>()
        TiskPlatformy(
            sluzba = TiskovaSluzba(
                transporty = transporty,
                uloziste = ulozene,
                zamek = ZamekTiskuIos(zamekTiskuProcesu, IdleTimerIos::tisk),
                kreslic = KreslicRastruIos(),
                vydavatel = VydavatelTiskuJadro(jadro) { texty.nacti() },
                podminky = StavBluetoothIos(central),
                textyStranky = { nactiTextyZkusebniStranky(nazevVerzeIos()) },
                // scope grafu: tisk zkoušky skončí s ní, jinak by dál držel tiskárnu (docs/56)
                scope = get(NAZEV_SCOPE_APLIKACE),
                logger = logger,
            ),
            uloziste = ulozene,
            transporty = transporty,
        )
    }
}

/** `CFBundleShortVersionString` pro zkušební stránku. */
private fun nazevVerzeIos(): String =
    NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String ?: ""
