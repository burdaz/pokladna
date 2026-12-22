package cz.ok3nko.pokladna.uctenka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Fáze obrazovky Účtenka (docs/34 kap. 9). */
enum class FazeUctenky {
    NACITANI,

    /** DB se právě neotevírá (zavřená, obnova): dá se zkusit znovu. */
    CEKA_NA_DB,

    /** Chybí jméno nebo adresa prodejce: bez nich účtenka nevznikne. */
    PRODEJCE_CHYBI,

    /** Tržba bez položek: nejdřív popis sortimentu. */
    POPIS,

    /** Účtenka je vydaná kanálem displej a ukázaná. */
    HOTOVO,

    NENALEZENA,

    /** Chyba čtení nebo zápisu DB; dá se zkusit znovu. */
    CHYBA,

    /** Tržba má 9 999 vydání. */
    LIMIT,
}

/** Chyba při vydání PDF nebo sdílení po otevření účtenky. */
enum class ChybaVystupu {
    /** Vydání se nepodařilo zapsat ani nouzově. */
    ZAPIS,
    LIMIT,
    PRILIS_DLOUHA,
    PDF,

    /** PDF je vytvořené, sdílení nešlo spustit. */
    SDILENI,
}

/**
 * Stav obrazovky. `toString` bez popisu, účtenky a částek (do logu nikdy nepatří).
 *
 * @property dalsiPdfJeKopie už někdy vzniklo PDF (nebo bylo vydání zapsáno), další bude označené „KOPIE“
 * @property nouzove vydání se nepodařilo zaznamenat (U17); účtenka nese „KOPIE“
 * @property chybiIco prodejce nemá vyplněné IČO (docs/51 kap. 8.3): jen upozornění, účtenku neblokuje
 */
data class UctenkaUiState(
    val faze: FazeUctenky = FazeUctenky.NACITANI,
    val uctenka: Uctenka? = null,
    val popis: String = "",
    val neplatnyPopis: Boolean = false,
    val bezi: Boolean = false,
    val nouzove: Boolean = false,
    val dalsiPdfJeKopie: Boolean = false,
    val chybaVystupu: ChybaVystupu? = null,
    val chybiIco: Boolean = false,
) {
    override fun toString() = "UctenkaUiState(faze=$faze, bezi=$bezi)"
}

/**
 * ViewModel obrazovky Účtenka na žádost (docs/34 kap. 9, U5). Otevření vydá účtenku kanálem DISPLEJ právě jednou
 * za život ViewModelu (rotace ani návrat ze sdílení ho nespustí znovu); „Poslat nebo uložit PDF“ vydá kanálem PDF
 * a PDF předá do sdílení. Dvojí ťuknutí = jedno vydání. Zápis vydání se po selhání PDF ani sdílení nevrací (U23).
 *
 * Do logu nejde nic než `trzba.id` a typ chyby (popis, jméno ani částky ne), do uloženého stavu nic.
 *
 * @param texty popisky účtenky z Compose resources (v testu pevné)
 * @param sdilej předání PDF do systémového sdílení
 */
