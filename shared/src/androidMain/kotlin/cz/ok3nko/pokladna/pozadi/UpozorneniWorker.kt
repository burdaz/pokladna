package cz.ok3nko.pokladna.pozadi

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.log.logovaniProcesu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Upozornění R7 (docs/32 kap. 7.8): tržby čekají déle než 24 h (`po24h`/`po48h`) nebo existují odložené DB.
 * Prostředí ze vstupu jen porovná s jedinou plnou DB (neshoda → `failure` bez DB i notifikace); DB neotevírá
 * zakládáním. DB nejde otevřít → obecná notifikace „evidence neběží“ (jen PRODUKCE).
 */
internal class UpozorneniWorker(
    ctx: Context,
    params: WorkerParameters,
    private val relace: RelaceDb,
    private val notifikace: NotifikaceEvidence,
    private val logger: Logger?,
) : CoroutineWorker(ctx, params) {

    @Suppress("ReturnCount", "CyclomaticComplexMethod") // jeden sled: vstup, otevření, přepočet, notifikace, výsledek
    override suspend fun doWork(): Result {
        try {
            logovaniProcesu()
            val db = relace.jedinaPlna()?.takeIf { it.prostredi.name == inputData.getString(K_PROSTREDI) }
                ?: return Result.failure()
            val p = db.prostredi
            val v = relace.otevriProPozadi(db, Zalozeni.NEZAKLADAT)
            // Přechodné stavy → retry: úloha nesmí skončit SUCCEEDED bez rozhodnutí, jinak by naplanujUpozorneni
            // stejnou hranici R7 už znovu nenaplánoval (stejný tag času).
            if (v is OtevreniVysledek.Ok) {
                val fronta = v.core.fronta
                val stav = withTimeoutOrNull(CEKANI_PREPOCTU_MS) { fronta.stav.first { it != StavFronty.POCATECNI } }
                    ?: return Result.retry()
                val odlozene = v.upozorneni.any { it is UpozorneniPriOtevreni.OdlozeneDb }
                val pozde = stav.po24h > 0 || stav.po48h > 0
                val zobrazeno = !pozde || notifikace.zobraz(p, DuvodNotifikace.TRZBY_CEKAJI)
                if (odlozene) notifikace.poOtevreni(p, v)
                // vypnuté notifikace: nesmí skončit SUCCEEDED, jinak by se po pozdějším povolení stejná hranice už
                // nenaplánovala; FAILED ji při dalším startu procesu naplánuje znovu
                if (!zobrazeno) return Result.failure()
            } else {
                notifikace.poOtevreni(p, v)
                if (v is OtevreniVysledek.ChybaIo || v == OtevreniVysledek.NedostupnaDoOdemceni) return Result.retry()
            }
            return Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
            logger?.w(tag = TAG_POZADI) { "upozorneni: ${t::class.simpleName}" }
            return Result.retry()
        }
    }

    private companion object {
        const val CEKANI_PREPOCTU_MS = 5_000L
    }
}
