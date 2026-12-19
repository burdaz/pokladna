package cz.ok3nko.pokladna.export

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.zaloha.PrehledZalohy
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** [prehled] `null` = nabídku nezobrazovat (iOS, `JEN_OVERENI`, chyba čtení); [zavrena] = „Teď ne“ na této obrazovce. */
data class NabidkaZalohyUiState(val prehled: PrehledZalohy? = null, val zavrena: Boolean = false)

/**
 * ViewModel nabídky „Zálohovat teď?“ na Detailu právě uložené uzávěrky (docs/41 kap. 6.1). Má vlastní instanci
 * [TokUlozeni] se stejným příkazem, upozorněním a výsledky jako karta na obrazovce Export dat. Nic neblokuje: uzávěrka je
 * už uložená a chyba zálohy ji nijak nemění. U dřívějších uzávěrek ([nova] = `false`) se nic nenačítá.
 */
@Suppress("LongParameterList")
class NabidkaZalohyViewModel(
    private val nova: Boolean,
    private val zdroj: ZdrojJadra,
    operace: OperaceExportu,
    soubory: SouboryExportu,
    aplikace: CoroutineScope,
    handle: SavedStateHandle,
    private val logger: Logger? = null,
    sdilet: suspend (String) -> Unit = ::sdilejExport,
    hlavni: CoroutineDispatcher = Dispatchers.Main.immediate,
    io: CoroutineDispatcher = Dispatchers.Default,
    bezici: BeziciExporty = BeziciExporty(),
) : ViewModel() {
    private val stav = MutableStateFlow(NabidkaZalohyUiState(zavrena = handle.get<Boolean>(KLIC_ZAVRENA) == true))
    val uiState: StateFlow<NabidkaZalohyUiState> = stav.asStateFlow()

    private val ulozeniZavrene = handle

    /** Vlastní instance toku (stejný příkaz, upozornění a výsledky jako karta na obrazovce Export dat). */
    val tok: TokUlozeni = TokUlozeni(
        operace,
        soubory,
        viewModelScope,
        aplikace,
        handle,
        sdilet,
        logger,
        hlavni = hlavni,
        io = io,
        bezici = bezici,
    )

    init {
        if (nova) {
            viewModelScope.launch {
                zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged().collectLatest { j ->
                    if (j != null) nactiPrehled(j)
                }
            }
            // po dokončení nebo chybě toku se přehled načte znovu („poslední záloha“ se změnila)
            viewModelScope.launch {
                tok.stav.drop(1).distinctUntilChanged().collect { s ->
                    if (s is StavToku.Hotovo || s is StavToku.Chyba || s == StavToku.Klid) obnov()
                }
            }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    private fun obnov() {
        val j = jadro() ?: return
        viewModelScope.launch { nactiPrehled(j) }
    }

    private suspend fun nactiPrehled(j: Jadro) {
        stav.value = stav.value.copy(prehled = nactiPrehledZalohy(j, logger))
    }

    fun ulozit() = tok.zahaj(PrikazExportu.Zaloha, CilAkce.ULOZIT)

    fun poslat() = tok.zahaj(PrikazExportu.Zaloha, CilAkce.SDILET)

    /** „Teď ne“: zavře nabídku jen na této obrazovce (po návratu na ni zůstane zavřená). */
    fun tedNe() {
        ulozeniZavrene[KLIC_ZAVRENA] = true
        stav.value = stav.value.copy(zavrena = true)
    }

    private companion object {
        const val KLIC_ZAVRENA = "zaloha.nabidka.zavrena"
    }
}

/**
 * Nabídka „Zálohovat teď?“ pod pruhem „Uzávěrka uložena“ (docs/41 kap. 6.1). Volá se jen u `nova = true`; v
 * `JEN_OVERENI` a na iOS je [NabidkaZalohyUiState.prehled] `null` a nezobrazí se nic.
 */
@Composable
fun NabidkaZalohyBlok(
    viewModel: NabidkaZalohyViewModel = koinViewModel(key = "nabidka-zalohy") { parametersOf(true) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tok by viewModel.tok.stav.collectAsStateWithLifecycle()
    val neulozeno by viewModel.tok.neulozeno.collectAsStateWithLifecycle()
    VyberUmisteni(viewModel.tok, tok)
    val prehled = uiState.prehled
    val akce = akceTokuZalohy(viewModel.tok)
    val bezi = tok is StavToku.Pripravuje || tok is StavToku.Zapisuje || tok is StavToku.Overuje
    if (prehled != null && !uiState.zavrena) {
        val tokUkazuje = tok != StavToku.Klid
        if (!tokUkazuje) {
            NabidkaZalohy(prehled, bezi, viewModel::ulozit, viewModel::poslat, viewModel::tedNe)
        }
        Prubeh(tok, neulozeno, akce)
        val dialog = tok
        if (dialog is StavToku.PotvrditUdaje) DialogUpozorneni(dialog, akce)
    }
}

/** Akce toku pro nabídku po uzávěrce: jen to, co s tokem souvisí (ostatní jsou prázdné). */
internal fun akceTokuZalohy(tok: TokUlozeni): ExportAkce = ExportAkce(
    onZpet = {},
    onUlozit = {},
    onSdilet = {},
    onNovy = {},
    onNeuplny = {},
    onPokracovat = tok::pokracuj,
    onZrusitDialog = tok::zrusit,
    onZavritVysledek = tok::zavri,
    onZkusitZnovu = {},
    onZkusitZnovuTok = { tok.zkusitZnovu() },
    onSdileniAno = { tok.potvrdSdileni(ano = true) },
    onSdileniNe = { tok.potvrdSdileni(ano = false) },
    onZavritNeulozeno = tok::zavriNeulozeno,
    onStavEet = {},
    onProdej = {},
    onVybratZnovu = tok::znovuVybrat,
)
