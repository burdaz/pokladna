package cz.ok3nko.pokladna.potvrzeni

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VarovaniFs
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.odesilaniStoji
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.staveet.RucniOdeslani
import cz.ok3nko.pokladna.staveet.StavAkci
import cz.ok3nko.pokladna.staveet.lzeOdeslatNyni
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Řádek „EET“ na Potvrzení (docs/33 kap. 5.2). Text skládá Composable; priorita viz [radekEet]. */
sealed interface RadekEet {
    /** Barevná třída řádku (stav se nikdy neukazuje jen barvou). */
    val uroven: UrovenRadku

    data object Nacitam : RadekEet {
        override val uroven = UrovenRadku.NEUTRALNI
    }

    /** Blokace fronty přebíjí vše u čekající tržby. */
    data class ZablokovanoFrontou(val blokace: Blokace, val podpisAutomatPo: Long?) : RadekEet {
        override val uroven = UrovenRadku.CERVENA
    }

    data object Neodeslano48h : RadekEet {
        override val uroven = UrovenRadku.CERVENA
    }

    /** Přes 48 h a fronta je vypnutá (blokace má vlastní řádek): bez „odesílá se dál“. */
    data object Neodeslano48hStoji : RadekEet {
        override val uroven = UrovenRadku.CERVENA
    }

    data object Neodeslano24h : RadekEet {
        override val uroven = UrovenRadku.ZLUTA
    }

    data object OdesilaSe : RadekEet {
        override val uroven = UrovenRadku.NEUTRALNI
    }

    data object CekaBezPokusu : RadekEet {
        override val uroven = UrovenRadku.NEUTRALNI
    }

    data class Ceka(val dalsiPokusPo: Long?) : RadekEet {
        override val uroven = UrovenRadku.NEUTRALNI
    }

    /** [test]: playground („Přijato (test)“, POK s `-ff` je neplatný); v produkci „potvrzeno FS (POK …)“. */
    data class Potvrzena(val pok: String, val test: Boolean) : RadekEet {
        override val uroven = UrovenRadku.ZELENA
    }

    /** `kod = null` = Fault bez kódu. */
    data class Odmitnuta(val kod: Int?, val lhuta: Lhuta) : RadekEet {
        override val uroven = UrovenRadku.CERVENA

        /** Kódy 2, 3, 6, 7: „Zařadit znovu“ se stejnými daty neprojde (docs/33 kap. 5.2). */
        val znovuNeprojde: Boolean get() = kod in KODY_BEZ_ZNOVU

        private companion object {
            val KODY_BEZ_ZNOVU = setOf(2, 3, 6, 7)
        }
    }

    /** Zkouška (docs/45 kap. 3.3): nic se neodeslalo, bez zelené a bez stavů fronty. */
    data object ZkusebniProdej : RadekEet {
        override val uroven = UrovenRadku.NEUTRALNI
    }

    data object Neexistuje : RadekEet {
        override val uroven = UrovenRadku.CERVENA
    }
}

enum class UrovenRadku { NEUTRALNI, ZELENA, ZLUTA, CERVENA }

/**
 * Priorita (první shoda shora): blokace fronty > `KRITICKE_48H` > `VAROVANI_24H` > `odesilaSe` > `pokusu = 0` >
 * ostatní. Blokace fronty přebíjí jen čekající tržbu; potvrzená a odmítnutá mají vlastní řádek.
 */
fun radekEet(s: StavEetTrzby, fronta: StavFronty, test: Boolean, zkusebni: Boolean): RadekEet = when {
    zkusebni -> RadekEet.ZkusebniProdej
    else -> radekEetOstry(s, fronta, test)
}

private fun radekEetOstry(s: StavEetTrzby, fronta: StavFronty, test: Boolean): RadekEet = when (s) {
    StavEetTrzby.Neexistuje -> RadekEet.Neexistuje

    is StavEetTrzby.Potvrzena -> RadekEet.Potvrzena(s.pok, test)

    is StavEetTrzby.Odmitnuta -> RadekEet.Odmitnuta(s.kod, s.lhuta)

    is StavEetTrzby.Ceka -> when {
        fronta.blokace.isNotEmpty() -> RadekEet.ZablokovanoFrontou(
            requireNotNull(fronta.hlavniBlokace),
            fronta.podpisAutomatPo,
        )

        s.lhuta == Lhuta.KRITICKE_48H ->
            if (fronta.odesilaniStoji()) RadekEet.Neodeslano48hStoji else RadekEet.Neodeslano48h

        s.lhuta == Lhuta.VAROVANI_24H -> RadekEet.Neodeslano24h

        s.odesilaSe -> RadekEet.OdesilaSe

        s.pokusu == 0 -> RadekEet.CekaBezPokusu

        else -> RadekEet.Ceka(s.dalsiPokusPo)
    }
}

