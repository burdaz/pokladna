package cz.ok3nko.pokladna.platnost

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.prostredi.PlatnostBuildu
import cz.ok3nko.pokladna.prostredi.TerminOznameniBuildu
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.notif_build_text
import cz.ok3nko.pokladna.resources.notif_build_title
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import org.jetbrains.compose.resources.getString
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter

/** Pevná ID oznámení o konci platnosti buildu (48, 24 a 2 h předem); nekolidují s `eet-*` evidence. */
internal val ID_OZNAMENI_BUILDU: List<String> = listOf("pokladna-build-48", "pokladna-build-24", "pokladna-build-2")

internal fun idOznameniBuildu(hodinPredKoncem: Int): String = "pokladna-build-$hodinPredKoncem"

/** Tenká vrstva nad `UNUserNotificationCenter` pro oznámení buildu (v testech náhrada). */
internal interface CentrumOznameniBuildu {
    /** Odebere čekající oznámení s [ids]. */
    fun odeberCekajici(ids: List<String>)

    /** Zadá jednorázové oznámení [id] za [zaS] sekund (> 0). */
    fun pridej(id: String, titulek: String, text: String, zaS: Long)
}

/**
 * Při startu procesu: nejdřív odebere všechna tři ID (nový build s jiným `PokladnaSestavenoS` tak nahradí staré
 * termíny), pak přidá jen ta s termínem v budoucnosti. Mimo TestFlight ([platnost] `null`) jen odebere. Text o
 * doslání čekajících tržeb je vždy (při plánování nejde vědět, zda v době doručení něco čeká). O oprávnění se
 * nežádá; bez něj systém oznámení tiše zahodí.
 */
internal suspend fun naplanujOznameniBuildu(
    platnost: PlatnostBuildu?,
    tedS: Long,
    centrum: CentrumOznameniBuildu,
    texty: suspend (konecS: Long) -> Pair<String, String> = ::textyOznameniBuildu,
) {
    centrum.odeberCekajici(ID_OZNAMENI_BUILDU)
    if (platnost == null) return
    val budouci: List<TerminOznameniBuildu> = platnost.terminyOznameni(tedS)
    if (budouci.isEmpty()) return
    val (titulek, text) = texty(platnost.konecS)
    for (t in budouci) {
        centrum.pridej(idOznameniBuildu(t.hodinPredKoncem), titulek, text, t.terminS - tedS)
    }
}

private suspend fun textyOznameniBuildu(konecS: Long): Pair<String, String> =
    getString(Res.string.notif_build_title) to getString(Res.string.notif_build_text, formatDatum(konecS))

/** `UNUserNotificationCenter`; chyba zadání se jen zaloguje (kód, bez textu). */
internal class UNCentrumOznameniBuildu(private val logger: Logger?) : CentrumOznameniBuildu {
    private val centrum: UNUserNotificationCenter get() = UNUserNotificationCenter.currentNotificationCenter()

    override fun odeberCekajici(ids: List<String>) {
        centrum.removePendingNotificationRequestsWithIdentifiers(ids)
    }

    override fun pridej(id: String, titulek: String, text: String, zaS: Long) {
        val obsah = UNMutableNotificationContent()
        obsah.setTitle(titulek)
        obsah.setBody(text)
        obsah.setSound(UNNotificationSound.defaultSound)
        val spoustec = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
            timeInterval = zaS.toDouble(),
            repeats = false,
        )
        centrum.addNotificationRequest(UNNotificationRequest.requestWithIdentifier(id, obsah, spoustec)) { chyba ->
            if (chyba != null) logger?.w(tag = TAG_PLATNOST) { "oznameni.add $id: kod=${chyba.code}" }
        }
    }
}

internal const val TAG_PLATNOST = "PlatnostBuildu"
