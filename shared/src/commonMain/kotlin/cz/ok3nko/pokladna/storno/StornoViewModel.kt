@file:Suppress("TooManyFunctions") // ViewModel Storna a čisté funkce zadání (částka, způsob, převod výsledků)

package cz.ok3nko.pokladna.storno

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.cas.OvladaniNastaveniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasuUi
import cz.ok3nko.pokladna.cas.SpousteciNastaveni
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.historie.ChybaHistorie
import cz.ok3nko.pokladna.historie.naChybu
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.prodej.ChybaProdeje
import cz.ok3nko.pokladna.prodej.naChybu
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Proč storno nevzniklo nebo nejde (text skládá Composable z resources; docs/36 kap. 4.2 bod 5). */
enum class ChybaStorna {
    /** Jiná operace s tržbou běží nebo čeká na ověření. */
    OBSAZENO,
    PUVODNI_NEEXISTUJE,
    NENI_PRODEJ,
    PREVYSUJE_ZBYTEK,
    CASTKA_MIMO_ROZSAH,
    DOPLNEK,
    SOUCET_POLOZEK,
    NEPLATNY_VSTUP,
    NEPLATNA_DATA,

    /** `NeverohodnyCas`: UI ukáže kartu času z U2b, jinak text. */
    CAS,
    ZARIZENI_CEKA,
    TREZOR,
    RESTART_RADY,
    RADA_VYCERPANA,
    NENAKONFIGUROVANO,
    JEN_OVERENI,

    /** Brána B-2. */
    PROSTREDI_NEPOVOLENO,
    DB_NEDOSTUPNA,
    CHYBA,

    /** V telefonu došlo místo; nic se neuložilo. */
    PLNE_ULOZISTE,

    /** [PLNE_ULOZISTE] u vrácení převodem: převod se posílá před potvrzením, text varuje před druhým odesláním. */
    PLNE_ULOZISTE_PREVOD,

    /** Větve, které `storno` nevrací (chyba programu). */
    CHYBA_PROGRAMU,
}

/** Plné úložiště podle potvrzeného způsobu vrácení; neznámý způsob (převzatá operace) dostane text s varováním. */
internal fun ChybaStorna.proZpusob(zpusob: ZpusobVraceni?): ChybaStorna =
    if (this == ChybaStorna.PLNE_ULOZISTE && zpusob != ZpusobVraceni.HOTOVE) ChybaStorna.PLNE_ULOZISTE_PREVOD else this

/** Vyčerpávající převod výsledku `storno` na hlášku; obecné větve přes [naChybu] prodeje. */
internal fun ProdejVysledek<*>.naChybuStorna(): ChybaStorna = when (this) {
    is ProdejVysledek.StornoNelze -> duvod.naChybuStorna()
    is ProdejVysledek.NeplatnyVstup -> chyba.naChybuStorna()
    ProdejVysledek.NeplatnaData -> ChybaStorna.NEPLATNA_DATA
    ProdejVysledek.RadaVycerpana -> ChybaStorna.RADA_VYCERPANA
    ProdejVysledek.JenOvereni -> ChybaStorna.JEN_OVERENI
    else -> naChybu().naChybuStorna()
}

/** `PRODEJ_V_POKLADNE` a `CISLO_TETO_POKLADNY` jsou důvody vratky bez vazby; storno podle id tržby je nevrací. */
private fun DuvodStorna.naChybuStorna() = when (this) {
    DuvodStorna.PUVODNI_NEEXISTUJE -> ChybaStorna.PUVODNI_NEEXISTUJE
    DuvodStorna.NENI_PRODEJ -> ChybaStorna.NENI_PRODEJ
    DuvodStorna.PREVYSUJE_ZBYTEK -> ChybaStorna.PREVYSUJE_ZBYTEK
    DuvodStorna.PRODEJ_V_POKLADNE, DuvodStorna.CISLO_TETO_POKLADNY -> ChybaStorna.CHYBA_PROGRAMU
}