/** Řádek EET, dokud se stav nenačetl (nebo je DB zavřená): ve zkoušce rovnou zkušební prodej, ne „Zjišťuji stav“. */
internal fun radekNacitani(zkusebni: Boolean): RadekEet = if (zkusebni) RadekEet.ZkusebniProdej else RadekEet.Nacitam

data class PotvrzeniUiState(
    /** `null` = detail tržby se nepodařilo načíst (po restartu jen číslo z navigace). */
    val trzba: HotovaTrzba? = null,
    val celkem: Halere? = null,
    /** Dohledaná tržba: varování prodeje nejsou k dispozici. */
    val dohledana: Boolean = false,
    val eet: RadekEet = RadekEet.Nacitam,
    val varovaniFs: List<VarovaniFs> = emptyList(),
    val odeslatNyniDostupne: Boolean = false,
    val akce: StavAkci = StavAkci(),
    /** Zbývající sekundy do automatického zavření; `null` = auto-zavření neběží. */
    val zbyvaS: Int? = null,
    val zavrit: Boolean = false,
    /** Playground (texty závislé na prostředí, např. minimální datum). */
    val test: Boolean = false,
    /** Vratka bez dokladu z obrazovky vratky (nadpis a věta o důvodu); `null` = běžné storno nebo prodej. */
    val duvodVratky: DuvodBezVazby? = null,
) {
    /** Tržba je storno (nadpis „Storno“, záporná částka). */
    val storno: Boolean get() = trzba?.typ == TypTrzby.STORNO
}

