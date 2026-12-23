package cz.ok3nko.pokladna.di

import android.app.Application
import android.content.Context
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.cas.modulNastaveniCasu
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.core.platform.NepodporovanyTrezor
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import cz.ok3nko.pokladna.core.platform.zarizeniTrezor
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.export.SouboryExportuAndroid
import cz.ok3nko.pokladna.export.uklidBezpecne
import cz.ok3nko.pokladna.export.uklidZalohyPoOtevreni
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.log.ADRESAR_LOGU
import cz.ok3nko.pokladna.log.ADRESAR_LOGU_ZKOUSKY
import cz.ok3nko.pokladna.log.inicializujLogovani
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.BezpecnyDekoder
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazku
import cz.ok3nko.pokladna.nastaveni.uctenka.logo.DekoderObrazkuAndroid
import cz.ok3nko.pokladna.pozadi.NotifikaceEvidence
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.pozadi.PlanovacWorkManager
import cz.ok3nko.pokladna.pozadi.StavPoprediAndroid
import cz.ok3nko.pokladna.pozadi.StavPoprediZkousky
import cz.ok3nko.pokladna.printing.BleTransport
import cz.ok3nko.pokladna.printing.KreslicRastruAndroid
import cz.ok3nko.pokladna.printing.PlatformaBleAndroid
import cz.ok3nko.pokladna.printing.SppTransport
import cz.ok3nko.pokladna.printing.StavBluetoothAndroid
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.TransportTisku
import cz.ok3nko.pokladna.printing.UlozisteTiskarnySoubor
import cz.ok3nko.pokladna.printing.VydavatelTiskuJadro
import cz.ok3nko.pokladna.printing.ZamekTiskuSoubor
import cz.ok3nko.pokladna.printing.nactiTextyZkusebniStranky
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.Provoz
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.provedStart
import cz.ok3nko.pokladna.prostredi.vstupyPojistky
import cz.ok3nko.pokladna.prostredi.vyzadujHlavniProces
import cz.ok3nko.pokladna.uctenka.PdfUctenky
import cz.ok3nko.pokladna.uctenka.PdfUctenkyAndroid
import cz.ok3nko.pokladna.uctenka.ZdrojTextuUctenky
import cz.ok3nko.pokladna.zkouska.OperaceZkousky
import cz.ok3nko.pokladna.zkouska.OperaceZkouskyAndroid
import cz.ok3nko.pokladna.zkouska.PrepinacNedostupny
import cz.ok3nko.pokladna.zkouska.PrepinacZkousky
import cz.ok3nko.pokladna.zkouska.PrepinacZkouskyOstry
import cz.ok3nko.pokladna.zkouska.ZkusebniProces
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.koin.core.Koin
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.mp.KoinPlatform

/**
 * Start procesu na Androidu – volá PokladnaApplication.onCreate. Pojistka prostředí → logování → Koin
 * (`provedStart`, docs/27); při blokaci vznikne jen minimální graf s chybovou obrazovkou.
 *
 * [dodatecneModuly] (debug-only náhrady z `androidApp`, docs/32 kap. 8a.2) se přidají **jen při `Povoleno`**,
 * nikdy do grafu `Zablokovano`. Při `Povoleno` se po startu grafu spustí plánování v popředí.
 *
 * Vrací stav startu, nebo `null` v procesu, který není ani hlavní, ani zkušební (nic se nespustí; docs/45 kap. 3.1).
 * Ve zkušebním procesu se ručně inicializují knihovny, které se samy inicializují jen v hlavním.
 */
fun startPokladnaDi(app: Application, dodatecneModuly: List<Module> = emptyList()): StavStartu? {
    val vstupy = vstupyPojistky(app)
    if (vstupy.druhProcesu == DruhProcesu.JINY) return null
    if (vstupy.druhProcesu == DruhProcesu.ZKOUSKA) ZkusebniProces.inicializujKnihovny(app)
    val stav = provedStart(
        vstupy = vstupy,
        initLogu = { ladici, typ ->
            val adresar = if (vstupy.druhProcesu == DruhProcesu.ZKOUSKA) ADRESAR_LOGU_ZKOUSKY else ADRESAR_LOGU
            inicializujLogovani(app, ladiciBuild = ladici, typBinarky = typ, adresarLogu = adresar)
        },
        platformniModul = { stav, logovani ->
            module {
                single<Context> { app }
                single<SouboryExportu> { SouboryExportuAndroid.pro(app, logovani?.logger) }
                single<PdfUctenky> { PdfUctenkyAndroid.pro(app) }
                single<DekoderObrazku> { BezpecnyDekoder(DekoderObrazkuAndroid(), getOrNull<Logger>()) }
                if (logovani != null) {
                    single { logovani }
                    single { logovani.logger }
                }
                // platforma (observer popředí) vzniká jen při Povoleno
                if (stav is StavStartu.Povoleno) {
                    val tisk = modulTisku(app, proces = if (stav.overene.jeZkusebni) "zkouska" else "pokladna")
                    val moduly = listOf(modulNastaveniCasu(), tisk) + dodatecneModuly
                    includes(
                        platformniModulPovoleno(
                            stav,
                            platformaPozadi(app, stav.overene.provoz, logovani?.logger),
                            moduly,
                        ),
                    )
                }
            }
        },
    )
    if (stav is StavStartu.Povoleno) {
        val koin = KoinPlatform.getKoin()
        spustPlanovani(koin)
        // adresář kopií sdílí oba procesy, při startu ho uklízí jen hlavní (docs/45 kap. 3.1); úklid starších 24 h
        // při otevření Exportu a sdílení logu běží i ve zkoušce, evidence se netýká
        if (!stav.overene.jeZkusebni) uklidExportuNaPozadi(koin)
    }
    return stav
}

