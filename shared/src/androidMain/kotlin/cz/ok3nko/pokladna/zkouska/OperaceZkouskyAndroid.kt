package cz.ok3nko.pokladna.zkouska

import android.app.Application
import android.content.Context
import android.content.Intent
import android.os.Process
import android.os.SystemClock
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.cas.najdiActivity
import cz.ok3nko.pokladna.prostredi.pidyZkousky
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** Hlavní proces: konec zkušebního procesu, značka a spuštění `ZkusebniActivity` (docs/45 kap. 3.5). */
internal class OperaceZkouskyAndroid(private val app: Application, private val logger: Logger?) : OperaceZkousky {
    override suspend fun ukonciProces(): Boolean = withContext(Dispatchers.Default) {
        val skoncil = withTimeoutOrNull(LIMIT_KONCE_MS) {
            while (true) {
                val pidy = pidyZkousky(app)
                if (pidy.isEmpty()) break
                pidy.forEach(Process::killProcess)
                delay(KROK_MS)
            }
            true
        }
        if (skoncil == null) logger?.w(tag = TAG) { "zkušební proces neskončil včas" }
        skoncil == true
    }

    override fun znackaExistuje(): Boolean = ZkusebniProces.znacka(app).existuje()

    override fun zapisZnacku(): Boolean = ZkusebniProces.znacka(app).zapis()

    override fun smazZnacku(): Boolean = ZkusebniProces.znacka(app).smaz()

    /** Ve stejné úloze nad hlavní Activity (bez `NEW_TASK`): na tom stojí návrat po pádu i z oznámení. */
    override suspend fun spust(nova: Boolean, kontext: Any?): Boolean = withContext(Dispatchers.Main.immediate) {
        val activity = (kontext as? Context)?.najdiActivity() ?: return@withContext false
        try {
            activity.startActivity(
                Intent()
                    .setClassName(activity, ZKUSEBNI_ACTIVITY)
                    .putExtra(ZkusebniProces.EXTRA_CAS, SystemClock.elapsedRealtime())
                    .putExtra(ZkusebniProces.EXTRA_NOVA, nova),
            )
            true
        } catch (@Suppress("TooGenericExceptionCaught") e: RuntimeException) {
            logger?.w(tag = TAG) { "zkouška se nespustila: ${e::class.simpleName}" }
            false
        }
    }

    private companion object {
        const val TAG = "Zkouska"
        const val LIMIT_KONCE_MS = 3_000L
        const val KROK_MS = 50L

        /** Třída v `androidApp` (modul `shared` ji nevidí); název drží manifest a kontrola M2. */
        const val ZKUSEBNI_ACTIVITY = "cz.ok3nko.pokladna.ZkusebniActivity"
    }
}
