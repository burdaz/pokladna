package cz.ok3nko.pokladna.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cz.ok3nko.pokladna.DiagnostikaScreen
import cz.ok3nko.pokladna.certifikat.CertifikatRoute
import cz.ok3nko.pokladna.export.ExportRoute
import cz.ok3nko.pokladna.export.exportDatDostupny
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.historie.DetailRoute
import cz.ok3nko.pokladna.historie.HistorieRoute
import cz.ok3nko.pokladna.mazani.MazaniRoute
import cz.ok3nko.pokladna.nastaveni.NastaveniRoute
import cz.ok3nko.pokladna.nastaveni.tiskarna.TiskarnaRoute
import cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyRoute
import cz.ok3nko.pokladna.oaplikaci.DokumentRoute
import cz.ok3nko.pokladna.oaplikaci.OAplikaciRoute
import cz.ok3nko.pokladna.obnova.HlidacVstupuObnovy
import cz.ok3nko.pokladna.obnova.ObnovaHostitel
import cz.ok3nko.pokladna.obnova.ObnovaOtazkaObsah
import cz.ok3nko.pokladna.obnova.ObnovaRoute
import cz.ok3nko.pokladna.obnova.VstupObnovy
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import cz.ok3nko.pokladna.onboarding.OnboardingRoute
import cz.ok3nko.pokladna.onboarding.POCET_KROKU_ONBOARDINGU
import cz.ok3nko.pokladna.overeni.TestSpojeniKrokRoute
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniRoute
import cz.ok3nko.pokladna.predvolby.SpravaPredvolbyRoute
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.prodej.ProdejRoute
import cz.ok3nko.pokladna.prodejce.ProdejceRoute
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.qr.QrPlatbaRoute
import cz.ok3nko.pokladna.start.StartRoute
import cz.ok3nko.pokladna.start.StartViewModel
import cz.ok3nko.pokladna.staveet.StavEetRoute
import cz.ok3nko.pokladna.storno.StornoRoute
import cz.ok3nko.pokladna.uctenka.UctenkaRoute
import cz.ok3nko.pokladna.uzaverka.DetailUzaverkyRoute
import cz.ok3nko.pokladna.uzaverka.UzaverkaRoute
import cz.ok3nko.pokladna.uzaverka.UzaverkySeznamRoute
import cz.ok3nko.pokladna.vratka.VratkaRoute
import cz.ok3nko.pokladna.zarizeni.RozhodnutiZarizeniHost
import cz.ok3nko.pokladna.zkouska.KonecZkouskyDialog
import cz.ok3nko.pokladna.zkouska.PrepinacZkousky
import cz.ok3nko.pokladna.zkouska.RozcestnikObsah
import cz.ok3nko.pokladna.zkouska.VstupZkouskyRoute
import kotlinx.coroutines.launch
import org.koin.compose.getKoin
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel

private fun NavHostController.naProdej() = navigate(Prodej) {
    popUpTo(0) { inclusive = true }
    launchSingleTop = true
}

/** Start s vyčištěným zásobníkem: znovu vyhodnotí stav evidence (onboarding, prodej, chybová karta). */
private fun NavHostController.naStart() = navigate(Start) {
    popUpTo(0) { inclusive = true }
    launchSingleTop = true
}

/**
 * Návrat po dokončení operace (QR Zaplaceno/Zrušit, Potvrzení → Zavřít): na Uzávěrku, je-li v zásobníku (přišlo se
 * z ní, zadaná hotovost zůstala), jinak na Prodej.
 */
private fun NavHostController.zpetNaUzaverkuNeboProdej() {
    if (!popBackStack<Uzaverka>(inclusive = false)) popBackStack(Prodej, inclusive = false)
}

/** Je Uzávěrka v zásobníku? (`getBackStackEntry` při chybějící trase hází `IllegalArgumentException`.) */
private fun NavHostController.maUzaverku(): Boolean = runCatching { getBackStackEntry<Uzaverka>() }.isSuccess

/**
 * Odkaz na Detail tržby (původní prodej storna, storna prodeje): je-li Detail téže tržby už v zásobníku, vrátí se na
 * něj (Prodej → Detail A → Detail B → Detail A nevytváří nekonečný zásobník), jinak se otevře nový.
 */
