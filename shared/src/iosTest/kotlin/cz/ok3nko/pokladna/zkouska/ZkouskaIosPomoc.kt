@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.zkouska

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.di.PlatformaPozadi
import cz.ok3nko.pokladna.di.SdileneSluzbyIos
import cz.ok3nko.pokladna.di.modulTiskuIos
import cz.ok3nko.pokladna.di.platformaPozadiZkousky
import cz.ok3nko.pokladna.di.zakladniModulIos
import cz.ok3nko.pokladna.pozadi.Popredi
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.pozadi.ZamekIos
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.InstalaceIos
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.koin.core.module.Module
import platform.Foundation.NSFileManager
import platform.Foundation.NSHomeDirectory
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import platform.posix.setenv
import platform.posix.unsetenv
import kotlin.concurrent.Volatile
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

// Pomůcky testů zkoušky na iPhonu (docs/56 kap. 9.2).

/** Domov aplikace v dočasném adresáři: `ulozisteDb()` i `ulozisteDbZkousky()` pak nesahají na data simulátoru. */
internal class TestovaciDomov {
    private val cesta = NSTemporaryDirectory().trimEnd('/') + "/zkouska-" + NSUUID().UUIDString
    val podpora = "$cesta/Library/Application Support"

    init {
        // Foundation si domov pamatuje po prvním volání: bez toho by dalším testům zůstal tento, už smazaný
        NSHomeDirectory()
        check(NSFileManager.defaultManager.createDirectoryAtPath(cesta, true, null, null))
        setenv("CFFIXED_USER_HOME", cesta, 1)
    }

    fun existuje(vPodpore: String): Boolean = NSFileManager.defaultManager.fileExistsAtPath("$podpora/$vPodpore")

    fun smaz() {
        unsetenv("CFFIXED_USER_HOME")
        NSFileManager.defaultManager.removeItemAtPath(cesta, null)
    }
}

/** Zkouška běží v reálném čase na `Dispatchers.Default`; virtuální čas by limity čekání přeskočil. */
internal fun vRealnemCase(blok: suspend CoroutineScope.() -> Unit) = runBlocking(Dispatchers.Default) {
    withTimeout(90.seconds) { blok() }
}

/** Počká, až [podminka] platí; nedočká-li se, test selže s [co]. */
internal suspend fun cekejAz(co: String, podminka: suspend () -> Boolean) {
    repeat(2_000) {
        if (podminka()) return
        delay(10.milliseconds)
    }
    error("nedočkal se: $co")
}

/** Seznam plněný z více vláken. */
internal class Zaznamy<T> {
    private val zamek = ZamekIos()
    private val polozky = mutableListOf<T>()

    fun pridej(t: T) = zamek.pod { polozky += t }

    fun vse(): List<T> = zamek.pod { polozky.toList() }

    fun vymaz() = zamek.pod { polozky.clear() }
}

/** Zprávy logu jako `<tag> <zpráva>`. */
internal class ZaznamLogu : LogWriter() {
    val radky = Zaznamy<String>()
    val logger = Logger(StaticConfig(Severity.Verbose, listOf(this)))

    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) =
        radky.pridej("$tag $message")
}

internal class RizenePopredi(viditelne: Boolean = false) : StavPopredi {
    override val stav = MutableStateFlow(Popredi(viditelne, viditelne))
}

/** Skutečný čas pro DB, monotónní čas řídí test. */
internal class RucniHodiny : Hodiny {
    @Volatile
    var mono = 0L

    @Volatile
    var ctenoMono = 0

    override fun ted(): Long = epochSecondsNow()

    override fun monotonicMs(): Long {
        ctenoMono++
        return mono
    }
}

private fun vstupyIos(ladici: Boolean, druh: DruhProcesu) = VstupyPojistky(
    ladiciBinarka = ladici,
    idAplikace = if (ladici) ID_LADICI else ID_PRODUKCE,
    chybaCteni = null,
    druhProcesu = druh,
    instalace = if (ladici) InstalaceIos.SIMULATOR else InstalaceIos.OBCHOD,
    zkouskaVGrafu = true,
)

internal fun stavZkousky(ladici: Boolean = true): StavStartu =
    OvereneProstredi.vyhodnot(vstupyIos(ladici, DruhProcesu.ZKOUSKA))

internal fun stavHlavni(ladici: Boolean = true): StavStartu =
    OvereneProstredi.vyhodnot(vstupyIos(ladici, DruhProcesu.HLAVNI))

/** Moduly navíc jako v `startPokladnaDi`. */
internal fun dodatecneModuly(): List<Module> = listOf(modulNastaveniCasu(), modulTiskuIos())

/**
 * Zkušební běh stejnou cestou jako aplikace. Bez viditelného [popredi] `start()` nic neotevře. [hlavni]: hlavní smyčka
 * v testovací binárce neběží.
 */
internal fun novyZkusebniBeh(
    stav: StavStartu = stavZkousky(),
    popredi: StavPopredi = RizenePopredi(),
    hodiny: Hodiny = RucniHodiny(),
    platforma: PlatformaPozadi = platformaPozadiZkousky(SdileneSluzbyIos(hodiny, popredi)),
    ostra: UlozisteDb = ulozisteDb(),
    zaklad: Module = zakladniModulIos(null),
    hlavni: CoroutineDispatcher = Dispatchers.Unconfined,
): ZkusebniBeh? = ZkusebniBeh.vytvor(stav, platforma, zaklad, dodatecneModuly(), ostra, hlavni)
