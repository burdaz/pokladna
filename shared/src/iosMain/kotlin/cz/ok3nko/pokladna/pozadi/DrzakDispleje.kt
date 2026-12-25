package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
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
import kotlinx.coroutines.flow.map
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
 * Složení zdrojů „nezhasínat“: [DrzakDispleje] ([nezhasinat]) **nebo** QR obrazovka ([qrObrazovka], docs/36 U8)
 * **nebo** běžící tisk ([tisk], docs/53 kap. 6.3; počítají se držitelé), takže si nepřepisují hodnotu. Hodnota se čte
 * **až v bloku na hlavním vlákně** (S2): bloky z různých vláken se mohou zařadit v jiném pořadí, než v jakém se stav
 * měnil, a poslední zápis tak vždy odpovídá aktuálnímu stavu. [naHlavnim] a [zapis] jsou v testech náhrady.
 */
internal class SlozeniDispleje(private val naHlavnim: (() -> Unit) -> Unit, private val zapis: (Boolean) -> Unit) :
    ZapisDispleje {
    private val zamek = ZamekIos()
    private var drzak = false
    private var qr = false
    private var tisku = 0

    override fun nezhasinat(ano: Boolean) = pouzij { drzak = ano }

    /** QR obrazovka je zobrazená (`true`) / opuštěná (`false`). */
    fun qrObrazovka(ano: Boolean) = pouzij { qr = ano }

    /** Tisk začal (`true`) / skončil (`false`). */
    fun tisk(ano: Boolean) = pouzij { tisku = (tisku + if (ano) 1 else -1).coerceAtLeast(0) }

    private fun pouzij(zmena: () -> Unit) {
        zamek.pod(zmena)
        naHlavnim { zapis(zamek.pod { drzak || qr || tisku > 0 }) }
    }
}

/**
 * `UIApplication.idleTimerDisabled` na hlavním vlákně; **jediné místo v aplikaci**, které ho mění (složení zdrojů
 * v [SlozeniDispleje]).
 */
internal object IdleTimerIos : ZapisDispleje {
    private val slozeni = SlozeniDispleje(
        naHlavnim = { blok -> NSOperationQueue.mainQueue.addOperationWithBlock(blok) },
        zapis = { UIApplication.sharedApplication.idleTimerDisabled = it },
    )

    override fun nezhasinat(ano: Boolean) = slozeni.nezhasinat(ano)

    /** QR obrazovka je zobrazená (`true`) / opuštěná (`false`). */
    fun qrObrazovka(ano: Boolean) = slozeni.qrObrazovka(ano)

    /** Tisk začal (`true`) / skončil (`false`). */
    fun tisk(ano: Boolean) = slozeni.tisk(ano)
}

/**
 * Aplikace je aktivní (O8): `willResignActive` (Ovládací centrum, hovor, systémový dialog, přepínač aplikací)
 * → `false`, `didBecomeActive` → `true`. **Popředí nemění** (to určuje jen `didBecomeActive`/`didEnterBackground`,
 * docs/52 kap. 4.3); slouží jen k vypnutí displeje v [DrzakDispleje], dokud aplikace není použitelná. Začíná `true`:
 * vzniká až po startu grafu (mohla zmeškat první `didBecomeActive`) a popředí hlídá [Popredi.viditelne].
 */
internal class AktivitaAplikaceIos : PosluchacAplikace {
    private val hodnota = MutableStateFlow(true)
    val aktivni: StateFlow<Boolean> = hodnota.asStateFlow()

    override fun poAktivaci(chranenaData: Boolean) {
        hodnota.value = true
    }

