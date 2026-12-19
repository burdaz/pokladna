package cz.ok3nko.pokladna.pozadi

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.di.NAZEV_SCOPE_APLIKACE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.koin.mp.KoinPlatform
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Reakce na obnovení sítě (docs/32 kap. 7.5). `registerDefaultNetworkCallback` jednou za proces. Při obnovení
 * v popředí s otevřenou DB `zpracuj(SIT)`, jinak expedited práce na pozadí; nejvýš 1× za 30 s na prostředí, obnovení
 * uvnitř okna se odloží na konec okna. Log jen booleany (nikdy `toString()` kapacit sítě).
 */
internal class SitAndroid(
    private val spojeni: ConnectivityManager,
    private val scope: CoroutineScope,
    private val prostredi: Set<EetEnvironment>,
    private val vPopredi: () -> Boolean,
    private val maOtevrenou: (EetEnvironment) -> Boolean,
    private val zpracujSit: suspend (EetEnvironment) -> Unit,
    private val poObnoveSite: (EetEnvironment) -> Unit,
    mono: () -> Long,
    private val logger: Logger?,
) {
    private val okno = OknoSite(mono)

    fun start() {
        val capsTed = spojeni.activeNetwork?.let { spojeni.getNetworkCapabilities(it) }
        val sledovani = SledovaniSite(dostupnaZ(capsTed))
        spojeni.registerDefaultNetworkCallback(
            object : ConnectivityManager.NetworkCallback() {
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
                    if (sledovani.kapacity(
                            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
                            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED),
                        )
                    ) {
                        obnovena()
                    }
                }

                override fun onBlockedStatusChanged(network: Network, blocked: Boolean) {
                    // Na pozadí systém aplikaci síť blokuje mimo běh úlohy (Android 15) a každá úloha ji odblokuje:
                    // odblokování na pozadí není obnovení sítě (jinak smyčka eet-sit každých 30 s, ověřeno na
                    // Motorole). Skutečné obnovení na pozadí kryje constraint CONNECTED naplánovaných úloh.
                    if (sledovani.blokovano(blocked) && vPopredi()) obnovena()
                }

                override fun onLost(network: Network) = sledovani.ztrata()
            },
        )
        logger?.i(tag = TAG_POZADI) { "sit: callback zaregistrován, dostupna=${dostupnaZ(capsTed)}" }
    }

    private fun obnovena() {
        logger?.d(tag = TAG_POZADI) { "sit: obnovena, popredi=${vPopredi()}" }
        for (p in prostredi) {
            val r = okno.zadost(p)
            if (r == RozhodnutiOkna.Hned) akce(p)
            if (r is RozhodnutiOkna.Odlozit) odlozit(p, r.ms)
        }
    }

    private fun odlozit(p: EetEnvironment, ms: Long) {
        scope.launch {
            delay(ms)
            okno.odlozeneSpusteno(p)
            akce(p)
        }
    }

    private fun akce(p: EetEnvironment) {
        try {
            if (vPopredi() && maOtevrenou(p)) scope.launch { zpracujSit(p) } else poObnoveSite(p)
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "sit.akce: ${e::class.simpleName}" }
        }
    }

    private fun dostupnaZ(c: NetworkCapabilities?): Boolean =
        c != null && c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private val sitSpustena = AtomicBoolean(false)

/**
 * Po startu grafu (jen `Povoleno`, jen hlavní proces): zaregistruje síťový callback. Jednou za proces; nehází.
 * Plán a pojistku zakládá `spustPlanovani` (`poStartu`).
 */
@Suppress("ReturnCount") // brzké návraty: bez grafu, ne Povoleno, už spuštěno
fun spustPraciNaPozadi(app: Application) {
    try {
        val koin = KoinPlatform.getKoinOrNull() ?: return
        if (koin.getOrNull<StavStartu>() !is StavStartu.Povoleno) return
        // zkušební proces nemá práci na pozadí ani síťový callback (docs/45 kap. 3.2)
        if (koin.get<OvereneProstredi>().jeZkusebni) return
        if (!sitSpustena.compareAndSet(false, true)) return
        val relace = koin.get<RelaceDb>()
        val popredi = koin.get<PlanovacPopredi>()
        val pozadi = koin.get<PlanovacPozadi>()
        val hodiny = koin.get<Hodiny>()
        val prostredi = koin.get<OvereneProstredi>().povoleneDb()
            .filter { it.rezim == RezimDb.PLNY }.map { it.prostredi }.toSet()
        val spojeni = app.getSystemService(ConnectivityManager::class.java) ?: return
        SitAndroid(
            spojeni = spojeni,
            scope = koin.get(NAZEV_SCOPE_APLIKACE),
            prostredi = prostredi,
            vPopredi = { popredi.aktivni },
            maOtevrenou = { relace.otevrena(it) != null },
            zpracujSit = { relace.zpracuj(it, Spoustec.SIT) },
            poObnoveSite = { pozadi.poObnoveSite(it) },
            mono = { hodiny.monotonicMs() },
            logger = koin.getOrNull<Logger>(),
        ).start()
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        Logger.w(tag = TAG_POZADI) { "spustPraciNaPozadi: ${e::class.simpleName}" }
    }
}
