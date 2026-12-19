package cz.ok3nko.pokladna.uzaverka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

enum class ZalozkaUzaverky { SMENA, DNES }

/** `NACITA` = první návrh (včetně doslání tržeb), `UZAVIRA` = běží `uzavri`, `HOTOVO` = uzávěrka uložena. */
enum class FazeUzaverky { NACITA, NAVRH, UZAVIRA, HOTOVO }

/** Proč návrh nebo přehled nejde načíst. */
enum class ChybaNacteni { CEKA_NA_DB, CHYBA, JEN_OVERENI }

/** Jednorázové hlášky nad obsahem (docs/40 kap. 3.4). */
sealed interface HlaskaUzaverky {
    data class OtevrenaRezervace(val poradCis: String) : HlaskaUzaverky

    data object Neaktualni : HlaskaUzaverky

    data object Neulozena : HlaskaUzaverky

    data object JenOvereni : HlaskaUzaverky
}

/** Čas poslední uzávěrky pro hlavičku: [Nacita] = zatím neznámý, [Zadna] = „Od začátku evidence“. */
sealed interface PredchoziUzaverka {
    data object Nenacteno : PredchoziUzaverka

    data object Zadna : PredchoziUzaverka

    data class Cas(val vytvoreno: Long) : PredchoziUzaverka
}

data class UzaverkaUiState(
    val zalozka: ZalozkaUzaverky = ZalozkaUzaverky.SMENA,
    val faze: FazeUzaverky = FazeUzaverky.NACITA,
    val navrh: NavrhUzaverky? = null,
    val predchozi: PredchoziUzaverka = PredchoziUzaverka.Nenacteno,
    val chyba: ChybaNacteni? = null,
    val dnes: SouhrnTrzeb? = null,
    val dnesNacita: Boolean = false,
    val chybaDnes: Boolean = false,
    val pocatek: String = "",
    val konec: String = "",
    val chybaPocatek: ChybaHotovosti? = null,
    val chybaKonec: ChybaHotovosti? = null,
    /** Konec minus očekávaná hotovost, jsou-li vyplněná obě pole a platná; jinak `null`. */
    val rozdil: Halere? = null,
    val dialog: Boolean = false,
    val hlaska: HlaskaUzaverky? = null,
    /** Načítání bez doslání (`navrh(0.seconds)`): text „Načítám součty…“ místo „Připravuji uzávěrku…“. */
    val limitNula: Boolean = false,
)

sealed interface UdalostUzaverky {
    /** Uzávěrka uložena: Detail s pruhem „Uzávěrka uložena“. */
    data class Ulozena(val id: Long) : UdalostUzaverky
}

/**
 * ViewModel Uzávěrky (docs/40 kap. 3): návrh směny nebo přehled dne, nepovinná hotovost, potvrzení a uložení.
 * `uzavri` běží v aplikačním scope (odchod z obrazovky ho nezruší); doménu nerozhoduje, součty a rozdíl počítá `core`.
 * Do logu jde jen typ výsledku a id uzávěrky, nikdy částky.
 */
