package cz.ok3nko.pokladna.historie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.odesilaniStoji
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.storno.Stornovatelnost
import cz.ok3nko.pokladna.storno.stornovatelnost
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ZpravaDetailu { ZARAZENO, NENI_ODMITNUTA, ZAVRENO, SELHALO }

/** Tlačítko Storno: jen prodej a jen se zbytkem k vrácení (docs/36 kap. 4.2 bod 1); jinak „Plně vráceno“ / nic. */
val DetailTrzby.lzeStornovat: Boolean
    get() = stornovatelnost(this) == Stornovatelnost.MOZNE

/** Jednorázové události Detailu (navigace). */
sealed interface UdalostDetailu {
    /** Otevřít obrazovku Storna původní tržby. */
    data object Storno : UdalostDetailu
}

data class DetailUiState(
    val nacitani: Boolean = true,
    val detail: DetailTrzby? = null,
    val chyba: ChybaHistorie? = null,
    /** Živý stav EET (`stavTrzby`), do prvního údaje snímek z detailu; `null` = načítám. */
    val eet: StavEetTrzby? = null,
    /** Hlavní blokace fronty (vysvětlení u čekající tržby). */
    val blokace: Blokace? = null,
    /** Blokace nebo vypnutá fronta: text 48 h nesmí tvrdit „odesílá se dál“. */
    val odesilaniStoji: Boolean = false,
    /** Fronta je přepočtená a odesílá: jen tehdy smí text tvrdit „zkouší odeslat dál sama“. */
    val odesilaniBezi: Boolean = false,
    /** `X-Global-Transaction-Id` ze `StavEetTrzby.Odmitnuta` (B-3, pro dotaz u FS); `null` mimo odmítnutou tržbu. */
    val transactionId: String? = null,
    val dialogZnovu: Boolean = false,
    val dialogStorno: Boolean = false,
    val bezi: Boolean = false,
    val zprava: ZpravaDetailu? = null,
    val test: Boolean = false,
) {
    val odmitnuta: Boolean get() = eet is StavEetTrzby.Odmitnuta
}