private fun ChybaVstupu.naChybuStorna() = when (this) {
    ChybaVstupu.CastkaMimoRozsah -> ChybaStorna.CASTKA_MIMO_ROZSAH
    ChybaVstupu.Doplnek -> ChybaStorna.DOPLNEK
    ChybaVstupu.SoucetPolozek -> ChybaStorna.SOUCET_POLOZEK
    else -> ChybaStorna.NEPLATNY_VSTUP
}

/** Obecné výsledky sdílené s prodejem (zařízení, čas, řada, DB, brána B-2) přes [naChybu]. */
private fun ChybaProdeje.naChybuStorna() = when (this) {
    ChybaProdeje.ZARIZENI_CEKA -> ChybaStorna.ZARIZENI_CEKA
    ChybaProdeje.TREZOR -> ChybaStorna.TREZOR
    ChybaProdeje.CAS -> ChybaStorna.CAS
    ChybaProdeje.RESTART_RADY -> ChybaStorna.RESTART_RADY
    ChybaProdeje.NENAKONFIGUROVANO -> ChybaStorna.NENAKONFIGUROVANO
    ChybaProdeje.NELZE_DOKONCIT -> ChybaStorna.NEPLATNA_DATA
    ChybaProdeje.DB_NEDOSTUPNA -> ChybaStorna.DB_NEDOSTUPNA
    ChybaProdeje.CHYBA -> ChybaStorna.CHYBA
    ChybaProdeje.PLNE_ULOZISTE -> ChybaStorna.PLNE_ULOZISTE
    ChybaProdeje.PROSTREDI_NEPOVOLENO -> ChybaStorna.PROSTREDI_NEPOVOLENO
    ChybaProdeje.CHYBA_PROGRAMU, ChybaProdeje.ZAPLACENO_PRED_RESTARTEM -> ChybaStorna.CHYBA_PROGRAMU
}

/** Co je s částkou v poli (prázdné pole = bez výtky, jen tlačítko je zakázané). */
enum class ChybaZadani { NULA, NEPLATNA, PREVYSUJE, HALERE_HOTOVE, PREVYSUJE_CAST }

/** Zadaná částka po kontrole: [castka] jen je-li platná, jinak [chyba] (nebo obojí `null` u prázdného pole). */
data class Zadani(val castka: Halere?, val chyba: ChybaZadani?)

/** Zmrazený příkaz potvrzovacího dialogu: to, co obsluha viděla, se také provede. */
data class DialogStorna(val castka: Halere, val zpusob: ZpusobVraceni)

/** Co zbývá vrátit podle způsobu původní platby (kombinovaná platba = dvě storna). */
data class KombinovaneStorno(val hotove: Halere, val prevod: Halere)

/** Zda a proč nejde stornovat. */
enum class Stornovatelnost { MOZNE, PLNE_VRACENO, NENI_PRODEJ }

sealed interface UdalostStorna {
    /** Storno vzniklo: Potvrzení nové tržby; [puvodniId] pro odkaz z varování `PuvodniOdmitnuta`. */
    data class Potvrzeni(val trzbaId: Long, val puvodniId: Long?) : UdalostStorna
}

data class StornoUiState(
    val nacitani: Boolean = true,
    val chybaNacteni: ChybaHistorie? = null,
    val poradCis: String? = null,
    val stornovatelnost: Stornovatelnost = Stornovatelnost.MOZNE,
    val zbytek: Halere = Halere(0),
    val kombinovana: KombinovaneStorno? = null,
    val vstup: String = "",
    val zpusob: ZpusobVraceni = ZpusobVraceni.HOTOVE,
    val zadani: Zadani = Zadani(null, null),
    val odmitnuta: Boolean = false,
    val dialog: DialogStorna? = null,
    val ukladam: Boolean = false,
    val nejasny: Boolean = false,
    /** Id tržby storna, které vzniklo jinde a čeká na převzetí (karta „Storno uloženo“); jinak `null`. */
    val ulozeno: Long? = null,
    val chyba: ChybaStorna? = null,
    val cas: PotvrzeniCasuUi = PotvrzeniCasuUi(),
    val nastaveniCasu: NastaveniCasuUi = NastaveniCasuUi.Zadne,
    val test: Boolean = false,
) {
    /** Tlačítko „Vrátit“: platná částka, nic neběží a není otevřený dialog. */
    val lzeVratit: Boolean
        get() = zadani.castka != null && stornovatelnost == Stornovatelnost.MOZNE && !ukladam && !nejasny &&
            ulozeno == null && dialog == null
}

