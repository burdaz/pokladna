package cz.ok3nko.pokladna.pozadi

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.runBlocking
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * [PlanovacPozadi] nad WorkManagerem (docs/32 kap. 7.4). Jeden slot `eet-doslani-<p>` s `REPLACE`; **běžící doslání
 * se nepřepisuje**: `naplanuj` za běhu jen uloží odložený plán a worker ho po doběhnutí zapíše (REPLACE ruší i běžící
 * práci). Žádná metoda nehází; `naplanujUpozorneni` neblokuje (sériový executor).
 */
@Suppress("TooManyFunctions") // rozhraní PlanovacPozadi (6) + ochrana běžícího doslání a pomocné zápisy práce
internal class PlanovacWorkManager(
    context: Context,
    private val mono: () -> Long,
    private val tedS: () -> Long,
    private val logger: Logger?,
    val notifikace: NotifikaceEvidence,
    private val manager: () -> WorkManager = { WorkManager.getInstance(context.applicationContext) },
) : PlanovacPozadi {
    private val zamek = Any()
    private val doslaniBezi = HashSet<EetEnvironment>()
    private val odlozeny = HashMap<EetEnvironment, Long>()

    /** Poslední plán: (mono čas zadání, mono termín) – pro [naplanujNejvyse]. */
    private val naposledyNaplanovano = HashMap<EetEnvironment, Pair<Long, Long>>()
    private val executor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "pozadi-planovac").apply { isDaemon = true }
    }
    private val sit = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    override fun naplanuj(p: EetEnvironment, nejdrive: Duration) = bezpecne("naplanuj") {
        val ted = mono()
        val deadline = ted + nejdrive.inWholeMilliseconds.coerceAtLeast(0)
        synchronized(zamek) {
            naposledyNaplanovano[p] = ted to deadline
            if (p in doslaniBezi) odlozeny[p] = deadline else zapisDoslani(p, nejdrive, ExistingWorkPolicy.REPLACE)
        }
    }

    /**
     * Plán nejvýš za [nejdrive] (po `Limit`/`Chyba` dávky): kratší plán, který `core` zadal od [zacatekDavky]
     * (mono ms), se nepřepíše.
     */
    fun naplanujNejvyse(p: EetEnvironment, nejdrive: Duration, zacatekDavky: Long) = bezpecne("naplanujNejvyse") {
        val ted = mono()
        val deadline = ted + nejdrive.inWholeMilliseconds
        synchronized(zamek) {
            // kratší plán, který core zadal během dávky (podle času zadání, ne termínu – review 7d2)
            val core = naposledyNaplanovano[p]
            if (core != null && core.first >= zacatekDavky && core.second <= deadline) return@bezpecne
            naposledyNaplanovano[p] = ted to deadline
            if (p in doslaniBezi) odlozeny[p] = deadline else zapisDoslani(p, nejdrive, ExistingWorkPolicy.REPLACE)
        }
    }

    /** Čas mono ms pro [naplanujNejvyse]. */
    fun ted(): Long = mono()

    /**
     * Obalí běh workeru: [slot] = `true` jen pro `eet-doslani-<p>` (PLAN); jen ten chrání plán před `REPLACE`.
     * Po doběhnutí zapíše odložený plán.
     */
    suspend fun <T> behem(p: EetEnvironment, slot: Boolean, blok: suspend () -> T): T {
        if (slot) synchronized(zamek) { doslaniBezi.add(p) }
        try {
            return blok()
        } finally {
            if (slot) ukonciDoslani(p)
        }
    }

    private fun ukonciDoslani(p: EetEnvironment) = bezpecne("ukonciDoslani") {
        synchronized(zamek) {
            doslaniBezi.remove(p)
            val deadline = odlozeny.remove(p) ?: return@bezpecne
            val zbyva = (deadline - mono()).coerceAtLeast(0)
            zapisDoslani(p, zbyva.milliseconds, ExistingWorkPolicy.REPLACE)
        }
    }

    override fun naplanujUpozorneni(p: EetEnvironment, casS: Long) {
        try {
            executor.execute { bezpecne("upozorneni") { zapisUpozorneni(p, casS) } }
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "naplanujUpozorneni: ${e::class.simpleName}" }
        }
    }

    private fun zapisUpozorneni(p: EetEnvironment, casS: Long) {
        val wm = manager()
        val jmeno = PREFIX_UPOZORNENI + p.name
        val tag = tagCasu(casS)
        val platne = setOf(WorkInfo.State.ENQUEUED, WorkInfo.State.RUNNING, WorkInfo.State.SUCCEEDED)
        val existuje = wm.getWorkInfosForUniqueWork(jmeno).get().any { tag in it.tags && it.state in platne }
        if (existuje) return
        val zpozdeni = (casS - tedS()).coerceAtLeast(0)
        val pozadavek = OneTimeWorkRequestBuilder<UpozorneniWorker>()
            .setInitialDelay(zpozdeni, TimeUnit.SECONDS)
            .addTag(tag)
            .setInputData(workDataOf(K_PROSTREDI to p.name, K_CAS to casS))
            .build()
        wm.enqueueUniqueWork(jmeno, ExistingWorkPolicy.REPLACE, pozadavek)
    }

    override fun zrusUpozorneni(p: EetEnvironment) = bezpecne("zrusUpozorneni") {
        manager().cancelUniqueWork(PREFIX_UPOZORNENI + p.name)
        notifikace.zrus(p, DuvodNotifikace.TRZBY_CEKAJI)
    }

    /** Hned na sériovém executoru (texty se čtou ze zdrojů); pořadí zobrazení a zrušení zůstává. */
    override fun vyzvaAktualizace(p: EetEnvironment, plati: Boolean) = bezpecne("vyzvaAktualizace") {
        executor.execute {
            bezpecne("vyzvaAktualizace") {
                if (plati) {
                    runBlocking { notifikace.zobraz(p, DuvodNotifikace.AKTUALIZACE) }
                } else {
                    notifikace.zrus(p, DuvodNotifikace.AKTUALIZACE)
                }
            }
        }
    }

    override fun poStartu(povolene: Set<PovolenaDb>) = bezpecne("poStartu") {
        for (db in povolene.filter { it.rezim == RezimDb.PLNY }) {
            val p = db.prostredi
            synchronized(zamek) { zapisDoslani(p, Duration.ZERO, ExistingWorkPolicy.KEEP) }
            val pojistka = PeriodicWorkRequestBuilder<DoslaniWorker>(INTERVAL_POJISTKY_H, TimeUnit.HOURS)
                .setConstraints(sit)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_S, TimeUnit.SECONDS)
                .setInputData(workDataOf(K_PROSTREDI to p.name, K_SPOUSTEC to vstupSpoustece(Spoustec.POZADI)))
                .build()
            manager().enqueueUniquePeriodicWork(PREFIX_POJISTKA + p.name, ExistingPeriodicWorkPolicy.KEEP, pojistka)
        }
    }

    override fun poObnoveSite(p: EetEnvironment) = bezpecne("poObnoveSite") {
        val pozadavek = OneTimeWorkRequestBuilder<DoslaniWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setConstraints(sit)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_S, TimeUnit.SECONDS)
            .setInputData(workDataOf(K_PROSTREDI to p.name, K_SPOUSTEC to vstupSpoustece(Spoustec.SIT)))
            .build()
        manager().enqueueUniqueWork(PREFIX_SIT + p.name, ExistingWorkPolicy.KEEP, pozadavek)
    }

    private fun zapisDoslani(p: EetEnvironment, nejdrive: Duration, politika: ExistingWorkPolicy) {
        val pozadavek: OneTimeWorkRequest = OneTimeWorkRequestBuilder<DoslaniWorker>()
            .setInitialDelay(nejdrive.inWholeMilliseconds.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .setConstraints(sit)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_S, TimeUnit.SECONDS)
            .setInputData(workDataOf(K_PROSTREDI to p.name, K_SPOUSTEC to vstupSpoustece(Spoustec.PLAN)))
            .build()
        manager().enqueueUniqueWork(PREFIX_DOSLANI + p.name, politika, pozadavek)
    }

    private inline fun bezpecne(co: String, blok: () -> Unit) {
        try {
            blok()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "workmanager.$co: ${e::class.simpleName}" }
        }
    }

    private companion object {
        const val INTERVAL_POJISTKY_H = 6L
        const val BACKOFF_S = 60L
    }
}

/** Plán po `Limit` dávky: nejvýš za 30 s. */
internal val PLAN_PO_LIMITU: Duration = 30.seconds

/**
 * Pojistka po `Chyba` dávky, kdyby `core` nenaplánoval nic: mez `core` (1 min) + [REZERVA_POPREDI]. Plán `core` tak
 * zůstane i v popředí, kde ho [PlanovacOdesilaniImpl] odsouvá o rezervu za časovač.
 */
internal val PLAN_PO_CHYBE: Duration = 1.minutes + REZERVA_POPREDI
