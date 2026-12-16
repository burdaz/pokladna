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
import kotlinx.coroutines.CancellationException
import org.koin.core.Koin
import org.koin.mp.KoinPlatform

/** Konfigurace WorkManageru (inicializace na požádání z `PokladnaApplication`, docs/32 kap. 7.4). */
fun pokladnaWorkConfiguration(@Suppress("UNUSED_PARAMETER") app: Application): Configuration =
    Configuration.Builder()
        .setWorkerFactory(PokladnaWorkerFactory { KoinPlatform.getKoinOrNull() })
        .setMinimumLoggingLevel(Log.ERROR)
        .build()

/** Worker bez účinku: `failure`, nic neotevírá (stav ≠ Povoleno, neznámá třída, výjimka). */
internal class NoOpWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result = Result.failure()
}

/**
 * Továrna workerů. **Nikdy nevrací `null`** (null = reflexní výchozí továrna = obejití pojistky prostředí). Celé
 * v `try`; stav ≠ `Povoleno`, neznámá třída (i interní workery knihovny) a výjimka → [NoOpWorker].
 */
internal class PokladnaWorkerFactory(private val graf: () -> Koin?) : WorkerFactory() {
    override fun createWorker(appContext: Context, workerClassName: String, workerParameters: WorkerParameters):
        ListenableWorker = try {
        val koin = graf()
        val povoleno = koin?.getOrNull<StavStartu>() is StavStartu.Povoleno
        when {
            koin == null || !povoleno -> NoOpWorker(appContext, workerParameters)
            workerClassName == DoslaniWorker::class.java.name -> {
                val planovac = koin.get<PlanovacPozadi>() as PlanovacWorkManager
                DoslaniWorker(appContext, workerParameters, koin.get(), planovac, koin.getOrNull<Logger>())
            }
            workerClassName == UpozorneniWorker::class.java.name -> {
                val planovac = koin.get<PlanovacPozadi>() as PlanovacWorkManager
                UpozorneniWorker(appContext, workerParameters, koin.get(), planovac.notifikace, koin.getOrNull<Logger>())
            }
            else -> NoOpWorker(appContext, workerParameters)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
        NoOpWorker(appContext, workerParameters)
    }
}
