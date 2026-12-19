package cz.ok3nko.pokladna.di

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.crypto.KlicoveUloziste
import cz.ok3nko.eet.odesilani.ktorEetOdesilacFactory
import cz.ok3nko.pokladna.certifikat.SpravaKlicuPlatforma
import cz.ok3nko.pokladna.certifikat.ZkusebniSpravaKlicu
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.platform.UlozisteKlicu
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.qr.QrPlatba
import cz.ok3nko.pokladna.jadro.SestavovacQr
import cz.ok3nko.pokladna.obnova.ObnovaPristup
import cz.ok3nko.pokladna.pozadi.PlanovacOdesilaniImpl
import cz.ok3nko.pokladna.pozadi.PlanovacPopredi
import cz.ok3nko.pokladna.pozadi.PlanovacPozadi
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StartovniUklid
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.zkouska.ZdrojeUkazkovychDatCore
import cz.ok3nko.pokladna.zkouska.zalozUkazkovaData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.withContext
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
            prostredi = overene.povoleneDb().map { it.prostredi }.toSet(),
            pozadi = get(),
            logger = getOrNull<Logger>(),
        )
    }
    single<PlanovacOdesilani> { PlanovacOdesilaniImpl(get(), get(), getOrNull<Logger>()) }
    single {
        val platforma = get<PlatformaPozadi>()
        val povolene = overene.povoleneDb()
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
            // verze aplikace se čte až tady (uvnitř otevření), ne při startu procesu
            val eet = get<FabrikaEet>().vytvor(get<PlanovacOdesilani>(), platforma.verzeAplikace())
            val vysledek = PokladnaCore.otevri(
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
            // zkouška: ukázková data uvnitř otevření, ještě před vrácením `Ok` (docs/45 kap. 3.5)
            if (overene.jeZkusebni && vysledek is OtevreniVysledek.Ok) dokonciUkazkovaData(vysledek) else vysledek
        }
    }
    single<RelacePokladny> { get<RelaceDb>() }
}

/**
 * Ukázková data zkoušky nad právě otevřeným jádrem. Selhání (výsledek i výjimka) jádro zavře a vrátí chybu otevření:
 * Start pak ukáže stávající kartu „Evidence neběží“, nikdy poloviční zkoušku; další otevření dokončí zbytek.
 */
private suspend fun dokonciUkazkovaData(ok: OtevreniVysledek.Ok): OtevreniVysledek {
    val core = ok.core
    val hotovo = try {
        zalozUkazkovaData(ZdrojeUkazkovychDatCore(core.konfigurace, core.nastaveni, core.predvolby))
    } catch (e: CancellationException) {
        withContext(NonCancellable) { core.zavri() }
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        false
    }
    if (hotovo) return ok
    withContext(NonCancellable) { core.zavri() }
    return OtevreniVysledek.NeocekavanaChyba(CHYBA_UKAZKOVYCH_DAT)
}

private const val CHYBA_UKAZKOVYCH_DAT = "UkazkovaData"

/** Skutečný SPAYD (vývoj, ostrý provoz). Instance jsou pojmenované, aby test grafu ověřil výběr (`assertSame`). */
internal val SESTAVOVAC_QR_SKUTECNY = SestavovacQr(QrPlatba::sestav)

/** Ukázka bez platebních údajů (zkouška, docs/45 kap. 3.6). */
internal val SESTAVOVAC_QR_UKAZKA = SestavovacQr(QrPlatba::ukazka)

/** Sestaví [ParametryEet] při každém otevření DB (volá ho jen `RelaceDb`); podle provozu s odesílačem, nebo bez něj. */
internal fun interface FabrikaEet {
    fun vytvor(planovac: PlanovacOdesilani, verzeAplikace: Int): ParametryEet
}

/**
 * Graf vývoje a ostrého provozu (docs/45 kap. 3.2): odesílač EET, úložiště a správa klíčů, skutečné QR.
 * Jen tady vzniká [KlicoveUloziste] a odesílač; zkušební graf je nemá ([modulZkusebni]).
 */
internal val modulOdesilani: Module = module {
    single<SpravaKlicu> { SpravaKlicuPlatforma(KlicoveUloziste(), get<SestaveniInfo>()) }
    single<UlozisteKlicu> {
        val uloziste = KlicoveUloziste()
        UlozisteKlicu { prostredi, alias, certifikatDer -> uloziste.podepisovac(prostredi, alias, certifikatDer) }
    }
    single<FabrikaEet> {
        val prostredi = get<OvereneProstredi>().povoleneDb().map { it.prostredi }.toSet()
        FabrikaEet { planovac, verze ->
            ParametryEet(ktorEetOdesilacFactory(prostredi), get<UlozisteKlicu>(), planovac, verze)
        }
    }
    single { SESTAVOVAC_QR_SKUTECNY }
}

/**
 * Graf zkušebního procesu (docs/45 kap. 3.2): **žádný odesílač, klíč ani podepisovač**, správa klíčů odmítá import,
 * QR je jen ukázka. Nesmí obsahovat `UlozisteKlicu`, `KlicoveUloziste` ani `ktorEetOdesilacFactory` (hlídá test).
 */
internal val modulZkusebni: Module = module {
    single<SpravaKlicu> { ZkusebniSpravaKlicu }
    single<FabrikaEet> { FabrikaEet { planovac, verze -> ParametryEet.bezOdesilani(planovac, verze) } }
    single { SESTAVOVAC_QR_UKAZKA }
}

/**
 * Platformní modul pro start procesu (Android i iOS): [PlatformaPozadi], služby z ní a [dodatecne]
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
 * `trezor`). [UlozisteKlicu] tu už není: patří jen do [modulOdesilani] (zkušební graf ho nemá).
 */
internal fun modulPlatformyPozadi(platforma: PlatformaPozadi): Module = module {
    single { platforma }
    single<ZarizeniTrezor> { platforma.trezor() }
    single<Hodiny> { platforma.hodiny }
    single<StavPopredi> { platforma.stavPopredi }
    single<PlanovacPozadi> { platforma.pozadi }
}

/** Spustí plánování v popředí po startu grafu (jen při `Povoleno`; volá platformní start). */
internal fun spustPlanovani(koin: Koin) {
    koin.get<PlanovacPozadi>().poStartu(koin.get<OvereneProstredi>().povoleneDb())
    koin.get<PlanovacPopredi>().start()
}
