package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.nastaveni.NastaveniPokladny
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplication
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** Nejdelší nepřerušená doba, po kterou displej nezhasíná (docs/52 kap. 4.6a). */
internal val MAX_DOBA_DISPLEJE: Duration = 60.minutes

/** Jediný zápis `UIApplication.idleTimerDisabled` (v testech náhrada). */
internal fun interface ZapisDispleje {
    /** `true` = displej nezhasínat. Smí se volat z libovolného vlákna. */
    fun nezhasinat(ano: Boolean)
}

/**
 * `UIApplication.idleTimerDisabled` na hlavním vlákně; **jediné místo v aplikaci**, které ho mění. Displej se
 * nezhasíná, když ho chce [DrzakDispleje] ([nezhasinat]) **nebo** QR obrazovka ([qrObrazovka], docs/36 U8), takže si
 * oba zdroje nepřepisují hodnotu.
 */
internal object IdleTimerIos : ZapisDispleje {
    private val zamek = ZamekIos()
    private var drzak = false
    private var qr = false

    override fun nezhasinat(ano: Boolean) = pouzij { drzak = ano }

    /** QR obrazovka je zobrazená (`true`) / opuštěná (`false`). */
    fun qrObrazovka(ano: Boolean) = pouzij { qr = ano }

    private fun pouzij(zmena: () -> Unit) {
        val hodnota = zamek.pod {
            zmena()
            drzak || qr
        }
        NSOperationQueue.mainQueue.addOperationWithBlock {
            UIApplication.sharedApplication.idleTimerDisabled = hodnota
        }
    }
}

/**
 * Hlídač „Nezhasínat displej, dokud čekají tržby“ (docs/52 kap. 4.6a, Q22 A, N1). **Jediné místo, které nastavuje a
 * obnovuje `idleTimerDisabled`** (jinde se hodnota nesmí měnit). Displej se nezhasíná, jen když platí současně:
 * - volba [nastaveni] je zapnutá (výchozí vypnuto),
 * - aplikace je v popředí,
 * - čekají tržby `CEKA`,
 * - fronta není blokovaná,
 * - od zapnutí neuplynulo [MAX_DOBA_DISPLEJE].
 *
 * Jakmile kterákoli podmínka přestane platit, displej se vrátí systému. Po uplynutí 60 min se znovu zapne až další
 * prodej (přibude čekající tržba) nebo návrat do popředí. Na stánku bez dozoru je zámek telefonu jediná ochrana
 * (PIN aplikace je odložený), proto je strop i automatické vypnutí.
 */
internal class DrzakDispleje(
    private val nastaveni: StateFlow<Boolean>,
    private val fronta: StateFlow<StavFronty?>,
    private val popredi: StateFlow<Popredi>,
    private val monoMs: () -> Long,
    private val displej: ZapisDispleje,
    private val scope: CoroutineScope,
    private val logger: Logger? = null,
) {
    private val zamek = ZamekIos()
    private val ucinny = MutableStateFlow(false)

    /** Účinný stav (informativně a pro testy): `true` = displej se teď nezhasíná. */
    val nezhasina: StateFlow<Boolean> = ucinny.asStateFlow()

    private var zapnutoOd: Long? = null
    private var vyprselo = false
    private var predchoziCekajici = 0
    private var casovac: Job? = null

    /** Začne sledovat vstupy. Volat jednou po startu grafu; při zrušení [scope] se displej vrátí systému. */
    fun start(): Job = scope.launch {
        try {
            combine(nastaveni, fronta, popredi) { n, f, p -> Vstup(n, f, p) }.collect { prepocti(it) }
        } finally {
            ucinny.value = false
            displej.nezhasinat(false)
        }
    }

    private data class Vstup(val nastaveni: Boolean, val fronta: StavFronty?, val popredi: Popredi)

    private fun prepocti(v: Vstup) = zamek.pod { prepoctiPodZamkem(v) }

    private fun prepoctiPodZamkem(v: Vstup) {
        casovac?.cancel()
        val f = v.fronta
        val cekajici = f?.cekajici ?: 0
        val podminky = v.nastaveni && v.popredi.viditelne && f != null && cekajici > 0 && f.blokace.isEmpty()
        val nova = cekajici > predchoziCekajici
        predchoziCekajici = cekajici
        if (!podminky) {
            zapnutoOd = null
            vyprselo = false
            nastav(false)
            return
        }
        if (vyprselo && nova) {
            // další prodej po uplynutí stropu: nové okno
            vyprselo = false
            zapnutoOd = null
        }
        if (vyprselo) {
            nastav(false)
            return
        }
        val od = zapnutoOd ?: monoMs().also { zapnutoOd = it }
        val zbyva = MAX_DOBA_DISPLEJE.inWholeMilliseconds - (monoMs() - od)
        if (zbyva <= 0) {
            vyprselo = true
            nastav(false)
        } else {
            nastav(true)
            casovac = scope.launch {
                delay(zbyva)
                zamek.pod {
                    vyprselo = true
                    nastav(false)
                }
            }
        }
    }

    private fun nastav(ano: Boolean) {
        if (ucinny.value == ano) return
        ucinny.value = ano
        try {
            displej.nezhasinat(ano)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "displej: ${e::class.simpleName}" }
        }
    }
}

/** Stav fronty otevřeného jádra relace, jinak `null` (DB zavřená nebo neotevřená). */
internal fun Flow<StavRelace>.stavFronty(): Flow<StavFronty?> =
    flatMapLatest { (it as? StavRelace.Otevreno)?.core?.fronta?.stav ?: flowOf(null) }

/** Volba displeje uložená v `nastaveni` otevřeného jádra (klíč `displej.nezhasinat`); iOS. */
internal class NezhasinaniDisplejeIos(
    relace: RelacePokladny,
    private val scope: CoroutineScope,
    private val logger: Logger? = null,
) : NezhasinaniDispleje {
    private val hodnota = MutableStateFlow(false)
    private val jadro = MutableStateFlow<PokladnaCore?>(null)

    override val dostupne: Boolean = true
    override val zapnuto: StateFlow<Boolean> = hodnota.asStateFlow()

    init {
        scope.launch {
            relace.stav.collect { s ->
                val core = (s as? StavRelace.Otevreno)?.core
                if (core !== jadro.value) {
                    jadro.value = core
                    hodnota.value = core?.nastaveni?.nezhasinatDisplej() ?: false
                }
            }
        }
    }

    override suspend fun nastav(zapnuto: Boolean): Boolean {
        val n: NastaveniPokladny = jadro.value?.nastaveni ?: return false
        return try {
            val ok = n.nastavNezhasinatDisplej(zapnuto) is ProdejVysledek.Ok
            if (ok) hodnota.value = zapnuto
            ok
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "displej.nastav: ${e::class.simpleName}" }
            false
        }
    }
}