@Suppress("TooManyFunctions") // akce jedné obrazovky
class UzaverkaViewModel(
    private val zdroj: ZdrojJadra,
    private val aplikace: CoroutineScope,
    private val logger: Logger? = null,
    private val ted: () -> Long = { epochSecondsNow() },
) : ViewModel() {
    private val stav = MutableStateFlow(UzaverkaUiState())
    val uiState: StateFlow<UzaverkaUiState> = stav.asStateFlow()

    private val kanal = Channel<UdalostUzaverky>(Channel.BUFFERED)
    val udalosti: Flow<UdalostUzaverky> = kanal.receiveAsFlow()

    private var navrhJob: Job? = null
    private var dnesJob: Job? = null

    /** Počátek se předvyplní z návrhu jen do první úpravy uživatelem. */
    private var pocatekUpraven = false

    /** Už jednou proběhl návrh: opakované načtení nečeká na doslání (`navrh(0.seconds)`). */
    private var navrhJizByl = false

    private val jadroFlow: Flow<Jadro?> = zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged()

    init {
        viewModelScope.launch {
            jadroFlow.collectLatest { j ->
                if (j == null) {
                    // CEKA_NA_DB platí jen do otevření DB; už načtený návrh zůstává
                    stav.update {
                        val bezNavrhu = it.copy(faze = FazeUzaverky.NAVRH, chyba = ChybaNacteni.CEKA_NA_DB)
                        if (it.navrh == null) bezNavrhu else it
                    }
                } else {
                    if (stav.value.zalozka == ZalozkaUzaverky.DNES) nactiDnesAsync()
                    nactiNavrhAsync(if (navrhJizByl) 0.seconds else null)
                }
            }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    // --- načtení ---

    private fun nactiNavrh(limit: Duration?) {
        navrhJob?.cancel()
        navrhJob = viewModelScope.launch { nactiNavrhAsync(limit) }
    }

    /**
     * Návrat na obrazovku (např. z QR platby nebo ze Stavu EET): obnoví návrh bez doslání, zadané hotovosti zůstanou;
     * v záložce Dnes znovu načte přehled. Při běžícím ukládání nic.
     */
    fun priNavratu() {
        val s = stav.value
        if (s.zalozka == ZalozkaUzaverky.DNES) {
            nactiDnes()
        } else if (s.faze == FazeUzaverky.NAVRH) {
            nactiNavrh(0.seconds)
        }
    }

    /**
     * Načte návrh (a čas poslední uzávěrky); po načtení je fáze vždy `NAVRH`. Selhání = `navrh = null` a
     * [UzaverkaUiState.chyba] (zadané hotovosti zůstávají).
     */
    private suspend fun nactiNavrhAsync(limit: Duration?) {
        val j = jadro()
        if (j == null) {
            stav.update { it.copy(faze = FazeUzaverky.NAVRH, navrh = null, chyba = ChybaNacteni.CEKA_NA_DB) }
            return
        }
        stav.update { it.copy(faze = FazeUzaverky.NACITA, chyba = null, limitNula = limit == 0.seconds) }
        when (val v = bezpecne(logger, "navrh") { j.uzaverky.navrh(limit) }) {
            is UzaverkaVysledek.Ok -> {
                navrhJizByl = true
                val predchozi = nactiPredchozi(j)
                stav.update { s ->
                    // rezervace se mezitím mohla vyřešit: stará hláška po úspěšném obnovení zmizí
                    val hlaska = if (s.hlaska is HlaskaUzaverky.OtevrenaRezervace) null else s.hlaska
                    val s2 = s.copy(
                        faze = FazeUzaverky.NAVRH,
                        navrh = v.hodnota,
                        chyba = null,
                        predchozi = predchozi,
                        hlaska = hlaska,
                    )
                    val predvyplneno = v.hodnota.navrhPocatku?.takeIf { it.hodnota % HALERU_NA_KC == 0L }
                    val s3 = if (!pocatekUpraven && predvyplneno != null) {
                        s2.copy(pocatek = (predvyplneno.hodnota / HALERU_NA_KC).toString())
                    } else {
                        s2
                    }
                    prepocti(s3)
                }
            }

            else -> stav.update {
                prepocti(it.copy(faze = FazeUzaverky.NAVRH, navrh = null, chyba = naChybuNacteni(v)))
            }
        }
    }

    private suspend fun nactiPredchozi(j: Jadro): PredchoziUzaverka =
        when (val p = bezpecne(logger, "seznam") { j.uzaverky.seznam(null, 1) }) {
            is UzaverkaVysledek.Ok ->
                p.hodnota.firstOrNull()?.let { PredchoziUzaverka.Cas(it.vytvoreno) } ?: PredchoziUzaverka.Zadna

            else -> PredchoziUzaverka.Nenacteno
        }

    private fun nactiDnes() {
        dnesJob?.cancel()
        dnesJob = viewModelScope.launch { nactiDnesAsync() }
    }

    private suspend fun nactiDnesAsync() {
        stav.update { it.copy(dnesNacita = true, chybaDnes = false) }
        val j = jadro()
        val v = if (j == null) null else bezpecne(logger, "prehledDne") { j.uzaverky.prehledDne(ted()) }
        stav.update {
            if (v is UzaverkaVysledek.Ok) {
                it.copy(dnes = v.hodnota, dnesNacita = false)
            } else {
                it.copy(dnes = null, dnesNacita = false, chybaDnes = true)
            }
        }
    }

    fun zmenZalozku(zalozka: ZalozkaUzaverky) {
        if (stav.value.zalozka == zalozka) return
        stav.update { it.copy(zalozka = zalozka, dialog = false) }
        if (zalozka == ZalozkaUzaverky.DNES) nactiDnes()
    }

    /** „Zkusit znovu“ po chybě načtení v aktivní záložce. */
    fun zkusitZnovu() {
        if (stav.value.zalozka == ZalozkaUzaverky.DNES) {
            nactiDnes()
        } else {
            nactiNavrh(if (navrhJizByl) 0.seconds else null)
        }
    }

    // --- hotovost ---

    fun zmenPocatek(text: String) {
        pocatekUpraven = true
        stav.update { prepocti(it.copy(pocatek = text, hlaska = null)) }
    }

    fun zmenKonec(text: String) {
        stav.update { prepocti(it.copy(konec = text, hlaska = null)) }
    }

    private fun prepocti(s: UzaverkaUiState): UzaverkaUiState {
        val p = parsujHotovost(s.pocatek)
        val k = parsujHotovost(s.konec)
        val rozdil = if (p is Hotovost.Ok && k is Hotovost.Ok && s.navrh != null) {
            Halere(k.halere.hodnota - s.navrh.souhrn.ocekavanaHotovost(p.halere).hodnota)
        } else {
            null
        }
        return s.copy(
            chybaPocatek = (p as? Hotovost.Chyba)?.duvod,
            chybaKonec = (k as? Hotovost.Chyba)?.duvod,
            rozdil = rozdil,
        )
    }

    // --- uzavření ---

    /** Tlačítko „Uzavřít směnu“: ověří zadání a otevře potvrzovací dialog (nic se neukládá). */
    fun otevriDialog() {
        stav.update { s ->
            val vyplneno = s.navrh != null && s.faze == FazeUzaverky.NAVRH && s.zalozka == ZalozkaUzaverky.SMENA
            val platne = s.chybaPocatek == null && s.chybaKonec == null
            if (vyplneno && platne) s.copy(dialog = true, hlaska = null) else s
        }
    }

    fun zavriDialog() {
        stav.update { it.copy(dialog = false) }
    }

    fun zavriHlasku() {
        stav.update { it.copy(hlaska = null) }
    }

    /** Potvrzení dialogu; dvojí ťuk = jedno volání `uzavri`. */
    fun potvrdUzavreni() {
        var navrh: NavrhUzaverky? = null
        var pocatek: Halere? = null
        var konec: Halere? = null
        stav.update { s ->
            navrh = null
            val pripraveno = s.dialog && s.chybaPocatek == null && s.chybaKonec == null
            if (s.faze == FazeUzaverky.NAVRH && pripraveno && s.navrh != null) {
                navrh = s.navrh
                pocatek = (parsujHotovost(s.pocatek) as? Hotovost.Ok)?.halere
                konec = (parsujHotovost(s.konec) as? Hotovost.Ok)?.halere
                s.copy(faze = FazeUzaverky.UZAVIRA, dialog = false, hlaska = null)
            } else {
                s.copy(dialog = false)
            }
        }
        val n = navrh ?: return
        val j = jadro()
        if (j == null) {
            stav.update { it.copy(faze = FazeUzaverky.NAVRH, hlaska = HlaskaUzaverky.Neulozena) }
            return
        }
        // aplikační scope: odchod z obrazovky operaci nezruší (zápis je jedna transakce, rollback při chybě)
        aplikace.launch {
            zpracuj(bezpecne(logger, "uzavri") { j.uzaverky.uzavri(n, pocatek, konec) })
        }
    }

    private suspend fun zpracuj(v: UzaverkaVysledek<Uzaverka>) {
        logger?.i { "uzavreni vysledek=${typVysledku(v)}" }
        when (v) {
            is UzaverkaVysledek.Ok -> {
                stav.update { it.copy(faze = FazeUzaverky.HOTOVO) }
                kanal.trySend(UdalostUzaverky.Ulozena(v.hodnota.id))
            }

            is UzaverkaVysledek.OtevrenaRezervace ->
                stav.update {
                    it.copy(faze = FazeUzaverky.NAVRH, hlaska = HlaskaUzaverky.OtevrenaRezervace(v.poradCis))
                }

            UzaverkaVysledek.Neaktualni -> znovuNacti(HlaskaUzaverky.Neaktualni)

            is UzaverkaVysledek.NeplatnyVstup ->
                stav.update {
                    it.copy(
                        faze = FazeUzaverky.NAVRH,
                        chybaPocatek = if ("hotovostPocatek" in v.pole) ChybaHotovosti.NEPLATNA else it.chybaPocatek,
                        chybaKonec = if ("hotovostKonec" in v.pole) ChybaHotovosti.NEPLATNA else it.chybaKonec,
                    )
                }

            UzaverkaVysledek.JenOvereni ->
                stav.update { it.copy(faze = FazeUzaverky.NAVRH, hlaska = HlaskaUzaverky.JenOvereni) }

            is UzaverkaVysledek.DbNedostupna, is UzaverkaVysledek.Chyba -> znovuNacti(HlaskaUzaverky.Neulozena)
        }
    }

    /** Hláška a nový návrh bez doslání (`navrh(0.seconds)`); zadané hotovosti zůstávají. */
    private suspend fun znovuNacti(hlaska: HlaskaUzaverky) {
        stav.update { it.copy(faze = FazeUzaverky.NACITA, hlaska = hlaska) }
        nactiNavrhAsync(0.seconds)
    }

    private companion object {
        const val HALERU_NA_KC = 100L
    }
}

private fun naChybuNacteni(v: UzaverkaVysledek<*>): ChybaNacteni = when (v) {
    UzaverkaVysledek.JenOvereni -> ChybaNacteni.JEN_OVERENI
    is UzaverkaVysledek.DbNedostupna -> ChybaNacteni.CEKA_NA_DB
    else -> ChybaNacteni.CHYBA
}

/** Jen typ výsledku a id uzávěrky: žádné částky, čísla dokladů ani texty chyb. */
private fun typVysledku(v: UzaverkaVysledek<Uzaverka>): String = when (v) {
    is UzaverkaVysledek.Ok -> "Ok id=${v.hodnota.id}"
    is UzaverkaVysledek.OtevrenaRezervace -> "OtevrenaRezervace"
    UzaverkaVysledek.Neaktualni -> "Neaktualni"
    is UzaverkaVysledek.NeplatnyVstup -> "NeplatnyVstup"
    UzaverkaVysledek.JenOvereni -> "JenOvereni"
    is UzaverkaVysledek.DbNedostupna -> "DbNedostupna"
    is UzaverkaVysledek.Chyba -> "Chyba"
}
