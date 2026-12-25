package cz.ok3nko.pokladna.pozadi

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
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
import cz.ok3nko.pokladna.resources.notif_update_text
import cz.ok3nko.pokladna.resources.notif_update_title
import kotlinx.coroutines.CancellationException
import org.jetbrains.compose.resources.getString

/**
 * Důvod notifikace; každý má na prostředí vlastní pevné ID (docs/32 kap. 7.8). [posun] stávajících důvodů se nemění,
 * jinak by nová verze aplikace nepoznala notifikaci, kterou zobrazila stará.
 */
@Suppress("MagicNumber") // pevné posuny ID
internal enum class DuvodNotifikace(val posun: Int) {
    TRZBY_CEKAJI(0),
    EVIDENCE_NEBEZI(1),
    ODLOZENE_DB(2),

    /** Aplikace neumí ověřit podpis FS, pomůže jen aktualizace (docs/49 kap. 13). */
    AKTUALIZACE(10),
}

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
    /** @return notifikace je zobrazená (i z dřívějška); `false` = vypnuté nebo chyba, obsluha se nic nedozvěděla. */
    @Suppress("ReturnCount") // brzké návraty: notifikace vypnuté, už aktivní
    suspend fun zobraz(p: EetEnvironment, duvod: DuvodNotifikace): Boolean {
        try {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return false
            val kanal = nm.getNotificationChannel(KANAL_EVIDENCE)?.importance
            if (!nm.areNotificationsEnabled() || kanal == NotificationManager.IMPORTANCE_NONE) {
                logger?.i(tag = TAG_POZADI) { "notifikace vypnuté: ${duvod.name}" }
                return false
            }
            val id = idNotifikace(p, duvod)
            if (nm.activeNotifications.any { it.id == id }) return true
            val t = texty(duvod)
            nm.createNotificationChannel(
                NotificationChannel(KANAL_EVIDENCE, t.kanal, NotificationManager.IMPORTANCE_DEFAULT),
            )
            // běžící zkoušku ukončí a vynese ostrou část (docs/45 kap. 3.5); ostrá Activity se jen vynese dopředu
            val spusteni = context.packageManager.getLaunchIntentForPackage(context.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val akce = spusteni?.let {
                val priznaky = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                PendingIntent.getActivity(context, id, it, priznaky)
            }
            val n = Notification.Builder(context, KANAL_EVIDENCE)
                .setSmallIcon(android.R.drawable.stat_sys_warning)
                .setContentTitle(t.titulek)
                .setContentText(t.text)
                .setStyle(Notification.BigTextStyle().bigText(t.text)) // jinak systém delší větu ořízne
                .setOnlyAlertOnce(true)
                .setAutoCancel(true)
                .setContentIntent(akce)
                .build()
            nm.notify(id, n)
            return true
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "notifikace: ${e::class.simpleName}" }
            return false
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
        val odlozene = when (v) {
            is OtevreniVysledek.Ok -> v.upozorneni.any { it is UpozorneniPriOtevreni.OdlozeneDb }
            is OtevreniVysledek.Chybi -> v.odlozene.isNotEmpty()
            else -> false
        }
        // každý výsledek kromě Ok, Chybi a přechodného stavu před prvním odemčením = evidence neběží (docs/22
        // kap. 15 ke S6): i MigraceSelhala, NovejsiSchema, Nesoulad…, NevhodnaPlatforma, ChybaIo bez příznaku
        val nebezi = when (v) {
            is OtevreniVysledek.Ok, is OtevreniVysledek.Chybi, OtevreniVysledek.NedostupnaDoOdemceni -> false
            else -> true
        }
        val duvod = when {
            odlozene -> DuvodNotifikace.ODLOZENE_DB
            nebezi -> DuvodNotifikace.EVIDENCE_NEBEZI
            else -> null
        }
        if (duvod != null) zobraz(p, duvod)
    }
}

/** Kanál notifikací evidence; vzniká až s první notifikací. */
internal const val KANAL_EVIDENCE = "evidence"

private const val ID_ZAKLAD = 9100

/** Odstup ID mezi prostředími. */
private const val ID_NA_PROSTREDI = 3

/** Pevné ID na prostředí a důvod. */
internal fun idNotifikace(p: EetEnvironment, duvod: DuvodNotifikace): Int =
    ID_ZAKLAD + p.ordinal * ID_NA_PROSTREDI + duvod.posun

private suspend fun textyZResources(duvod: DuvodNotifikace): TextNotifikace {
    val (titulek, text) = when (duvod) {
        DuvodNotifikace.TRZBY_CEKAJI -> Res.string.notif_late_title to Res.string.notif_late_text
        DuvodNotifikace.EVIDENCE_NEBEZI -> Res.string.notif_stopped_title to Res.string.notif_stopped_text
        DuvodNotifikace.ODLOZENE_DB -> Res.string.notif_old_db_title to Res.string.notif_old_db_text
        DuvodNotifikace.AKTUALIZACE -> Res.string.notif_update_title to Res.string.notif_update_text
    }
    return TextNotifikace(getString(titulek), getString(text), getString(Res.string.notif_channel_name))
}
