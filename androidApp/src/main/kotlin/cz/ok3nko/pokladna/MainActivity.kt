package cz.ok3nko.pokladna

import android.Manifest
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import cz.ok3nko.pokladna.prostredi.jeStartPovolen

class MainActivity : ComponentActivity() {

    // minSdk 31 (Android 12): BLE bez oprávnění k poloze
    private val requiredPermissions: Array<String> =
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)

    private val permissionRequest =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            /* výsledek ukáže diagnostika */
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Při blokaci pojistkou prostředí (docs/27, P4 A) se o BLE nežádá; stav čte shared z grafu Koinu.
        if (savedInstanceState == null && jeStartPovolen()) permissionRequest.launch(requiredPermissions)
        // Navigation Compose zpracuje intent Activity jako deep link (i explicitní extras
        // android-support-nav:*, exported Activity) → aplikace se vždy otevře na startovní trase.
        // Platí i pro budoucí onNewIntent / singleTop: legitimní vstupy (notifikace, sdílení) číst
        // a validovat explicitně PŘED tímto řádkem, nikdy je nepředávat do handleDeepLink.
        setIntent(Intent(Intent.ACTION_MAIN))
        setContent { App() }
    }
}
