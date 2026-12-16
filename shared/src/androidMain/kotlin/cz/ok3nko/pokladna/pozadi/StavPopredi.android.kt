package cz.ok3nko.pokladna.pozadi

import android.app.KeyguardManager
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Stav popředí z `ProcessLifecycleOwner` (ON_START/ON_STOP s vestavěným debounce 700 ms) a `KeyguardManager`
 * (docs/32 kap. 7.3): `odemceno` se vyhodnotí při ON_START. Observer se přidává na hlavním vlákně
 * (`startPokladnaDi` běží v `Application.onCreate`).
 */
internal class StavPoprediAndroid(context: Context) : StavPopredi {
    private val klavesnice = context.applicationContext.getSystemService(KeyguardManager::class.java)
    private val aktualni = MutableStateFlow(Popredi(viditelne = false, odemceno = false))

    override val stav: StateFlow<Popredi> = aktualni.asStateFlow()

    init {
        ProcessLifecycleOwner.get().lifecycle.addObserver(
            object : DefaultLifecycleObserver {
                override fun onStart(owner: LifecycleOwner) {
                    val zamceno = klavesnice?.isDeviceLocked ?: true
                    aktualni.value = Popredi(viditelne = true, odemceno = !zamceno)
                }

                override fun onStop(owner: LifecycleOwner) {
                    aktualni.value = Popredi(viditelne = false, odemceno = false)
                }
            },
        )
    }
}
