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
import cz.ok3nko.pokladna.resources.notif_update_text
import cz.ok3nko.pokladna.resources.notif_update_title
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.getString
import platform.UserNotifications.UNMutableNotificationContent
import platform.UserNotifications.UNNotification
import platform.UserNotifications.UNNotificationRequest
import platform.UserNotifications.UNNotificationSound
import platform.UserNotifications.UNTimeIntervalNotificationTrigger
import platform.UserNotifications.UNUserNotificationCenter
import kotlin.coroutines.resume
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Druhy místních oznámení evidence (docs/52 kap. 4.6); každý má na prostředí pevné ID `<předpona>-<prostředí>`. */
internal enum class DruhOznameni(val predpona: String) {
    /** R7: tržby bez POK déle než 24 h (stávající texty `notif_late_*`; počítá i `ODMITNUTA`). */
    R7("eet-r7"),

    /** 2 h od odchodu z aplikace, jen tržby `CEKA` bez blokace. */
    PRIPOMINKA("eet-pripominka"),

    /** Nejstarší čekající tržba + 40 h. */
    LHUTA("eet-lhuta"),

    /** Aplikace neumí ověřit podpis FS, pomůže jen aktualizace (docs/49 kap. 13); hned, bez termínu. */
    AKTUALIZACE("eet-aktualizace"),
}

internal fun idOznameni(p: EetEnvironment, druh: DruhOznameni): String = "${druh.predpona}-${p.name}"

/** Plánování místních oznámení (v testech náhrada za `UNUserNotificationCenter`). */
internal interface OznameniEvidenceIos {
    /**
     * Naplánuje [druh] za [zaS] sekund od teď (≤ 0 → hned; stejné ID nahradí předchozí), [terminS] = termín v s od
     * epochy. **Čeká-li nebo už bylo doručeno oznámení [druh] se stejným termínem** (i z předchozího procesu), nic
     * se nezadá (docs/52 kap. 4.6, O7). Neodkládá se, doručí se i bez aplikace.
     */
    fun naplanuj(p: EetEnvironment, druh: DruhOznameni, zaS: Long, terminS: Long)

    /** Zruší naplánované i už doručené oznámení [druh]. */
    fun zrus(p: EetEnvironment, druh: DruhOznameni)

    /**
     * Počká, až se provedou všechny dosud zadané operace (O1): úloha na pozadí ho volá před `setTaskCompleted` /
     * `endBackgroundTask`, jinak by systém proces uspal dřív, než se oznámení zadají nebo zruší.
     */
    suspend fun pockejNaZadane()
}

internal class TextOznameni(val titulek: String, val text: String)

/** Tenká vrstva nad `UNUserNotificationCenter` (v testech náhrada). */
internal interface CentrumOznameni {
    /** Termíny (`userInfo`) **čekajících i doručených** oznámení s [id]. */
    suspend fun terminy(id: String): Set<Long>

    /** Zadá oznámení a počká na potvrzení systému. */
    suspend fun pridej(id: String, text: TextOznameni, zaS: Long, terminS: Long)

    /** Odebere čekající i doručené oznámení s [id]. */
    fun odeber(id: String)
}

/** Nejdelší doba jedné operace se systémem oznámení (completion handler nemusí přijít). */
private val STROP_OPERACE: Duration = 5.seconds

/**
 * Oznámení nad [CentrumOznameni]. Operace se provádějí **v pořadí zadání** jedním konzumentem (zrušení nesmí
 * předběhnout dřív zadané plánování; kontrola termínu se provede až po předchozích operacích). Bez oprávnění systém
 * oznámení tiše zahodí. Texty jsou bez částek a čísel účtenek; log jen druh a kód chyby.
 */
