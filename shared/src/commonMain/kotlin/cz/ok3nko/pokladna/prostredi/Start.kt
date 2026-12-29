package cz.ok3nko.pokladna.prostredi

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import cz.ok3nko.pokladna.core.log.Logovani
import cz.ok3nko.pokladna.di.modulOdesilani
import cz.ok3nko.pokladna.di.modulProstredi
import cz.ok3nko.pokladna.di.modulZkusebni
import cz.ok3nko.pokladna.di.pokladnaModuly
import cz.ok3nko.pokladna.di.spustitPokladnaDi
import cz.ok3nko.pokladna.ui.prostredi.ChybaProstrediViewModel
import kotlinx.coroutines.CancellationException
import org.koin.core.module.Module
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

/** Tag logu pojistky (lokální konstanta `shared`, docs/27 kap. 2.5). */
internal const val TAG_PROSTREDI = "Prostredi"

private val POVOLENE_ID = Regex("[A-Za-z0-9._-]{1,100}")

/**
 * Start procesu (docs/27 kap. 2.4): vyhodnocení pojistky → logování → Koin. Platformní `startPokladnaDi`
 * jen sestaví [vstupy] a lambdy. [initLogu] = platformní `inicializujLogovani(ladiciBuild, typBinarky)`.
 *
 * - Povoleno: výjimka [initLogu] propadne (programová chyba; Koin ještě neběží → nic nevzniklo).
 * - Zablokovano: logování na úrovni release (P1 A) a jeden řádek Warn; výjimka [initLogu] se spolkne
 *   (i `Error`; kromě `CancellationException`) a globální Kermit se ztlumí. Graf obsahuje jen stav
 *   a chybovou obrazovku – nikdy DB, trezor, odesílač.
 */
internal fun provedStart(
    vstupy: VstupyPojistky,
    initLogu: (ladiciBuild: Boolean, typBinarky: String) -> Logovani,
    platformniModul: (StavStartu, Logovani?) -> Module,
    spustKoin: (List<Module>) -> Unit = ::spustitPokladnaDi,
): StavStartu {
    val stav = OvereneProstredi.vyhodnot(vstupy)
    val logovani: Logovani? = when (stav) {
        is StavStartu.Povoleno -> initLogu(stav.overene.jeLadici, stav.typBinarky).also { l ->
            l.zaznamenejProstredi(stav.overene.prostredi)
            l.logger.i(tag = TAG_PROSTREDI) { "start: binarka=${stav.typBinarky} instalace=${vstupy.instalace.name}" }
        }

        is StavStartu.Zablokovano -> logovaniPriBlokaci(stav, initLogu)?.also { l ->
            l.logger.w(tag = TAG_PROSTREDI) { radekBlokace(stav, vstupy) }
        }
    }
    spustKoin(modulyGrafu(stav) + platformniModul(stav, logovani))
    return stav
}

private fun logovaniPriBlokaci(
    stav: StavStartu.Zablokovano,
    initLogu: (ladiciBuild: Boolean, typBinarky: String) -> Logovani,
): Logovani? = try {
    initLogu(false, stav.typBinarky)
} catch (e: CancellationException) {
    throw e
} catch (
    // Záměrně Throwable a bez logu: při blokaci nesmí selhání logování – ani Error (např. chybějící nativní
    // knihovna, nedostatek paměti) – shodit chybovou obrazovku (fail-closed); zrušení korutiny se nespolkne
    // (větev výše). Není kam logovat, proto se globální Kermit ztlumí (nic do Logcatu/OSLogu).
    @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Throwable,
) {
    Logger.setLogWriters(emptyList())
    Logger.setMinSeverity(Severity.Assert)
    null
}

/**
 * Moduly grafu podle stavu. `when` bez jiné větve: Zablokovano NIKDY nesloží plný graf.
 * Povoleno: appModule + ověřené prostředí + SestaveniInfo + stav a graf podle [Provoz] (docs/45 kap. 3.2):
 * vývoj a ostrý provoz [modulOdesilani], zkouška [modulZkusebni] (bez odesílače, klíčů a WorkManageru).
 * Zablokovano: stav + ViewModel chybové obrazovky.
 */
internal fun modulyGrafu(stav: StavStartu): List<Module> = when (stav) {
    is StavStartu.Povoleno -> pokladnaModuly() + modulProstredi(stav.overene) + modulyProvozu(stav.overene.provoz) +
        module {
            single { stav.overene }
            single { SestaveniInfo(stav.overene) }
            single<StavStartu> { stav }
        }

    is StavStartu.Zablokovano -> listOf(
        module {
            single<StavStartu> { stav }
            viewModel { ChybaProstrediViewModel(stav.duvod, getOrNull<Logovani>()) }
        },
    )
}

/** Vyčerpávající `when` podle [Provoz]: nový provoz bez grafu se nepřeloží (docs/45 kap. 3.2). */
private fun modulyProvozu(provoz: Provoz): List<Module> = when (provoz) {
    Provoz.VYVOJ, Provoz.OSTRY -> listOf(modulOdesilani())
    Provoz.ZKUSEBNI -> listOf(modulZkusebni())
}

/**
 * Řádek logu při blokaci: `pojistka: ZABLOKOVANO kod=P5 binarka=debug id=… [chyba=…] instalace=…`.
 * ID a název výjimky se zapíšou doslova jen při shodě s `[A-Za-z0-9._-]{1,100}`; žádné zprávy výjimek ani cesty.
 */
internal fun radekBlokace(stav: StavStartu.Zablokovano, vstupy: VstupyPojistky): String = buildString {
    append("pojistka: ZABLOKOVANO kod=").append(stav.duvod.kod)
    append(" binarka=").append(stav.typBinarky)
    append(" id=").append(sanitizuj(vstupy.idAplikace))
    vstupy.chybaCteni?.let { append(" chyba=").append(sanitizuj(it)) }
    append(" instalace=").append(vstupy.instalace.name)
}

internal fun sanitizuj(hodnota: String?): String = when {
    hodnota == null -> "[nezjisteno]"
    POVOLENE_ID.matches(hodnota) -> hodnota
    else -> "[neplatne, delka ${hodnota.length}]"
}
