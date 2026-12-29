package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.ZnackaZkousky
import cz.ok3nko.pokladna.core.db.chranenaDataDostupnaIos
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.core.db.ulozisteZnackyZkousky
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.NepodporovanyTrezor
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.core.platform.zarizeniTrezor
import cz.ok3nko.pokladna.pozadi.NezhasinaniDisplejeIos
import cz.ok3nko.pokladna.pozadi.OznameniEvidenceIosSystem
import cz.ok3nko.pokladna.pozadi.PlanovacBgTask
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.pozadi.PlanovacUlohIosSystem
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.pozadi.StavPoprediIos
import cz.ok3nko.pokladna.pozadi.StavPozadiIos
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import cz.ok3nko.pokladna.zkouska.EvidenceZkouskyCore
import cz.ok3nko.pokladna.zkouska.OperaceZkouskyIos
import cz.ok3nko.pokladna.zkouska.PrepinacNedostupny
import cz.ok3nko.pokladna.zkouska.PrepinacZkouskyOstry
import cz.ok3nko.pokladna.zkouska.ZkusebniBeh
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.mp.KoinPlatform
import platform.Foundation.NSBundle

/** Neznámá verze: obnova kontrolu „záloha z novější verze“ přeskočí a blokace „po aktualizaci“ se neuvolní. */
private const val VERZE_NEZNAMA = 0

/**
 * Kód verze z `CFBundleShortVersionString` (= `MARKETING_VERSION` z `version.properties`) stejným schématem jako
 * Android `versionCode` (docs/53 kap. 1.1). Neplatný tvar (nemá nastat, hlídá ho `check-version.sh`) = [VERZE_NEZNAMA]
 * a varování do logu; do ostrého běhu se tím nic neotevře, jen se přeskočí kontrola verze zálohy.
 */
internal fun verzeAplikaceIos(): Int {
    val text = NSBundle.mainBundle.objectForInfoDictionaryKey("CFBundleShortVersionString") as? String
    val kod = kodVerze(text.orEmpty())
    if (kod == null) Logger.w { "Verze aplikace v Info.plist má neplatný tvar, kontrola verze zálohy se přeskočí." }
    return kod ?: VERZE_NEZNAMA
}

/**
 * Může iOS otevřít PRODUKCI? **Ne** do PR C (BZ-16); drží ji zavřenou jen tento příznak, hlídá
 * `PlatformaPozadiIosTest`.
 */
private const val PRODUKCE_POVOLENA_IOS = false

/**
 * Nabízí iOS zkušební režim? **Ne**, dokud ho kořen UI neumí zobrazit (docs/56 kap. 11, PR Z2): vstup by zavřel ostrou
 * navigaci a místo zkoušky by zůstala přechodová obrazovka. Hlídá `PlatformaPozadiIosTest`.
 */
internal const val ZKOUSKA_POVOLENA_IOS = false

/** Jediné, co smí zkušební graf sdílet s ostrým (docs/56 kap. 3.1); obojí jen ke čtení. */
internal class SdileneSluzbyIos(val hodiny: Hodiny, val stavPopredi: StavPopredi)

/**
 * Platformní vstupy relace na iOS (docs/32 kap. 8, docs/52 kap. 6.1, 10.1 ř. 1): trezor v Keychainu
 * (`zarizeniTrezor()`, `produkcni = true`), sonda chráněných dat pro otevření DB, popředí z událostí UIKit
 * (`StavPoprediIos`, start `(false, false)`), plánovač pozadí (`PlanovacBgTask`: `BGTaskScheduler` a místní oznámení,
 * jen pro prostředí z [povolene]) a stav omezení pozadí. **PRODUKCI na iOS drží zavřenou jen
 * `produkcePovolena = false`** (B3, BZ-16; povolí až PR C) – hlídá `PlatformaPozadiIosTest`.
 *
 * [povolene] = `OvereneProstredi.povoleneDb()`; plánovač z nich vezme jen PLNY DB, kterou platforma smí otevřít
 * (v release s `produkcePovolena = false` tedy žádnou, E8). Bez parametru (testy) se nic neplánuje.
 *
 * [zkusebniBeh] sestaví zkušební graf (docs/56); `null` = zkouška se nenabízí.
 */
internal fun platformaPozadi(
    povolene: Set<PovolenaDb> = emptySet(),
    zkusebniBeh: ((SdileneSluzbyIos) -> ZkusebniBeh?)? = null,
): PlatformaPozadi {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val sdilene = SdileneSluzbyIos(systemoveHodiny(), StavPoprediIos())
    val operace = zkusebniBeh?.let { sestav ->
        OperaceZkouskyIos(
            znacka = { ZnackaZkousky(ulozisteZnackyZkousky()) },
            evidence = EvidenceZkouskyCore(zkouska = ::ulozisteDbZkousky, ostra = ::ulozisteDb),
            vytvorBeh = { sestav(sdilene) },
            popredi = sdilene.stavPopredi.stav,
            hodiny = sdilene.hodiny,
            scope = scope,
            logger = Logger,
        )
    }
    val plnaPovolena = povolene
        .filter { it.rezim == RezimDb.PLNY && (it.prostredi != EetEnvironment.PRODUKCE || PRODUKCE_POVOLENA_IOS) }
        .map { it.prostredi }
        .toSet()
    val plan = PlanovacBgTask(
        ulohy = PlanovacUlohIosSystem(Logger),
        oznameni = OznameniEvidenceIosSystem(scope, Logger),
        povolene = plnaPovolena,
        tedS = ::epochSecondsNow,
        ceka = { p -> KoinPlatform.getKoinOrNull()?.getOrNull<RelaceDb>()?.ceka(p) ?: false },
        logger = Logger,
    )
    return PlatformaPozadi(
        ulozisteDb = { ulozisteDb() },
        trezor = { zarizeniTrezor() },
        hodiny = sdilene.hodiny,
        stavPopredi = sdilene.stavPopredi,
        pozadi = plan,
        verzeAplikace = ::verzeAplikaceIos,
        produkcePovolena = PRODUKCE_POVOLENA_IOS,
        prepinacZkousky = operace?.let(::PrepinacZkouskyOstry) ?: PrepinacNedostupny,
        behZkousky = operace,
        chranenaDataDostupna = { chranenaDataDostupnaIos() },
        stavPozadi = StavPozadiIos(),
        nezhasinani = { relace, scopeAplikace -> NezhasinaniDisplejeIos(relace, scopeAplikace, Logger) },
    )
}

/**
 * Platforma zkušebního grafu (docs/56 kap. 3.1): vlastní adresář DB, žádný Keychain (`NepodporovanyTrezor`, i v ladicí
 * verzi), žádná práce na pozadí ani oznámení, nikdy PRODUKCE a žádná další zkouška. Omezení pozadí ani „Nezhasínat
 * displej“ zkouška nemá (výchozí hodnoty).
 */
internal fun platformaPozadiZkousky(sdilene: SdileneSluzbyIos): PlatformaPozadi = PlatformaPozadi(
    ulozisteDb = ::ulozisteDbZkousky,
    trezor = { NepodporovanyTrezor },
    hodiny = sdilene.hodiny,
    stavPopredi = sdilene.stavPopredi,
    pozadi = PlanovacPozadiLog(null),
    verzeAplikace = ::verzeAplikaceIos,
    produkcePovolena = false,
    prepinacZkousky = PrepinacNedostupny,
    chranenaDataDostupna = { chranenaDataDostupnaIos() },
)