internal class OznameniEvidenceIosSystem(
    scope: CoroutineScope,
    private val logger: Logger?,
    private val centrum: CentrumOznameni = UNCentrumOznameni(logger),
    private val texty: suspend (DruhOznameni) -> TextOznameni = ::textyZResources,
) : OznameniEvidenceIos {
    private val fronta = Channel<suspend () -> Unit>(Channel.UNLIMITED)

    init {
        scope.launch {
            for (operace in fronta) {
                try {
                    withTimeoutOrNull(STROP_OPERACE) { operace() }
                        ?: logger?.w(tag = TAG_POZADI) { "oznameni: operace bez odpovědi systému" }
                } catch (e: CancellationException) {
                    throw e
                } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                    logger?.w(tag = TAG_POZADI) { "oznameni: ${e::class.simpleName}" }
                }
            }
        }
    }

    override fun naplanuj(p: EetEnvironment, druh: DruhOznameni, zaS: Long, terminS: Long) {
        fronta.trySend {
            val id = idOznameni(p, druh)
            if (terminS !in centrum.terminy(id)) centrum.pridej(id, texty(druh), zaS, terminS)
        }
    }

    override fun zrus(p: EetEnvironment, druh: DruhOznameni) {
        fronta.trySend { centrum.odeber(idOznameni(p, druh)) }
    }

    override suspend fun pockejNaZadane() {
        val hotovo = CompletableDeferred<Unit>()
        if (fronta.trySend { hotovo.complete(Unit) }.isSuccess) hotovo.await()
    }
}

/** Klíč termínu (s od epochy jako text) v `userInfo` oznámení. */
private const val KLIC_TERMIN = "termin"

/** Termín z `userInfo` oznámení; `null` = oznámení bez termínu (starší verze) nebo cizí hodnota. */
internal fun terminZUserInfo(userInfo: Map<Any?, *>): Long? = (userInfo[KLIC_TERMIN] as? String)?.toLongOrNull()

/** `UNUserNotificationCenter` (completion handlery z libovolného vlákna). */
internal class UNCentrumOznameni(private val logger: Logger?) : CentrumOznameni {
    private val centrum: UNUserNotificationCenter get() = UNUserNotificationCenter.currentNotificationCenter()

    override suspend fun terminy(id: String): Set<Long> {
        val cekajici = suspendCancellableCoroutine { k ->
            centrum.getPendingNotificationRequestsWithCompletionHandler { l -> k.resume(l.orEmpty()) }
        }
        val dorucene = suspendCancellableCoroutine { k ->
            centrum.getDeliveredNotificationsWithCompletionHandler { l -> k.resume(l.orEmpty()) }
        }
        val zadosti = cekajici.filterIsInstance<UNNotificationRequest>() +
            dorucene.filterIsInstance<UNNotification>().map { it.request }
        return zadosti.filter { it.identifier == id }.mapNotNull { terminZUserInfo(it.content.userInfo) }.toSet()
    }

    override suspend fun pridej(id: String, text: TextOznameni, zaS: Long, terminS: Long) {
        val obsah = UNMutableNotificationContent()
        obsah.setTitle(text.titulek)
        obsah.setBody(text.text)
        obsah.setSound(UNNotificationSound.defaultSound)
        obsah.setUserInfo(mapOf<Any?, Any?>(KLIC_TERMIN to terminS.toString()))
        val spoustec = UNTimeIntervalNotificationTrigger.triggerWithTimeInterval(
            timeInterval = zaS.coerceAtLeast(1).toDouble(),
            repeats = false,
        )
        val zadost = UNNotificationRequest.requestWithIdentifier(id, obsah, spoustec)
        suspendCancellableCoroutine { k ->
            centrum.addNotificationRequest(zadost) { chyba ->
                if (chyba != null) logger?.w(tag = TAG_POZADI) { "oznameni.add $id: kod=${chyba.code}" }
                k.resume(Unit)
            }
        }
    }

    override fun odeber(id: String) {
        val ids = listOf(id)
        centrum.removePendingNotificationRequestsWithIdentifiers(ids)
        centrum.removeDeliveredNotificationsWithIdentifiers(ids)
    }
}

private suspend fun textyZResources(druh: DruhOznameni): TextOznameni = when (druh) {
    DruhOznameni.R7 -> TextOznameni(getString(Res.string.notif_late_title), getString(Res.string.notif_late_text))

    DruhOznameni.PRIPOMINKA ->
        TextOznameni(getString(Res.string.notif_reminder_title), getString(Res.string.notif_reminder_text))

    DruhOznameni.LHUTA ->
        TextOznameni(getString(Res.string.notif_deadline_title), getString(Res.string.notif_deadline_text))

    DruhOznameni.AKTUALIZACE ->
        TextOznameni(getString(Res.string.notif_update_title), getString(Res.string.notif_update_text))
}
