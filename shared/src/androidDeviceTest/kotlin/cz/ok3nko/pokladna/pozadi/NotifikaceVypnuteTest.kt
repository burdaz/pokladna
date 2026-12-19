package cz.ok3nko.pokladna.pozadi

import android.app.NotificationChannel
import android.app.NotificationManager
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Upozornění při vypnutých oznámeních (docs/44 kap. 8): po pozdějším povolení nesmí zůstat zapomenuté. */
class NotifikaceVypnuteTest {
    private val p = EetEnvironment.PLAYGROUND
    private val nm = testCtx().getSystemService(NotificationManager::class.java)

    @After
    fun uklid() {
        nm.deleteNotificationChannel(KANAL_EVIDENCE)
        nm.cancelAll()
    }

    /** Vypnutý kanál (nebo chybějící oprávnění testovací aplikace) → `false`, nic se nezobrazí. */
    @Test
    fun vypnutyKanalSeNehlasiJakoZobrazeno() {
        nm.createNotificationChannel(
            NotificationChannel(KANAL_EVIDENCE, "test", NotificationManager.IMPORTANCE_NONE),
        )
        val notifikace = NotifikaceEvidence(testCtx(), null) { TextNotifikace("t", "x", "k") }
        val zobrazeno = runBlocking { notifikace.zobraz(p, DuvodNotifikace.TRZBY_CEKAJI) }
        assertFalse(zobrazeno)
        assertTrue(nm.activeNotifications.isEmpty())
    }

    /** Úloha, která skončila `FAILED` (nic se nezobrazilo), stejnou hranici nedrží: naplánuje se znovu. */
    @Test
    fun neuspesneUpozorneniSeNaplanujeZnovu() {
        val wm = testWorkManager()
        val jmeno = PREFIX_UPOZORNENI + p.name
        val stara = OneTimeWorkRequestBuilder<UpozorneniWorker>()
            .addTag(tagCasu(CAS))
            .setInitialState(WorkInfo.State.FAILED)
            .build()
        wm.enqueueUniqueWork(jmeno, ExistingWorkPolicy.REPLACE, stara).result.get()
        testPlanovac(wm).naplanujUpozorneni(p, CAS)
        val konec = System.currentTimeMillis() + 5_000
        fun ceka() = wm.getWorkInfosForUniqueWork(jmeno).get().count { it.state == WorkInfo.State.ENQUEUED }
        while (ceka() == 0 && System.currentTimeMillis() < konec) Thread.sleep(20)
        assertEquals(1, ceka())
    }

    private companion object {
        const val CAS = 2_000_000L
    }
}