private fun NavHostController.naDetail(id: Long) {
    // `popBackStack(HistorieDetail(id))` porovnává jen trasu, ne `trzbaId`: našel by i aktuální Detail jiné tržby
    // a nenavigoval by (vazba storno → původní nic neudělala). Hledá se proto položka se stejným `trzbaId`.
    val zasobnik = currentBackStack.value
    val cil = zasobnik.indexOfLast {
        it.destination.hasRoute<HistorieDetail>() && it.toRoute<HistorieDetail>().trzbaId == id
    }
    when {
        cil < 0 -> navigate(HistorieDetail(id))
        cil == zasobnik.lastIndex -> Unit
        else -> repeat(zasobnik.lastIndex - cil) { popBackStack() }
    }
}

/** Oprava údajů nebo certifikátu z výsledku testu spojení: bez duplicit v zásobníku, po uložení zpět na test. */
private fun NavHostController.naOpravuZTestu(krok: KrokOnboardingu) {
    // bez `launchSingleTop`: OVERENI je také trasa `Onboarding` a singleTop by jen přepsal jeho argumenty;
    // proti dvojímu ťuknutí stačí, že horní položka už není oprava
    val horni = currentBackStackEntry
    val uzOprava = horni?.destination?.hasRoute<Onboarding>() == true && horni.toRoute<Onboarding>().zpetPoDokonceni
    if (!uzOprava) navigate(Onboarding(krok, zpetPoDokonceni = true))
}

/** Z Údajů pokladny na výměnu certifikátu: otevřely-li se z ní, vrátí se na ni, jinak nahradí formulář údajů. */
private fun NavHostController.naCertifikatPoUdajich() {
    popBackStack()
    if (currentDestination?.hasRoute<Certifikat>() != true) navigate(Certifikat) { launchSingleTop = true }
}

/** Navigace na trasu z [TRASY_BEZ_ZKOUSKY]: ve zkoušce nic neudělá (trasa v grafu není, aplikace by spadla). */
private fun <T : Any> NavHostController.naTrasu(trasa: T, zkusebni: Boolean) {
    if (trasaDostupna(trasa::class, zkusebni)) navigate(trasa) { launchSingleTop = true }
}

/**
 * Graf tras + dialog rozhodnutí o zařízení (klon, nová DB, restart řady) hostovaný jednou nad celým grafem: modální
 * nad každou obrazovkou, prodej je do rozhodnutí zakázaný (docs/36 kap. 2.5).
 */
@Composable
fun PokladnaNavHost(navController: NavHostController = rememberNavController()) {
    Box(Modifier.fillMaxSize()) {
        PokladnaGraf(navController)
        val naObnove = navController.currentBackStackEntryAsState().value?.destination?.hasRoute<Obnova>() == true
        if (koinInject<SestaveniInfo>().jeZkusebni) {
            // zkouška: obnova v ní není (docs/45 kap. 3.7), tedy ani výzva k importu certifikátu po obnově
            RozhodnutiZarizeniHost()
            KonecZkouskyDialog(onUlozitSeznam = { navController.navigate(Export()) { launchSingleTop = true } })
        } else {
            ObnovaHostitel(
                onCertifikat = { navController.navigate(Certifikat) { launchSingleTop = true } },
                naTraseObnovy = naObnove,
            )
        }
    }
}

@Composable
private fun PokladnaGraf(navController: NavHostController) {
    val sestaveni = koinInject<SestaveniInfo>()
    // ostrý provoz na Androidu, na iPhonu ostrý provoz i vývoj; ve zkoušce samé ne
    val zkouskaDostupna = koinInject<PrepinacZkousky>().dostupny
    // tisk registruje jen platforma, která ho umí (Android); jinde se obrazovka ani řádek v Nastavení nenabízí
    val umiTisk = getKoin().getOrNull<TiskPlatformy>() != null
    // `remember` je nutné: s novou instancí lambdy by NavHost při každé rekompozici sestavil graf znovu
    val trasy = remember(navController, sestaveni, zkouskaDostupna, umiTisk) {
        grafTras(navController, sestaveni, zkouskaDostupna, umiTisk)
    }
    NavHost(navController = navController, startDestination = Start, builder = trasy)
}