@Suppress("TooManyFunctions") // načtení, popis a PDF jsou tři kroky jednoho toku, každý s vlastními pomocnými funkcemi
class UctenkaViewModel(
    private val trzbaId: Long,
    private val zdroj: ZdrojJadra,
    private val pdf: PdfUctenky,
    private val texty: suspend () -> TextyUctenky,
    private val sdilej: suspend (String) -> Unit,
    private val logger: Logger? = null,
) : ViewModel() {
    private val id = TrzbaId(trzbaId)

    private class Podklad(val poradCis: String, val prostredi: EetEnvironment)

    private val stav = MutableStateFlow(UctenkaUiState())
    val uiState: StateFlow<UctenkaUiState> = stav.asStateFlow()

    private var podklad: Podklad? = null

    /** Popis sortimentu zadaný při prvním vydání; předává se i dalším vydáním (core ho u nich ignoruje). */
    private var popisVydani: String? = null
    private var nacitani: Job? = null
    private var cteniIca: Job? = null

    /** DISPLEJ už byl zapsán (nebo nouzově vydán): opakované načtení ho nezapisuje znovu. */
    private var displejVydan = false

    /** Sdílení právě proběhlo: tlačítko zůstane ještě chvíli vypnuté. */
    private var sdileno = false

    init {
        nacti()
        // po zabití procesu (např. během sdílení) se DB otevře až za chvíli: obrazovka se načte sama
        viewModelScope.launch {
            zdroj.stav.collect {
                if (it is StavJadra.Otevreno && stav.value.faze == FazeUctenky.CEKA_NA_DB) nacti()
            }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Načte tržbu a vydá účtenku na displej; také „Zkusit znovu“ po chybě. */
    fun nacti() {
        nacitani?.cancel()
        cteniIca?.cancel()
        stav.update { UctenkaUiState(dalsiPdfJeKopie = it.dalsiPdfJeKopie) }
        nacitani = viewModelScope.launch { zachyt { nactiPrubeh() } }
    }

    /**
     * Návrat z Nastavení › Údaje prodejce: chyběli-li údaje, účtenka se načte znovu; u vydané účtenky se jen znovu
     * zjistí, zda chybí IČO (žádné další vydání).
     */
    fun poNavratu() {
        when (stav.value.faze) {
            FazeUctenky.PRODEJCE_CHYBI -> nacti()
            FazeUctenky.HOTOVO -> jadro()?.let(::zjistiChybiIco)
            else -> Unit
        }
    }

    /** Vlastní korutina: čtení účtenku ani tlačítko PDF nezdržuje a jeho chyba znamená jen „bez upozornění“. */
    private fun zjistiChybiIco(j: Jadro) {
        cteniIca?.cancel()
        cteniIca = viewModelScope.launch {
            zachyt({ stav.update { it.copy(chybiIco = false) } }) {
                val prodejce = (j.nastaveni.prodejce() as? ProdejVysledek.Ok)?.hodnota
                stav.update { it.copy(chybiIco = prodejce != null && prodejce.ico.isNullOrBlank()) }
            }
        }
    }

    fun zmenPopis(text: String) {
        stav.update { it.copy(popis = text.take(MAX_POPIS), neplatnyPopis = false) }
    }

    /** „Zobrazit účtenku“ po zadání popisu sortimentu. */
    fun zobraz() {
        val s = stav.value
        if (s.faze != FazeUctenky.POPIS || s.bezi) return
        // jen hrubá kontrola; zakázané znaky odmítne core (`NeplatnyPopis`) a obrazovka zůstane u popisu
        val popis = s.popis.trim()
        if (popis.isEmpty() || popis.length > MAX_POPIS) {
            stav.update { it.copy(neplatnyPopis = true) }
            return
        }
        stav.update { it.copy(bezi = true) }
        viewModelScope.launch {
            try {
                zachyt {
                    val j = jadro()
                    if (j == null) nastavFazi(FazeUctenky.CEKA_NA_DB) else vydejDisplej(j, popis)
                }
            } finally {
                stav.update { it.copy(bezi = false) }
            }
        }
    }

    /** „Poslat nebo uložit PDF“. Dvojí ťuknutí spustí jedno vydání (příznak `bezi` se nastaví hned). */
    fun poslatPdf() {
        val s = stav.value
        if (s.faze != FazeUctenky.HOTOVO || s.bezi) return
        stav.update { it.copy(bezi = true, chybaVystupu = null) }
        viewModelScope.launch {
            try {
                zachyt({ chyba(ChybaVystupu.PDF) }) { pdfPrubeh() }
                if (sdileno) {
                    sdileno = false
                    // systémová nabídka se po návratu `sdilej` ještě nevykreslila: další ťuknutí by zapsalo KOPII
                    delay(PRODLEVA_PO_SDILENI_MS)
                }
            } finally {
                stav.update { it.copy(bezi = false) }
            }
        }
    }

    private suspend fun nactiPrubeh() {
        val j = jadro()
        if (j == null) {
            nastavFazi(FazeUctenky.CEKA_NA_DB)
            return
        }
        if (nactiPodklad(j)) vydejNebo(j)
    }

    /** Načte číslo dokladu a prostředí z DB; při neúspěchu nastaví fázi a vrátí `false`. */
    private suspend fun nactiPodklad(j: Jadro): Boolean {
        when (val d = j.historie.detail(id)) {
            is HistorieVysledek.Ok -> podklad = Podklad(d.hodnota.radek.poradCis, d.hodnota.prostredi)
            HistorieVysledek.NeniTrzba -> nastavFazi(FazeUctenky.NENALEZENA)
            HistorieVysledek.Zavreno -> nastavFazi(FazeUctenky.CEKA_NA_DB)
            is HistorieVysledek.DbNedostupna, is HistorieVysledek.Chyba -> nastavFazi(FazeUctenky.CHYBA)
        }
        return podklad != null && stav.value.faze == FazeUctenky.NACITANI
    }

    private suspend fun vydejNebo(j: Jadro) {
        when (val n = j.uctenky.pripravit(id, texty())) {
            is VysledekUctenky.Ok -> {
                val nahled = n.hodnota
                stav.update { it.copy(dalsiPdfJeKopie = nahled.jeKopie) }
                if (nahled.potrebaPopisu) {
                    stav.update { it.copy(faze = FazeUctenky.POPIS, popis = nahled.navrhPopisu.orEmpty()) }
                } else {
                    vydejDisplej(j, null)
                }
            }

            else -> nastavFazi(faze(n))
        }
    }

    private suspend fun vydejDisplej(j: Jadro, popis: String?) {
        if (displejVydan) return
        when (val v = j.uctenky.vydej(id, KanalUctenky.DISPLEJ, popis, texty())) {
            is VysledekUctenky.Ok -> {
                displejVydan = true
                popisVydani = popis
                stav.update {
                    it.copy(
                        faze = FazeUctenky.HOTOVO,
                        uctenka = v.hodnota.uctenka,
                        nouzove = !v.hodnota.zaznamenano,
                        neplatnyPopis = false,
                    )
                }
                zjistiChybiIco(j)
            }

            VysledekUctenky.NeplatnyPopis -> stav.update { it.copy(faze = FazeUctenky.POPIS, neplatnyPopis = true) }

            else -> nastavFazi(faze(v))
        }
    }

    private suspend fun pdfPrubeh() {
        val j = jadro()
        val p = podklad
        if (j == null || p == null) {
            chyba(ChybaVystupu.ZAPIS)
            return
        }
        val t = texty()
        when (val v = j.uctenky.vydej(id, KanalUctenky.PDF, popisVydani, t)) {
            is VysledekUctenky.Ok -> {
                val vydana = v.hodnota
                val jeKopie = !vydana.zaznamenano || stav.value.dalsiPdfJeKopie
                // U23: zápis vydání je hotový před výstupem a zůstává; další PDF je kopie, i když se tohle nepovede
                // displej ukazuje přesně to, co odešlo (stav EET i nouzové vydání se mohly od DISPLEJE změnit)
                stav.update {
                    it.copy(
                        uctenka = vydana.uctenka,
                        dalsiPdfJeKopie = it.dalsiPdfJeKopie || vydana.zaznamenano,
                        nouzove = !vydana.zaznamenano,
                    )
                }
                predejPdf(vydana, p, jeKopie, t)
            }

            VysledekUctenky.LimitVydani -> chyba(ChybaVystupu.LIMIT)

            else -> {
                logger?.w { "Účtenka: vydání PDF selhalo (trzba=$trzbaId, ${v::class.simpleName})" }
                chyba(ChybaVystupu.ZAPIS)
            }
        }
    }

    private suspend fun predejPdf(vydana: VydanaUctenka, p: Podklad, jeKopie: Boolean, t: TextyUctenky) {
        when (val r = pdf.vytvor(vydana.uctenka, p.poradCis, p.prostredi, jeKopie, vydana.poradi, t)) {
            is VysledekPdf.Ok -> zachyt({ chyba(ChybaVystupu.SDILENI) }) {
                sdilej(r.cesta)
                sdileno = true
            }

            VysledekPdf.PrilisDlouha -> chyba(ChybaVystupu.PRILIS_DLOUHA)

            is VysledekPdf.Chyba -> {
                logger?.w { "Účtenka: PDF se nevytvořilo (trzba=$trzbaId, ${r.typ})" }
                chyba(ChybaVystupu.PDF)
            }
        }
    }

    private fun chyba(c: ChybaVystupu) = stav.update { it.copy(chybaVystupu = c) }

    private fun nastavFazi(f: FazeUctenky) = stav.update { it.copy(faze = f) }

    private fun faze(v: VysledekUctenky<*>): FazeUctenky = when (v) {
        VysledekUctenky.ProdejceNenastaven -> FazeUctenky.PRODEJCE_CHYBI

        VysledekUctenky.TrzbaNeexistuje -> FazeUctenky.NENALEZENA

        VysledekUctenky.LimitVydani -> FazeUctenky.LIMIT

        VysledekUctenky.ChybiPopis -> FazeUctenky.POPIS

        is VysledekUctenky.Ok -> error("Ok není chyba")

        VysledekUctenky.NeplatnyPopis, VysledekUctenky.Soubeh, is VysledekUctenky.DbNedostupna,
        is VysledekUctenky.Chyba,
        -> {
            logger?.w { "Účtenka: ${v::class.simpleName} (trzba=$trzbaId)" }
            FazeUctenky.CHYBA
        }
    }

    /** Výjimka (mimo zrušení) skončí chybou obrazovky; do logu jen typ a `trzba.id`. */
    private suspend fun zachyt(priChybe: () -> Unit = { nastavFazi(FazeUctenky.CHYBA) }, blok: suspend () -> Unit) {
        try {
            blok()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // záměrně obecně: texty výjimek mohou nést cesty a údaje, do logu jen typ
            logger?.w { "Účtenka: výjimka (trzba=$trzbaId, ${e::class.simpleName})" }
            priChybe()
        }
    }

    private companion object {
        /** Stejný limit jako název položky (`core`, docs/34 kap. 9.1); přesné pravidlo hlídá core. */
        const val MAX_POPIS = 100

        /** Po úspěšném sdílení zůstane „Poslat nebo uložit PDF“ vypnuté (náhodné ťuknutí těsně po návratu). */
        const val PRODLEVA_PO_SDILENI_MS = 1_500L
    }
}
