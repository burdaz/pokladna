package cz.ok3nko.pokladna.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import cz.ok3nko.pokladna.DiagnostikaScreen
import cz.ok3nko.pokladna.nastaveni.NastaveniRoute
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import cz.ok3nko.pokladna.onboarding.OnboardingRoute
import cz.ok3nko.pokladna.onboarding.POCET_KROKU_ONBOARDINGU
import cz.ok3nko.pokladna.overeni.TestSpojeniKrokRoute
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniRoute
import cz.ok3nko.pokladna.predvolby.SpravaPredvolbyRoute
import cz.ok3nko.pokladna.prodej.ProdejRoute
import cz.ok3nko.pokladna.prodejce.ProdejceRoute
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.qr.QrPlatbaRoute
import cz.ok3nko.pokladna.start.StartRoute
import cz.ok3nko.pokladna.staveet.StavEetRoute
import org.koin.compose.koinInject

private fun NavHostController.naProdej() = navigate(Prodej) {
    popUpTo(0) { inclusive = true }
    launchSingleTop = true
}

@Composable
@Suppress("LongMethod") // jeden graf tras na jednom místě
fun PokladnaNavHost(navController: NavHostController = rememberNavController()) {
    val sestaveni = koinInject<SestaveniInfo>()
    NavHost(navController = navController, startDestination = Start) {
        composable<Start> {
            StartRoute(
                onOnboarding = {
                    navController.navigate(Onboarding(KrokOnboardingu.ODPOVEDNOST)) {
                        popUpTo<Start> { inclusive = true }
                    }
                },
                onProdej = { navController.naProdej() },
            )
        }
        composable<Onboarding> { entry ->
            val krok = entry.toRoute<Onboarding>().krok
            // 1. krok bez předchozí obrazovky: Zpět se nezobrazí (jinak prázdný zásobník)
            val zpet: (() -> Unit)? =
                if (navController.previousBackStackEntry == null) null else ({ navController.popBackStack() })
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
                    onUdajePokladny = { navController.navigate(Onboarding(KrokOnboardingu.UDAJE)) },
                    onCertifikat = { navController.navigate(Onboarding(KrokOnboardingu.CERTIFIKAT)) },
                    onDokoncit = { navController.naProdej() },
                )

                else -> OnboardingRoute(
                    krok = krok,
                    onZpet = zpet,
                    onDale = {
                        when (krok) {
                            KrokOnboardingu.ODPOVEDNOST ->
                                navController.navigate(Onboarding(KrokOnboardingu.CERTIFIKAT))

                            KrokOnboardingu.CERTIFIKAT -> navController.navigate(Onboarding(KrokOnboardingu.UDAJE))

                            KrokOnboardingu.UDAJE -> navController.navigate(Onboarding(KrokOnboardingu.PRODEJCE))

                            KrokOnboardingu.PRODEJCE, KrokOnboardingu.OVERENI -> Unit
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
                onOnboarding = { navController.navigate(Onboarding(KrokOnboardingu.ODPOVEDNOST)) },
                onPredvolby = { navController.navigate(Predvolby) { launchSingleTop = true } },
                onQr = { poradCis -> navController.navigate(QrPlatba(poradCis)) { launchSingleTop = true } },
                onNastaveniProdejce = { navController.navigate(Prodejce) { launchSingleTop = true } },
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
                onZpetDoProdeje = { navController.popBackStack(Prodej, inclusive = false) },
                onNastaveniProdejce = { navController.navigate(Prodejce) { launchSingleTop = true } },
            )
        }
        composable<Potvrzeni> { entry ->
            val zavrit = { navController.popBackStack(Prodej, inclusive = false) }
            PotvrzeniRoute(
                trzbaId = entry.toRoute<Potvrzeni>().trzbaId,
                onZavrit = { zavrit() },
                onStavEet = { navController.navigate(StavEet) },
                onImportovatCertifikat = { navController.navigate(Onboarding(KrokOnboardingu.CERTIFIKAT)) },
            )
        }
        composable<StavEet> {
            StavEetRoute(
                onZpet = { navController.popBackStack() },
                onImportovatCertifikat = { navController.navigate(Onboarding(KrokOnboardingu.CERTIFIKAT)) },
            )
        }
        composable<Nastaveni> {
            NastaveniRoute(
                onZpet = { navController.popBackStack() },
                onPredvolby = { navController.navigate(Predvolby) { launchSingleTop = true } },
                onProdejce = { navController.navigate(Prodejce) { launchSingleTop = true } },
                onUdajePokladny = { navController.navigate(Onboarding(KrokOnboardingu.UDAJE)) },
                onCertifikat = { navController.navigate(Onboarding(KrokOnboardingu.CERTIFIKAT)) },
                onOtevritDiagnostiku = {
                    if (sestaveni.jeLadici) navController.navigate(Diagnostika) { launchSingleTop = true }
                },
            )
        }
        composable<Predvolby> { SpravaPredvolbyRoute(onZpet = { navController.popBackStack() }) }
        composable<Prodejce> {
            val zpet = { navController.popBackStack() }
            ProdejceRoute(onboarding = false, onZpet = { zpet() }, onHotovo = { zpet() })
        }
        // R22: diagnostika posílá na playground natvrdo → v release trasa v grafu neexistuje
        if (sestaveni.jeLadici) {
            composable<Diagnostika> { DiagnostikaScreen() }
        }
    }
}
