package cz.ok3nko.pokladna.obnova

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.Odpoved
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Proč se platba nevyřídila (text z resources). */
enum class HlaskaQrPoObnove {
    /** Prodej je zastaven (volba čísla zařízení, restart řady, nenakonfigurováno). */
    ZASTAVEN,

    /** Čas telefonu není věrohodný: nejdřív ho obsluha potvrdí v kartě času. */
    CAS,

    /** Jiná operace s tržbou běží nebo čeká na ověření (např. nejasný prodej hotově). */
    OBSAZENO,

    /** Platba už byla vyřízena (jiným tapem nebo dřív): nic se nezaevidovalo. */
    VYRIZENO,

    /** Je otevřená QR platba: nejdřív ji dokončit nebo zrušit. */
    OTEVRENA_QR,

    /** Výsledek zaevidování nejde ověřit; platbu znovu neevidovat, nejdřív hledat v Historii. */
    NEOVERENO,

    /** Zaevidování se nepodařilo. */
    CHYBA,

    /** „Neevidovat“ se nepodařilo uložit. */
    CHYBA_ULOZENI,
}

/** Stav karet zaplacených QR po obnově: [polozky] a probíhající akce pro [prace] číslo. */
data class ZaplaceneQrUi(
    val polozky: List<ZaplacenaQr> = emptyList(),
    val prace: String? = null,
    val hlaska: HlaskaQrPoObnove? = null,
)

/**
 * Trvalé upozornění na QR platby zaplacené před obnovou (docs/43 kap. 2.4, 6.3): seznam je v DB
 * (`obnova.zaplacene_qr`), přežije restart i pád, a zmizí až po „Zaevidovat“ nebo „Neevidovat“. **Obě akce jdou přes
 * [ProdejRelace]** (jeden `Mutex`, stav operace): nejasný prodej hotově nebo jiná operace je zablokuje, takže „Ověřit
 * znovu“ nemůže prohlásit QR tržbu za jiný prodej. Po úspěchu otevře Potvrzení `ProdejViewModel` (přechod
 * `Probiha → Hotovo`) a po jeho zavření se znovu přečte „Poslední tržba“. Seznam se po každé akci čte znovu z DB.
 */
class ZaplaceneQrViewModel(
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    private val logger: Logger? = null,
) : ViewModel() {
    private val lok = MutableStateFlow(ZaplaceneQrUi())
    val stav: StateFlow<ZaplaceneQrUi> = lok.asStateFlow()

    init {
        viewModelScope.launch { zdroj.stav.collect { s -> if (s is StavJadra.Otevreno) nacti(s.jadro) } }
        viewModelScope.launch { relace.stav.collect { s -> prijmi(s) } }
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

    /** Výsledek „Zaevidovat“ z relace: seznam se čte znovu z DB, hláška podle výsledku. */
    private suspend fun prijmi(s: StavProdeje) {
        val cislo = lok.value.prace
        val hlaska = when {
            s is StavProdeje.Hotovo && s.typ == TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA -> null

            s is StavProdeje.Selhal && s.typ == TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA -> hlaskaSelhani(s.vysledek)

            // výjimka nebo ztracený výsledek: tržba mohla vzniknout; Prodej nabídne „Ověřit znovu“
            s is StavProdeje.Nejasny && s.typ == TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA -> HlaskaQrPoObnove.NEOVERENO

            else -> return
        }
        jadro()?.let { nacti(it) }
        // položka je v seznamu dál = transakce neproběhla; zmizela = tržba mohla vzniknout, nezaevidovat podruhé
        val zustala = lok.value.polozky.any { it.poradCis == cislo }
        val vysledek = if (hlaska == HlaskaQrPoObnove.NEOVERENO && zustala) HlaskaQrPoObnove.CHYBA else hlaska
        lok.update { it.copy(prace = null, hlaska = vysledek) }
    }

    private fun hlaskaSelhani(v: ProdejVysledek<Any?>): HlaskaQrPoObnove = when (v) {
        ProdejVysledek.RezervaceNeplatna -> HlaskaQrPoObnove.VYRIZENO

        is ProdejVysledek.RezervaceExistuje -> HlaskaQrPoObnove.OTEVRENA_QR

        is ProdejVysledek.ZarizeniNeovereno, ProdejVysledek.RestartRady, ProdejVysledek.Nenakonfigurovano ->
            HlaskaQrPoObnove.ZASTAVEN

        is ProdejVysledek.NeverohodnyCas -> HlaskaQrPoObnove.CAS

        else -> HlaskaQrPoObnove.CHYBA
    }

    /** „Zaevidovat“: platba přišla; tržba vznikne s časem stisku z původního telefonu. */
    fun zaevidovat(q: ZaplacenaQr) {
        if (!rezervuj(q.poradCis)) return
        if (!relace.zaevidujQrPoObnove(q.poradCis, Halere(q.castka), q.cas)) {
            lok.update { it.copy(prace = null, hlaska = HlaskaQrPoObnove.OBSAZENO) }
        }
    }

    /** „Neevidovat“ (po potvrzení v dialogu): platba se odebere ze seznamu, tržba nevznikne. */
    fun odmitnout(poradCis: String) {
        if (!rezervuj(poradCis)) return
        viewModelScope.launch {
            val hlaska = try {
                when (val o = relace.odmitniQrPoObnove(poradCis)) {
                    is Odpoved.Obsazeno -> HlaskaQrPoObnove.OBSAZENO

                    is Odpoved.Hotova -> when (o.hodnota) {
                        is ProdejVysledek.Ok -> null
                        ProdejVysledek.RezervaceNeplatna -> HlaskaQrPoObnove.VYRIZENO
                        else -> HlaskaQrPoObnove.CHYBA_ULOZENI
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w { "zaplacene qr odmitnuti vyjimka=${e::class.simpleName}" }
                HlaskaQrPoObnove.CHYBA_ULOZENI
            }
            jadro()?.let { nacti(it) }
            lok.update { it.copy(prace = null, hlaska = hlaska) }
        }
    }

    /** Druhé ťuknutí za běhu akce nic nespustí. */
    private fun rezervuj(poradCis: String): Boolean {
        while (true) {
            val s = lok.value
            if (s.prace != null) return false
            if (lok.compareAndSet(s, s.copy(prace = poradCis, hlaska = null))) return true
        }
    }
}
