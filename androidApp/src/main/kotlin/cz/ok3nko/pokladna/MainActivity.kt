package cz.ok3nko.pokladna

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import cz.ok3nko.pokladna.zkouska.NavratZeZkousky
import cz.ok3nko.pokladna.zkouska.ZkusebniProces
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        // ostrá část se ve zkušebním procesu nikdy neukáže (docs/45 kap. 3.1)
        if (ZkusebniProces.jeZkusebniProces()) {
            finish()
            return
        }
        // Navigation Compose zpracuje intent Activity jako deep link (i explicitní extras
        // android-support-nav:*, exported Activity) → aplikace se vždy otevře na startovní trase.
        // Platí i pro budoucí onNewIntent / singleTop: legitimní vstupy (notifikace, sdílení) číst
        // a validovat explicitně PŘED tímto řádkem, nikdy je nepředávat do handleDeepLink.
        // po otočení nebo obnovení procesu je intent starý: výsledek už byl přečten
        if (savedInstanceState == null) NavratZeZkousky.prijmiVysledek(intent)
        setIntent(Intent(Intent.ACTION_MAIN))
        // přechodovou obrazovku po zkoušce jde opustit jen volbou (docs/45 kap. 3.5); navigace při ní není složená
        val zpet = onBackPressedDispatcher.addCallback(this, enabled = false) {}
        lifecycleScope.launch { NavratZeZkousky.jePrechod().collect { zpet.isEnabled = it } }
        setContent { App() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        NavratZeZkousky.prijmiVysledek(intent)
    }

    /** Značka zkoušky se ověří synchronně před prvním snímkem: ostrá navigace se po zkoušce nesmí ani mihnout. */
    override fun onStart() {
        NavratZeZkousky.overZnacku()
        super.onStart()
    }
}
