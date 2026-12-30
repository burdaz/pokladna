@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.zkouska

import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.stejneUloziste
import cz.ok3nko.pokladna.core.log.Tagy
import cz.ok3nko.pokladna.core.platform.NepodporovanyTrezor
import cz.ok3nko.pokladna.di.NAZEV_SCOPE_APLIKACE
import cz.ok3nko.pokladna.di.PlatformaPozadi
import cz.ok3nko.pokladna.di.platformniModulPovoleno
import cz.ok3nko.pokladna.pozadi.PlanovacPopredi
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.Koin
import org.koin.core.KoinApplication
import org.koin.core.module.Module
import org.koin.dsl.koinApplication
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Jeden běh zkoušky na iPhonu (docs/56 kap. 3): izolovaný graf Koinu vedle ostrého ve stejném procesu, s vlastní DB,
 * relací, scope a ViewModely. Je to **jediné místo**, kde zkušební graf vzniká (hlídá tools/ci/kontrola-prostredi.sh,
 * P10), a nikdy není globální.
 *
 * Konec má dva kroky, protože graf se nesmí zavřít pod složeným stromem Compose: [zavriEvidenci] (DB, ViewModely,
 * scope) a [zavriGraf] až po odebrání stromu.
 */
internal class ZkusebniBeh private constructor(
    /** Pro `KoinIsolatedContext` zkušebního kořene. */
    val app: KoinApplication,
    private val hlavni: CoroutineDispatcher,
) {
    val koin: Koin get() = app.koin

    /** Obsluha konec potvrdila (`KonecZkousky`). */
    val ukonceno: StateFlow<Boolean> = koin.get<KonecZkousky>().ukonceno

    /** Konec bez dialogu a bez obrazovek zkoušky (karta „Zkoušku nejde otevřít“); evidenci zavře řízení běhu. */
    fun ukonci() = koin.get<KonecZkousky>().ukonci()

    /** ViewModely zkoušky; nikdy nesdílí úložiště s ostrou částí. */
    val vlastnikVm: ViewModelStoreOwner = VlastnikVm()

    // vše se bere hned: chybějící definice = běh nevznikne, ne výjimka při startu nebo konci
    private val planovac = koin.get<PlanovacPopredi>()
    val relace = koin.get<RelaceDb>()
    private val scopeZkousky = koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
    private val logger = koin.getOrNull<Logger>()

    private val zamek = Mutex()
    private var evidenceZavrena = false
    private val grafZavreny = AtomicBoolean(false)

    /** Je graf zavřený? Strom Compose se pak nesmí složit. */
    val zavreny: Boolean get() = grafZavreny.load()

    /** Začne sledovat popředí: je-li aplikace vidět, hned otevře zkušební DB. Volat jednou. */
    fun start() = planovac.start()

    /**
     * Zavře relaci a DB, zahodí ViewModely a zruší scope; idempotentní, nehází. Na DB i na scope čeká nejvýš
     * [LIMIT_MS], zavírání pak doběhne samo. Volat až po odebrání běhu z UI.
     */
    suspend fun zavriEvidenci() = zamek.withLock {
        if (evidenceZavrena) return@withLock
        evidenceZavrena = true
        // jádro se zavírá nezrušitelně, proto běží zvlášť a limit platí jen pro čekání na něj
        val zavirani = CoroutineScope(Dispatchers.Default).launch { bezpecne("zavreni DB") { relace.zavriNatrvalo() } }
        withTimeoutOrNull(LIMIT_MS) { zavirani.join() }
        withContext(hlavni) { bezpecne("ViewModely") { vlastnikVm.viewModelStore.clear() } }
        scopeZkousky.cancel()
        withTimeoutOrNull(LIMIT_MS) { scopeZkousky.coroutineContext.job.join() }
        Unit
    }

    /** Zavře graf Koinu; idempotentní. Jen na hlavním vlákně a jen bez složeného stromu. */
    fun zavriGraf() {
        if (grafZavreny.compareAndSet(expectedValue = false, newValue = true)) {
            // strom, který konec evidence přežil, mohl mezitím založit nové ViewModely
            bezpecne("ViewModely") { vlastnikVm.viewModelStore.clear() }
            bezpecne("graf") { app.close() }
        }
    }

    /** Selhání úklidu zkoušky nesmí shodit proces s ostrou evidencí. */
    private inline fun bezpecne(krok: String, akce: () -> Unit) {
        try {
            akce()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_ZKOUSKY) { "konec behu, $krok: ${e::class.simpleName}" }
        }
    }

    private class VlastnikVm : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }

    companion object {
        /** Nejdelší čekání na zavření DB a na scope. */
        const val LIMIT_MS = 3_000L

        /**
         * Sestaví zkušební graf, nebo `null` (fail-closed), když:
         * - [stav] není `Povoleno` s provozem `ZKUSEBNI`;
         * - [platforma] by dala zkoušce skutečný trezor, PRODUKCI nebo další zkoušku;
         * - zkušební úložiště je totéž co [ostreUloziste] (zkouška by psala do ostré DB a mohla by z registru
         *   dostat jádro s odesílačem).
         *
         * [zaklad] = základní služby platformy (stejné jako v ostrém grafu), [dodatecne] = tisk apod. Bez otevření DB.
         */
        fun vytvor(
            stav: StavStartu,
            platforma: PlatformaPozadi,
            zaklad: Module,
            dodatecne: List<Module>,
            ostreUloziste: UlozisteDb,
            hlavni: CoroutineDispatcher = Dispatchers.Main,
        ): ZkusebniBeh? {
            val povoleno = stav is StavStartu.Povoleno && stav.overene.provoz == Provoz.ZKUSEBNI
            val oddelena = platforma.trezor() === NepodporovanyTrezor && !platforma.produkcePovolena &&
                !platforma.prepinacZkousky.dostupny && !platforma.ulozisteDb().stejneUloziste(ostreUloziste)
            if (!povoleno || !oddelena) return null
            val app = koinApplication {
                modules(modulyGrafu(stav) + zaklad + platformniModulPovoleno(stav, platforma, dodatecne))
            }
            return try {
                ZkusebniBeh(app, hlavni)
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                app.close()
                throw e
            }
        }
    }
}

internal const val TAG_ZKOUSKY = Tagy.ZKOUSKA
