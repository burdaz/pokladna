package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import cz.ok3nko.pokladna.prostredi.StavStartu
import kotlinx.coroutines.CancellationException
import org.koin.core.Koin
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Výsledek otevření DB pro úlohu na pozadí; trvalé stavy se neliší (řeší je UI v popředí). */
internal sealed interface OtevreniProUlohu {
    class Ok(val fronta: EetFronta) : OtevreniProUlohu

    /** Před prvním odemčením (nebo −25308 v trezoru): tržba čeká, nejde o chybu. */
    data object NedostupnaDoOdemceni : OtevreniProUlohu

    data object ChybaIo : OtevreniProUlohu

    /** Poškozená DB, chybí, nepovolená, nesoulad…: trvalý stav. */
    data object Trvale : OtevreniProUlohu
}

/** Vše, co obsluha úlohy bere z grafu Koinu `Povoleno` (v testech náhrada). */
internal interface KontextUlohy {
    val planovac: PlanovacBgTask

    /** Jediná DB režimu PLNY aktivního prostředí, nebo `null`. */
    fun jedinaPlna(): PovolenaDb?

    /** `RelaceDb.otevriProPozadi(db, NEZAKLADAT)`; nikdy `RelaceDb.zpracuj` (bez limitu, E1). */
    suspend fun otevri(db: PovolenaDb): OtevreniProUlohu
}

/** `null` = Koin neběží nebo graf není `Povoleno` (blokace pojistky prostředí). */
internal fun interface ZdrojKontextuUlohy {
    fun kontext(): KontextUlohy?
}

/**
 * Obsluha úlohy `BGTaskScheduler` (docs/52 kap. 4.5). Pořadí kontrol: Koin a povolená DB (bez I/O) → sonda ochrany dat
 * → otevření DB → dávka `fronta.zpracuj(spoustec, limit)` přímo.
 *
 * - **Končí jen sonda `false`**; `null` pokračuje do otevření (O-2).
 * - Úloha, která DB neotevřela, se **znovu naplánuje** (OBNOVA i ZPRACOVANI za 15 min), jinak by iOS požadavek
 *   spotřeboval a doslání stálo do dalšího otevření aplikace (K1).
 * - Blokace nebo nepovolená DB: `zrusVse()` + `dokonci(false)`, nic se neplánuje (E8).
 * - **Vypršení** dávku ani HTTP neruší (invariant 3 `FrontaEet`): `expirationHandler` jen ohlásí `dokonci(false)`
 *   (viz `BgTaskRegistrator`); korutina běží dál, rozběhnutá výměna se po probuzení dokončí.
 * - `finally`: právě jedno `setTaskCompleted` i po výjimce (K4).
 */
internal class ObsluhaUlohy(
    private val zdroj: ZdrojKontextuUlohy,
    private val ulohy: PlanovacUlohIos,
    private val sonda: () -> Boolean?,
    private val monoMs: () -> Long,
    private val logger: Logger?,
) {
    @Suppress("ReturnCount", "CyclomaticComplexMethod") // kontroly v pevném pořadí, každá s vlastním koncem
    suspend fun obsluz(druh: DruhUlohy, uloha: DokonceniUlohy) {
        try {
            val zacatek = monoMs()
            val kontext = zdroj.kontext()
            val db = kontext?.jedinaPlna()
            if (kontext == null || db == null || db.prostredi !in kontext.planovac.povolene) {
                ulohy.zrusVse()
                uloha.dokonci(false)
                return
            }
            val planovac = kontext.planovac
            val p = db.prostredi
            if (sonda() == false) {
                planovac.znovuPoNeotevreni(p)
                uloha.dokonci(true)
                return
            }
            when (val v = kontext.otevri(db)) {
                is OtevreniProUlohu.Ok -> {
                    val zbyva = druh.limit - (monoMs() - zacatek).milliseconds
                    val r = v.fronta.zpracuj(druh.spoustec, zbyva)
                    planPoDavce(r)?.let { planovac.naplanuj(p, it) }
                    planovac.poDavce(p, v.fronta.stav.value)
                    uloha.dokonci(true)
                }

                OtevreniProUlohu.NedostupnaDoOdemceni, OtevreniProUlohu.ChybaIo -> {
                    planovac.znovuPoNeotevreni(p)
                    uloha.dokonci(true)
                }

                OtevreniProUlohu.Trvale -> uloha.dokonci(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "uloha ${druh.name}: ${e::class.simpleName}" }
        } finally {
            uloha.dokonciPokudNe(true)
        }
    }
}

/**
 * Nejpozdější další průchod po dávce; `null` = plánuje jen `core`. Kopie `planPoDavce` z Androidu (docs/52 kap. 4.5,
 * přesun by měnil Android bez užitku).
 */
internal fun planPoDavce(v: VysledekDavky): Duration? = when (v) {
    VysledekDavky.Limit -> PLAN_PO_LIMITU
    is VysledekDavky.Chyba -> PLAN_PO_CHYBE
    else -> null
}

private val PLAN_PO_LIMITU: Duration = 30.seconds
private val PLAN_PO_CHYBE: Duration = 1.minutes + REZERVA_POPREDI

/** Adaptér nad Koinem a [RelaceDb] (jediné místo, které z grafu čte). */
internal class KoinZdrojKontextuUlohy(private val koin: () -> Koin?) : ZdrojKontextuUlohy {
    override fun kontext(): KontextUlohy? {
        val k = koin()?.takeIf { it.getOrNull<StavStartu>() is StavStartu.Povoleno }
        val planovac = k?.getOrNull<PlanovacPozadi>() as? PlanovacBgTask
        val relace = k?.getOrNull<RelaceDb>()
        return if (planovac != null && relace != null) KontextZKoinu(planovac, relace) else null
    }
}

private class KontextZKoinu(override val planovac: PlanovacBgTask, private val relace: RelaceDb) : KontextUlohy {
    override fun jedinaPlna(): PovolenaDb? = relace.jedinaPlna()

    override suspend fun otevri(db: PovolenaDb): OtevreniProUlohu =
        when (val v = relace.otevriProPozadi(db, Zalozeni.NEZAKLADAT)) {
            is OtevreniVysledek.Ok -> OtevreniProUlohu.Ok(v.core.fronta)
            OtevreniVysledek.NedostupnaDoOdemceni -> OtevreniProUlohu.NedostupnaDoOdemceni
            is OtevreniVysledek.ChybaIo -> OtevreniProUlohu.ChybaIo
            else -> OtevreniProUlohu.Trvale
        }
}
