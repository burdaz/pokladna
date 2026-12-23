package cz.ok3nko.pokladna.printing

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import cz.ok3nko.pokladna.cas.najdiActivity

@Composable
internal actual fun rememberBluetooth(): BluetoothStav {
    val kontext = LocalContext.current
    val platforma = remember(kontext) { BluetoothAndroid(kontext) }
    val bluetooth = remember(platforma) { BluetoothStav(platforma) }
    val zadost = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        bluetooth.poZadosti()
    }
    val zadostHledani = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        bluetooth.poZadostiHledani()
    }
    platforma.zadost = { zadost.launch(Manifest.permission.BLUETOOTH_CONNECT) }
    platforma.zadostHledani = { zadostHledani.launch(Manifest.permission.BLUETOOTH_SCAN) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { bluetooth.obnov() }
    SledujZmenuBluetooth(kontext, bluetooth)
    return bluetooth
}

/**
 * Dokud je obrazovka zobrazená, poslouchá `ACTION_STATE_CHANGED`: po systémovém dotazu „Zapnout Bluetooth“ adaptér
 * chvíli hlásí `STATE_TURNING_ON` a zapnutí ze stahovací lišty žádný návrat na obrazovku nevyvolá (docs/47
 * kap. 13.4, O5). Registrace jen uvnitř aplikace (`RECEIVER_NOT_EXPORTED`), příjem nepotřebuje
 * `BLUETOOTH_CONNECT`; `onReceive` nečte extras, jen znovu přečte stav.
 */
@Composable
private fun SledujZmenuBluetooth(kontext: Context, bluetooth: BluetoothStav) {
    DisposableEffect(kontext, bluetooth) {
        val prijimac = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) = bluetooth.obnov()
        }
        ContextCompat.registerReceiver(
            kontext,
            prijimac,
            IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose { kontext.unregisterReceiver(prijimac) }
    }
}

private class BluetoothAndroid(private val kontext: Context) : BluetoothPlatformy {
    var zadost: () -> Unit = {}
    var zadostHledani: () -> Unit = {}

    override fun stav(): StavBluetoothUi = when (stavBluetooth(kontext)) {
        ChybaTisku.BT_NEPODPOROVAN -> StavBluetoothUi.NEDOSTUPNY
        ChybaTisku.CHYBI_OPRAVNENI -> StavBluetoothUi.CHYBI_OPRAVNENI
        ChybaTisku.BT_VYPNUTY -> StavBluetoothUi.VYPNUTY
        else -> StavBluetoothUi.ZAPNUTY
    }

    override fun zadejOpravneni() = zadost()

    override fun smiHledat(): Boolean =
        kontext.checkSelfPermission(Manifest.permission.BLUETOOTH_SCAN) == PackageManager.PERMISSION_GRANTED

    override fun zadejHledani() = zadostHledani()

    override fun zapni() = otevri(Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE))

    override fun otevriParovani() = otevri(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))

    override fun otevriNastaveniAplikace() = otevri(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", kontext.packageName, null)),
    )

    // nepodařené otevření (chybí aktivita, odebrané oprávnění) = návod v UI; výjimka nenese data
    @Suppress("TooGenericExceptionCaught", "SwallowedException")
    private fun otevri(zamer: Intent): Boolean {
        val activity = kontext.najdiActivity() ?: return false
        return try {
            activity.startActivity(zamer)
            true
        } catch (e: RuntimeException) {
            false
        }
    }
}

/** Podmínky před tiskem (docs/47 kap. 8.3): adaptér, oprávnění, zapnuto. `null` = lze tisknout. */
internal class StavBluetoothAndroid(private val kontext: Context) : PodminkyTisku {
    override suspend fun over(druh: DruhPripojeni): ChybaTisku? = stavBluetooth(kontext)
}

private fun stavBluetooth(kontext: Context): ChybaTisku? {
    val adapter = kontext.getSystemService(BluetoothManager::class.java)?.adapter
    val povoleno =
        kontext.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
    return when {
        adapter == null -> ChybaTisku.BT_NEPODPOROVAN
        !povoleno -> ChybaTisku.CHYBI_OPRAVNENI
        !adapter.isEnabled -> ChybaTisku.BT_VYPNUTY
        else -> null
    }
}
