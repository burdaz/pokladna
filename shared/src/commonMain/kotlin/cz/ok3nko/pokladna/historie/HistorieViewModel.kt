package cz.ok3nko.pokladna.historie

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.historie.FiltrHistorie
import cz.ok3nko.pokladna.core.historie.FiltrStavu
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.historie.KurzorHistorie
import cz.ok3nko.pokladna.core.historie.MAX_LIMIT
import cz.ok3nko.pokladna.core.historie.RadekHistorie
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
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
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

/** Čipy filtru (docs/36 kap. 2.3); „Storna“ = `FiltrHistorie(typ = STORNO)`. */
@Serializable
enum class ChipHistorie {
    VSE,
    CEKA,
    ODMITNUTO,
    PRIJATO,
    STORNA,
    ;

    fun filtr(): FiltrHistorie = when (this) {
        VSE -> FiltrHistorie()
        CEKA -> FiltrHistorie(stav = FiltrStavu.CEKA)
        ODMITNUTO -> FiltrHistorie(stav = FiltrStavu.ODMITNUTO)
        PRIJATO -> FiltrHistorie(stav = FiltrStavu.PRIJATO)
        STORNA -> FiltrHistorie(typ = TypTrzby.STORNO)
    }
}

/** Proč seznam/detail nejde ukázat. */
enum class ChybaHistorie {
    /** DB zavřená: čeká se na znovuotevření, bez tlačítka. */
    CEKA_NA_DB,

    /** `DbNedostupna`, `Chyba`: Zkusit znovu. */
    CHYBA,

    /** Detail: tržba neexistuje. */
    NENALEZENO,
}

/** Jednorázová zpráva po akci. */
sealed interface ZpravaHistorie {
    data class VseZarazeno(val pocet: Int) : ZpravaHistorie

    data object NicKZarazeni : ZpravaHistorie

    data object ZarazeniSelhalo : ZpravaHistorie

    /** `Chyba` po commitu: [pocet] tržeb už je zařazeno (skutečný počet z `core`), zásah ale skončil chybou. */
    data class ZarazeniCastecne(val pocet: Int) : ZpravaHistorie

    data object BlokaceUvolnena : ZpravaHistorie

    data object UvolneniSelhalo : ZpravaHistorie
}

data class HistorieUiState(
    val chip: ChipHistorie = ChipHistorie.VSE,
    val radky: List<RadekHistorie> = emptyList(),
    /** První načtení (nebo změna filtru) bez dat. */
    val nacitani: Boolean = true,
    val nacitaniDalsi: Boolean = false,
    val maDalsi: Boolean = false,
    val chyba: ChybaHistorie? = null,
    /** Počet odmítnutých z fronty (tlačítko „Zařadit znovu všechny“). */
    val odmitnute: Int = 0,
    val blokaceSystemova: Boolean = false,
    /** Blokace `EIC` (kód 6): karta stejně jako u `SYSTEMOVA`. */
    val blokaceEic: Boolean = false,
    /** Fronta má jakoukoli blokaci: zprávy o zařazení varují, že se neodesílá. */
    val zablokovano: Boolean = false,
    val dialogVse: Boolean = false,
    val bezi: Boolean = false,
    val zprava: ZpravaHistorie? = null,
    val test: Boolean = false,
)