/**
 * ViewModel Storna (U4, docs/36 kap. 4.2): načte detail tržby, hlídá zadání (celé Kč u hotově, haléře jen převodem),
 * po potvrzení dialogem spustí `ProdejRelace.storno` a odběratelem jeho výsledku je jen tato obrazovka. Doménu
 * nerozhoduje: pravidla storna, zbytek, číslování i EET jsou v `core`. Do logu jen id a výsledek (žádné částky).
 */
@Suppress("TooManyFunctions") // akce zadání, dialogu a operace jednoho Storna
class StornoViewModel(
    private val trzbaId: Long,
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    sestaveni: SestaveniInfo,
    spoustec: SpousteciNastaveni? = null,
    private val logger: Logger? = null,
    hodiny: () -> Long = ::epochSecondsNow,
) : ViewModel() {
    private val id = TrzbaId(trzbaId)
    private val test = sestaveni.jeTest
    private val nastaveniCasu = OvladaniNastaveniCasu(spoustec)
    private val cas = PotvrzeniCasu(relace, hodiny)

    private data class Lokalni(
        val nacitani: Boolean = true,
        val chybaNacteni: ChybaHistorie? = null,
        val detail: DetailTrzby? = null,
        val vstup: String = "",
        val zpusob: ZpusobVraceni = ZpusobVraceni.HOTOVE,
        val dialog: DialogStorna? = null,
        val chyba: ChybaStorna? = null,
        val inicializovano: Boolean = false,
        /** Id storna, které už se předalo Potvrzení (karta „uloženo“ se pro něj neukáže). */
        val predanoId: Long? = null,
    )

    private val lokalni = MutableStateFlow(Lokalni())
    private val kanal = Channel<UdalostStorna>(Channel.BUFFERED)

    /** Jednorázové události (navigace na Potvrzení). */
    val udalosti: Flow<UdalostStorna> = kanal.receiveAsFlow()

    /** Výsledek storna (spuštěného zde, nebo převzatého) se po `Hotovo` otevře na Potvrzení a po `Selhal` ukáže. */
    private var prevzit = false

    /** Storno spustila tato obrazovka (zná původní tržbu pro odkaz z Potvrzení). */
    private var vlastni = false

    /** Způsob ze zmrazeného příkazu dialogu (formulář se může během ukládání změnit); převzaté storno ho nezná. */
    private var potvrzenyZpusob: ZpusobVraceni? = null

    val uiState: StateFlow<StornoUiState> = combine(lokalni, relace.stav, cas.ui, nastaveniCasu.ui) { l, s, c, nc ->
        sestav(l, s, c, nc)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StornoUiState(test = test))

    init {
        cas.sledujZmenyHodin(viewModelScope, zdroj)
        viewModelScope.launch {
            zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged().collectLatest { j ->
                if (j == null) {
                    lokalni.update { it.copy(nacitani = false, chybaNacteni = ChybaHistorie.CEKA_NA_DB) }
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
        viewModelScope.launch {
            // hláška o času zmizí, jakmile je čas v pořádku (karta zmizela)
            cas.ui.map { it.karta == null }.distinctUntilChanged().collect { bezKarty ->
                if (bezKarty && lokalni.value.chyba == ChybaStorna.CAS) lokalni.update { it.copy(chyba = null) }
            }
        }
        viewModelScope.launch { relace.stav.collect { prevezmi(it) } }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    private suspend fun nacti(j: Jadro, ticho: Boolean) {
        if (!ticho) lokalni.update { it.copy(nacitani = true, chybaNacteni = null) }
        when (val v = j.historie.detail(id)) {
            is HistorieVysledek.Ok -> lokalni.update { l -> sDetailem(l, v.hodnota) }

            // tichá obnova nesmí po chybě zahodit už ukázaný detail
            else -> lokalni.update {
                it.copy(nacitani = false, chybaNacteni = if (ticho && it.detail != null) null else naChybu(v))
            }
        }
    }

    /** Detail se uloží; výchozí způsob a částka se nastaví jen při prvním načtení (pozdější obnova neplete zadání). */
    private fun sDetailem(l: Lokalni, d: DetailTrzby): Lokalni {
        val novy = l.copy(nacitani = false, chybaNacteni = null, detail = d)
        if (l.inicializovano) return novy
        val zpusob = vychoziZpusob(d)
        return novy.copy(inicializovano = true, zpusob = zpusob, vstup = formatVstup(vychoziCastka(d, zpusob)))
    }

    private fun sestav(l: Lokalni, s: StavProdeje, c: PotvrzeniCasuUi, nc: NastaveniCasuUi): StornoUiState {
        val d = l.detail
        val zbytek = d?.zbytekKStornu ?: Halere(0)
        val komb = d?.let { kombinovana(it) }
        return StornoUiState(
            nacitani = l.nacitani,
            chybaNacteni = l.chybaNacteni,
            poradCis = d?.radek?.poradCis,
            stornovatelnost = stornovatelnost(d),
            zbytek = zbytek,
            kombinovana = komb,
            vstup = l.vstup,
            zpusob = l.zpusob,
            zadani = zkontroluj(l.vstup, l.zpusob, zbytek, komb),
            odmitnuta = d?.stavEet is StavEetTrzby.Odmitnuta,
            dialog = l.dialog,
            ukladam = s is StavProdeje.Probiha && s.typ == TypOperace.STORNO,
            nejasny = s is StavProdeje.Nejasny && s.typ == TypOperace.STORNO,
            ulozeno = (s as? StavProdeje.Hotovo)
                ?.takeIf { it.typ == TypOperace.STORNO && !prevzit && it.trzba.id.hodnota != l.predanoId }
                ?.trzba?.id?.hodnota,
            chyba = l.chyba,
            cas = c,
            nastaveniCasu = nc,
            test = test,
        )
    }

    // --- zadání ---

    /** Pole částky: jen číslice a jeden oddělovač (číselná klávesnice vkládá i čárku). */
    fun zmenVstup(vstup: String) {
        val cisty = vstup.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_VSTUP)
        // nezměněná hodnota (pole ji po zavření dialogu hlásí znovu) hlášku o výsledku nesmaže
        lokalni.update { if (it.dialog != null || it.vstup == cisty) it else it.copy(vstup = cisty, chyba = null) }
    }

    /** Volba způsobu vrácení; částka se přepíše výchozí hodnotou pro daný způsob (hotově jen celé Kč). */
    fun zvolZpusob(zpusob: ZpusobVraceni) {
        lokalni.update { l ->
            val d = l.detail
            if (l.dialog != null || l.zpusob == zpusob || d == null) {
                l
            } else {
                l.copy(zpusob = zpusob, vstup = formatVstup(vychoziCastka(d, zpusob)), chyba = null)
            }
        }
    }

    // --- dialog a operace ---

    /** „Vrátit“: potvrzovací dialog se zmrazeným příkazem (bez PINu, docs/36 kap. 1). */
    fun vratit() {
        val st = uiState.value
        val castka = st.zadani.castka ?: return
        if (!st.lzeVratit) return
        lokalni.update {
            if (it.dialog == null) it.copy(dialog = DialogStorna(castka, st.zpusob), chyba = null) else it
        }
    }

    fun zavriDialog() = lokalni.update { it.copy(dialog = null) }

    /** Potvrzené storno; dvojí ťuk = jedno volání (dialog se odebere atomicky, `ProdejRelace` hlídá souběh). */
    fun potvrd() {
        val l = lokalni.value
        val d = l.dialog ?: return
        if (!lokalni.compareAndSet(l, l.copy(dialog = null, chyba = null))) return
        prevzit = true
        vlastni = true
        potvrzenyZpusob = d.zpusob
        if (!relace.storno(id, d.castka, d.zpusob)) {
            prevzit = false
            vlastni = false
            lokalni.update { it.copy(chyba = ChybaStorna.OBSAZENO) }
        }
    }

    fun overZnovu() = relace.overZnovu()

    /** „Otevřít potvrzení“ u storna, které vzniklo jinde (uložené cizí `Hotovo`). */
    fun otevriUlozene() {
        val ulozeno = uiState.value.ulozeno ?: return
        lokalni.update { it.copy(predanoId = ulozeno) }
        kanal.trySend(UdalostStorna.Potvrzeni(ulozeno, null))
    }

    /** Znovu načte detail po chybě čtení. */
    fun zkusitZnovu() {
        val j = jadro() ?: return
        viewModelScope.launch { nacti(j, ticho = false) }
    }

    fun zavriHlasku() = lokalni.update { it.copy(chyba = null) }

    /**
     * Výsledek operace z automatu operací. Storno, které tato obrazovka nespustila, ale které právě běží nebo čeká na
     * ověření (`Probiha`/`Nejasny`, např. po návratu na obrazovku), se převezme: „Ověřit znovu“ funguje a výsledek
     * skončí na Potvrzení (bez odkazu na původní tržbu, ten nevíme). Už uložené cizí storno ukáže karta
     * [StornoUiState.ulozeno].
     */
    private fun prevezmi(s: StavProdeje) {
        val bezi = (s as? StavProdeje.Probiha)?.typ ?: (s as? StavProdeje.Nejasny)?.typ
        if (bezi == TypOperace.STORNO) prevzit = true
        if (!prevzit) return
        val puvodni = if (vlastni) trzbaId else null
        val zpusob = if (vlastni) potvrzenyZpusob else null
        when {
            s is StavProdeje.Hotovo && s.typ == TypOperace.STORNO -> {
                prevzit = false
                vlastni = false
                lokalni.update { it.copy(predanoId = s.trzba.id.hodnota) }
                logger?.i(tag = "Storno") { "storno ok: puvodni=$trzbaId nova=${s.trzba.id.hodnota}" }
                kanal.trySend(UdalostStorna.Potvrzeni(s.trzba.id.hodnota, puvodni))
            }

            s is StavProdeje.Selhal && s.typ == TypOperace.STORNO -> {
                prevzit = false
                vlastni = false
                val chyba = s.vysledek.naChybuStorna().proZpusob(zpusob)
                logger?.w(tag = "Storno") { "storno selhalo: puvodni=$trzbaId ${s.vysledek::class.simpleName}" }
                if (s.vysledek is ProdejVysledek.NeverohodnyCas) cas.prijmi(s.vysledek)
                lokalni.update { it.copy(chyba = chyba) }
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

    /** Potvrzení času; storno se po něm **nezopakuje samo** (vrací se peníze, obsluha ho potvrdí znovu). */
    fun potvrdCas() {
        viewModelScope.launch {
            if (cas.potvrd()) lokalni.update { it.copy(chyba = null) }
        }
    }

    private companion object {
        const val MAX_VSTUP = 11
    }
}

internal fun stornovatelnost(d: DetailTrzby?): Stornovatelnost = when {
    d == null -> Stornovatelnost.MOZNE
    d.radek.typ != TypTrzby.PRODEJ -> Stornovatelnost.NENI_PRODEJ
    (d.zbytekKStornu?.hodnota ?: 0L) <= 0L -> Stornovatelnost.PLNE_VRACENO
    else -> Stornovatelnost.MOZNE
}

private fun absolutne(h: Halere) = if (h.hodnota < 0) -h.hodnota else h.hodnota

/** Zbývá vrátit hotově a převodem u kombinované platby; `null` u jednoduché platby. */
internal fun kombinovana(d: DetailTrzby): KombinovaneStorno? {
    if (d.radek.zpusob != ZpusobPlatby.KOMBINOVANA) return null
    val hotove = d.radek.hotove.hodnota - d.storna.sumOf { absolutne(it.hotove) }
    val prevod = d.radek.bezhotovostne.hodnota - d.storna.sumOf { absolutne(it.bezhotovostne) }
    return KombinovaneStorno(Halere(hotove.coerceAtLeast(0)), Halere(prevod.coerceAtLeast(0)))
}

/** Výchozí způsob podle původní platby: hotově → hotově, QR → převodem, kombinovaná → první zbývající část. */
internal fun vychoziZpusob(d: DetailTrzby): ZpusobVraceni {
    val zbyvaHotove = (kombinovana(d)?.hotove?.hodnota ?: 0L) > 0L
    val z = when (d.radek.zpusob) {
        ZpusobPlatby.HOTOVE -> ZpusobVraceni.HOTOVE
        ZpusobPlatby.BEZHOTOVOSTNE -> ZpusobVraceni.PREVOD
        ZpusobPlatby.KOMBINOVANA -> if (zbyvaHotove) ZpusobVraceni.HOTOVE else ZpusobVraceni.PREVOD
    }
    // hotově jen celé Kč: zbývá-li méně než 1 Kč, jde jen převodem
    return if (z == ZpusobVraceni.HOTOVE && vychoziCastka(d, z).hodnota == 0L) ZpusobVraceni.PREVOD else z
}

private const val HALERU_NA_KC = 100L

/** Výchozí částka: zbytek (u kombinované jen zbytek dané části); hotově zaokrouhlený dolů na celé Kč. */
internal fun vychoziCastka(d: DetailTrzby, zpusob: ZpusobVraceni): Halere {
    val zbytek = d.zbytekKStornu?.hodnota ?: 0L
    val cast = kombinovana(d)?.let { if (zpusob == ZpusobVraceni.HOTOVE) it.hotove.hodnota else it.prevod.hodnota }
    val strop = if (cast == null) zbytek else minOf(zbytek, cast)
    return Halere(if (zpusob == ZpusobVraceni.HOTOVE) strop / HALERU_NA_KC * HALERU_NA_KC else strop)
}

/** Částka do pole: „24,50“, celé Kč bez desetinné části; prázdná pro nulu. */
internal fun formatVstup(h: Halere): String {
    if (h.hodnota <= 0L) return ""
    val kc = h.hodnota / HALERU_NA_KC
    val hal = h.hodnota % HALERU_NA_KC
    return if (hal == 0L) kc.toString() else "$kc," + hal.toString().padStart(2, '0')
}

private const val MAX_KC_CIFER = 7
private const val MAX_HALERU_CIFER = 2

/** „150“, „24,50“, „24.5“ → haléře; cokoli jiného `null`. */
internal fun parsujKc(vstup: String): Halere? {
    val casti = vstup.trim().replace(',', '.').split('.')
    val kc = casti[0]
    val hal = casti.getOrElse(1) { "" }
    val platne = casti.size <= 2 && (kc.isNotEmpty() || hal.isNotEmpty()) && kc.all(Char::isDigit) &&
        hal.all(Char::isDigit) && kc.length <= MAX_KC_CIFER && hal.length <= MAX_HALERU_CIFER
    if (!platne) return null
    return Halere((kc.ifEmpty { "0" }.toLong()) * HALERU_NA_KC + hal.padEnd(MAX_HALERU_CIFER, '0').toLong())
}

/**
 * Kontrola zadání: nula, neplatný zápis, nad zbytek, haléře u hotově (docs/36 kap. 4.2 bod 3). Finální slovo má
 * `core`.
 */
internal fun zkontroluj(
    vstup: String,
    zpusob: ZpusobVraceni,
    zbytek: Halere,
    kombinovana: KombinovaneStorno? = null,
): Zadani {
    val h = parsujKc(vstup)
    val halereHotove = zpusob == ZpusobVraceni.HOTOVE && (h?.hodnota ?: 0L) % HALERU_NA_KC != 0L
    // kombinovaná platba = dvě storna: zvolená část (hotová, nebo QR) se nevrací víc, než z ní zbývá
    val cast = kombinovana?.let { if (zpusob == ZpusobVraceni.HOTOVE) it.hotove else it.prevod }
    return when {
        vstup.isBlank() -> Zadani(null, null)
        h == null -> Zadani(null, ChybaZadani.NEPLATNA)
        h.hodnota <= 0L -> Zadani(null, ChybaZadani.NULA)
        halereHotove -> Zadani(null, ChybaZadani.HALERE_HOTOVE)
        h.hodnota > zbytek.hodnota -> Zadani(null, ChybaZadani.PREVYSUJE)
        cast != null && h.hodnota > cast.hodnota -> Zadani(null, ChybaZadani.PREVYSUJE_CAST)
        else -> Zadani(h, null)
    }
}
