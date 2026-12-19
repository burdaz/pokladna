package cz.ok3nko.pokladna

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // Navigation Compose zpracuje intent Activity jako deep link (i explicitní extras
        // android-support-nav:*, exported Activity) → aplikace se vždy otevře na startovní trase.
        // Platí i pro budoucí onNewIntent / singleTop: legitimní vstupy (notifikace, sdílení) číst
        // a validovat explicitně PŘED tímto řádkem, nikdy je nepředávat do handleDeepLink.
        setIntent(Intent(Intent.ACTION_MAIN))
        setContent { App() }
    }
}
