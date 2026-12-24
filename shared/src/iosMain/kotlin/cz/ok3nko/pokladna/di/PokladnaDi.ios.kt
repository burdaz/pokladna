package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.export.SouboryExportuIos
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.BezpecnyDekoder
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazku
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazkuIos
import cz.ok3nko.pokladna.pozadi.spustPraciNaPozadiIos
import cz.ok3nko.pokladna.pozadi.zaregistrujUlohyPozadi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.uctenka.PdfUctenkyIos
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/**
 * Start procesu na iOS – volá iOSApp.init() (Swift: PokladnaDi_iosKt.startPokladnaDi()). Pojistka
 * prostředí → logování → Koin (`provedStart`, docs/27); při blokaci jen minimální graf s chybovou obrazovkou.
 * PRODUKCE se na iOS neotevře (`produkcePovolena = false`, BZ-16).
 */
fun startPokladnaDi() {
    // BGTaskScheduler: registrace úloh musí skončit do konce didFinishLaunching, vždy a jednou (docs/52 kap. 4.4)
    zaregistrujUlohyPozadi()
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
                    includes(
                        platformniModulPovoleno(
                            stav,
                            platformaPozadi(stav.overene.povoleneDb()),
                            listOf(modulNastaveniCasu()),
                        ),
                    )
                }
            }
        },
    )
    if (stav is StavStartu.Povoleno) {
        val koin = KoinPlatform.getKoin()
        spustPlanovani(koin)
        spustPraciNaPozadiIos(koin)
        // PDF účtenek starší 24 h (docs/34 kap. 8); mimo hlavní vlákno, `uklid` je best-effort
        val uctenky = koin.get<PdfUctenky>()
        koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE).launch(Dispatchers.Default) { uctenky.uklid() }
    }
}
