package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.crypto.KlicoveUloziste
import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.obnova.ObnovaPristup
import cz.ok3nko.pokladna.pozadi.PlanovacOdesilaniImpl
import cz.ok3nko.pokladna.pozadi.PlanovacPopredi
import cz.ok3nko.pokladna.pozadi.PlanovacPozadi
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StartovniUklid
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.StavStartu
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.core.qualifier.named
import org.koin.dsl.module
import kotlin.time.Duration.Companion.seconds

// Jediné místo, kde vzniká OtevreniParametry a odesílač EET (P3, docs/27 kap. 4.3).

/** Qualifier aplikačního scope (přežije Activity; UI i relace ho berou přes `get(NAZEV_SCOPE_APLIKACE)`). */
internal val NAZEV_SCOPE_APLIKACE = named("aplikace")

/** Pojistný plán pozadí při nové čekající tržbě (plán z `core` ho po výsledku pokusu nahradí). */
private val POJISTKA_NOVE_TRZBY = 60.seconds

/**
 * Platformní vstupy relace a plánování (docs/32 kap. 8). Registruje je jen platformní modul a jen v grafu Povoleno.
 * Lambdy se volají až při otevření DB (uvnitř `try` relace) – při startu bez I/O.
 */
internal class PlatformaPozadi(
    val ulozisteDb: () -> UlozisteDb,
    val trezor: () -> ZarizeniTrezor,
    val hodiny: Hodiny,
    val stavPopredi: StavPopredi,
    val pozadi: PlanovacPozadi,
    val verzeAplikace: () -> Int,
    val produkcePovolena: Boolean,
)

/**
 * Koin modul relace a plánování. Jen v grafu Povoleno (`modulyGrafu`), nikdy v Zablokovano. Platformní služby
 * ([PlatformaPozadi], [ZarizeniTrezor], [Hodiny], [UlozisteKlicu]…) se berou povinným `get()`: chybějící registrace
 * má spadnout v testu, ne potichu vypnout evidenci (docs/32 kap. 8a.2).
 */
internal fun modulProstredi(overene: OvereneProstredi): Module = module {
    single(NAZEV_SCOPE_APLIKACE) { CoroutineScope(SupervisorJob() + Dispatchers.Default) }
    single {
        // RelaceDb se bere líně až při volání (cyklus RelaceDb ↔ plánovač přes PlanovacOdesilani)
        PlanovacPopredi(
            scope = get(NAZEV_SCOPE_APLIKACE),
            stavPopredi = get<StavPopredi>().stav,
            monoMs = { get<Hodiny>().monotonicMs() },
            spust = { p, s -> get<RelaceDb>().zpracuj(p, s) },
            cekajici = { get<RelaceDb>().ceka(it) },
            prvniPopredi = { get<RelaceDb>().znovuOtevrit() },
            poNavratu = { get<RelaceDb>().poNavratu(it) },
            prostredi = overene.povoleneDb(vyvojarskyRezim = false).map { it.prostredi }.toSet(),
            pozadi = get(),
            logger = getOrNull<Logger>(),
        )
    }
    single<PlanovacOdesilani> { PlanovacOdesilaniImpl(get(), get(), getOrNull<Logger>()) }
    single {
        val platforma = get<PlatformaPozadi>()
        val povolene = overene.povoleneDb(vyvojarskyRezim = false)
        RelaceDb(
            povolene = povolene,
            produkcePovolena = platforma.produkcePovolena,
            scope = get(NAZEV_SCOPE_APLIKACE),
            logger = getOrNull<Logger>(),
            priNoveTrzbe = { p -> get<PlanovacPozadi>().naplanuj(p, POJISTKA_NOVE_TRZBY) },
            // `ObnovaPristup` se bere líně: až při prvním otevření DB (obnova docs/43 kap. 2.6)
            startovniUklid = object : StartovniUklid {
                override suspend fun predOtevrenim() = get<ObnovaPristup>().uklidPriStartu(dbOtevrena = false)

                override suspend fun poOtevreni() = get<ObnovaPristup>().uklidPriStartu(dbOtevrena = true)
            },
        ) { db, zalozeni ->
            val odesilace = ktorEetOdesilacFactory(povolene.map { it.prostredi }.toSet())
            val eet = ParametryEet(odesilace, get<UlozisteKlicu>(), get<PlanovacOdesilani>(), platforma.verzeAplikace())
            PokladnaCore.otevri(
                OtevreniParametry(
                    prostredi = db.prostredi,
                    rezim = db.rezim,
                    uloziste = platforma.ulozisteDb(),
                    trezor = get<ZarizeniTrezor>(),
                    hodiny = get<Hodiny>(),
                    zalozeni = zalozeni,
                    eet = eet,
                    logger = getOrNull<Logger>(),
                ),
            )
        }
    }
    single<RelacePokladny> { get<RelaceDb>() }
}

/**
 * Platformní modul pro start procesu (Android i iOS): [PlatformaPozadi], služby z ní, [UlozisteKlicu] a [dodatecne]
 * moduly (vývojové náhrady) **jen při `Povoleno`**; při `Zablokovano` je modul prázdný (hradlo je testované).
 */
internal fun platformniModulPovoleno(stav: StavStartu, platforma: PlatformaPozadi, dodatecne: List<Module>): Module =
    module {
        if (stav is StavStartu.Povoleno) {
            includes(modulPlatformyPozadi(platforma))
            includes(dodatecne)
        }
    }

/**
 * Platformní vstupy společné pro Android i iOS. Služby se z [platforma] vytvoří až při prvním `get()` (lambda
 * `trezor`); [UlozisteKlicu] nad [KlicoveUloziste] také líně, bez I/O.
 */
internal fun modulPlatformyPozadi(platforma: PlatformaPozadi): Module = module {
    single { platforma }
    single<ZarizeniTrezor> { platforma.trezor() }
    single<Hodiny> { platforma.hodiny }
    single<StavPopredi> { platforma.stavPopredi }
    single<PlanovacPozadi> { platforma.pozadi }
    single<UlozisteKlicu> {
        val uloziste = KlicoveUloziste()
        UlozisteKlicu { prostredi, alias, certifikatDer -> uloziste.podepisovac(prostredi, alias, certifikatDer) }
    }
}

/** Spustí plánování v popředí po startu grafu (jen při `Povoleno`; volá platformní start). */
internal fun spustPlanovani(koin: Koin) {
    koin.get<PlanovacPozadi>().poStartu(koin.get<OvereneProstredi>().povoleneDb(vyvojarskyRezim = false))
    koin.get<PlanovacPopredi>().start()
}
