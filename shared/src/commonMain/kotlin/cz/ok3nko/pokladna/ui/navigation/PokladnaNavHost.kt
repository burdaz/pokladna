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
import cz.ok3nko.pokladna.potvrzeni.PotvrzeniRoute
import cz.ok3nko.pokladna.predvolby.SpravaPredvolbyRoute
import cz.ok3nko.pokladna.prodej.ProdejRoute
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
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
            OnboardingRoute(
                krok = krok,
                // 1. krok bez předchozí obrazovky: Zpět se nezobrazí (jinak prázdný zásobník)
                onZpet = if (navController.previousBackStackEntry == null) null else ({ navController.popBackStack() }),
                onDale = {
                    when (krok) {
                        KrokOnboardingu.ODPOVEDNOST -> navController.navigate(Onboarding(KrokOnboardingu.CERTIFIKAT))
                        KrokOnboardingu.CERTIFIKAT -> navController.navigate(Onboarding(KrokOnboardingu.UDAJE))
                        KrokOnboardingu.UDAJE -> navController.naProdej()
                    }
                },
            )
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
                onOtevritDiagnostiku = {
                    if (sestaveni.jeLadici) navController.navigate(Diagnostika) { launchSingleTop = true }
                },
            )
        }
        composable<Predvolby> { SpravaPredvolbyRoute(onZpet = { navController.popBackStack() }) }
        // R22: diagnostika posílá na playground natvrdo → v release trasa v grafu neexistuje
        if (sestaveni.jeLadici) {
            composable<Diagnostika> { DiagnostikaScreen() }
        }
    }
}