    override fun predDeaktivaci() {
        hodnota.value = false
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
 * Jakmile kterákoli podmínka přestane platit (nebo aplikace přestane být aktivní, [aktivni]: Ovládací centrum,
 * hovor), displej se vrátí systému. **Okno 60 min začne znovu jen** při návratu do popředí (`viditelne`
 * false → true), zapnutí volby a novém prodeji (přibude čekající tržba po stropu nebo do prázdné fronty). Blokace,
 * dočasně zavřená fronta (`null`) ani neaktivní aplikace okno nevynulují, jen vypnou displej (S3). Na stánku bez
 * dozoru je zámek telefonu jediná ochrana (PIN aplikace je odložený), proto je strop i automatické vypnutí.
 */
@Suppress("LongParameterList") // vstupy hlídače (docs/52 kap. 4.3) + náhrady pro testy
internal class DrzakDispleje(
    private val nastaveni: StateFlow<Boolean>,
    private val fronta: StateFlow<StavFronty?>,
    private val popredi: StateFlow<Popredi>,
    private val monoMs: () -> Long,
    private val displej: ZapisDispleje,
    private val scope: CoroutineScope,
    private val logger: Logger? = null,
    private val aktivni: StateFlow<Boolean> = MutableStateFlow(true),
) {
    private val zamek = ZamekIos()
    private val ucinny = MutableStateFlow(false)

    /** Účinný stav (informativně a pro testy): `true` = displej se teď nezhasíná. */
    val nezhasina: StateFlow<Boolean> = ucinny.asStateFlow()

    private var zapnutoOd: Long? = null
    private var vyprselo = false
    private var predchoziCekajici = 0
    private var predchoziViditelne = false
    private var predchoziNastaveni = false
    private var casovac: Job? = null

    /** Začne sledovat vstupy. Volat jednou po startu grafu; při zrušení [scope] se displej vrátí systému. */
    fun start(): Job = scope.launch {
        try {
            combine(nastaveni, fronta, popredi, aktivni) { n, f, p, a -> Vstup(n, f, p, a) }.collect { prepocti(it) }
        } finally {
            ucinny.value = false
            displej.nezhasinat(false)
        }
    }

    private data class Vstup(
        val nastaveni: Boolean,
        val fronta: StavFronty?,
        val popredi: Popredi,
        val aktivni: Boolean,
    )

    private fun prepocti(v: Vstup) = zamek.pod { prepoctiPodZamkem(v) }

    private fun prepoctiPodZamkem(v: Vstup) {
        casovac?.cancel()
        val f = v.fronta
        novaOkna(v)
        val podminky = v.nastaveni && v.popredi.viditelne && v.aktivni && f != null && f.cekajici > 0 &&
            f.blokace.isEmpty()
        if (!podminky || vyprselo) {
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

    /**
     * Nové okno 60 min (S3) jen při návratu do popředí, zapnutí volby a novém prodeji: přibyla čekající tržba po
     * uplynutí stropu nebo do prázdné fronty (prodej uvnitř běžícího okna strop neprodlouží). Zavřená fronta (`null`)
     * počet čekajících nemění, takže její znovuotevření prodejem není.
     */
    private fun novaOkna(v: Vstup) {
        val navrat = v.popredi.viditelne && !predchoziViditelne
        val zapnuti = v.nastaveni && !predchoziNastaveni
        val cekajici = v.fronta?.cekajici
        val prodej = cekajici != null && cekajici > predchoziCekajici && (vyprselo || predchoziCekajici == 0)
        predchoziViditelne = v.popredi.viditelne
        predchoziNastaveni = v.nastaveni
        if (cekajici != null) predchoziCekajici = cekajici
        if (navrat || zapnuti || prodej) {
            zapnutoOd = null
            vyprselo = false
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
    nastaveniJadra: Flow<NastaveniPokladny?>,
    scope: CoroutineScope,
    private val logger: Logger? = null,
) : NezhasinaniDispleje {
    constructor(relace: RelacePokladny, scope: CoroutineScope, logger: Logger? = null) : this(
        relace.stav.map { s -> (s as? StavRelace.Otevreno)?.core?.nastaveni },
        scope,
        logger,
    )

    private val hodnota = MutableStateFlow(false)
    private val jadro = MutableStateFlow<NastaveniPokladny?>(null)

    override val dostupne: Boolean = true
    override val zapnuto: StateFlow<Boolean> = hodnota.asStateFlow()

    init {
        scope.launch {
            nastaveniJadra.collect { n ->
                if (n !== jadro.value) {
                    jadro.value = n
                    // Zavřené jádro (n == null) poslední hodnotu ponechá: `false` by při znovuotevření DB v popředí
                    // vypadalo jako zapnutí volby a `DrzakDispleje` by vynuloval okno 60 min (S3).
                    if (n != null) hodnota.value = n.nezhasinatDisplej()
                }
            }
        }
    }

    override suspend fun nastav(zapnuto: Boolean): Boolean {
        val n: NastaveniPokladny = jadro.value ?: return false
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
