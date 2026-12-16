package cz.ok3nko.pokladna.pozadi

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import cz.ok3nko.pokladna.core.Zalozeni
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals

class DoslaniWorkerTest {
    private fun worker(t: TestRelace, vstup: Map<String, String>): DoslaniWorker {
        val planovac = testPlanovac(testWorkManager())
        val tovarna = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, p: WorkerParameters) =
                DoslaniWorker(appContext, p, t.relace, planovac, null)
        }
        return TestListenableWorkerBuilder<DoslaniWorker>(testCtx())
            .setWorkerFactory(tovarna)
            .setInputData(workDataOf(*vstup.map { it.key to it.value }.toTypedArray()))
            .build()
    }

    @Test
    fun jineProstrediNezJedinaPlnaDbVedeKFailureBezOtevreni() {
        val t = TestRelace()
        val vysledek = runBlocking { worker(t, mapOf(K_PROSTREDI to "PRODUKCE", K_SPOUSTEC to "PLAN")).doWork() }
        assertEquals(ListenableWorker.Result.failure(), vysledek)
        assertEquals(0, t.otevreni.get())
    }

    @Test
    fun neznamySpoustecVedeKFailureBezOtevreni() {
        val t = TestRelace()
        val vysledek = runBlocking { worker(t, mapOf(K_PROSTREDI to "PLAYGROUND", K_SPOUSTEC to "START")).doWork() }
        assertEquals(ListenableWorker.Result.failure(), vysledek)
        assertEquals(0, t.otevreni.get())
    }

    @Test
    fun chybejiciDbVedeKSuccessANezakladaSe() {
        val t = TestRelace()
        val vysledek = runBlocking { worker(t, mapOf(K_PROSTREDI to "PLAYGROUND", K_SPOUSTEC to "PLAN")).doWork() }
        assertEquals(ListenableWorker.Result.success(), vysledek)
        assertEquals(1, t.otevreni.get())
        assertEquals(Zalozeni.NEZAKLADAT, t.posledniZalozeni.get())
    }

    @Test
    fun chybaIoVedeKRetry() {
        val t = TestRelace(vysledek = cz.ok3nko.pokladna.core.OtevreniVysledek.ChybaIo(10))
        val vysledek = runBlocking { worker(t, mapOf(K_PROSTREDI to "PLAYGROUND", K_SPOUSTEC to "POZADI")).doWork() }
        assertEquals(ListenableWorker.Result.retry(), vysledek)
    }
}
