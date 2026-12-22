package cz.ok3nko.pokladna.pozadi

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.log.logovaniProcesu
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * Doslání tržeb na pozadí (docs/32 kap. 7.4): `eet-doslani-<p>` (PLAN), `eet-sit-<p>` (SIT) a `eet-pojistka-<p>`
 * (POZADI). Prostředí ze vstupu se jen porovná s jedinou plnou DB grafu (neshoda → `failure` bez otevření DB);
 * pozadí DB nikdy nezakládá. Žádná výjimka neopustí `doWork`.
 */
internal class DoslaniWorker(
    ctx: Context,
    params: WorkerParameters,
    private val relace: RelaceDb,
    private val planovac: PlanovacWorkManager,
    private val logger: Logger?,
) : CoroutineWorker(ctx, params) {

    @Suppress("ReturnCount") // brzké návraty `failure` před otevřením DB jsou čitelnější než vnořování
    override suspend fun doWork(): Result {
        try {
            logovaniProcesu()
            val db = relace.jedinaPlna()?.takeIf { it.prostredi.name == inputData.getString(K_PROSTREDI) }
                ?: return Result.failure()
            val s = spoustecZVstupu(inputData.getString(K_SPOUSTEC)) ?: return Result.failure()
            val zacatek = planovac.ted()
            return planovac.behem(db.prostredi, slot = s == Spoustec.PLAN) { davka(db, s, zacatek) }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
            logger?.w(tag = TAG_POZADI) { "doslani: ${t::class.simpleName}" }
            return Result.success()
        }
    }

    private suspend fun davka(db: PovolenaDb, s: Spoustec, zacatek: Long): ListenableWorker.Result {
        val p = db.prostredi
        val v = relace.otevriProPozadi(db, Zalozeni.NEZAKLADAT)
        planovac.notifikace.poOtevreni(p, v)
        if (v is OtevreniVysledek.Ok) {
            planPoDavce(v.core.fronta.zpracuj(s, limitPro(s)))?.let { planovac.naplanujNejvyse(p, it, zacatek) }
            return Result.success()
        }
        return if (v is OtevreniVysledek.ChybaIo) Result.retry() else Result.success()
    }
}

private val LIMIT_PLAN: Duration = 8.minutes
private val LIMIT_SIT: Duration = 2.minutes

/** Rozpočet dávky: PLAN a POZADI 8 min, SIT 2 min (kap. 7.4). */
internal fun limitPro(s: Spoustec): Duration = if (s == Spoustec.SIT) LIMIT_SIT else LIMIT_PLAN

/**
 * Nejpozdější další průchod po dávce; `null` = plánuje jen `core`. Po `Chyba` mez `core` s rezervou popředí (docs/16
 * kap. 5.8), takže jeho plán zůstane v pozadí i v popředí a tento platí, jen když `core` nenaplánoval nic.
 */
internal fun planPoDavce(v: VysledekDavky): Duration? = when (v) {
    VysledekDavky.Limit -> PLAN_PO_LIMITU
    is VysledekDavky.Chyba -> PLAN_PO_CHYBE
    else -> null
}
