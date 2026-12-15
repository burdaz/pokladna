package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.crypto.KlicoveUloziste
import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavRelace
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import cz.ok3nko.pokladna.prostredi.StavStartu
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import org.koin.dsl.module

// Jediné místo, kde vzniká OtevreniParametry a odesílač EET (P3, docs/27 kap. 4.3).
// DOČASNÁ implementace RelacePokladny pro UI fáze 4 (docs/32 kap. 8a.2, docs/33). PR 7d1 ji nahradí RelaceDb
// a povinným `get()` místo `getOrNull()`.

/** Qualifier aplikačního scope (přežije Activity; UI i relace ho berou přes `get(NAZEV_SCOPE_APLIKACE)`). */
internal val NAZEV_SCOPE_APLIKACE = named("aplikace")

private const val TAG = "Pozadi"
private const val BEZ_PLATFORMY = "BezPlatformy"

/**
 * Platformní vstupy DB (Android `ulozisteDb(context)`, `versionCode`; iOS `ulozisteDb()`). Registruje je jen
 * platformní modul a jen v grafu Povoleno. Lambdy se volají až při otevření (uvnitř `try`).
 */
internal class PlatformaDb(val ulozisteDb: () -> UlozisteDb, val verzeAplikace: () -> Int)

/** Vše, co otevření potřebuje z platformy; vzniká jen úplné (jinak `null` → BezPlatformy). */
internal class SluzbyRelace(
    val trezor: ZarizeniTrezor,
    val hodiny: Hodiny,
    val planovac: PlanovacOdesilani,
    val platforma: PlatformaDb,
    val klice: UlozisteKlicu,
)

/**
 * Koin modul relace. Jen v grafu Povoleno (`modulyGrafu`), nikdy v Zablokovano.
 * Služby ([ZarizeniTrezor], [Hodiny], [PlanovacOdesilani], [PlatformaDb]) se berou přes `getOrNull()`; chybí-li
 * některá, nebo její vytvoření hodí (např. `require(PLAYGROUND)` ve vývojovém trezoru), relace je v
 * `Chyba(NeocekavanaChyba("BezPlatformy"))` bez jakéhokoli I/O (fail-closed).
 */
internal fun modulProstredi(overene: OvereneProstredi): org.koin.core.module.Module = module {
    single(NAZEV_SCOPE_APLIKACE) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single<RelacePokladny> {
        RelaceDocasna(
            overene = overene,
            sluzby = { nactiSluzby() },
            scope = get<CoroutineScope>(NAZEV_SCOPE_APLIKACE),
            logger = getOrNull<Logger>(),
        )
    }
}

private inline fun <reified T : Any> Scope.sluzba(): T? = try {
    getOrNull<T>()
} catch (e: CancellationException) {
    throw e
} catch (
    // Koin obalí výjimku konstruktoru do InstanceCreationException; každá = služba není k dispozici (fail-closed).
    @Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception,
) {
    null
}

private fun Scope.nactiSluzby(): SluzbyRelace? {
    val trezor = sluzba<ZarizeniTrezor>()
    val hodiny = sluzba<Hodiny>()
    val planovac = sluzba<PlanovacOdesilani>()
    val platforma = sluzba<PlatformaDb>()
    val klice = sluzba<UlozisteKlicu>()
    // všechny najednou: chybí-li kterákoli, relace nevznikne (fail-closed)
    val casti = if (trezor != null && hodiny != null && planovac != null) Triple(trezor, hodiny, planovac) else null
    val uloziste = if (platforma != null && klice != null) platforma to klice else null
    return if (casti != null && uloziste != null) {
        SluzbyRelace(casti.first, casti.second, casti.third, uloziste.first, uloziste.second)
    } else {
        null
    }
}

/**
 * Dočasná [RelacePokladny] (UI fáze 4). Stav začíná `Neotevreno`. Otevření se spustí **líně při prvním čtení
 * [stav]** (nebo výslovně [spust]) v aplikačním [scope]: jediná povolená DB režimu PLNY aktivního prostředí;
 * PLAYGROUND `ZALOZIT` (žádná ostrá data), PRODUKCE `NEZAKLADAT` (založí onboarding přes [otevri]). Po `Ok`
 * se v [scope] zavolá `fronta.zpracuj(START)`, ať se po startu dosílá. Otevření je serializované zámkem.
 *
 * Logy: jen `simpleName` a kódy, nikdy cesty ani zprávy výjimek.
 */