/**
 * ViewModel Potvrzení: živý `stavTrzby` (UI nikdy nečeká na EET, jen pozoruje), auto-zavření za 10 s (ne při
 * odmítnutí, červeném stavu, varování ani dohledané tržbě).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PotvrzeniViewModel(
    private val trzbaId: Long,
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    sestaveni: SestaveniInfo,
    private val rucne: RucniOdeslani,
) : ViewModel() {

    private val test = sestaveni.jeTest
    private val zkusebni = sestaveni.jeZkusebni
    private val detail = MutableStateFlow<Detail?>(null)
    private val zbyva = MutableStateFlow<Int?>(null)
    private val zavrit = MutableStateFlow(false)

    /** Obsluha otevřela účtenku: automatické zavření se už nespustí (potvrzená tržba ani košík se neztratí). */
    private val odpocetZastaven = MutableStateFlow(false)

    private class Detail(
        val trzba: HotovaTrzba,
        val celkem: Halere?,
        val dohledana: Boolean,
        /** Důvod vratky bez dokladu z tržby (`historie.detail`); `null` = storno s vazbou, prodej, nezjištěno. */
        val duvodVratky: DuvodBezVazby? = null,
    )

    private class EetStav(
        val radek: RadekEet,
        val fronta: StavFronty,
        val ceka: StavEetTrzby.Ceka?,
        val fs: List<VarovaniFs>,
    )

    private val eet: Flow<EetStav> = zdroj.stav.flatMapLatest { s ->
        when (s) {
            is StavJadra.Otevreno -> {
                val f = s.jadro.fronta
                // Flow skončí při zavření DB: není to „Neexistuje“ (null = Načítám), po dalším Otevreno znovu
                val trzba = f.stavTrzby(TrzbaId(trzbaId))
                    .map<StavEetTrzby, StavEetTrzby?> { it }
                    .onCompletion { cause -> if (cause == null) emit(null) }
                combine(trzba, f.stav) { t, sf ->
                    if (t == null) {
                        EetStav(radekNacitani(zkusebni), StavFronty.POCATECNI, null, emptyList())
                    } else {
                        EetStav(
                            radek = radekEet(t, sf, test, zkusebni),
                            fronta = sf,
                            ceka = t as? StavEetTrzby.Ceka,
                            fs = (t as? StavEetTrzby.Potvrzena)?.varovani.orEmpty(),
                        )
                    }
                }
            }

            else -> flowOf(EetStav(radekNacitani(zkusebni), StavFronty.POCATECNI, null, emptyList()))
        }
    }

    val uiState: StateFlow<PotvrzeniUiState> = combine(
        eet,
        detail,
        rucne.stav,
        zbyva,
        zavrit,
    ) { e, d, a, z, zav ->
        PotvrzeniUiState(
            trzba = d?.trzba,
            celkem = d?.celkem,
            dohledana = d?.dohledana == true,
            duvodVratky = d?.duvodVratky,
            eet = e.radek,
            varovaniFs = e.fs,
            // jen u čekání bez blokace a jen do 24 h / po 24 h (ne při 48 h, ne při blokaci)
            odeslatNyniDostupne = e.ceka != null &&
                (e.radek is RadekEet.Ceka || e.radek == RadekEet.Neodeslano24h) &&
                lzeOdeslatNyni(e.fronta, a, e.ceka),
            akce = a,
            test = test,
            zbyvaS = z,
            zavrit = zav,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, PotvrzeniUiState())

    init {
        viewModelScope.launch {
            val d = nactiDetail()
            detail.value = d
            // nadpis a důvod vratky se odvozují z tržby (ne z trasy): přežije restart i otevření z Prodeje
            if (d != null && d.trzba.typ == TypTrzby.STORNO) {
                val duvod = nactiDuvodVratky()
                if (duvod != null) detail.value = Detail(d.trzba, d.celkem, d.dohledana, duvod)
            }
        }
        viewModelScope.launch {
            // auto-zavření: odpočet se restartuje při každé změně způsobilosti
            val sezpusobilo = combine(eet, detail, odpocetZastaven) { e, d, stop -> !stop && zpusobile(e, d) }
            sezpusobilo.distinctUntilChanged().collectLatest { ok ->
                if (ok) {
                    for (s in AUTO_ZAVRENI_S downTo 1) {
                        zbyva.value = s
                        delay(SEKUNDA_MS)
                    }
                    zbyva.value = null
                    zavrit.value = true
                } else {
                    zbyva.value = null
                }
            }
        }
    }

    @Suppress("ComplexCondition", "ReturnCount") // auto-zavření jen bez varování a dohledané tržby
    private fun zpusobile(e: EetStav, d: Detail?): Boolean {
        if (d == null || d.dohledana || d.trzba.varovani.isNotEmpty() || e.fs.isNotEmpty()) return false
        return when (e.radek.uroven) {
            UrovenRadku.NEUTRALNI, UrovenRadku.ZELENA -> e.radek != RadekEet.Nacitam
            UrovenRadku.ZLUTA, UrovenRadku.CERVENA -> false
        }
    }

    /** `duvodBezVazby` tržby z `historie.detail` (jen u vratky bez vazby); chyba čtení = `null` (bez věty o důvodu). */
    private suspend fun nactiDuvodVratky(): DuvodBezVazby? {
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: return null
        val v = j.historie.detail(TrzbaId(trzbaId))
        return (v as? HistorieVysledek.Ok)?.hodnota?.takeIf { it.radek.bezVazby }?.duvodBezVazby
    }

    @Suppress("ReturnCount") // detail z prodeje / dohledaný / nenalezen
    private suspend fun nactiDetail(): Detail? {
        val s = relace.stav.value
        if (s is StavProdeje.Hotovo && s.trzba.id.hodnota == trzbaId) {
            // dohledaná tržba nese `celkem` z `core` (REQ 6), takže částka je vidět i po nejasném výsledku
            return Detail(s.trzba, s.celkem ?: s.trzba.celkem, s.dohledana)
        }
        // po restartu: karta „Poslední tržba“ → dohledané čtení; varování prodeje nejsou k dispozici
        val t = relace.nactiPosledni()?.takeIf { it.id.hodnota == trzbaId } ?: return null
        return Detail(t.copy(varovani = emptyList()), t.celkem, true)
    }

    /** Před otevřením účtenky: zastaví odpočet „Nový prodej“; tržba i stav prodeje zůstávají, nic nevzniká znovu. */
    fun zastavOdpocet() {
        odpocetZastaven.value = true
    }

    fun odeslatNyni() = rucne.odesliNyni()

    /** Zásah u blokace: globální uvolnění (docs/28 kap. 5.1). */
    fun uvolnitBlokaci(b: Blokace) = rucne.uvolni(b)

    /** „Nový prodej“ (tlačítko i auto-zavření): vrátí prodej do výchozího stavu. */
    fun novyProdej() = relace.novy()

    /** Odchod z Potvrzení (i systémové Zpět) = nový prodej; tržba je uložena. */
    override fun onCleared() {
        relace.novy()
        super.onCleared()
    }

    private companion object {
        const val AUTO_ZAVRENI_S = 10
        const val SEKUNDA_MS = 1_000L
    }
}
