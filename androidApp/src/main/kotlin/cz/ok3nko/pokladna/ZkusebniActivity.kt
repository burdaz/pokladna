package cz.ok3nko.pokladna

import android.app.ActivityManager
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import cz.ok3nko.pokladna.zkouska.ZkusebniProces
import kotlinx.coroutines.launch

/**
 * Zkušební část aplikace (docs/45 kap. 3): neexportovaná, v procesu `:zkouska`, ve stejné úloze nad [MainActivity]
 * (bez `taskAffinity`, `launchMode` a `NEW_TASK`). Spouští ji jen `PrepinacZkousky` na výslovnou volbu obsluhy.
 *
 * Spuštění přijme jen podle pravidla `rozhodniSpusteni` (čerstvý proces: bez uloženého stavu a spuštění staré nejvýš
 * 30 s, existující značka), jinak se otevře ostrá část a tento proces skončí. Po zabití procesu, pádu a restartu
 * telefonu tak vždy následuje ostrý provoz. Proces nesmí přežít konec zkoušky: při `isFinishing` se ukončí.
 */
class ZkusebniActivity : ComponentActivity() {
    private var ukoncuje = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // tmavý pruh zkoušky pod stavovým řádkem: světlé ikony; oranžová pod navigační lištou: tmavé ikony
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        // název okna v přehledu aplikací (docs/45 kap. 3.4)
        setTaskDescription(ActivityManager.TaskDescription(getString(R.string.zkouska_nazev_okna)))
        val cas = if (intent.hasExtra(ZkusebniProces.EXTRA_CAS)) {
            intent.getLongExtra(ZkusebniProces.EXTRA_CAS, 0)
        } else {
            null
        }
        val nova = if (intent.hasExtra(ZkusebniProces.EXTRA_NOVA)) {
            intent.getBooleanExtra(ZkusebniProces.EXTRA_NOVA, false)
        } else {
            null
        }
        // jako MainActivity: Navigation Compose bere intent jako deep link; vlastní extras jsou už přečtené
        setIntent(Intent(Intent.ACTION_MAIN))
        if (!ZkusebniProces.prijmiSpusteni(application, savedInstanceState != null, cas, nova)) {
            // obnovení z uloženého stavu (po zabití procesu) není neúspěšný start
            otevriOstrouCast(nezacala = savedInstanceState == null)
            return
        }
        // Zpět na první obrazovce = dialog konce; navigace si Zpět bere sama, dokud má kam
        onBackPressedDispatcher.addCallback(this) { ZkusebniProces.konec()?.pozadej() }
        lifecycleScope.launch { ZkusebniProces.konec()?.ukonceno?.collect { if (it) otevriOstrouCast() } }
        setContent { App() }
    }

    override fun onStart() {
        super.onStart()
        if (!ukoncuje && !ZkusebniProces.priStartu(application)) otevriOstrouCast()
    }

    override fun onStop() {
        super.onStop()
        if (!ukoncuje) ZkusebniProces.priZastaveni()
    }

    override fun onDestroy() {
        super.onDestroy()
        // ukončit se smí jen skutečně zkušební proces (druh procesu z adaptéru pojistky), nikdy hlavní
        if (isFinishing && ZkusebniProces.smiUkoncitProces(application)) Process.killProcess(Process.myPid())
    }

    /** Otevře ostrou část ve stejné úloze (existující [MainActivity] se jen vynese dopředu) a ukončí zkoušku. */
    private fun otevriOstrouCast(nezacala: Boolean = false) {
        if (ukoncuje) return
        ukoncuje = true
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                .putExtra(ZkusebniProces.EXTRA_NEZACALA, nezacala),
        )
        finish()
    }
}
