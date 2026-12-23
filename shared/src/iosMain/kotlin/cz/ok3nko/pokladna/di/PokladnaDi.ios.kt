package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.core.platform.zarizeniTrezor
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.export.SouboryExportuIos
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.BezpecnyDekoder
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazku
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazkuIos
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.pozadi.Popredi
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.uctenka.PdfUctenkyIos
import cz.ok3nko.pokladna.zkouska.PrepinacNedostupny
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

// TODO PR 7: skutečná verze z CFBundleVersion; do té doby konstanta (produkce na iOS je zakázaná, PG verzi
// používá jen pro uvolnění blokací).
private const val VERZE_APLIKACE_IOS = 1

/** iOS do „iOS release“ (docs/32 kap. 8.2): vždy v popředí a odemčeno; plánuje jen časovač v popředí. */
private object StavPoprediIos : StavPopredi {
    override val stav: StateFlow<Popredi> = MutableStateFlow(Popredi(viditelne = true, odemceno = true))
}

/**
 * Start procesu na iOS – volá iOSApp.init() (Swift: PokladnaDi_iosKt.startPokladnaDi()). Pojistka
 * prostředí → logování → Koin (`provedStart`, docs/27); při blokaci jen minimální graf s chybovou obrazovkou.
 * PRODUKCE se na iOS neotevře (`produkcePovolena = false`, BZ-16).
 */
fun startPokladnaDi() {
    val stav = provedStart(
        vstupy = vstupyPojistky(),
        initLogu = { ladici, typ -> inicializujLogovani(ladiciBuild = ladici, typBinarky = typ) },
        platformniModul = { stav, logovani ->
            module {
                single<SouboryExportu> { SouboryExportuIos() }
                single<PdfUctenky> { PdfUctenkyIos() }
                single<DekoderObrazku> { BezpecnyDekoder(DekoderObrazkuIos(), getOrNull<Logger>()) }
                if (logovani != null) {
                    single { logovani }
                    single { logovani.logger }
                }
                if (stav is StavStartu.Povoleno) {
                    includes(platformniModulPovoleno(stav, platformaPozadi(), listOf(modulNastaveniCasu())))
                }
            }
        },
    )
    if (stav is StavStartu.Povoleno) {
        val koin = KoinPlatform.getKoin()
        spustPlanovani(koin)
        // PDF účtenek starší 24 h (docs/34 kap. 8); mimo hlavní vlákno, `uklid` je best-effort
        val uctenky = koin.get<PdfUctenky>()
        koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE).launch(Dispatchers.Default) { uctenky.uklid() }
    }
}

internal fun platformaPozadi(): PlatformaPozadi = PlatformaPozadi(
    ulozisteDb = { ulozisteDb() },
    trezor = { zarizeniTrezor() },
    hodiny = systemoveHodiny(),
    stavPopredi = StavPoprediIos,
    pozadi = PlanovacPozadiLog(),
    verzeAplikace = { VERZE_APLIKACE_IOS },
    produkcePovolena = false,
    prepinacZkousky = PrepinacNedostupny,
)
