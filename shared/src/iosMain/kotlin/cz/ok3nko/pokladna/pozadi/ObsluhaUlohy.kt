package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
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
 * - **Vypršení před dávkou** (před otevřením DB i před `zpracuj`): nic nespouštět, jen znovu naplánovat (O3).
 * - Blokace nebo nepovolená DB: `zrusVse()` + `dokonci(false)`, nic se neplánuje (E8).
 * - **Po dávce** se rozhoduje podle **čerstvého stavu** (`aktualniStav`, O1), plán nepřepíše kratší plán `core`
 *   (O9) a pokryje i časovače `core`, které běží jen v procesu (N14, konec backoffu tržby; O2). Před
 *   `setTaskCompleted` se počká na zadání oznámení (O1).
 * - **Vypršení** dávku ani HTTP neruší (invariant 3 `FrontaEet`): `expirationHandler` jen ohlásí `dokonci(false)`
 *   (viz `BgTaskRegistrator`); korutina běží dál, rozběhnutá výměna se po probuzení dokončí.
 * - Výjimka: znovu naplánovat (je-li známé prostředí, O4); `finally`: právě jedno `setTaskCompleted` (K4).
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
        var planovac: PlanovacBgTask? = null
        var p: EetEnvironment? = null
        var zacatekDavkyS: Long? = null
        try {
            val zacatek = monoMs()
            val kontext = zdroj.kontext()
            val db = kontext?.jedinaPlna()
            if (kontext == null || db == null || db.prostredi !in kontext.planovac.povolene) {
                ulohy.zrusVse()
                uloha.dokonci(false)
                return
            }
            val plan = kontext.planovac.also { planovac = it }
            val prostredi = db.prostredi.also { p = it }
            val zacatekS = plan.ted().also { zacatekDavkyS = it }
            if (uloha.dokonceno || sonda() == false) {
                plan.znovuPoNeotevreni(prostredi)
                uloha.dokonci(true)
                return
            }
            when (val v = kontext.otevri(db)) {
                is OtevreniProUlohu.Ok -> {
                    if (uloha.dokonceno) {
                        plan.znovuPoNeotevreni(prostredi) // O3: systém čas vzal už během otevření
                        return
                    }
                    // PRODUKCE: po dávce se ještě čeká na zadání oznámení (nejvýš STROP_OZNAMENI), do ~30 s úlohy
                    // se musí vejít i `aktualniStav`, proto se rozpočet dávky o strop zkrátí
                    val rezerva = if (plan.cekaNaOznameni(prostredi)) STROP_OZNAMENI else Duration.ZERO
                    val zbyva = druh.limit - rezerva - (monoMs() - zacatek).milliseconds
                    val r = v.fronta.zpracuj(druh.spoustec, zbyva)
                    plan.poDavceNaPozadi(prostredi, r, v.fronta.aktualniStav(), zacatekS)
                    plan.pockejNaOznameni()
                    uloha.dokonci(true)
                }

                OtevreniProUlohu.NedostupnaDoOdemceni, OtevreniProUlohu.ChybaIo -> {
                    plan.znovuPoNeotevreni(prostredi)
                    uloha.dokonci(true)
                }

                OtevreniProUlohu.Trvale -> uloha.dokonci(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "uloha ${druh.name}: ${e::class.simpleName}" }
            // O4: iOS požadavek spotřeboval; bez nového plánu by doslání stálo do dalšího otevření aplikace.
            // Po začátku dávky se nepřepíše kratší plán, který `core` zadal během ní (O9).
            val s = zacatekDavkyS
            if (p != null) if (s != null) planovac?.znovuPoVyjimce(p, s) else planovac?.znovuPoNeotevreni(p)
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
