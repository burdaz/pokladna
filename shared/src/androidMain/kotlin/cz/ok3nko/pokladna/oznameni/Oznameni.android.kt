package cz.ok3nko.pokladna.oznameni

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cz.ok3nko.pokladna.cas.najdiActivity
import cz.ok3nko.pokladna.pozadi.KANAL_EVIDENCE

@Composable
internal actual fun rememberOznameni(): OznameniStav {
    val kontext = LocalContext.current
    val platforma = remember(kontext) { OznameniAndroid(kontext) }
    val oznameni = remember(platforma) { OznameniStav(platforma) }
    val zadost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        oznameni.poZadosti()
    }
    platforma.zadost = { zadost.launch(Manifest.permission.POST_NOTIFICATIONS) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { oznameni.obnov() }
    return oznameni
}

private class OznameniAndroid(private val kontext: Context) : OznameniPlatformy {
    var zadost: () -> Unit = {}

    override fun stav(): StavOznameni {
        val nm = kontext.getSystemService(NotificationManager::class.java) ?: return StavOznameni.VYPNUTA_V_TELEFONU
        val opravneni = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            kontext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return stavOznameni(
            opravneni = opravneni,
            povolena = nm.areNotificationsEnabled(),
            dulezitostKanalu = nm.getNotificationChannel(KANAL_EVIDENCE)?.importance,
        )
    }

    override fun zadej() = zadost()

    // nepodařené otevření (chybí aktivita, jiná chyba systému) = návod v UI; výjimka nenese data
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    override fun otevriNastaveni(): Boolean {
        val activity = kontext.najdiActivity() ?: return false
        return try {
            activity.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName),
            )
            true
        } catch (e: RuntimeException) {
            false
        }
    }
}

/**
 * [opravneni] = `POST_NOTIFICATIONS` (na Androidu 12 vždy `true`), [povolena] = oznámení aplikace v telefonu,
 * [dulezitostKanalu] = kanál evidence; `null` = kanál ještě nevznikl (zakládá ho až první notifikace), tedy nevypnutý.
 */
internal fun stavOznameni(opravneni: Boolean, povolena: Boolean, dulezitostKanalu: Int?): StavOznameni = when {
    !opravneni -> StavOznameni.CHYBI_OPRAVNENI
    !povolena || dulezitostKanalu == NotificationManager.IMPORTANCE_NONE -> StavOznameni.VYPNUTA_V_TELEFONU
    else -> StavOznameni.ZAPNUTA
}
