@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.chranenaDataDostupnaIos
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.di.NAZEV_SCOPE_APLIKACE
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.mp.KoinPlatform
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

private val scopeUloh = CoroutineScope(SupervisorJob() + Dispatchers.Default)

/** Registrace úloh jednou za proces (docs/52 kap. 4.4); obsluha si graf bere z Koinu až při spuštění úlohy. */
private val registraceUloh = RegistraceUloh(
    registrator = BgTaskRegistrator,
    obsluha = { druh, uloha ->
        scopeUloh.launch {
            ObsluhaUlohy(
                zdroj = KoinZdrojKontextuUlohy { KoinPlatform.getKoinOrNull() },
                ulohy = PlanovacUlohIosSystem(Logger),
                sonda = { chranenaDataDostupnaIos() },
                monoMs = systemoveHodiny()::monotonicMs,
                logger = Logger,
            ).obsluz(druh, uloha)
        }
    },
    logger = Logger,
)

/**
 * Registrace `BGTaskScheduler` (docs/52 kap. 4.4, Q9 A): **první příkaz `startPokladnaDi()`**, vždy (i při blokaci
 * pojistky prostředí, kdy obsluha jen zruší požadavky) a jen jednou za proces.
 */
internal fun zaregistrujUlohyPozadi() = registraceUloh.zaregistruj()

private val spusteno = AtomicBoolean(false)

/**
 * Po startu grafu `Povoleno` (jednou za proces): `SitIos` (jen popředí), `PokracovaniNaPozadi`, otevření po
 * zpřístupnění chráněných dat a `DrzakDispleje`. Nehází; bez grafu nebo bez iOS plánovače nic.
 */
internal fun spustPraciNaPozadiIos(koin: Koin, zdroj: ZdrojStavuAplikace = UIKitStavAplikace) {
    try {
        val planovac = koin.getOrNull<PlanovacPozadi>() as? PlanovacBgTask
        val overene = koin.getOrNull<OvereneProstredi>()
        // zkušební proces nemá práci na pozadí (docs/45 kap. 3.2)
        val smiSpustit = planovac != null && overene != null && !overene.jeZkusebni
        if (smiSpustit && spusteno.compareAndSet(expectedValue = false, newValue = true)) {
            sestavPosluchace(koin, zdroj, checkNotNull(planovac), checkNotNull(overene))
        }
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        Logger.w(tag = TAG_POZADI) { "spustPraciNaPozadiIos: ${e::class.simpleName}" }
    }
}

@Suppress("LongMethod") // jedno místo, kde se skládají posluchači životního cyklu
private fun sestavPosluchace(
    koin: Koin,
    zdroj: ZdrojStavuAplikace,
    planovac: PlanovacBgTask,
    overene: OvereneProstredi,
) {
    val relace = koin.get<RelaceDb>()
    val scope = koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
    val hodiny = koin.get<Hodiny>()
    val popredi = koin.get<StavPopredi>()
    val logger = koin.getOrNull<Logger>()
    val prostredi = overene.povoleneDb()
        .filter { it.rezim == RezimDb.PLNY && it.prostredi in planovac.povolene }
        .map { it.prostredi }
        .toSet()
    val sit = SitIos(
        zdroj = NwZdrojSite(),
        scope = scope,
        prostredi = prostredi,
        vPopredi = { popredi.stav.value.viditelne },
        maOtevrenou = { relace.otevrena(it) != null },
        zpracujSit = { relace.zpracuj(it, Spoustec.SIT) },
        monoMs = hodiny::monotonicMs,
        logger = logger,
    )
    zdroj.pripoj(sit)
    zdroj.pripoj(
        PokracovaniNaPozadi(
            system = UIKitSystemovePozadi(),
            scope = scope,
            prostredi = prostredi,
            fronta = { relace.otevrena(it)?.fronta },
            planovac = planovac,
            zmenaSite = sit::spotrebujZmenuSite,
            logger = logger,
        ),
    )
    zdroj.pripoj(
        OtevreniPoOdemceni(
            vPopredi = { popredi.stav.value.viditelne },
            jadroOtevrene = { prostredi.any { relace.otevrena(it) != null } },
            poNavratu = { relace.poNavratu(it) },
            scope = scope,
            logger = logger,
        ),
    )
    pozorujZmenuCasu(prostredi, { relace.otevrena(it)?.prepocitejCas() }, logger)
    val nezhasinani = koin.get<NezhasinaniDispleje>()
    if (nezhasinani.dostupne) {
        val aktivita = AktivitaAplikaceIos()
        zdroj.pripoj(aktivita)
        DrzakDispleje(
            nastaveni = nezhasinani.zapnuto,
            fronta = relace.stav.stavFronty().stateIn(scope, SharingStarted.Eagerly, null),
            popredi = popredi.stav,
            monoMs = hodiny::monotonicMs,
            displej = IdleTimerIos,
            scope = scope,
            logger = logger,
            aktivni = aktivita.aktivni,
        ).start()
    }
}
