package cz.ok3nko.pokladna.obnova

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.jadro.Odpoved
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.VysledekZaevidovani
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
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

    /** Zaevidování selhalo, v telefonu došlo místo; platba v seznamu zůstává. */
    PLNE_ULOZISTE,

    /** „Neevidovat“ se nepodařilo uložit. */
    CHYBA_ULOZENI,

    /** „Neevidovat“ se neuložilo, v telefonu došlo místo; platba v seznamu zůstává. */
    CHYBA_ULOZENI_PLNE_ULOZISTE,
}

/** Stav karet zaplacených QR po obnově: [polozky] a probíhající akce pro [prace] číslo. */
data class ZaplaceneQrUi(
    val polozky: List<ZaplacenaQr> = emptyList(),
    val prace: String? = null,
    val hlaska: HlaskaQrPoObnove? = null,
    /** Číslo platby, se kterou obsluha naposledy zahájila akci (jen pro [HlaskaQrPoObnove.NEOVERENO]). */
    val pokus: String? = null,
)

/**
 * Trvalé upozornění na QR platby zaplacené před obnovou (docs/43 kap. 2.4, 6.3): seznam je v DB
 * (`obnova.zaplacene_qr`), přežije restart i pád, a zmizí až po „Zaevidovat“ nebo „Neevidovat“. **Obě akce jdou přes
 * [ProdejRelace]** (jeden `Mutex`, stav operace): nejasný prodej hotově nebo jiná operace je zablokuje, takže „Ověřit
 * znovu“ nemůže prohlásit QR tržbu za jiný prodej. Po úspěchu otevře Potvrzení `ProdejViewModel` (přechod
 * `Probiha → Hotovo`) a po jeho zavření se znovu přečte „Poslední tržba“. Seznam se po každé akci čte znovu z DB.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ZaplaceneQrViewModel(
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    private val logger: Logger? = null,
) : ViewModel() {
    private val lok = MutableStateFlow(ZaplaceneQrUi())

    /**
     * „Výsledek nejde ověřit“ platí jen když položka ze seznamu zmizela (transakce mohla proběhnout, platbu znovu
     * neevidovat). Zůstala-li v seznamu, nic se nezapsalo: obecná chyba. Odvozuje se ze stavu, takže nezáleží na
     * pořadí, v jakém dorazí výsledek operace a nový seznam upozornění.
     */
    val stav: StateFlow<ZaplaceneQrUi> = lok
        .map { u ->
            val zustala = u.polozky.any { it.poradCis == u.pokus }
            if (u.hlaska == HlaskaQrPoObnove.NEOVERENO && zustala) u.copy(hlaska = HlaskaQrPoObnove.CHYBA) else u
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ZaplaceneQrUi())

    init {
        // jediný zdroj pravdy je trvalé upozornění `core` (`ZaplacenaQrPoObnove`), přepočítané po každé akci
        viewModelScope.launch {
            zdroj.stav.flatMapLatest { s -> seznam(s) }.collect { p -> lok.update { it.copy(polozky = p) } }
        }
        // vyřešená hláška nesmí svítit dál: „Ověřit znovu“ tržbu našlo, nebo obsluha potvrdila čas
        viewModelScope.launch {
            relace.stav.collect { s ->
                if (s is StavProdeje.Hotovo && s.typ == TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA) {
                    zrusHlasku(HlaskaQrPoObnove.NEOVERENO)
                }
            }
        }
        viewModelScope.launch { relace.potvrzeniCasu.collect { zrusHlasku(HlaskaQrPoObnove.CAS) } }
    }

    private fun zrusHlasku(h: HlaskaQrPoObnove) = lok.update { if (it.hlaska == h) it.copy(hlaska = null) else it }

    private fun seznam(s: StavJadra): Flow<List<ZaplacenaQr>> =
        (s as? StavJadra.Otevreno)?.jadro?.upozorneni?.map { l ->
            l.filterIsInstance<UpozorneniPriOtevreni.ZaplacenaQrPoObnove>()
                .map { ZaplacenaQr(it.poradCis, it.castka, it.cas) }
        } ?: flowOf(emptyList())

    private fun hlaskaSelhani(v: ProdejVysledek<Any?>): HlaskaQrPoObnove = when (v) {
        ProdejVysledek.RezervaceNeplatna -> HlaskaQrPoObnove.VYRIZENO

        is ProdejVysledek.RezervaceExistuje -> HlaskaQrPoObnove.OTEVRENA_QR

        is ProdejVysledek.ZarizeniNeovereno, ProdejVysledek.RestartRady, ProdejVysledek.Nenakonfigurovano ->
            HlaskaQrPoObnove.ZASTAVEN

        is ProdejVysledek.NeverohodnyCas -> HlaskaQrPoObnove.CAS

        is ProdejVysledek.Chyba -> if (v.plneUloziste) HlaskaQrPoObnove.PLNE_ULOZISTE else HlaskaQrPoObnove.CHYBA

        else -> HlaskaQrPoObnove.CHYBA
    }

    private fun hlaskaOdmitnuti(v: ProdejVysledek<Unit>): HlaskaQrPoObnove? = when {
        v is ProdejVysledek.Ok -> null
        v == ProdejVysledek.RezervaceNeplatna -> HlaskaQrPoObnove.VYRIZENO
        v is ProdejVysledek.Chyba && v.plneUloziste -> HlaskaQrPoObnove.CHYBA_ULOZENI_PLNE_ULOZISTE
        else -> HlaskaQrPoObnove.CHYBA_ULOZENI
    }

    /** „Zaevidovat“: platba přišla; tržba vznikne s časem stisku z původního telefonu. */
    fun zaevidovat(q: ZaplacenaQr) {
        if (!rezervuj(q.poradCis)) return
        viewModelScope.launch {
            // výsledek se bere z odpovědi relace, ne ze stavu: `NeverohodnyCas` převezme karta času a stav hned uvolní
            val hlaska = try {
                when (val o = relace.zaevidujQrPoObnove(q.poradCis, Halere(q.castka), q.cas)) {
                    is Odpoved.Obsazeno -> HlaskaQrPoObnove.OBSAZENO

                    is Odpoved.Hotova -> when (val v = o.hodnota) {
                        is VysledekZaevidovani.Hotovo -> null

                        is VysledekZaevidovani.Selhalo -> hlaskaSelhani(v.vysledek)

                        // výjimka nebo ztracený výsledek: tržba mohla vzniknout; Prodej nabídne „Ověřit znovu“
                        VysledekZaevidovani.Nejasne -> HlaskaQrPoObnove.NEOVERENO
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w { "zaplacene qr zaevidovani vyjimka=${e::class.simpleName}" }
                HlaskaQrPoObnove.NEOVERENO
            }
            lok.update { it.copy(prace = null, hlaska = hlaska) }
        }
    }

    /** „Neevidovat“ (po potvrzení v dialogu): platba se odebere ze seznamu, tržba nevznikne. */
    fun odmitnout(poradCis: String) {
        if (!rezervuj(poradCis)) return
        viewModelScope.launch {
            val hlaska = try {
                when (val o = relace.odmitniQrPoObnove(poradCis)) {
                    is Odpoved.Obsazeno -> HlaskaQrPoObnove.OBSAZENO
                    is Odpoved.Hotova -> hlaskaOdmitnuti(o.hodnota)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w { "zaplacene qr odmitnuti vyjimka=${e::class.simpleName}" }
                HlaskaQrPoObnove.CHYBA_ULOZENI
            }
            lok.update { it.copy(prace = null, hlaska = hlaska) }
        }
    }

    /** Druhé ťuknutí za běhu akce nic nespustí. */
    private fun rezervuj(poradCis: String): Boolean {
        while (true) {
            val s = lok.value
            if (s.prace != null) return false
            if (lok.compareAndSet(s, s.copy(prace = poradCis, pokus = poradCis, hlaska = null))) return true
        }
    }
}