/**
 * ViewModel Historie: seznam od nejnovější s kurzorem, filtr čipy, hromadné zařazení odmítnutých a uvolnění
 * blokace `SYSTEMOVA`. Doménu nerozhoduje; UI nikdy nečeká na EET.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // akce seznamu, načítání a zásahů jedné obrazovky
class HistorieViewModel(private val zdroj: ZdrojJadra, pocatecni: ChipHistorie, sestaveni: SestaveniInfo) :
    ViewModel() {
    private val test = sestaveni.jeLadici

    private data class Seznam(
        val chip: ChipHistorie,
        val radky: List<RadekHistorie> = emptyList(),
        val nacitani: Boolean = true,
        val nacitaniDalsi: Boolean = false,
        val kurzor: KurzorHistorie? = null,
        val chyba: ChybaHistorie? = null,
    )

    private val seznam = MutableStateFlow(Seznam(pocatecni))
    private val dialogVse = MutableStateFlow(false)
    private val bezi = MutableStateFlow(false)
    private val zprava = MutableStateFlow<ZpravaHistorie?>(null)

    /** Jediné běžící načítání (první stránka, tichá obnova, doplnění); nové předchozí zruší. */
    private var nacitaniJob: Job? = null

    /** Generace načítání: výsledek zrušeného nebo předběhnutého načítání se nikdy nepoužije. */
    private var generace = 0

    private class Fronta(val odmitnute: Int, val systemova: Boolean, val eic: Boolean, val zablokovano: Boolean)

    private val jadroFlow: Flow<Jadro?> = zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged()

    private val fronta: Flow<Fronta> = jadroFlow.flatMapLatest { j ->
        j?.fronta?.stav?.map {
            Fronta(it.odmitnute, Blokace.SYSTEMOVA in it.blokace, Blokace.EIC in it.blokace, it.blokace.isNotEmpty())
        } ?: flowOf(Fronta(0, false, false, false))
    }

    val uiState: StateFlow<HistorieUiState> = combine(seznam, fronta, dialogVse, bezi, zprava) { s, f, d, b, z ->
        HistorieUiState(
            chip = s.chip,
            radky = s.radky,
            nacitani = s.nacitani,
            nacitaniDalsi = s.nacitaniDalsi,
            maDalsi = s.kurzor != null,
            chyba = s.chyba,
            odmitnute = f.odmitnute,
            blokaceSystemova = f.systemova,
            blokaceEic = f.eic,
            zablokovano = f.zablokovano,
            dialogVse = d,
            bezi = b,
            zprava = z,
            test = test,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, HistorieUiState(chip = pocatecni, test = test))

    init {
        viewModelScope.launch {
            jadroFlow.collectLatest { j ->
                if (j == null) {
                    zrusNacitani()
                    seznam.update { Seznam(it.chip, chyba = ChybaHistorie.CEKA_NA_DB, nacitani = false) }
                } else {
                    // `zmeny` vydá první hodnotu hned (to je první načtení, s blikáním), pak při každé změně
                    // (tichá obnova); po zavření DB tok skončí a čeká se na novou instanci jádra
                    var prvni = true
                    j.historie.zmeny.collect {
                        spustPrvni(j, ticho = !prvni)
                        prvni = false
                    }
                }
            }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Zruší běžící načítání a zneplatní jeho výsledek. */
    private fun zrusNacitani(): Int {
        nacitaniJob?.cancel()
        return ++generace
    }

    /** První stránka (nebo tichá obnova); předchozí načítání zruší, takže běží nejvýš jedno. */
    private fun spustPrvni(j: Jadro, ticho: Boolean) {
        val g = zrusNacitani()
        nacitaniJob = viewModelScope.launch { nactiPrvni(j, ticho, g) }
    }

    /**
     * Tichá obnova (po `zmeny`) nevrací na 1. stránku: načte `max(LIMIT, dosud načteno)` řádků (nejvýš `MAX_LIMIT`),
     * takže doplněné stránky zůstanou. Chyba tiché obnovy načtené řádky nesmaže.
     */
    private suspend fun nactiPrvni(j: Jadro, ticho: Boolean, g: Int) {
        val pred = seznam.value
        if (!ticho) seznam.value = Seznam(pred.chip)
        val limit = if (ticho) pred.radky.size.coerceIn(LIMIT, MAX_LIMIT) else LIMIT
        val v = j.historie.seznam(pred.chip.filtr(), null, limit)
        // zrušené nebo předběhnuté načítání, nebo mezitím jiný filtr: výsledek se zahodí
        if (g != generace || seznam.value.chip != pred.chip) return
        seznam.value = when {
            v is HistorieVysledek.Ok ->
                Seznam(pred.chip, v.hodnota.polozky, nacitani = false, kurzor = v.hodnota.dalsi)

            ticho && seznam.value.radky.isNotEmpty() -> seznam.value.copy(nacitani = false, nacitaniDalsi = false)

            else -> Seznam(pred.chip, nacitani = false, chyba = naChybu(v))
        }
    }

    fun zmenChip(chip: ChipHistorie) {
        if (seznam.value.chip == chip) return
        val j = jadro()
        zrusNacitani()
        seznam.value = Seznam(chip)
        if (j == null) {
            seznam.value = Seznam(chip, chyba = ChybaHistorie.CEKA_NA_DB, nacitani = false)
            return
        }
        spustPrvni(j, ticho = true)
    }

    /** „Zkusit znovu“ po chybě čtení. */
    fun zkusitZnovu() {
        val j = jadro() ?: return
        spustPrvni(j, ticho = false)
    }

    /** Další stránka (kurzor); jedno načítání najednou. */
    fun dalsiStranka() {
        val s = seznam.value
        val kurzor = s.kurzor
        val j = jadro()
        val zaneprazdneno = s.nacitani || s.nacitaniDalsi || s.chyba != null || nacitaniJob?.isActive == true
        if (kurzor == null || j == null || zaneprazdneno) return
        seznam.value = Seznam(s.chip, s.radky, nacitani = false, nacitaniDalsi = true, kurzor = kurzor)
        val g = zrusNacitani()
        nacitaniJob = viewModelScope.launch {
            val v = j.historie.seznam(s.chip.filtr(), kurzor, LIMIT)
            val akt = seznam.value
            // zrušené načítání, jiný filtr, nebo se seznam mezitím změnil (obnova): doplnění se nepřipojí
            if (g != generace || akt.chip != s.chip || akt.kurzor != kurzor) return@launch
            seznam.value = when (v) {
                is HistorieVysledek.Ok -> {
                    val znama = akt.radky.mapTo(HashSet()) { it.id }
                    Seznam(
                        s.chip,
                        akt.radky + v.hodnota.polozky.filter { it.id !in znama },
                        nacitani = false,
                        kurzor = v.hodnota.dalsi,
                    )
                }

                // chyba při doplnění: zachovat načtené, kurzor ponechat, další pokus znovu posunem
                else -> Seznam(s.chip, akt.radky, nacitani = false, kurzor = kurzor)
            }
        }
    }

    fun otevriDialogVse() {
        if (uiState.value.odmitnute > 0 && !bezi.value) dialogVse.value = true
    }

    fun zavriDialogVse() {
        dialogVse.value = false
    }

    /** Potvrzení hromadného zařazení; dvojí ťuk = jedno volání. */
    fun potvrditVse() {
        dialogVse.value = false
        val j = jadro() ?: return
        if (!bezi.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val v = j.historie.znovuZaraditVse()
                zprava.value = when (v.vysledek) {
                    ZasahVysledek.Ok -> ZpravaHistorie.VseZarazeno(v.pocet)
                    ZasahVysledek.NeniCo -> ZpravaHistorie.NicKZarazeni
                    else -> chybaZarazeni(v.pocet)
                }
            } finally {
                bezi.value = false
            }
        }
    }

    /** Uvolnění blokace (v Historii `SYSTEMOVA` a `EIC`); globální zásah, potvrzení řeší dialog v UI. */
    fun uvolnitBlokaci(b: Blokace) {
        val j = jadro() ?: return
        if (!bezi.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                zprava.value = when (j.historie.uvolnitBlokaci(b)) {
                    ZasahVysledek.Ok -> ZpravaHistorie.BlokaceUvolnena
                    ZasahVysledek.NeniCo -> ZpravaHistorie.BlokaceUvolnena
                    else -> ZpravaHistorie.UvolneniSelhalo
                }
            } finally {
                bezi.value = false
            }
        }
    }

    fun zavriZpravu() {
        zprava.value = null
    }

    private companion object {
        const val LIMIT = 30
    }
}

/** Zásah skončil chybou: po commitu už je [pocet] tržeb zařazeno (skutečný počet z `core`), jinak nic. */
private fun chybaZarazeni(pocet: Int): ZpravaHistorie =
    if (pocet > 0) ZpravaHistorie.ZarazeniCastecne(pocet) else ZpravaHistorie.ZarazeniSelhalo

internal fun naChybu(v: HistorieVysledek<*>): ChybaHistorie = when (v) {
    HistorieVysledek.Zavreno -> ChybaHistorie.CEKA_NA_DB
    HistorieVysledek.NeniTrzba -> ChybaHistorie.NENALEZENO
    is HistorieVysledek.DbNedostupna, is HistorieVysledek.Chyba, is HistorieVysledek.Ok -> ChybaHistorie.CHYBA
}
