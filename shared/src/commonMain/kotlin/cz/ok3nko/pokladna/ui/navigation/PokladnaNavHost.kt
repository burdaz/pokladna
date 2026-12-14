package cz.ok3nko.pokladna.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import cz.ok3nko.pokladna.DiagnostikaScreen
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.ui.domu.DomuRoute
import org.koin.compose.koinInject

@Composable
fun PokladnaNavHost(navController: NavHostController = rememberNavController()) {
    val sestaveni = koinInject<SestaveniInfo>()
    NavHost(navController = navController, startDestination = Domu) {
        composable<Domu> {
            DomuRoute(
                onOtevritDiagnostiku = {
                    if (sestaveni.jeLadici) navController.navigate(Diagnostika) { launchSingleTop = true }
                },
            )
        }
        // R22: diagnostika posílá na playground natvrdo → v release trasa v grafu neexistuje
        if (sestaveni.jeLadici) {
            composable<Diagnostika> { DiagnostikaScreen() }
        }
    }
}