internal class RelaceDocasna(
    private val overene: OvereneProstredi,
    private val sluzby: () -> SluzbyRelace?,
    private val scope: CoroutineScope,
    private val logger: Logger? = null,
) : RelacePokladny {

    private val aktualni = MutableStateFlow<StavRelace>(StavRelace.Neotevreno)
    private val spusteno = MutableStateFlow(false)
    private val zamek = Mutex()

    override val stav: StateFlow<StavRelace>
        get() {
            spust()
            return aktualni
        }

    /** Spustí první otevření (jen jednou). */
    fun spust() {
        if (spusteno.compareAndSet(expect = false, update = true)) {
            val zalozeni = if (overene.jeLadici) Zalozeni.ZALOZIT else Zalozeni.NEZAKLADAT
            scope.launch { otevri(zalozeni) }
        }
    }

    override suspend fun otevri(zalozeni: Zalozeni): OtevreniVysledek = zamek.withLock {
        existujiciOk(aktualni.value)?.let { return@withLock it }
        aktualni.value = StavRelace.Otevira
        val vysledek = try {
            provedOtevreni(zalozeni)
        } catch (e: CancellationException) {
            aktualni.value = StavRelace.Neotevreno
            throw e
        }
        logger?.i(tag = TAG) { "otevreni: ${popis(vysledek)}" }
        aktualni.value = when (vysledek) {
            is OtevreniVysledek.Ok -> StavRelace.Otevreno(vysledek.core)
            is OtevreniVysledek.Chybi -> StavRelace.Neotevreno
            else -> StavRelace.Chyba(vysledek)
        }
        if (vysledek is OtevreniVysledek.Ok) scope.launch { dosli(vysledek.core) }
        vysledek
    }

    private suspend fun provedOtevreni(zalozeni: Zalozeni): OtevreniVysledek {
        val s = nactiBezpecne()
        val db = overene.povoleneDb(vyvojarskyRezim = false).singleOrNull { it.rezim == RezimDb.PLNY }
        return when {
            s == null -> OtevreniVysledek.NeocekavanaChyba(BEZ_PLATFORMY)
            db == null -> OtevreniVysledek.NeocekavanaChyba("NepovolenaDb")
            else -> otevriCore(s, db, zalozeni)
        }
    }

    private fun nactiBezpecne(): SluzbyRelace? = try {
        sluzby()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        null
    }

    private suspend fun otevriCore(s: SluzbyRelace, db: PovolenaDb, zalozeni: Zalozeni): OtevreniVysledek = try {
        val odesilace = ktorEetOdesilacFactory(overene.povoleneDb(false).map { it.prostredi }.toSet())
        PokladnaCore.otevri(
            OtevreniParametry(
                prostredi = db.prostredi,
                rezim = db.rezim,
                uloziste = s.platforma.ulozisteDb(),
                trezor = s.trezor,
                hodiny = s.hodiny,
                zalozeni = zalozeni,
                eet = ParametryEet(odesilace, s.klice, s.planovac, s.platforma.verzeAplikace()),
                logger = logger,
            ),
        )
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        OtevreniVysledek.NeocekavanaChyba(e::class.simpleName ?: "Vyjimka")
    }

    private suspend fun dosli(core: PokladnaCore) {
        try {
            core.fronta.zpracuj(Spoustec.START)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG) { "dosleni START: ${e::class.simpleName}" }
        }
    }

    private fun popis(v: OtevreniVysledek): String = when (v) {
        is OtevreniVysledek.ChybaIo -> "ChybaIo kod=${v.kod}"
        is OtevreniVysledek.NeocekavanaChyba -> "NeocekavanaChyba typ=${v.typ}"
        else -> v::class.simpleName ?: "?"
    }
}

/**
 * Guard proti druhému otevření: ve stavu `Otevreno` se vrátí existující `Ok` (nikdy druhé `PokladnaCore` nad stejnou
 * DB, nikdy zavření běžící instance); jinak `null` = otevřít.
 */
internal fun existujiciOk(stav: StavRelace): OtevreniVysledek.Ok? =
    (stav as? StavRelace.Otevreno)?.let { OtevreniVysledek.Ok(it.core, it.core.upozorneni.value) }

/**
 * Platformní modul pro start procesu (Android i iOS): [PlatformaDb], [UlozisteKlicu] a [dodatecne] moduly (vývojové
 * náhrady) **jen při `Povoleno`**; při `Zablokovano` je modul prázdný (hradlo je testované, docs/32 kap. 8a.2).
 */
internal fun platformniModulPovoleno(
    stav: StavStartu,
    platforma: PlatformaDb,
    dodatecne: List<org.koin.core.module.Module>,
): org.koin.core.module.Module = module {
    if (stav is StavStartu.Povoleno) {
        includes(modulPlatformyDb(platforma))
        includes(dodatecne)
    }
}

/**
 * Platformní vstupy relace společné pro Android i iOS: [PlatformaDb] a [UlozisteKlicu] nad [KlicoveUloziste]
 * (vytvoří se líně; bez I/O při vytvoření). Platformní `startPokladnaDi` ho přidá jen při `Povoleno`.
 */
internal fun modulPlatformyDb(platforma: PlatformaDb): org.koin.core.module.Module = module {
    single { platforma }
    single<UlozisteKlicu> {
        val uloziste = KlicoveUloziste()
        UlozisteKlicu { prostredi, alias, certifikatDer -> uloziste.podepisovac(prostredi, alias, certifikatDer) }
    }
}
