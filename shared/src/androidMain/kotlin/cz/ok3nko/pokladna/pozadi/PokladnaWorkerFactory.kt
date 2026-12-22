package cz.ok3nko.pokladna.pozadi

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.Worker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.vyzadujHlavniProces
import kotlinx.coroutines.CancellationException
import org.koin.core.Koin
import org.koin.mp.KoinPlatform

/** Konfigurace WorkManageru (inicializace na požádání z `PokladnaApplication`, docs/32 kap. 7.4). */
fun pokladnaWorkConfiguration(app: Application): Configuration {
    // WorkManager smí vzniknout jen v hlavním procesu (docs/45 kap. 3.1); jinde IllegalStateException
    vyzadujHlavniProces(app)
    return konfiguracePrace { KoinPlatform.getKoinOrNull() }
}

/**
 * Vlastní DB WorkManageru leží ve stejném úložišti jako evidence. Při plném úložišti úklid po startu
 * (`ForceStopRunnable`) selže a bez `initializationExceptionHandler` shodí celou aplikaci (docs/16 kap. 5.8).
 * Handler dostává jen tyto chyby WorkManageru; instance zůstává použitelná a další plán se zapíše po uvolnění místa.
 */
internal fun konfiguracePrace(
    zaloguj: (String) -> Unit = { zprava -> Logger.w(tag = TAG_POZADI) { zprava } },
    graf: () -> Koin?,
): Configuration = Configuration.Builder()
    .setWorkerFactory(PokladnaWorkerFactory(graf))
    .setMinimumLoggingLevel(Log.ERROR)
    .setInitializationExceptionHandler { zaloguj("workmanager.start: ${popisChybyPrace(it)}") }
    .build()

private val KOD_SQLITE = Regex("""\(code (\d{1,5})\b""")

/** Typ prvotní příčiny a kód SQLite; text zprávy výjimky do logu nesmí. */
internal fun popisChybyPrace(t: Throwable): String {
    val pricina = generateSequence(t) { it.cause }.take(MAX_PRICIN).last()
    val kod = pricina.message?.let { KOD_SQLITE.find(it) }?.groupValues?.get(1)
    return "${pricina::class.simpleName} kod=${kod ?: "-"}"
}

private const val MAX_PRICIN = 10

/** Worker bez účinku: `failure`, nic neotevírá (stav ≠ Povoleno, neznámá třída, výjimka). */
internal class NoOpWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result = Result.failure()
}

/**
 * Továrna workerů. **Nikdy nevrací `null`** (null = reflexní výchozí továrna = obejití pojistky prostředí). Celé
 * v `try`; stav ≠ `Povoleno`, neznámá třída (i interní workery knihovny) a výjimka → [NoOpWorker].
 */
internal class PokladnaWorkerFactory(private val graf: () -> Koin?) : WorkerFactory() {
    override fun createWorker(
        appContext: Context,
        workerClassName: String,
        workerParameters: WorkerParameters,
    ): ListenableWorker = try {
        vyrob(graf(), appContext, workerClassName, workerParameters)
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") t: Throwable) {
        NoOpWorker(appContext, workerParameters)
    }

    private fun vyrob(koin: Koin?, ctx: Context, trida: String, params: WorkerParameters): ListenableWorker {
        if (koin == null || koin.getOrNull<StavStartu>() !is StavStartu.Povoleno) return NoOpWorker(ctx, params)
        val logger = koin.getOrNull<Logger>()
        return when (trida) {
            DoslaniWorker::class.java.name -> {
                val planovac = koin.get<PlanovacPozadi>() as PlanovacWorkManager
                DoslaniWorker(ctx, params, koin.get(), planovac, logger)
            }

            UpozorneniWorker::class.java.name -> {
                val planovac = koin.get<PlanovacPozadi>() as PlanovacWorkManager
                UpozorneniWorker(ctx, params, koin.get(), planovac.notifikace, logger)
            }

            else -> NoOpWorker(ctx, params)
        }
    }
}
