package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.BezpecnyDekoder
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazku
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazkuIos
import cz.ok3nko.pokladna.platnost.TAG_PLATNOST
import cz.ok3nko.pokladna.platnost.UNCentrumOznameniBuildu
import cz.ok3nko.pokladna.platnost.naplanujOznameniBuildu
import cz.ok3nko.pokladna.platnost.zjistiPlatnostBuildu
import cz.ok3nko.pokladna.pozadi.spustPraciNaPozadiIos
import cz.ok3nko.pokladna.pozadi.zaregistrujUlohyPozadi
import cz.ok3nko.pokladna.prostredi.PlatnostBuildu
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.TAG_PROSTREDI
import cz.ok3nko.pokladna.prostredi.ZdrojPlatnostiBuildu
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.uctenka.PdfUctenkyIos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.Koin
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
    val vstupy = vstupyPojistky()
    // TestFlight a klíč sestavení se zjišťují jednou (docs/54 kap. 5.4); mimo TestFlight `null`
    val platnost = zjistiPlatnostBuildu(vstupy.instalace)
    val stav = provedStart(
        vstupy = vstupy,
        initLogu = { ladici, typ -> inicializujLogovani(ladiciBuild = ladici, typBinarky = typ) },
        platformniModul = { stav, logovani ->
            module {
                includes(modulSouboruIos())
                single<PdfUctenky> { PdfUctenkyIos() }
                single<ZdrojPlatnostiBuildu> { ZdrojPlatnostiBuildu { platnost } }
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
                            listOf(modulNastaveniCasu(), modulTiskuIos()),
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
        uklidSouboruNaPozadi(koin)
        planujOznameniBuildu(koin, platnost)
    }
}

/** Log (jednou) a plánování oznámení o konci platnosti buildu; mimo hlavní vlákno, selhání jen do logu. */
private fun planujOznameniBuildu(koin: Koin, platnost: PlatnostBuildu?) {
    val logger = koin.getOrNull<Logger>()
    logger?.i(tag = TAG_PROSTREDI) {
        "platnost buildu: testflight=${platnost != null} konec=${platnost?.konecS ?: "zadna"}"
    }
    koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE).launch(Dispatchers.Default) {
        try {
            naplanujOznameniBuildu(platnost, epochSecondsNow(), UNCentrumOznameniBuildu(logger))
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_PLATNOST) { "oznameni buildu: ${e::class.simpleName}" }
        }
    }
}
