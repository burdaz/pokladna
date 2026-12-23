package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.notif_deadline_text
import cz.ok3nko.pokladna.resources.notif_deadline_title
import cz.ok3nko.pokladna.resources.notif_late_text
import cz.ok3nko.pokladna.resources.notif_late_title
import cz.ok3nko.pokladna.resources.notif_reminder_text
import cz.ok3nko.pokladna.resources.notif_reminder_title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.getString
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/** Druhy místních oznámení evidence (docs/52 kap. 4.6); každý má na prostředí pevné ID `<předpona>-<prostředí>`. */
internal enum class DruhOznameni(val predpona: String) {
    /** R7: tržby bez POK déle než 24 h (stávající texty `notif_late_*`; počítá i `ODMITNUTA`). */
    R7("eet-r7"),

    /** 2 h od odchodu z aplikace, jen tržby `CEKA` bez blokace. */
    PRIPOMINKA("eet-pripominka"),

    /** Nejstarší čekající tržba + 40 h. */
    LHUTA("eet-lhuta"),
}

internal fun idOznameni(p: EetEnvironment, druh: DruhOznameni): String = "${druh.predpona}-${p.name}"

/** Plánování místních oznámení (v testech náhrada za `UNUserNotificationCenter`). */
internal interface OznameniEvidenceIos {
    /** Naplánuje [druh] za [zaS] sekund od teď (stejné ID nahradí předchozí); neodkládá se, doručí i bez aplikace. */
    fun naplanuj(p: EetEnvironment, druh: DruhOznameni, zaS: Long)

    /** Zruší naplánované i už doručené oznámení [druh]. */
    fun zrus(p: EetEnvironment, druh: DruhOznameni)
}

internal class TextOznameni(val titulek: String, val text: String)

/**
 * Oznámení nad `UNUserNotificationCenter`. Operace se provádějí **v pořadí zadání** jedním konzumentem (zrušení
 * nesmí předběhnout dřív zadané plánování). Bez oprávnění systém oznámení tiše zahodí. Texty jsou bez částek a čísel
 * účtenek; log jen druh a kód chyby.
 */
internal class OznameniEvidenceIosSystem(
    scope: CoroutineScope,
    private val logger: Logger?,
    private val texty: suspend (DruhOznameni) -> TextOznameni = ::textyZResources,
) : OznameniEvidenceIos {
    private val fronta = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (operace in fronta) {
                try {
                    operace()
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    logger?.w(tag = TAG_POZADI) { "oznameni: ${e::class.simpleName}" }
                }
            }
        }
    }

    override fun naplanuj(p: EetEnvironment, druh: DruhOznameni, zaS: Long) {
        fronta.trySend {
            val t = texty(druh)
            val obsah = UNMutableNotificationContent()
            obsah.setTitle(t.titulek)
            obsah.setBody(t.text)
            obsah.setSound(UNNotificationSound.defaultSound)
            val spoustec = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
                timeInterval = zaS.coerceAtLeast(1).toDouble(),
                repeats = false,
            )
            val zadost = UNNotificationRequest.requestWithIdentifier(idOznameni(p, druh), obsah, spoustec)
            UNUserNotificationCenter.currentNotificationCenter().addNotificationRequest(zadost) { chyba ->
                if (chyba != null) logger?.w(tag = TAG_POZADI) { "oznameni.add ${druh.name}: kod=${chyba.code}" }
            }
        }
    }

    override fun zrus(p: EetEnvironment, druh: DruhOznameni) {
        fronta.trySend {
            val id = listOf(idOznameni(p, druh))
            val centrum = UNUserNotificationCenter.currentNotificationCenter()
            centrum.removePendingNotificationRequestsWithIdentifiers(id)
            centrum.removeDeliveredNotificationsWithIdentifiers(id)
        }
    }
}

private suspend fun textyZResources(druh: DruhOznameni): TextOznameni = when (druh) {
    DruhOznameni.R7 -> TextOznameni(getString(Res.string.notif_late_title), getString(Res.string.notif_late_text))

    DruhOznameni.PRIPOMINKA ->
        TextOznameni(getString(Res.string.notif_reminder_title), getString(Res.string.notif_reminder_text))

    DruhOznameni.LHUTA ->
        TextOznameni(getString(Res.string.notif_deadline_title), getString(Res.string.notif_deadline_text))
}
