package cz.ok3nko.pokladna.pozadi

import android.content.Context
import androidx.test.platform.app.InstrumentationRegistry
import androidx.work.Configuration
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

internal fun testCtx(): Context = InstrumentationRegistry.getInstrumentation().targetContext

/** Testovací WorkManager: nic se nespouští skutečně (továrna vrací jen `NoOpWorker`). */
internal fun testWorkManager(): WorkManager {
    val cfg = Configuration.Builder()
        .setExecutor(SynchronousExecutor())
        .setWorkerFactory(PokladnaWorkerFactory { null })
        .build()
    WorkManagerTestInitHelper.initializeTestWorkManager(testCtx(), cfg)
    return WorkManager.getInstance(testCtx())
}

internal fun povoleno(): StavStartu = OvereneProstredi.vyhodnot(
    VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI, druhProcesu = DruhProcesu.HLAVNI),
)

internal fun koinSe(vararg moduly: org.koin.core.module.Module): Koin = koinApplication { modules(*moduly) }.koin

/** `RelaceDb` bez I/O: počítá otevření a pamatuje si, s jakým `Zalozeni` se volalo; vrací [vysledek]. */
internal class TestRelace(
    val vysledek: OtevreniVysledek = OtevreniVysledek.Chybi(emptyList(), false),
    povolene: Set<PovolenaDb> = setOf(PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)),
) {
    val otevreni = AtomicInteger(0)
    val posledniZalozeni = AtomicReference<Zalozeni?>(null)
    val relace = RelaceDb(
        povolene = povolene,
        produkcePovolena = true,
        scope = CoroutineScope(Job()),
        logger = null,
    ) { _, zalozeni ->
        otevreni.incrementAndGet()
        posledniZalozeni.set(zalozeni)
        vysledek
    }
}

internal fun testPlanovac(wm: WorkManager, mono: () -> Long = { 0L }): PlanovacWorkManager = PlanovacWorkManager(
    context = testCtx(),
    mono = mono,
    tedS = { 1_000_000L },
    logger = null,
    notifikace = NotifikaceEvidence(testCtx(), null),
    manager = { wm },
)

internal fun koinModulSe(stav: StavStartu, vararg dalsi: org.koin.core.module.Module): Koin =
    koinSe(module { single<StavStartu> { stav } }, *dalsi)
