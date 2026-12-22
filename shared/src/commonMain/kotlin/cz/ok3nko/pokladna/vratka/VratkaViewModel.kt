package cz.ok3nko.pokladna.vratka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.cas.OvladaniNastaveniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasuUi
import cz.ok3nko.pokladna.cas.SpousteciNastaveni
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.prodej.NastaveniProdeje
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import cz.ok3nko.pokladna.storno.ChybaStorna
import cz.ok3nko.pokladna.storno.naChybuStorna
import cz.ok3nko.pokladna.storno.parsujKc
import cz.ok3nko.pokladna.storno.proZpusob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Chyba zadané částky (prázdné pole = bez výtky, jen tlačítko je zakázané). */
enum class ChybaCastky { NULA, NEPLATNA, HALERE_HOTOVE }

/** Výsledky `core`, které mají vlastní nabídku (ne obecnou hlášku). */
enum class VyjimkaVratky {
    /** Číslo je prodej v této pokladně: storno z Historie (s vazbou a zbytkem). */
    PRODEJ_V_POKLADNE,

    /** Číslo patří této pokladně, ale není to prodej: vratka s ním nejde, nabídne se vratka bez čísla. */
    CISLO_TETO_POKLADNY,

    /** `NeplatnyVstup(PuvodniCislo)` z `core` (i budoucí číslo vlastní řady): chyba u pole čísla. */
    CISLO_ODMITNUTO,
}

/** Zmrazený příkaz potvrzovacího dialogu; [nadLimit] = částka je nad měkkým limitem (jiný text dialogu). */
data class DialogVratky(
    val castka: Halere,
    val zpusob: ZpusobVraceni,
    val duvod: DuvodBezVazby,
    val cislo: String?,
    val nadLimit: Boolean,
)

sealed interface UdalostVratky {
    /** Vratka vznikla: Potvrzení nové tržby; [duvod] jen u vratky spuštěné z této obrazovky. */
    data class Potvrzeni(val trzbaId: Long, val duvod: DuvodBezVazby?) : UdalostVratky
}

data class VratkaUiState(
    val vstup: String = "",
    val zpusob: ZpusobVraceni = ZpusobVraceni.HOTOVE,
    val duvod: DuvodBezVazby = DuvodBezVazby.JINE_ZARIZENI,
    val cislo: String = "",
    val castka: Halere? = null,
    val chybaCastky: ChybaCastky? = null,
    /** Číslo nemá platný formát podle důvodu, nebo ho odmítl `core`. */
    val chybaCisla: Boolean = false,
    val dialog: DialogVratky? = null,
    val ukladam: Boolean = false,
    val nejasny: Boolean = false,
    /** Id vratky, která vznikla jinde a čeká na převzetí (karta „uloženo“). */
    val ulozeno: Long? = null,
    val chyba: ChybaStorna? = null,
    val vyjimka: VyjimkaVratky? = null,
    /** Tržba prodeje k otevření Detailu u `PRODEJ_V_POKLADNE`; `null` = jen Historie. */
    val prodejKDetailu: Long? = null,
    /** Měkký limit z [NastaveniProdeje] (jediný zdroj výchozí hodnoty je `NastaveniProdeje.VYCHOZI_LIMIT_VRATKY`). */
    val limit: Halere = NastaveniProdeje.VYCHOZI_LIMIT_VRATKY,
    /** Jednorázový příznak: pole čísla má dostat fokus („Doplnit číslo dokladu“); UI ho vyřídí `fokusVyrizen`. */
    val fokusCisla: Boolean = false,
    val cas: PotvrzeniCasuUi = PotvrzeniCasuUi(),
    val nastaveniCasu: NastaveniCasuUi = NastaveniCasuUi.Zadne,
    val test: Boolean = false,
) {
    val lzeVratit: Boolean
        get() = castka != null && !chybaCisla && !ukladam && !nejasny && ulozeno == null && dialog == null

    /** Je co ukázat nad formulářem (karta nebo pruh s výsledkem); UI na to formulář odroluje nahoru. */
    val maVysledek: Boolean
        get() = nejasny || chyba != null || vyjimka != null
}

