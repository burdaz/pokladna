package cz.ok3nko.pokladna.export

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.backup_offer_done
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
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
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/**
 * [zaloha] `Skryto` = nabídku nezobrazovat (iOS, `JEN_OVERENI`); [zavrena] = „Teď ne“ zde; [zalohovano] = záloha
 * se právě povedla (uložená a zkontrolovaná, nebo potvrzené doručení): místo nabídky jen „Zálohováno.“.
 */
data class NabidkaZalohyUiState(
    val zaloha: PrehledZalohyUi = PrehledZalohyUi.Skryto,
    val zavrena: Boolean = false,
    val zalohovano: Boolean = false,
)

/**
 * ViewModel nabídky „Zálohovat teď?“ na Detailu právě uložené uzávěrky (docs/41 kap. 6.1). Má vlastní instanci
 * [TokUlozeni] se stejným příkazem, upozorněním a výsledky jako karta na obrazovce Export dat. Nic neblokuje:
 * uzávěrka je už uložená a chyba zálohy ji nijak nemění. U dřívějších uzávěrek ([nova] = `false`) se nic nenačítá.
 */
@Suppress("LongParameterList")
class NabidkaZalohyViewModel(
    private val nova: Boolean,
    private val zdroj: ZdrojJadra,
    operace: OperaceExportu,
    soubory: SouboryExportu,
    aplikace: CoroutineScope,
    private val handle: SavedStateHandle,
    private val logger: Logger? = null,
    sdilet: suspend (String) -> Unit = ::sdilejExport,
    hlavni: CoroutineDispatcher = Dispatchers.Main.immediate,
    io: CoroutineDispatcher = Dispatchers.Default,
    bezici: BeziciExporty = BeziciExporty(),
) : ViewModel() {
    private val stav = MutableStateFlow(
        NabidkaZalohyUiState(
            zavrena = handle.get<Boolean>(KLIC_ZAVRENA) == true,
            zalohovano = handle.get<Boolean>(KLIC_ZALOHOVANO) == true,
        ),
    )
    val uiState: StateFlow<NabidkaZalohyUiState> = stav.asStateFlow()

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
                var predchozi: StavToku = tok.stav.value
                tok.stav.drop(1).distinctUntilChanged().collect { s ->
                    val ulozeno = s is StavToku.Hotovo &&
                        (s.vysledek == VysledekToku.Ulozeno || s.vysledek == VysledekToku.UlozenoSVarovanim)
                    val potvrzeno = s == StavToku.Klid && predchozi == StavToku.Pripravuje
                    if (ulozeno || potvrzeno) oznacZalohovano()
                    if (s is StavToku.Hotovo || s is StavToku.Chyba || s == StavToku.Klid) obnov()
                    predchozi = s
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
        stav.value = stav.value.copy(zaloha = nactiPrehledZalohy(j, logger))
    }

    private fun oznacZalohovano() {
        handle[KLIC_ZALOHOVANO] = true
        stav.value = stav.value.copy(zalohovano = true)
    }

    /** Odložené DB z přehledu: dialog je ukáže i v nabídce (jako karta na obrazovce Export dat). */
    private fun odlozeneDb(): Int = stav.value.zaloha.odlozeneDb

    fun ulozit() = tok.zahaj(PrikazExportu.Zaloha, CilAkce.ULOZIT, odlozeneDb())

    fun poslat() = tok.zahaj(PrikazExportu.Zaloha, CilAkce.SDILET, odlozeneDb())

    /** „Zkusit znovu“ po chybě: stejná akce, odložené DB se předají znovu. */
    fun zkusitZnovu() = tok.zkusitZnovu(odlozeneDb())

    /** „Teď ne“: zavře nabídku jen na této obrazovce (po návratu na ni zůstane zavřená). */
    fun tedNe() {
        handle[KLIC_ZAVRENA] = true
        stav.value = stav.value.copy(zavrena = true)
    }

    private companion object {
        const val KLIC_ZAVRENA = "zaloha.nabidka.zavrena"
        const val KLIC_ZALOHOVANO = "zaloha.nabidka.zalohovano"
    }
}

/**
 * Nabídka „Zálohovat teď?“ pod pruhem „Uzávěrka uložena“ (docs/41 kap. 6.1). Volá se jen u `nova = true`; v
 * `JEN_OVERENI` a na iOS je [NabidkaZalohyUiState.zaloha] `Skryto` a nezobrazí se nabídka. Průběh, výsledek, chyba a
 * karta po sdílení jsou vidět vždy, když tok není v klidu.
 */
@Composable
fun NabidkaZalohyBlok(
    viewModel: NabidkaZalohyViewModel = koinViewModel(key = "nabidka-zalohy") { parametersOf(true) },
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val tok by viewModel.tok.stav.collectAsStateWithLifecycle()
    val neulozeno by viewModel.tok.neulozeno.collectAsStateWithLifecycle()
    VyberUmisteni(viewModel.tok, tok)
    val akce = akceTokuZalohy(viewModel.tok, viewModel::zkusitZnovu)
    val bezi = tok is StavToku.Pripravuje || tok is StavToku.Zapisuje || tok is StavToku.Overuje
    Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera)) {
        Prubeh(tok, neulozeno, akce, viewModel.tok.druhTextu)
        val dialog = tok
        if (dialog is StavToku.PotvrditUdaje) DialogUpozorneni(dialog, akce.onPokracovat, akce.onZrusitDialog)
        val nabidkaMozna = tok == StavToku.Klid && uiState.zaloha != PrehledZalohyUi.Skryto && !uiState.zavrena
        when {
            nabidkaMozna && uiState.zalohovano ->
                Text(stringResource(Res.string.backup_offer_done), style = MaterialTheme.typography.bodyLarge)

            nabidkaMozna -> NabidkaZalohy(
                zaloha = uiState.zaloha,
                bezi = bezi,
                onUlozit = viewModel::ulozit,
                onPoslat = viewModel::poslat,
                onTedNe = viewModel::tedNe,
                modifier = Modifier,
            )
        }
    }
}

/** Akce toku pro nabídku po uzávěrce: jen to, co s tokem souvisí (ostatní jsou prázdné). */
internal fun akceTokuZalohy(tok: TokUlozeni, zkusitZnovu: () -> Unit): ExportAkce = ExportAkce(
    onZpet = {},
    onUlozit = {},
    onSdilet = {},
    onNovy = {},
    onNeuplny = {},
    onPokracovat = tok::pokracuj,
    onZrusitDialog = tok::zrusit,
    onZavritVysledek = tok::zavri,
    onZkusitZnovu = {},
    onZkusitZnovuTok = zkusitZnovu,
    onSdileniAno = { tok.potvrdSdileni(ano = true) },
    onSdileniNe = { tok.potvrdSdileni(ano = false) },
    onZavritNeulozeno = tok::zavriNeulozeno,
    onStavEet = {},
    onProdej = {},
    onVybratZnovu = tok::znovuVybrat,
)