/** ViewModel Detailu tržby: snímek z `historie.detail`, stav EET živě, „Zařadit znovu“ s potvrzením. */
@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModel(private val trzbaId: Long, private val zdroj: ZdrojJadra, sestaveni: SestaveniInfo) :
    ViewModel() {
    private val test = sestaveni.jeTest
    private val id = TrzbaId(trzbaId)

    private class Snimek(
        val nacitani: Boolean = true,
        val detail: DetailTrzby? = null,
        val chyba: ChybaHistorie? = null,
    )

    private val snimek = MutableStateFlow(Snimek())
    private val dialogZnovu = MutableStateFlow(false)
    private val dialogStorno = MutableStateFlow(false)
    private val bezi = MutableStateFlow(false)
    private val zprava = MutableStateFlow<ZpravaDetailu?>(null)
    private val kanal = Channel<UdalostDetailu>(Channel.BUFFERED)

    val udalosti: Flow<UdalostDetailu> = kanal.receiveAsFlow()

    private val jadroFlow: Flow<Jadro?> = zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged()

    private class Zivy(
        val eet: StavEetTrzby?,
        val blokace: Blokace?,
        val stoji: Boolean = false,
        val bezi: Boolean = false,
    )

    private val zivy: Flow<Zivy> = jadroFlow.flatMapLatest { j ->
        if (j == null) {
            flowOf(Zivy(null, null))
        } else {
            // Flow skončí při zavření DB: není to „Neexistuje“ (null = načítám)
            val t = j.fronta.stavTrzby(id).map<StavEetTrzby, StavEetTrzby?> { it }
                .onCompletion { cause -> if (cause == null) emit(null) }
            combine(t, j.fronta.stav) { s, f ->
                val stoji = f.odesilaniStoji()
                Zivy(s, f.hlavniBlokace, stoji, f.prepocteno && !stoji)
            }
        }
    }

    private val akce = combine(dialogZnovu, dialogStorno, bezi, zprava) { a, b, c, d -> Akce(a, b, c, d) }

    private class Akce(val znovu: Boolean, val storno: Boolean, val bezi: Boolean, val zprava: ZpravaDetailu?)

    val uiState: StateFlow<DetailUiState> = combine(snimek, zivy, akce) { s, z, a ->
        val eet = z.eet ?: s.detail?.stavEet
        DetailUiState(
            nacitani = s.nacitani,
            detail = s.detail,
            chyba = s.chyba,
            eet = eet,
            blokace = z.blokace,
            odesilaniStoji = z.stoji,
            odesilaniBezi = z.bezi,
            transactionId = (eet as? StavEetTrzby.Odmitnuta)?.transactionId,
            dialogZnovu = a.znovu,
            dialogStorno = a.storno,
            bezi = a.bezi,
            zprava = a.zprava,
            test = test,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DetailUiState(test = test))

    init {
        viewModelScope.launch {
            jadroFlow.collectLatest { j ->
                if (j == null) {
                    snimek.update { Snimek(nacitani = false, detail = it.detail, chyba = ChybaHistorie.CEKA_NA_DB) }
                } else {
                    // první hodnota `zmeny` je první načtení (s blikáním), další jsou tiché obnovy
                    var prvni = true
                    j.historie.zmeny.collect {
                        nacti(j, ticho = !prvni)
                        prvni = false
                    }
                }
            }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    private suspend fun nacti(j: Jadro, ticho: Boolean) {
        if (!ticho) snimek.value = Snimek()
        snimek.value = when (val v = j.historie.detail(id)) {
            is HistorieVysledek.Ok -> Snimek(nacitani = false, detail = v.hodnota)

            // tichá obnova nesmí po chybě zahodit už ukázaný detail
            // smazaná tržba (roční mazání) naopak nesmí zůstat na obrazovce
            else -> {
                val chyba = naChybu(v)
                val detail = snimek.value.detail.takeIf { ticho && chyba != ChybaHistorie.NENALEZENO }
                Snimek(nacitani = false, detail = detail, chyba = chyba)
            }
        }
    }

    fun zkusitZnovu() {
        val j = jadro() ?: return
        viewModelScope.launch { nacti(j, ticho = false) }
    }

    fun otevriZnovu() {
        if (uiState.value.odmitnuta && !bezi.value) dialogZnovu.value = true
    }

    fun zavriZnovu() {
        dialogZnovu.value = false
    }

    /** Potvrzení „Zařadit znovu“; dvojí ťuk = jedno volání. */
    fun potvrditZnovu() {
        dialogZnovu.value = false
        val j = jadro() ?: return
        if (!bezi.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                zprava.value = when (j.historie.znovuZaradit(id)) {
                    ZasahVysledek.Ok -> ZpravaDetailu.ZARAZENO
                    ZasahVysledek.NeniCo -> ZpravaDetailu.NENI_ODMITNUTA
                    ZasahVysledek.Zavreno -> ZpravaDetailu.ZAVRENO
                    ZasahVysledek.NelzeUvolnit, is ZasahVysledek.Chyba -> ZpravaDetailu.SELHALO
                }
            } finally {
                bezi.value = false
            }
        }
    }

    /**
     * „Storno“ (U4): u odmítnuté tržby nejdřív varovný dialog (primárně Zařadit znovu), jinak rovnou obrazovka Storna.
     * Nabídka je jen u prodeje se zbytkem k vrácení (tlačítko skrývá UI; `core` to hlídá znovu).
     */
    fun otevriStorno() {
        val st = uiState.value
        if (st.detail?.lzeStornovat != true) return
        if (st.odmitnuta) dialogStorno.value = true else kanal.trySend(UdalostDetailu.Storno)
    }

    /** Z varovného dialogu: „Přesto stornovat“ vede na obrazovku Storna (stejná jako u přijaté tržby). */
    fun pokracovatStorno() {
        dialogStorno.value = false
        kanal.trySend(UdalostDetailu.Storno)
    }

    /** Z varovného dialogu: „Zařadit znovu“ je primární cesta u odmítnuté tržby (otevře její potvrzení). */
    fun zaraditMisto() {
        dialogStorno.value = false
        otevriZnovu()
    }

    fun zavriStorno() {
        dialogStorno.value = false
    }

    fun zavriZpravu() {
        zprava.value = null
    }
}