/**
 * ViewModel vratky bez dokladu (C3-REQ23, docs/36 kap. 4.2 bod 7, docs/38 kap. 6): částka, způsob, důvod a volitelné
 * číslo původního dokladu; nad měkkým limitem (jen UI) jiný potvrzovací dialog. Doménu nerozhoduje (kontroly, číslování
 * a EET jsou v `core`). Do logu jen id a název výsledku, žádné částky ani číslo dokladu.
 */
@Suppress("TooManyFunctions") // akce zadání, dialogu a operace jedné obrazovky
class VratkaViewModel(
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    private val nastaveni: NastaveniProdeje,
    sestaveni: SestaveniInfo,
    spoustec: SpousteciNastaveni? = null,
    private val logger: Logger? = null,
    hodiny: () -> Long = ::epochSecondsNow,
) : ViewModel() {
    private val test = sestaveni.jeTest
    private val nastaveniCasu = OvladaniNastaveniCasu(spoustec)
    private val cas = PotvrzeniCasu(relace, hodiny)

    private data class Lokalni(
        val vstup: String = "",
        val zpusob: ZpusobVraceni = ZpusobVraceni.HOTOVE,
        val duvod: DuvodBezVazby = DuvodBezVazby.JINE_ZARIZENI,
        val cislo: String = "",
        val dialog: DialogVratky? = null,
        val chyba: ChybaStorna? = null,
        val vyjimka: VyjimkaVratky? = null,
        val prodejKDetailu: Long? = null,
        val predanoId: Long? = null,
        val fokusCisla: Boolean = false,
    )

    private val lokalni = MutableStateFlow(Lokalni())
    private val kanal = Channel<UdalostVratky>(Channel.BUFFERED)

    /** Jednorázové události (navigace na Potvrzení). */
    val udalosti: Flow<UdalostVratky> = kanal.receiveAsFlow()

    /** Výsledek vratky (spuštěné zde, nebo převzaté) se po `Hotovo` otevře na Potvrzení, po `Selhal` ukáže. */
    private var prevzit = false

    /** Vratku spustila tato obrazovka (důvod pro událost bere ze zmrazeného příkazu). */
    private var vlastni = false

    /** Důvod ze zmrazeného příkazu dialogu (ne z aktuálního formuláře, který se může během ukládání změnit). */
    private var potvrzenyDuvod: DuvodBezVazby? = null

    /** Způsob vrácení ze zmrazeného příkazu; převzatá vratka ho nezná. */
    private var potvrzenyZpusob: ZpusobVraceni? = null

    /** Platný měkký limit: hodnota ≤ 0 z nastavení je neplatná a nahradí se výchozí. */
    private val limit: Flow<Halere> = nastaveni.limitVratkyBezDokladu.map {
        if (it.hodnota > 0L) it else NastaveniProdeje.VYCHOZI_LIMIT_VRATKY
    }

    val uiState: StateFlow<VratkaUiState> =
        combine(lokalni, relace.stav, cas.ui, nastaveniCasu.ui, limit) { l, s, c, nc, lim ->
            sestav(l, s, c, nc, lim)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, VratkaUiState(test = test))

    init {
        cas.sledujZmenyHodin(viewModelScope, zdroj)
        viewModelScope.launch { relace.stav.collect { prevezmi(it) } }
    }

    private fun sestav(
        l: Lokalni,
        s: StavProdeje,
        c: PotvrzeniCasuUi,
        nc: NastaveniCasuUi,
        lim: Halere,
    ): VratkaUiState {
        val (castka, chybaCastky) = zkontrolujCastku(l.vstup, l.zpusob)
        return VratkaUiState(
            vstup = l.vstup,
            zpusob = l.zpusob,
            duvod = l.duvod,
            cislo = l.cislo,
            castka = castka,
            chybaCastky = chybaCastky,
            chybaCisla = zkontrolujCislo(l.cislo, l.duvod) != null || l.vyjimka == VyjimkaVratky.CISLO_ODMITNUTO,
            dialog = l.dialog,
            ukladam = s is StavProdeje.Probiha && s.typ == TypOperace.VRATKA,
            nejasny = s is StavProdeje.Nejasny && s.typ == TypOperace.VRATKA,
            ulozeno = (s as? StavProdeje.Hotovo)
                ?.takeIf { it.typ == TypOperace.VRATKA && !prevzit && it.trzba.id.hodnota != l.predanoId }
                ?.trzba?.id?.hodnota,
            chyba = l.chyba,
            vyjimka = l.vyjimka,
            prodejKDetailu = l.prodejKDetailu.takeIf { l.vyjimka == VyjimkaVratky.PRODEJ_V_POKLADNE },
            limit = lim,
            fokusCisla = l.fokusCisla,
            cas = c,
            nastaveniCasu = nc,
            test = test,
        )
    }

    // --- zadání ---

    /**
     * Zadání je zamčené (zmrazený příkaz): při otevřeném dialogu a po celou dobu operace (`Probiha`, `Nejasny`), takže
     * vratka se provede přesně tak, jak ji obsluha potvrdila.
     */
    private fun zamceno(l: Lokalni) = l.dialog != null || prevzit

    fun zmenVstup(vstup: String) {
        val cisty = vstup.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_VSTUP)
        // nezměněná hodnota (textové pole ji po zavření dialogu nebo návratu fokusu hlásí znovu) výsledek nesmaže
        lokalni.update {
            if (zamceno(it) || it.vstup == cisty) it else it.copy(vstup = cisty, chyba = null, vyjimka = null)
        }
    }

    /** Přepnutí způsobu nepřepisuje částku: hotově s haléři ukáže chybu `HALERE_HOTOVE` (vede na převod). */
    fun zvolZpusob(zpusob: ZpusobVraceni) {
        lokalni.update { l ->
            if (zamceno(l) || l.zpusob == zpusob) l else l.copy(zpusob = zpusob, chyba = null, vyjimka = null)
        }
    }

    fun zvolDuvod(duvod: DuvodBezVazby) {
        lokalni.update {
            if (zamceno(it) || it.duvod == duvod) it else it.copy(duvod = duvod, chyba = null, vyjimka = null)
        }
    }

    /** Číslo původního dokladu (formát hlídá [zkontrolujCislo] a `core`). */
    fun zmenCislo(cislo: String) {
        val nove = cislo.take(MAX_CISLO)
        lokalni.update {
            if (zamceno(it) || it.cislo == nove) it else it.copy(cislo = nove, chyba = null, vyjimka = null)
        }
    }

    /** „Vratka bez čísla“ po `CISLO_TETO_POKLADNY` (nabídka, ne automatika). */
    fun bezCisla() {
        lokalni.update { if (zamceno(it)) it else it.copy(cislo = "", chyba = null, vyjimka = null) }
    }

    // --- dialog a operace ---

    /** „Vrátit“: potvrzovací dialog se zmrazeným příkazem; nad limitem jiný text (bez PINu, docs/36 kap. 1). */
    fun vratit() {
        val st = uiState.value
        val castka = st.castka ?: return
        if (!st.lzeVratit) return
        val cislo = st.cislo.trim().ifEmpty { null }
        val dialog = DialogVratky(castka, st.zpusob, st.duvod, cislo, nadLimit = castka.hodnota > st.limit.hodnota)
        lokalni.update { if (it.dialog == null) it.copy(dialog = dialog, chyba = null, vyjimka = null) else it }
    }

    fun zavriDialog() = lokalni.update { it.copy(dialog = null) }

    /** Dialog nad limitem: „Doplnit číslo dokladu“ zavře dialog (zadání zůstává) a pole čísla dostane fokus. */
    fun doplnitCislo() = lokalni.update { it.copy(dialog = null, fokusCisla = true) }

    /** UI fokus vyřídilo: příznak je jednorázový. */
    fun fokusVyrizen() = lokalni.update { it.copy(fokusCisla = false) }

    /** Potvrzená vratka; dvojí ťuk = jedno volání (dialog se odebere atomicky, relace hlídá souběh). */
    fun potvrd() {
        val l = lokalni.value
        val d = l.dialog ?: return
        if (!lokalni.compareAndSet(l, l.copy(dialog = null, chyba = null, vyjimka = null))) return
        prevzit = true
        vlastni = true
        potvrzenyDuvod = d.duvod
        potvrzenyZpusob = d.zpusob
        if (!relace.vratkaBezVazby(d.castka, d.zpusob, d.duvod, d.cislo)) {
            prevzit = false
            vlastni = false
            potvrzenyDuvod = null
            lokalni.update { it.copy(chyba = ChybaStorna.OBSAZENO) }
        }
    }

    fun overZnovu() = relace.overZnovu()

    fun zavriHlasku() = lokalni.update { it.copy(chyba = null, vyjimka = null) }

    /** „Otevřít potvrzení“ u vratky, která vznikla jinde (uložené cizí `Hotovo`). */
    fun otevriUlozene() {
        val ulozeno = uiState.value.ulozeno ?: return
        lokalni.update { it.copy(predanoId = ulozeno) }
        kanal.trySend(UdalostVratky.Potvrzeni(ulozeno, null))
    }

    /** Výsledek operace z automatu; cizí běžící nebo nejasnou vratku obrazovka převezme (neuvízne). */
    private fun prevezmi(s: StavProdeje) {
        val bezi = (s as? StavProdeje.Probiha)?.typ ?: (s as? StavProdeje.Nejasny)?.typ
        if (bezi == TypOperace.VRATKA) prevzit = true
        if (!prevzit) return
        val duvod = if (vlastni) potvrzenyDuvod else null
        val zpusob = if (vlastni) potvrzenyZpusob else null
        when {
            s is StavProdeje.Hotovo && s.typ == TypOperace.VRATKA -> {
                prevzit = false
                vlastni = false
                potvrzenyDuvod = null
                lokalni.update { it.copy(predanoId = s.trzba.id.hodnota) }
                logger?.i(tag = "Vratka") { "vratka ok: nova=${s.trzba.id.hodnota}" }
                kanal.trySend(UdalostVratky.Potvrzeni(s.trzba.id.hodnota, duvod))
            }

            s is StavProdeje.Selhal && s.typ == TypOperace.VRATKA -> {
                prevzit = false
                vlastni = false
                potvrzenyDuvod = null
                logger?.w(tag = "Vratka") { "vratka selhala: ${s.vysledek::class.simpleName}" }
                if (s.vysledek is ProdejVysledek.NeverohodnyCas) cas.prijmi(s.vysledek)
                val vyjimka = s.vysledek.naVyjimku()
                lokalni.update {
                    it.copy(
                        vyjimka = vyjimka,
                        prodejKDetailu = (s.vysledek as? ProdejVysledek.StornoNelze)?.prodej?.hodnota,
                        chyba = if (vyjimka == null) s.vysledek.naChybuVratky().proZpusob(zpusob) else null,
                    )
                }
                relace.novy()
            }
        }
    }

    // --- čas ---

    fun nastavitCas(kontext: Any?) = nastaveniCasu.otevri(kontext)

    fun hodinySpravne() {
        viewModelScope.launch { cas.otevriDialog() }
    }

    fun zmenVstupCasu(vstup: String) = cas.zmenVstup(vstup)

    fun zavriDialogCasu() = cas.zavriDialog()

    /** Potvrzení času; vratka se po něm **nezopakuje sama** (vrací se peníze, obsluha ji potvrdí znovu). */
    fun potvrdCas() {
        viewModelScope.launch {
            if (cas.potvrd()) lokalni.update { it.copy(chyba = null) }
        }
    }

    private companion object {
        const val MAX_VSTUP = 11
        const val MAX_CISLO = 40
    }
}

