package cz.ok3nko.pokladna.pozadi

import android.content.Context
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import cz.ok3nko.pokladna.prostredi.DuvodBlokace
import cz.ok3nko.pokladna.prostredi.StavStartu
import org.koin.core.Koin
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/** Továrna nikdy nevrací `null` a mimo `Povoleno` (i při chybě) vyrobí jen `NoOpWorker` (docs/32 kap. 7.4, BZ-8). */
class WorkerFactoryTest {
    private val tridy = listOf(
        DoslaniWorker::class.java.name,
        UpozorneniWorker::class.java.name,
        "androidx.work.impl.workers.ConstraintTrackingWorker",
        "androidx.work.impl.workers.DiagnosticsWorker",
        "cz.ok3nko.NeexistujiciWorker",
        "",
    )

    /** Vyrobí worker přes testovanou továrnu pod jménem [trida] (builder jméno nahradí obalem). */
    private fun vyrob(tovarna: WorkerFactory, trida: String): ListenableWorker? {
        val obal = object : WorkerFactory() {
            override fun createWorker(appContext: Context, workerClassName: String, p: WorkerParameters) =
                tovarna.createWorker(appContext, trida, p)
        }
        // builder kontroluje typ přes isAssignableFrom: ListenableWorker připustí každý worker továrny
        return TestListenableWorkerBuilder.from(testCtx(), ListenableWorker::class.java)
            .setWorkerFactory(obal)
            .build()
    }

    private fun overNoOp(tovarna: WorkerFactory) {
        for (t in tridy) {
            val w = vyrob(tovarna, t)
            assertNotNull(w, t)
            assertIs<NoOpWorker>(w, t)
            assertEquals(androidx.work.ListenableWorker.Result.failure(), w.startWork().get(), t)
        }
    }

    @Test
    fun zablokovanoVyrobiJenNoOp() {
        val relace = TestRelace()
        val koin = koinModulSe(
            StavStartu.Zablokovano(DuvodBlokace.CIZI_ID, "debug"),
            module { single { relace.relace } },
        )
        overNoOp(PokladnaWorkerFactory { koin })
        assertEquals(0, relace.otevreni.get(), "žádné otevření DB")
    }

    @Test
    fun bezGrafuVyrobiNoOp() {
        overNoOp(PokladnaWorkerFactory { null })
    }

    @Test
    fun vyjimkaPriZiskaniGrafuVyrobiNoOp() {
        overNoOp(PokladnaWorkerFactory { error("graf") })
    }

    @Test
    fun povolenoBezSluzebVyrobiNoOp() {
        // chybí RelaceDb i plánovač → výjimka při `get()` → NoOpWorker
        val koin: Koin = koinModulSe(povoleno())
        overNoOp(PokladnaWorkerFactory { koin })
    }

    @Test
    fun povolenoNeznamaTridaVyrobiNoOp() {
        val relace = TestRelace()
        val koin = koinModulSe(
            povoleno(),
            module {
                single { relace.relace }
                single<PlanovacPozadi> { testPlanovac(testWorkManager()) }
            },
        )
        val tovarna = PokladnaWorkerFactory { koin }
        for (t in tridy.filter { it != DoslaniWorker::class.java.name && it != UpozorneniWorker::class.java.name }) {
            assertIs<NoOpWorker>(vyrob(tovarna, t), t)
        }
        assertEquals(0, relace.otevreni.get())
    }

    @Test
    fun povolenoZnamaTridaVyrobiSkutecnyWorker() {
        val relace = TestRelace()
        val koin = koinModulSe(
            povoleno(),
            module {
                single { relace.relace }
                single<PlanovacPozadi> { testPlanovac(testWorkManager()) }
            },
        )
        val tovarna = PokladnaWorkerFactory { koin }
        assertIs<DoslaniWorker>(vyrob(tovarna, DoslaniWorker::class.java.name))
        assertIs<UpozorneniWorker>(vyrob(tovarna, UpozorneniWorker::class.java.name))
    }
}