/**
 * Tisk (docs/47 kap. 3): jen Android, v hlavním i zkušebním procesu, vzniká až při prvním použití. Profil a zámek
 * v `noBackupFilesDir` jsou oběma procesům společné, [proces] odliší jen rozepsaný soubor profilu.
 */
private fun modulTisku(app: Application, proces: String): Module = module {
    single {
        val logger = getOrNull<Logger>()
        val transporty = listOf<TransportTisku>(
            SppTransport(app, logger),
            BleTransport(PlatformaBleAndroid(app, logger), logger),
        )
        val uloziste = UlozisteTiskarnySoubor(app.noBackupFilesDir, proces, logger = logger)
        val jadro = get<ZdrojJadra>()
        val texty = get<ZdrojTextuUctenky>()
        TiskPlatformy(
            sluzba = TiskovaSluzba(
                transporty = transporty,
                uloziste = uloziste,
                zamek = ZamekTiskuSoubor(app.noBackupFilesDir),
                kreslic = KreslicRastruAndroid(),
                vydavatel = VydavatelTiskuJadro(jadro) { texty.nacti() },
                podminky = StavBluetoothAndroid(app),
                textyStranky = { nactiTextyZkusebniStranky(nazevVerze(app)) },
                logger = logger,
            ),
            uloziste = uloziste,
            transporty = transporty,
        )
    }
}

/** `versionName` z PackageInfo pro zkušební stránku. */
private fun nazevVerze(app: Application): String =
    app.packageManager.getPackageInfo(app.packageName, 0).versionName.orEmpty()

/** Úklid kopií exportu starších 24 h při startu (vedle `logovani.uklidExporty`); mimo hlavní vlákno, chyba do logu. */
private fun uklidExportuNaPozadi(koin: Koin) {
    val aplikace = koin.get<CoroutineScope>(NAZEV_SCOPE_APLIKACE)
    val soubory = koin.get<SouboryExportu>()
    val logger = koin.getOrNull<Logger>()
    aplikace.launch(Dispatchers.IO) { soubory.uklidBezpecne(logger) }
    // PDF účtenek starší 24 h (docs/34 kap. 8); `uklid` je best-effort
    val uctenky = koin.get<PdfUctenky>()
    aplikace.launch(Dispatchers.IO) { uctenky.uklid() }
    // zbytek dočasného snímku zálohy po pádu: až po otevření DB, pod zámkem zálohy v jádru
    val zdroj = koin.get<ZdrojJadra>()
    aplikace.launch(Dispatchers.IO) { uklidZalohyPoOtevreni(zdroj, logger) }
}

/**
 * Platformní vstupy podle [provoz] (docs/45 kap. 3.2); lambdy se volají až při otevření DB (bez I/O při startu).
 * Zkouška: vlastní adresář DB, `NepodporovanyTrezor`, plánovač bez práce, stav popředí z Activity.
 */
internal fun platformaPozadi(app: Application, provoz: Provoz, logger: Logger? = null): PlatformaPozadi {
    val hodiny = systemoveHodiny()
    val volba = volbaPlatformy(provoz)
    return PlatformaPozadi(
        ulozisteDb = {
            when (volba.adresarDb) {
                AdresarDb.POKLADNA -> ulozisteDb(app)

                AdresarDb.ZKOUSKA -> {
                    ZkusebniProces.stavDb.oznacOtevreni()
                    ulozisteDbZkousky(app)
                }
            }
        },
        trezor = {
            when (volba.trezor) {
                VolbaTrezoru.ZARIZENI_V_HLAVNIM_PROCESU -> {
                    // trezor smí otevřít jen hlavní proces (docs/45 kap. 3.1)
                    vyzadujHlavniProces(app)
                    zarizeniTrezor(app)
                }

                VolbaTrezoru.NEPODPOROVANY -> NepodporovanyTrezor
            }
        },
        hodiny = hodiny,
        stavPopredi = when (volba.popredi) {
            VolbaPopredi.PROCESS_LIFECYCLE -> StavPoprediAndroid(app)
            VolbaPopredi.ACTIVITY -> StavPoprediZkousky
        },
        pozadi = when (volba.planovac) {
            VolbaPlanovace.WORK_MANAGER -> PlanovacWorkManager(
                context = app,
                mono = { hodiny.monotonicMs() },
                tedS = { hodiny.ted() },
                logger = logger,
                notifikace = NotifikaceEvidence(app, logger),
            )

            VolbaPlanovace.LOG -> PlanovacPozadiLog(logger)
        },
        verzeAplikace = { verzeAplikace(app) },
        produkcePovolena = volba.produkcePovolena,
        prepinacZkousky = prepinacProProvoz(provoz) { OperaceZkouskyAndroid(app, logger) },
    )
}

/** Zkoušku nabízí jen ostrý provoz (vývoj ani zkušební proces ne, docs/45 kap. 3.5). */
internal fun prepinacProProvoz(provoz: Provoz, operace: () -> OperaceZkousky): PrepinacZkousky = when (provoz) {
    Provoz.OSTRY -> PrepinacZkouskyOstry(operace())
    Provoz.VYVOJ, Provoz.ZKUSEBNI -> PrepinacNedostupny
}

/** `versionCode` z PackageInfo (minSdk 31 → `longVersionCode`). Hází jen při chybě systému; volá se v `try` relace. */
private fun verzeAplikace(app: Application): Int =
    app.packageManager.getPackageInfo(app.packageName, 0).longVersionCode.toInt()
