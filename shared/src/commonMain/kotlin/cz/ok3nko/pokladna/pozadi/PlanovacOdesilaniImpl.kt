package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import kotlinx.coroutines.CancellationException
import kotlin.time.Duration

/**
 * [PlanovacOdesilani] pro `core` (docs/32 kap. 7.1): přesný časovač v popředí + pojistka na pozadí (v popředí
 * o [REZERVA_POPREDI] později, aby se obě cesty nepotkaly). Neblokuje a nehází (chyby jen do logu, `simpleName`).
 */
internal class PlanovacOdesilaniImpl(
    private val popredi: PlanovacPopredi,
    private val pozadi: PlanovacPozadi,
    private val logger: Logger? = null,
) : PlanovacOdesilani {

    override fun naplanuj(prostredi: EetEnvironment, nejdrive: Duration) {
        bezpecne("naplanuj") {
            popredi.naplanuj(prostredi, nejdrive)
            pozadi.naplanuj(prostredi, nejdrive + if (popredi.aktivni) REZERVA_POPREDI else Duration.ZERO)
        }
    }

    override fun naplanujUpozorneni(prostredi: EetEnvironment, cas: Long) {
        bezpecne("naplanujUpozorneni") { pozadi.naplanujUpozorneni(prostredi, cas) }
    }

    override fun zrusUpozorneni(prostredi: EetEnvironment) {
        bezpecne("zrusUpozorneni") { pozadi.zrusUpozorneni(prostredi) }
    }

    override fun vyzvaAktualizace(prostredi: EetEnvironment, plati: Boolean) {
        bezpecne("vyzvaAktualizace") { pozadi.vyzvaAktualizace(prostredi, plati) }
    }

    private inline fun bezpecne(co: String, blok: () -> Unit) {
        try {
            blok()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "planovac.$co: ${e::class.simpleName}" }
        }
    }
}