/** Všechny trasy aplikace; mimo Compose, aby šel celý graf sestavit v testu (`GrafTrasIosTest`). */
@Suppress("LongMethod", "CyclomaticComplexMethod") // jeden graf tras na jednom místě
internal fun grafTras(
    navController: NavHostController,
    sestaveni: SestaveniInfo,
    zkouskaDostupna: Boolean,
    umiTisk: Boolean,
): NavGraphBuilder.() -> Unit {
    // zkouška (docs/45 kap. 3.3): trasy z TRASY_BEZ_ZKOUSKY v grafu nejsou a jejich volání nic neudělá
    val zkusebni = sestaveni.jeZkusebni
    val naCertifikat: () -> Unit = { navController.naTrasu(Certifikat, zkusebni) }
    val naProdejce: () -> Unit = { navController.naTrasu(Prodejce, zkusebni) }
    val naZkousku: (() -> Unit)? = if (zkouskaDostupna) {
        { navController.naTrasu(VstupZkousky, zkusebni) }
    } else {
        null
    }
    return {
        composable<Start> {
            StartRoute(
                onOnboarding = {
                    // obnova ze zálohy je jen Android; před založením pokladny se povinně zeptáme (docs/43 kap. 2.2)
                    // zkouška: ani onboarding, ani obnova (ukázková pokladna už existuje)
                    if (zkusebni) return@StartRoute
                    if (exportDatDostupny()) {
                        navController.navigate(ObnovaOtazka) { popUpTo<Start> { inclusive = true } }
                    } else {
                        navController.navigate(Onboarding(KrokOnboardingu.ODPOVEDNOST)) {
                            popUpTo<Start> { inclusive = true }
                        }
                    }
                },
                onProdej = { navController.naProdej() },
                onZkusit = naZkousku,
            )
        }
        trasa<ObnovaOtazka>(zkusebni) {
            // po smrti procesu mohla pokladna vzniknout: otázka „Máte zálohu?“ se nikdy neukáže po obnově
            HlidacVstupuObnovy(VstupObnovy.OTAZKA, onStart = { navController.naStart() })
            val startVm = koinViewModel<StartViewModel>()
            val scope = rememberCoroutineScope()
            // po návratu z nastavení už pokladna (bez tržeb) existovat může: obnova je dál možná jako z karty
            // Záloha, jinak by hlídač trasy obsluhu bez vysvětlení poslal na Prodej
            val onObnovit: () -> Unit = {
                scope.launch {
                    val zalozena = startVm.pokladnaExistuje()
                    if (navController.currentDestination?.hasRoute<ObnovaOtazka>() == true) {
                        navController.navigate(Obnova(zKarty = zalozena)) { launchSingleTop = true }
                    }
                }
            }
            // otázka zůstává v zásobníku: po omylem zvoleném „Začít znovu“ se na ni jde vrátit tlačítkem Zpět
            val onZacit: () -> Unit = {
                navController.navigate(Onboarding(KrokOnboardingu.ODPOVEDNOST)) { launchSingleTop = true }
            }
            if (naZkousku != null) {
                RozcestnikObsah(onNaostro = onZacit, onZaloha = onObnovit, onZkusit = naZkousku)
            } else {
                ObnovaOtazkaObsah(onObnovit = onObnovit, onZacitZnovu = onZacit)
            }
        }
        trasa<VstupZkousky>(zkusebni) {
            VstupZkouskyRoute(
                onZpet = { navController.popBackStack() },
                onStavEet = { navController.navigate(StavEet) { launchSingleTop = true } },
                onQr = { poradCis -> navController.navigate(QrPlatba(poradCis)) { launchSingleTop = true } },
                onProdej = { navController.naProdej() },
            )
        }
        trasa<Obnova>(zkusebni) { entry ->
            val zKarty = entry.toRoute<Obnova>().zKarty
            HlidacVstupuObnovy(
                if (zKarty) VstupObnovy.OBNOVA_Z_KARTY else VstupObnovy.OBNOVA_Z_ONBOARDINGU,
                onStart = { navController.naStart() },
            )
            ObnovaRoute(
                // dvojí Zpět (ťuknutí + gesto) nesmí vyprázdnit zásobník
                onZpet = {
                    if (navController.currentDestination?.hasRoute<Obnova>() == true) navController.popBackStack()
                },
                onStart = { navController.naStart() },
                onPokracovat = { navController.naStart() },
            )
        }
        trasa<Onboarding>(zkusebni) { entry ->
            val trasa = entry.toRoute<Onboarding>()
            val krok = trasa.krok
            // 1. krok bez předchozí obrazovky: Zpět se nezobrazí (jinak prázdný zásobník)
            val zpet: (() -> Unit)? = if (navController.previousBackStackEntry == null) {
                null
            } else {
                // druhé ťuknutí během přechodu nesmí odebrat i předchozí obrazovku (prázdný zásobník)
                { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() }
            }
            when (krok) {
                // krok „Prodejce a účet pro QR“: uložit i „Vyplnit později“ vedou na test spojení (docs/36 kap. 1)
                KrokOnboardingu.PRODEJCE -> ProdejceRoute(
                    onboarding = true,
                    onZpet = zpet,
                    onHotovo = { navController.navigate(Onboarding(KrokOnboardingu.OVERENI)) },
                )

                // poslední krok (PRODUKCE i PG): test spojení nic neblokuje, „Dokončit“ vede do Prodeje
                KrokOnboardingu.OVERENI -> TestSpojeniKrokRoute(
                    cisloKroku = KrokOnboardingu.OVERENI.ordinal + 1,
                    pocetKroku = POCET_KROKU_ONBOARDINGU,
                    onZpet = zpet,
                    onUdajePokladny = { navController.naOpravuZTestu(KrokOnboardingu.UDAJE) },
                    onCertifikat = { navController.navigate(Certifikat) { launchSingleTop = true } },
                    onDokoncit = { navController.naProdej() },
                )

                else -> OnboardingRoute(
                    krok = krok,
                    oprava = trasa.zpetPoDokonceni,
                    onCertifikat = { navController.naCertifikatPoUdajich() },
                    onZkouska = naZkousku,
                    onZpet = zpet,
                    onDale = {
                        if (trasa.zpetPoDokonceni) {
                            // oprava z výsledku testu spojení: zpět na test, ne dalšími kroky onboardingu
                            navController.popBackStack()
                        } else {
                            when (krok) {
                                KrokOnboardingu.ODPOVEDNOST ->
                                    navController.navigate(Onboarding(KrokOnboardingu.CERTIFIKAT))

                                KrokOnboardingu.CERTIFIKAT -> navController.navigate(Onboarding(KrokOnboardingu.UDAJE))

                                KrokOnboardingu.UDAJE -> navController.navigate(Onboarding(KrokOnboardingu.PRODEJCE))

                                KrokOnboardingu.PRODEJCE, KrokOnboardingu.OVERENI -> Unit
                            }
                        }
                    },
                    // otevření evidence selhalo: karta „Evidence neběží“ na Startu, ne onboarding
                    onEvidenceNebezi = {
                        navController.navigate(Start) { popUpTo(0) { inclusive = true } }
                    },
                )
            }
        }
        composable<Prodej> {
            ProdejRoute(
                onPotvrzeni = { id ->
                    if (navController.currentDestination?.hasRoute<Prodej>() ==
                        true
                    ) {
                        navController.navigate(Potvrzeni(id))
                    }
                },
                onStavEet = { navController.navigate(StavEet) },
                onNastaveni = { navController.navigate(Nastaveni) },
                onOnboarding = { if (!zkusebni) navController.navigate(Onboarding(KrokOnboardingu.ODPOVEDNOST)) },
                onPredvolby = { navController.navigate(Predvolby) { launchSingleTop = true } },
                onQr = { poradCis -> navController.navigate(QrPlatba(poradCis)) { launchSingleTop = true } },
                onNastaveniProdejce = naProdejce,
                onHistorie = { navController.navigate(Historie()) { launchSingleTop = true } },
                onUzaverka = { navController.navigate(Uzaverka) { launchSingleTop = true } },
                onExport = { navController.navigate(Export()) { launchSingleTop = true } },
                onDetailPosledni = { id -> navController.navigate(HistorieDetail(id)) { launchSingleTop = true } },
                onImportovatCertifikat = naCertifikat,
                onExportRoku = { rok -> navController.navigate(Export(rok)) { launchSingleTop = true } },
            )
        }
        composable<Historie>(typeMap = TYPY_TRAS) { entry ->
            HistorieRoute(
                chip = entry.toRoute<Historie>().chip,
                onZpet = { navController.popBackStack() },
                onDetail = { id -> navController.naDetail(id) },
                onVratka = { navController.navigate(Vratka) { launchSingleTop = true } },
                // Historie ↔ Stav EET: je-li Stav EET v zásobníku, vrátí se na něj (zásobník neroste)
                onStavEet = {
                    if (!navController.popBackStack<StavEet>(inclusive = false)) {
                        navController.navigate(StavEet) { launchSingleTop = true }
                    }
                },
            )
        }
        composable<HistorieDetail> { entry ->
            DetailRoute(
                trzbaId = entry.toRoute<HistorieDetail>().trzbaId,
                onZpet = { navController.popBackStack() },
                onStorno = { id -> navController.navigate(Storno(id)) { launchSingleTop = true } },
                onDetail = { id -> navController.naDetail(id) },
                onUctenka = { id -> navController.navigate(Uctenka(id)) { launchSingleTop = true } },
            )
        }
        composable<Uctenka> { entry ->
            UctenkaRoute(
                trzbaId = entry.toRoute<Uctenka>().trzbaId,
                // druhé ťuknutí během přechodu nesmí odebrat i předchozí obrazovku
                onZpet = { if (navController.currentBackStackEntry?.id == entry.id) navController.popBackStack() },
                onProdejce = naProdejce,
                onTiskarna = { if (umiTisk) navController.navigate(Tiskarna) { launchSingleTop = true } },
            )
        }
        composable<Vratka> {
            VratkaRoute(
                onZpet = { navController.popBackStack() },
                // „Otevřít prodej“: Vratka se z zásobníku odstraní, jinak by po stornu Zpět vedl znovu na vratku
                // ke stejnému prodeji
                onDetail = { id ->
                    navController.navigate(HistorieDetail(id)) {
                        popUpTo<Vratka> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                // vratka vznikla: Potvrzení nad Historií (obrazovka vratky se odstraní)
                // nadpis a důvod vratky odvozuje Potvrzení z tržby (ne z trasy)
                onPotvrzeni = { id, _ ->
                    navController.navigate(Potvrzeni(id)) {
                        popUpTo<Vratka> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<Storno> { entry ->
            StornoRoute(
                trzbaId = entry.toRoute<Storno>().trzbaId,
                onZpet = { navController.popBackStack() },
                // storno vzniklo: Potvrzení nad Detailem (Storno obrazovka se odstraní, Zpět nevede na formulář)
                onPotvrzeni = { id, puvodniId ->
                    navController.navigate(Potvrzeni(id, puvodniId)) {
                        popUpTo<Storno> { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<QrPlatba> { entry ->
            QrPlatbaRoute(
                poradCis = entry.toRoute<QrPlatba>().poradCis,
                // Zaplaceno → Potvrzení nad Prodejem (QR obrazovka se z historie odstraní, Zpět nevede na platbu)
                onPotvrzeni = { id ->
                    navController.navigate(Potvrzeni(id)) {
                        popUpTo<QrPlatba> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onZpetDoProdeje = { navController.zpetNaUzaverkuNeboProdej() },
                onNastaveniProdejce = naProdejce,
            )
        }
        composable<Potvrzeni> { entry ->
            val zavrit = { navController.zpetNaUzaverkuNeboProdej() }
            val trasa = entry.toRoute<Potvrzeni>()
            val zUzaverky = remember(entry) { navController.maUzaverku() }
            PotvrzeniRoute(
                trzbaId = trasa.trzbaId,
                onZavrit = { zavrit() },
                zUzaverky = zUzaverky,
                // odkaz na původní (nezaevidovanou) tržbu: Detail nad Prodejem, Potvrzení se opouští
                onOtevritPuvodni = trasa.puvodniId?.let { puvodni ->
                    {
                        navController.navigate(HistorieDetail(puvodni)) {
                            popUpTo<Prodej> { inclusive = false }
                            launchSingleTop = true
                        }
                    }
                },
                onStavEet = { navController.navigate(StavEet) },
                onImportovatCertifikat = naCertifikat,
                onUctenka = { id -> navController.navigate(Uctenka(id)) { launchSingleTop = true } },
            )
        }
        composable<StavEet> {
            StavEetRoute(
                onZpet = { navController.popBackStack() },
                onImportovatCertifikat = naCertifikat,
                onOdmitnute = {
                    // existující Historie se nahradí novou s filtrem Odmitnuto (Stav EET ↔ Historie nenarůstá)
                    navController.popBackStack<Historie>(inclusive = true)
                    navController.navigate(Historie(ChipHistorie.ODMITNUTO)) { launchSingleTop = true }
                },
                onCekajici = {
                    navController.popBackStack<Historie>(inclusive = true)
                    navController.navigate(Historie(ChipHistorie.CEKA)) { launchSingleTop = true }
                },
            )
        }
        composable<Nastaveni> {
            NastaveniRoute(
                onZpet = { navController.popBackStack() },
                onPredvolby = { navController.navigate(Predvolby) { launchSingleTop = true } },
                onProdejce = naProdejce,
                onUctenka = { navController.naTrasu(NastaveniUctenky, zkusebni) },
                onUdajePokladny = { if (!zkusebni) navController.naOpravuZTestu(KrokOnboardingu.UDAJE) },
                onCertifikat = naCertifikat,
                onZkouska = naZkousku,
                onTiskarna = if (umiTisk) {
                    { navController.navigate(Tiskarna) { launchSingleTop = true } }
                } else {
                    null
                },
                onOAplikaci = { navController.navigate(OAplikaci) { launchSingleTop = true } },
                onOtevritDiagnostiku = {
                    if (sestaveni.jeLadici) navController.navigate(Diagnostika) { launchSingleTop = true }
                },
            )
        }
        if (umiTisk) {
            composable<Tiskarna> { TiskarnaRoute(onZpet = { navController.popBackStack() }) }
        }
        composable<OAplikaci> {
            OAplikaciRoute(
                onZpet = { navController.popBackStack() },
                onDokument = { druh -> navController.navigate(Dokument(druh)) { launchSingleTop = true } },
            )
        }
        composable<Dokument>(typeMap = TYPY_TRAS) { entry ->
            DokumentRoute(druh = entry.toRoute<Dokument>().druh, onZpet = { navController.popBackStack() })
        }
        composable<Uzaverka> {
            UzaverkaRoute(
                onZpet = { navController.popBackStack() },
                // uložená uzávěrka nahradí obrazovku Uzávěrky: Zpět z Detailu vede na Prodej
                onUlozena = { id ->
                    navController.navigate(DetailUzaverky(id, nova = true)) {
                        popUpTo<Uzaverka> { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onSeznam = { navController.navigate(Uzaverky) { launchSingleTop = true } },
                onStavEet = { navController.navigate(StavEet) { launchSingleTop = true } },
                onTrzba = { id -> navController.navigate(HistorieDetail(id)) { launchSingleTop = true } },
                onQrPlatba = { poradCis -> navController.navigate(QrPlatba(poradCis)) { launchSingleTop = true } },
            )
        }
        composable<Uzaverky> {
            UzaverkySeznamRoute(
                onZpet = { navController.popBackStack() },
                onDetail = { id -> navController.navigate(DetailUzaverky(id)) { launchSingleTop = true } },
            )
        }
        composable<DetailUzaverky> { entry ->
            val trasa = entry.toRoute<DetailUzaverky>()
            DetailUzaverkyRoute(
                id = trasa.id,
                nova = trasa.nova,
                onZpet = { navController.popBackStack() },
                onStavEet = { navController.navigate(StavEet) { launchSingleTop = true } },
            )
        }
        composable<Export> { entry ->
            ExportRoute(
                rok = entry.toRoute<Export>().rok,
                onZpet = { navController.popBackStack() },
                onStavEet = { navController.navigate(StavEet) { launchSingleTop = true } },
                onProdej = { navController.popBackStack(Prodej, inclusive = false) },
                onObnovit = { navController.naTrasu(Obnova(zKarty = true), zkusebni) },
                onSmazat = { rok -> navController.naTrasu(SmazatRok(rok), zkusebni) },
            )
        }
        trasa<SmazatRok>(zkusebni) { entry ->
            MazaniRoute(
                rok = entry.toRoute<SmazatRok>().rok,
                onZpet = { navController.popBackStack() },
                onStavEet = { navController.navigate(StavEet) { launchSingleTop = true } },
                onProdej = { navController.popBackStack(Prodej, inclusive = false) },
            )
        }
        composable<Predvolby> { SpravaPredvolbyRoute(onZpet = { navController.popBackStack() }) }
        trasa<Prodejce>(zkusebni) {
            val zpet = { navController.popBackStack() }
            ProdejceRoute(onboarding = false, onZpet = { zpet() }, onHotovo = { zpet() })
        }
        trasa<NastaveniUctenky>(zkusebni) {
            UctenkaTextyRoute(onZpet = { navController.popBackStack() })
        }
        trasa<Certifikat>(zkusebni) {
            CertifikatRoute(
                onZpet = { navController.popBackStack() },
                onUdajePokladny = { navController.naOpravuZTestu(KrokOnboardingu.UDAJE) },
            )
        }
        // R22: diagnostika posílá na playground natvrdo → v release trasa v grafu neexistuje
        if (sestaveni.jeLadici) {
            composable<Diagnostika> { DiagnostikaScreen(onZpet = { navController.popBackStack() }) }
        }
    }
}
