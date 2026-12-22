package cz.ok3nko.pokladna.zkouska

import android.content.Intent
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import org.koin.mp.KoinPlatform

/**
 * Strana hlavního procesu pro `MainActivity` (`androidApp`, docs/45 kap. 3.5): značka „zkouška proběhla“ a výsledek
 * neúspěšného spuštění. Mimo ostrý provoz (vývoj, zkušební proces) nic nedělá.
 */
object NavratZeZkousky {
    /** Ověří značku synchronně; volat v `onStart` **před** `super.onStart()`, tedy před prvním snímkem. */
    fun overZnacku() {
        prepinac()?.overZnacku()
    }

    /** Je místo ostré navigace přechodová obrazovka? Tlačítko Zpět ji pak nesmí opustit. */
    fun jePrechod(): Flow<Boolean> = prepinac()?.znacka?.map { it == StavZnacky.JE } ?: flowOf(false)

    /** Výsledek ze `ZkusebniActivity`; jen text na přechodové obrazovce, cizí intent tím nic nezmění. */
    fun prijmiVysledek(intent: Intent?) {
        // MainActivity je exportovaná: cizí Bundle s neznámou třídou nesmí start shodit (Android 12 rozbalí celý)
        val nezacala = try {
            intent?.getBooleanExtra(ZkusebniProces.EXTRA_NEZACALA, false) == true
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: RuntimeException) {
            false
        }
        if (nezacala) prepinac()?.zkouskaNezacala()
    }

    private fun prepinac(): PrepinacZkouskyOstry? =
        KoinPlatform.getKoinOrNull()?.getOrNull<PrepinacZkousky>() as? PrepinacZkouskyOstry
}
