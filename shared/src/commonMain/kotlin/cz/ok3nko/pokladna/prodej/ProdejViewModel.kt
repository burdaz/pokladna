package cz.ok3nko.pokladna.prodej

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.cas.OvladaniNastaveniCasu
import cz.ok3nko.pokladna.cas.SpousteciNastaveni
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.PredvolbaId
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.Pripravenost
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.VstupPripravenosti
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.chipFronty
import cz.ok3nko.pokladna.jadro.pripravenostProdeje
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Řádek košíku; částky v haléřích (v 4c-1 vždy celé Kč). [volna] = částka z číselníku (výchozí popis), odebírá se
 * smazáním vstupu.
 */
data class RadekKosiku(
    val nazev: String,
    val mnozstvi: Int,
    val cenaKs: Halere,
    val predvolbaId: Long? = null,
    val volna: Boolean = false,
) {
    val celkem: Halere get() = Halere(cenaKs.hodnota * mnozstvi)
}

/** Stav obrazovky Prodej. Bez hotových textů (texty z Compose resources). */
data class ProdejUiState(
    /** Číslice zadané částky v celých Kč (bez úvodních nul). */
    val vstup: String = "",
    val kosik: List<RadekKosiku> = emptyList(),
    val predvolby: List<Predvolba> = emptyList(),
    /** `false`, dokud se předvolby z databáze nenačetly (prázdný seznam ≠ nenačteno). */
    val predvolbyNactene: Boolean = false,
    val celkem: Halere = Halere(0),
    /** `null` = jádro (ještě) neběží. */
    val pripravenost: Pripravenost? = null,
    val chip: ChipFronty = ChipFronty.Neznamy,
    val stavProdeje: StavProdeje = StavProdeje.Volny,
    val posledni: HotovaTrzba? = null,
    val sheetOtevren: Boolean = false,
    /** Přijatá hotovost v haléřích; `null` = přesně. */
    val prijato: Halere? = null,
    val chyba: ChybaProdeje? = null,
    val hotovoId: TrzbaId? = null,
    /** Sheet „Další“ se všemi předvolbami (docs/36 kap. 2.1). */
    val predvolbyVse: Boolean = false,
    /** Tlačítko „Nastavit čas“ a/nebo návod (docs/36 kap. 2.1). */
    val nastaveniCasu: NastaveniCasuUi = NastaveniCasuUi.Zadne,
) {
    val probiha: Boolean get() = stavProdeje is StavProdeje.Probiha
    val nejasny: Boolean get() = stavProdeje is StavProdeje.Nejasny

    /** Číselník a předvolby jsou aktivní jen při povolené připravenosti a bez rozpracovaného prodeje. */
    val prodejDostupny: Boolean
        get() = pripravenost?.prodejPovolen == true &&
            (stavProdeje is StavProdeje.Volny || stavProdeje is StavProdeje.Selhal)

    val lzePotvrditHotove: Boolean
        get() = prodejDostupny && celkem.hodnota > 0 && (prijato == null || prijato.hodnota >= celkem.hodnota)

    /** Vrácené drobné, jen je-li zadáno přijato. */
    val vratit: Halere? get() = prijato?.let { Halere(maxOf(0L, it.hodnota - celkem.hodnota)) }
}