private const val HALERU_NA_KC = 100L

/**
 * Výsledky s vlastní nabídkou. `PREVYSUJE_ZBYTEK` ani jiný důvod storna s vazbou se tu nenabízí jako cesta k vratce bez
 * čísla (kontrolor-eet, docs/38 kap. 6.4): jsou to obecné chyby.
 */
private fun ProdejVysledek<*>.naVyjimku(): VyjimkaVratky? = when {
    this is ProdejVysledek.StornoNelze && duvod == DuvodStorna.PRODEJ_V_POKLADNE -> VyjimkaVratky.PRODEJ_V_POKLADNE
    this is ProdejVysledek.StornoNelze && duvod == DuvodStorna.CISLO_TETO_POKLADNY -> VyjimkaVratky.CISLO_TETO_POKLADNY
    this is ProdejVysledek.NeplatnyVstup && chyba == ChybaVstupu.PuvodniCislo -> VyjimkaVratky.CISLO_ODMITNUTO
    else -> null
}

/**
 * Obecná chyba vratky: výsledky storna s vazbou na prodej (`PREVYSUJE_ZBYTEK`, `PUVODNI_NEEXISTUJE`, `NENI_PRODEJ`)
 * `vratkaBezVazby` nevrací; kdyby přišly, je to chyba programu (nenabízí se z nich žádná cesta, ani vratka bez čísla).
 */
