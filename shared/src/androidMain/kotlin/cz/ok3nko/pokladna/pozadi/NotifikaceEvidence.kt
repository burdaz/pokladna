package cz.ok3nko.pokladna.pozadi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.notif_channel_name
import cz.ok3nko.pokladna.resources.notif_late_text
import cz.ok3nko.pokladna.resources.notif_late_title
import cz.ok3nko.pokladna.resources.notif_old_db_text
import cz.ok3nko.pokladna.resources.notif_old_db_title
import cz.ok3nko.pokladna.resources.notif_stopped_text
import cz.ok3nko.pokladna.resources.notif_stopped_title
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.getString

/** Důvod notifikace; každý má na prostředí vlastní pevné ID (docs/32 kap. 7.8). */
internal enum class DuvodNotifikace { TRZBY_CEKAJI, EVIDENCE_NEBEZI, ODLOZENE_DB }

/** Titulek a text notifikace. */
internal class TextNotifikace(val titulek: String, val text: String, val kanal: String)

/**
 * Notifikace evidence (kanál `evidence`): pevné ID na prostředí a důvod, `setOnlyAlertOnce`, bez částek, čísel
 * účtenek a EIČ. Je-li notifikace se stejným ID už aktivní, nezobrazuje se znovu. Bez oprávnění nebo s vypnutými
 * notifikacemi jen log I. Nic nehází (kromě `CancellationException`); log jen `simpleName`.
 */
internal class NotifikaceEvidence(
    private val context: Context,
    private val logger: Logger?,
    private val texty: suspend (DuvodNotifikace) -> TextNotifikace = ::textyZResources,
) {
    suspend fun zobraz(p: EetEnvironment, duvod: DuvodNotifikace) {
        try {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            if (!nm.areNotificationsEnabled()) {
                logger?.i(tag = TAG_POZADI) { "notifikace vypnuté: ${duvod.name}" }
                return
            }
            val id = idNotifikace(p, duvod)
            if (nm.activeNotifications.any { it.id == id }) return
            val t = texty(duvod)
            nm.createNotificationChannel(
                NotificationChannel(KANAL_EVIDENCE, t.kanal, NotificationManager.IMPORTANCE_DEFAULT),
            )
            val spusteni = context.packageManager.getLaunchIntentForPackage(context.packageName)
            val akce = spusteni?.let {
                PendingIntent.getActivity(context, id, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            }
            val n = Notification.Builder(context, KANAL_EVIDENCE)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle(t.titulek)
                .setContentText(t.text)
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setContentIntent(akce)
                .build()
            nm.notify(id, n)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "notifikace: ${e::class.simpleName}" }
        }
    }

    /** Zruší zobrazenou notifikaci důvodu. Nehází. */
    fun zrus(p: EetEnvironment, duvod: DuvodNotifikace) {
        try {
            context.getSystemService(NotificationManager::class.java)?.cancel(idNotifikace(p, duvod))
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "zrus notifikaci: ${e::class.simpleName}" }
        }
    }

    /**
     * Notifikace podle výsledku otevření DB na pozadí (docs/32 kap. 7.8). „Evidence neběží“ a „starší databáze“ jen
     * v PRODUKCI (v playgroundu jen log).
     */
    suspend fun poOtevreni(p: EetEnvironment, v: OtevreniVysledek) {
        if (p != EetEnvironment.PRODUKCE) return
        val duvod = when (v) {
            is OtevreniVysledek.Ok ->
                DuvodNotifikace.ODLOZENE_DB.takeIf { v.upozorneni.any { it is UpozorneniPriOtevreni.OdlozeneDb } }
            is OtevreniVysledek.Chybi -> DuvodNotifikace.ODLOZENE_DB.takeIf { v.odlozene.isNotEmpty() }
            is OtevreniVysledek.ChybaIo -> DuvodNotifikace.EVIDENCE_NEBEZI.takeIf { v.cekaPriznak }
            is OtevreniVysledek.Poskozena, is OtevreniVysledek.NeocekavanaChyba -> DuvodNotifikace.EVIDENCE_NEBEZI
            else -> null
        }
        if (duvod != null) zobraz(p, duvod)
    }

    private companion object {
        const val KANAL_EVIDENCE = "evidence"
    }
}

private const val ID_ZAKLAD = 9100

/** Pevné ID na prostředí a důvod. */
internal fun idNotifikace(p: EetEnvironment, duvod: DuvodNotifikace): Int =
    ID_ZAKLAD + p.ordinal * DuvodNotifikace.entries.size + duvod.ordinal

private suspend fun textyZResources(duvod: DuvodNotifikace): TextNotifikace {
    val kanal = getString(Res.string.notif_channel_name)
    return when (duvod) {
        DuvodNotifikace.TRZBY_CEKAJI ->
            TextNotifikace(getString(Res.string.notif_late_title), getString(Res.string.notif_late_text), kanal)
        DuvodNotifikace.EVIDENCE_NEBEZI ->
            TextNotifikace(getString(Res.string.notif_stopped_title), getString(Res.string.notif_stopped_text), kanal)
        DuvodNotifikace.ODLOZENE_DB ->
            TextNotifikace(getString(Res.string.notif_old_db_title), getString(Res.string.notif_old_db_text), kanal)
    }
}