/**
 * ViewModel Prodeje (docs/33 kap. 2.2, 3.3). Doménu nerozhoduje: skládá vstup do `NovaPolozka`, volá
 * [ProdejRelace] a zobrazuje, co `core` zveřejňuje. Košík se vyprázdní při `Hotovo`, při `Selhal` zůstane.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // akce číselníku, košíku a Hotově (docs/33 kap. 5.1)
class ProdejViewModel(
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    predvolby: PredvolbyZdroj,
    private val nastaveni: NastaveniProdeje,
    private val logger: Logger? = null,
    spoustec: SpousteciNastaveni? = null,
) : ViewModel() {
    private val nastaveniCasu = OvladaniNastaveniCasu(spoustec)

    private data class Lokalni(
        val vstup: String = "",
        val kosik: List<RadekKosiku> = emptyList(),
        val sheetOtevren: Boolean = false,
        val prijato: Halere? = null,
        val posledni: HotovaTrzba? = null,
        val predvolbyVse: Boolean = false,
    )

    private class Externi(val pripravenost: Pripravenost?, val chip: ChipFronty)

    private val lokalni = MutableStateFlow(Lokalni())

    private val kanalPotvrzeni = Channel<Long>(Channel.BUFFERED)

    /** Jednorázová událost „otevři Potvrzení tržby (id)“ po přechodu Probiha → Hotovo. */
    val otevreniPotvrzeni: Flow<Long> = kanalPotvrzeni.receiveAsFlow()

    /** Do logu jen typ výsledku (nikdy data); chyba programu a rollback jsou pro vývojáře. */
    private fun zalogujSelhani(s: StavProdeje.Selhal) {
        val c = s.vysledek.naChybu()
        if (c == ChybaProdeje.CHYBA_PROGRAMU || c == ChybaProdeje.CHYBA || c == ChybaProdeje.NELZE_DOKONCIT) {
            logger?.w(tag = "Prodej") { "prodej selhal: ${s.vysledek::class.simpleName} ($c)" }
        }
    }

    private val externi: Flow<Externi> = zdroj.stav.flatMapLatest { s ->
        when (s) {
            is StavJadra.Otevreno -> externiZJadra(s.jadro)
            else -> flowOf(Externi(null, ChipFronty.Neznamy))
        }
    }

    val uiState: StateFlow<ProdejUiState> = combine(
        lokalni,
        externi,
        predvolby.predvolby,
        relace.stav,
        nastaveniCasu.ui,
    ) { l, e, p, sp, nc -> sestav(l, e, p, sp, nc) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProdejUiState())

    init {
        // Hotovo → vyprázdnit košík (při Selhal zůstává)
        viewModelScope.launch {
            var predchozi: StavProdeje = relace.stav.value
            relace.stav.collect { s ->
                if (s is StavProdeje.Hotovo) {
                    lokalni.update { it.copy(vstup = "", kosik = emptyList(), sheetOtevren = false, prijato = null) }
                    // jednorázová událost: jen přechod Probiha → Hotovo (ne každé překreslení)
                    if (predchozi is StavProdeje.Probiha) kanalPotvrzeni.trySend(s.trzba.id.hodnota)
                }
                if (s is StavProdeje.Selhal) zalogujSelhani(s)
                if (s is StavProdeje.Volny) nactiPosledni()
                predchozi = s
            }
        }
        viewModelScope.launch {
            // po restartu: karta Poslední tržba (jakmile je jádro otevřené)
            zdroj.stav.collect { if (it is StavJadra.Otevreno) nactiPosledni() }
        }
    }

    private fun externiZJadra(j: Jadro): Flow<Externi> {
        val pokladna = flow { emit(pokladnaExistuje(j)) }
        val zaklad = combine(j.zdravi, j.rozhodnutiZarizeni, j.upozorneni, j.cas, j.fronta.stav) { z, r, u, c, f ->
            VstupPripravenosti(z, r != null, u, c, f, null)
        }
        return combine(zaklad, pokladna) { v, p ->
            val vstup = v.copy(pokladnaExistuje = p)
            Externi(pripravenostProdeje(vstup), chipFronty(vstup.fronta))
        }
    }

    private suspend fun pokladnaExistuje(j: Jadro): Boolean? = when (j.pokladna()) {
        CtenaPokladna.Zadna -> false
        is CtenaPokladna.Existuje -> true
        CtenaPokladna.Nedostupna -> null // chyba čtení ≠ prázdná DB
    }

    private fun sestav(
        l: Lokalni,
        e: Externi,
        p: NactenePredvolby,
        sp: StavProdeje,
        nc: NastaveniCasuUi,
    ): ProdejUiState {
        val radky = radky(l)
        return ProdejUiState(
            vstup = l.vstup,
            kosik = radky,
            predvolby = p.seznam,
            predvolbyNactene = p.nacteno,
            celkem = Halere(radky.sumOf { it.celkem.hodnota }),
            pripravenost = e.pripravenost,
            chip = e.chip,
            stavProdeje = sp,
            posledni = l.posledni,
            sheetOtevren = l.sheetOtevren,
            prijato = l.prijato,
            chyba = (sp as? StavProdeje.Selhal)?.vysledek?.naChybu(),
            hotovoId = (sp as? StavProdeje.Hotovo)?.trzba?.id,
            // sheet jen při povoleném prodeji (po ztrátě připravenosti se sám skryje)
            predvolbyVse = l.predvolbyVse && e.pripravenost?.prodejPovolen == true,
            nastaveniCasu = nc,
        )
    }

    /** Řádky košíku včetně volné částky z číselníku (řádek s výchozím popisem); `celkem` = jejich součet. */
    private fun radky(l: Lokalni): List<RadekKosiku> {
        val kc = l.vstup.toLongOrNull() ?: 0L
        return if (kc > 0) {
            l.kosik + RadekKosiku(nastaveni.vychoziPopis, 1, Halere(kc * HALERU_NA_KC), volna = true)
        } else {
            l.kosik
        }
    }

    // --- číselník a košík ---

    fun cislice(c: Char) {
        if (!uiState.value.prodejDostupny || c !in '0'..'9') return
        lokalni.update {
            val novy = (it.vstup + c).trimStart('0')
            if (novy.length > MAX_CISLIC) it else it.copy(vstup = novy)
        }
    }

    fun dveNuly() {
        cislice('0')
        cislice('0')
    }

    fun smazPosledni() {
        lokalni.update { it.copy(vstup = it.vstup.dropLast(1)) }
    }

    fun smazVse() {
        lokalni.update { it.copy(vstup = "", kosik = emptyList(), prijato = null) }
    }

    /** Ťuk na předvolbu: přidá jednu položku (stejná předvolba zvýší množství). */
    fun pridejPredvolbu(p: Predvolba) {
        if (!uiState.value.prodejDostupny) return
        lokalni.update { l ->
            // sloučit jen při shodě id, ceny i názvu: po změně předvolby se stará cena nesmí dostat do EET
            val i = l.kosik.indexOfFirst { it.predvolbaId == p.id && it.cenaKs == p.cena && it.nazev == p.nazev }
            val novy = if (i < 0) {
                l.kosik + RadekKosiku(p.nazev, 1, p.cena, p.id)
            } else {
                l.kosik.toMutableList().also { it[i] = it[i].copy(mnozstvi = it[i].mnozstvi + 1) }
            }
            l.copy(kosik = novy, predvolbyVse = false)
        }
    }

    /** Odebere jednu jednotku řádku košíku. */
    fun odeberJednotku(index: Int) {
        lokalni.update { l ->
            if (index == l.kosik.size && radky(l).getOrNull(index)?.volna == true) return@update l.copy(vstup = "")
            val r = l.kosik.getOrNull(index) ?: return@update l
            val novy = l.kosik.toMutableList()
            if (r.mnozstvi > 1) novy[index] = r.copy(mnozstvi = r.mnozstvi - 1) else novy.removeAt(index)
            l.copy(kosik = novy)
        }
    }

    // --- Hotově ---

    /**
     * Tlačítko Hotově: bez pomůcky vrácení (výchozí) tržba vznikne hned jedním ťuknutím; s pomůckou se otevře
     * sheet „Přijato → Vrátit“ (rozhodnutí autora 15. 12. 2026, docs/33 kap. 10).
     */
    fun hotove() {
        if (nastaveni.pomuckaVraceni) otevriHotove() else potvrditHotove()
    }

    fun otevriHotove() {
        if (uiState.value.celkem.hodnota <= 0 || !uiState.value.prodejDostupny) return
        lokalni.update { it.copy(sheetOtevren = true, prijato = null) }
    }

    fun zavriHotove() {
        lokalni.update { it.copy(sheetOtevren = false, prijato = null) }
    }

    /** `null` = přesně. */
    fun nastavPrijato(prijato: Halere?) {
        lokalni.update { it.copy(prijato = prijato) }
    }

    /** Potvrdit hotově: položky do `NovaPolozka`, prodej v aplikačním scope; UI nečeká na síť. */
    fun potvrditHotove() {
        val s = uiState.value
        if (!s.lzePotvrditHotove) return
        val polozky = radky(lokalni.value).map { r ->
            NovaPolozka(r.nazev, r.mnozstvi * TISICIN, r.cenaKs, r.celkem, r.predvolbaId?.let(::PredvolbaId))
        }
        lokalni.update { it.copy(sheetOtevren = false) }
        // celkem je vždy součet položek (core to vyžaduje)
        relace.prodejHotove(polozky, Halere(polozky.sumOf { it.cenaCelkem.hodnota }))
    }

    // --- stavy ---

    /** „Nastavit čas“: otevře systémové nastavení, jinak se ukáže návod. */
    fun nastavitCas(kontext: Any?) = nastaveniCasu.otevri(kontext)

    fun otevriPredvolby() = lokalni.update { it.copy(predvolbyVse = true) }

    fun zavriPredvolby() = lokalni.update { it.copy(predvolbyVse = false) }

    fun overZnovu() = relace.overZnovu()

    /** Zavře kartu chyby po `Selhal` (košík zůstane). */
    fun zahodChybu() = relace.novy()

    fun novyProdej() = relace.novy()

    /** Při návratu do popředí (ON_START/ON_RESUME) – hodiny se přepočítají (docs/33 kap. 2.2). */
    fun priNavratuDoPopredi() {
        (zdroj.stav.value as? StavJadra.Otevreno)?.jadro?.prepocitejCas()
    }

    /** „Rozumím“ u jednorázového upozornění; trvalá `core` ignoruje. */
    fun zavriUpozorneni(u: UpozorneniPriOtevreni) {
        (zdroj.stav.value as? StavJadra.Otevreno)?.jadro?.potvrd(u)
    }

    private fun nactiPosledni() {
        viewModelScope.launch {
            val t = relace.nactiPosledni()
            lokalni.update { it.copy(posledni = t) }
        }
    }

    private companion object {
        const val MAX_CISLIC = 7
        const val HALERU_NA_KC = 100L
        const val TISICIN = 1_000L
    }
}