private fun ProdejVysledek<*>.naChybuVratky(): ChybaStorna = when (val c = naChybuStorna()) {
    ChybaStorna.PREVYSUJE_ZBYTEK, ChybaStorna.PUVODNI_NEEXISTUJE, ChybaStorna.NENI_PRODEJ -> ChybaStorna.CHYBA_PROGRAMU
    else -> c
}

/** Kontrola částky: nula, neplatný zápis, haléře u hotově (jen celé Kč); horní mez nemá UI ani limit, `core` ano. */
internal fun zkontrolujCastku(vstup: String, zpusob: ZpusobVraceni): Pair<Halere?, ChybaCastky?> {
    val h = parsujKc(vstup)
    return when {
        vstup.isBlank() -> null to null
        h == null -> null to ChybaCastky.NEPLATNA
        h.hodnota <= 0L -> null to ChybaCastky.NULA
        zpusob == ZpusobVraceni.HOTOVE && h.hodnota % HALERU_NA_KC != 0L -> null to ChybaCastky.HALERE_HOTOVE
        else -> h to null
    }
}

private val ZNAKY_CISLA = Regex("[0-9a-zA-Z.,:;/#_ -]{1,25}")
private val DESET_CIFER = Regex("[0-9]{10}")

/**
 * Formát čísla původního dokladu podle důvodu (po oříznutí mezer; prázdné = bez čísla = bez výtky): PRODEJ_NEDOSTUPNY
 * přesně 10 číslic, JINE_ZARIZENI 1–25 znaků `[0-9a-zA-Z.,:;/#_ -]`. `null` = v pořádku.
 */
internal fun zkontrolujCislo(cislo: String, duvod: DuvodBezVazby): ChybaCisla? {
    val c = cislo.trim()
    val platne = when {
        c.isEmpty() -> true
        duvod == DuvodBezVazby.PRODEJ_NEDOSTUPNY -> DESET_CIFER.matches(c)
        else -> ZNAKY_CISLA.matches(c)
    }
    return if (platne) null else ChybaCisla.FORMAT
}

enum class ChybaCisla { FORMAT }
