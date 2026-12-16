package cz.ok3nko.pokladna.staveet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.cas.OvladaniNastaveniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasuUi
import cz.ok3nko.pokladna.cas.SpousteciNastaveni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.NapovedaCasu
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.chipFronty
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Akce u blokace (docs/33 kap. 2.5); `ZKUSIT_ZNOVU` = `uvolnitBlokaci` (globální zásah). */
enum class AkceBlokace { IMPORTOVAT_CERTIFIKAT, ZKUSIT_ZNOVU, AKTUALIZOVAT_APLIKACI, SDILET_LOG }

/** Akce v pořadí z návrhu (docs/33 kap. 2.4, 2.5); `PROSTREDI_NEPOVOLENO` nelze uvolnit. */
fun akceBlokace(b: Blokace): List<AkceBlokace> = when (b) {
    Blokace.PROSTREDI_NEPOVOLENO -> listOf(AkceBlokace.SDILET_LOG)

    Blokace.CERT_NEPOUZITELNY -> listOf(AkceBlokace.IMPORTOVAT_CERTIFIKAT)

    Blokace.PODPIS -> listOf(AkceBlokace.ZKUSIT_ZNOVU, AkceBlokace.IMPORTOVAT_CERTIFIKAT)

    Blokace.CERTIFIKAT_ODMITNUT -> listOf(
        AkceBlokace.ZKUSIT_ZNOVU,
        AkceBlokace.IMPORTOVAT_CERTIFIKAT,
        AkceBlokace.AKTUALIZOVAT_APLIKACI,
    )

    Blokace.ODPOVED_PROSTREDI -> listOf(AkceBlokace.AKTUALIZOVAT_APLIKACI, AkceBlokace.ZKUSIT_ZNOVU)

    Blokace.SYSTEMOVA -> listOf(
        AkceBlokace.AKTUALIZOVAT_APLIKACI,
        AkceBlokace.ZKUSIT_ZNOVU,
        AkceBlokace.SDILET_LOG,
    )

    Blokace.EIC -> listOf(AkceBlokace.ZKUSIT_ZNOVU)
}

data class RadekBlokace(val blokace: Blokace, val akce: List<AkceBlokace>, val podpisAutomatPo: Long?)

data class StavEetUiState(
    /** `null` = jádro neběží. */
    val fronta: StavFronty? = null,
    val chip: ChipFronty = ChipFronty.Neznamy,
    val cas: StavCasu? = null,
    val napovedaCasu: NapovedaCasu = NapovedaCasu.Zadna,
    val blokace: List<RadekBlokace> = emptyList(),
    val odeslatNyni: Boolean = false,
    val akce: StavAkci = StavAkci(),
    /** Playground: „Vše přijato (test)“ místo „Vše evidováno“. */
    val test: Boolean = false,
    val nastaveniCasu: NastaveniCasuUi = NastaveniCasuUi.Zadne,
    /** Karta času s „Hodiny jsou správné“, existuje-li token z `overCas` (docs/36 kap. 2.1). */
    val potvrzeniCasu: PotvrzeniCasuUi = PotvrzeniCasuUi(),
)

/** ViewModel Stavu EET: chip, počty, hodiny, blokace s akcemi, Odeslat nyní. Doménu nerozhoduje. */
@OptIn(ExperimentalCoroutinesApi::class)
class StavEetViewModel(
    private val zdroj: ZdrojJadra,
    sestaveni: SestaveniInfo,
    private val rucne: RucniOdeslani,
    spoustec: SpousteciNastaveni? = null,
    relace: ProdejRelace,
    hodiny: () -> Long = ::epochSecondsNow,
) : ViewModel() {
    private val test = sestaveni.jeLadici
    private val nastaveniCasu = OvladaniNastaveniCasu(spoustec)
    private val cas = PotvrzeniCasu(relace, hodiny)

    init {
        // změna hodin na otevřené obrazovce obnoví kartu času
        cas.sledujZmenyHodin(viewModelScope, zdroj)
    }

    private class Data(val fronta: StavFronty, val cas: StavCasu, val zdravi: ZdraviDb)

    private val data: Flow<Data?> = zdroj.stav.flatMapLatest { s ->
        when (s) {
            is StavJadra.Otevreno ->
                combine(s.jadro.fronta.stav, s.jadro.cas, s.jadro.zdravi) { f, c, z -> Data(f, c, z) }

            else -> flowOf(null)
        }
    }

    val uiState: StateFlow<StavEetUiState> = combine(data, rucne.stav, nastaveniCasu.ui, cas.ui) { d, a, nc, pc ->
        if (d == null) {
            StavEetUiState(akce = a, test = test, nastaveniCasu = nc, potvrzeniCasu = pc)
        } else {
            StavEetUiState(
                nastaveniCasu = nc,
                potvrzeniCasu = pc,
                fronta = d.fronta,
                chip = chipFronty(d.fronta, d.zdravi),
                cas = d.cas,
                napovedaCasu = NapovedaCasu.z(d.cas.odchylkaS, d.cas.nejistotaS),
                blokace = d.fronta.blokace.sortedBy { it.priorita }
                    .map { RadekBlokace(it, akceBlokace(it), d.fronta.podpisAutomatPo) },
                odeslatNyni = lzeOdeslatNyni(d.fronta, a),
                akce = a,
                test = test,
            )
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StavEetUiState(test = test))

    fun odeslatNyni() = rucne.odesliNyni()

    /** „Nastavit čas“: otevře systémové nastavení, jinak se ukáže návod. */
    fun nastavitCas(kontext: Any?) = nastaveniCasu.otevri(kontext)

    fun zkusitZnovu(b: Blokace) = rucne.uvolni(b)

    fun priNavratuDoPopredi() {
        (zdroj.stav.value as? StavJadra.Otevreno)?.jadro?.prepocitejCas()
        // karta času s tokenem (po návratu z „Nastavit čas“ se ověří znovu)
        viewModelScope.launch { cas.over() }
    }

    /** „Hodiny jsou správné“: otevře potvrzovací dialog bez PINu (jen s tokenem). */
    fun hodinySpravne() {
        viewModelScope.launch { cas.otevriDialog() }
    }

    fun zmenVstupCasu(vstup: String) = cas.zmenVstup(vstup)

    fun zavriDialogCasu() = cas.zavriDialog()

    /** Potvrzení času zmrazeným příkazem: jedno ťuknutí = jedno volání `potvrdCasTelefonu`, pak znovu `overCas`. */
    fun potvrdCas() {
        viewModelScope.launch { cas.potvrd() }
    }
}
