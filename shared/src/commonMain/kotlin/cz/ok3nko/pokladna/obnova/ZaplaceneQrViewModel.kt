package cz.ok3nko.pokladna.obnova

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Proč se platba nezaevidovala (text z resources). */
enum class HlaskaQrPoObnove {
    /** Prodej je zastaven (volba čísla zařízení, restart řady, nenakonfigurováno). */
    ZASTAVEN,

    /** Čas telefonu není věrohodný: nejdřív ho obsluha potvrdí při prodeji. */
    CAS,

    CHYBA,
}

/** Stav karet zaplacených QR po obnově: [polozky] a probíhající akce pro [prace] číslo. */
data class ZaplaceneQrUi(
    val polozky: List<ZaplacenaQr> = emptyList(),
    val prace: String? = null,
    val hlaska: HlaskaQrPoObnove? = null,
)

/**
 * Trvalé upozornění na QR platby zaplacené před obnovou (docs/43 kap. 2.4, 6.3): seznam je v DB
 * (`obnova.zaplacene_qr`), přežije restart i pád, a zmizí až po „Zaevidovat“ nebo „Platba nepřišla“. Akce běží v
 * aplikačním scope ([aplikace]): otočení ani odchod z obrazovky je nepřeruší; po každé akci se seznam čte znovu z DB.
 */
class ZaplaceneQrViewModel(
    private val zdroj: ZdrojJadra,
    private val aplikace: CoroutineScope,
    private val logger: Logger? = null,
) : ViewModel() {
    private val lok = MutableStateFlow(ZaplaceneQrUi())
    val stav: StateFlow<ZaplaceneQrUi> = lok.asStateFlow()

    init {
        viewModelScope.launch { zdroj.stav.collect { s -> if (s is StavJadra.Otevreno) nacti(s.jadro) } }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    private suspend fun nacti(j: Jadro) {
        val seznam = try {
            j.prodej.zaplaceneQrPoObnove()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // nečitelný seznam se nezobrazí; další otevření DB ho přečte znovu
            logger?.w { "zaplacene qr cteni vyjimka=${e::class.simpleName}" }
            return
        }
        lok.update { it.copy(polozky = seznam) }
    }

    /** „Zaevidovat“: platba přišla; tržba vznikne s časem stisku z původního telefonu. */
    fun zaevidovat(poradCis: String) = spust(poradCis) { j ->
        when (j.prodej.zaevidujQrPoObnove(poradCis)) {
            is ProdejVysledek.Ok, ProdejVysledek.RezervaceNeplatna -> null

            is ProdejVysledek.ZarizeniNeovereno, ProdejVysledek.RestartRady, ProdejVysledek.Nenakonfigurovano ->
                HlaskaQrPoObnove.ZASTAVEN

            is ProdejVysledek.NeverohodnyCas -> HlaskaQrPoObnove.CAS

            else -> HlaskaQrPoObnove.CHYBA
        }
    }

    /** „Platba nepřišla“ (po potvrzení v dialogu): platba se odebere ze seznamu, tržba nevznikne. */
    fun odmitnout(poradCis: String) = spust(poradCis) { j ->
        when (j.prodej.odmitniQrPoObnove(poradCis)) {
            is ProdejVysledek.Ok, ProdejVysledek.RezervaceNeplatna -> null
            else -> HlaskaQrPoObnove.CHYBA
        }
    }

    private fun spust(poradCis: String, akce: suspend (Jadro) -> HlaskaQrPoObnove?) {
        val j = jadro() ?: return
        // druhé ťuknutí za běhu akce nic nespustí
        while (true) {
            val s = lok.value
            if (s.prace != null) return
            if (lok.compareAndSet(s, s.copy(prace = poradCis, hlaska = null))) break
        }
        aplikace.launch {
            val hlaska = try {
                akce(j)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w { "zaplacene qr akce vyjimka=${e::class.simpleName}" }
                HlaskaQrPoObnove.CHYBA
            }
            // pravdu o seznamu říká DB, ne výsledek volání (i po výjimce mohla transakce proběhnout)
            nacti(j)
            lok.update { it.copy(prace = null, hlaska = hlaska) }
        }
    }
}
