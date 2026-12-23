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
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.printing.StavTisku
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.ZadaniTisku
import cz.ok3nko.pokladna.printing.pominula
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

    /** PDF je vytvořené, systémový tisk nešel spustit. */
    SYSTEMOVY_TISK,
}

/**
 * Stav obrazovky. `toString` bez popisu, účtenky a částek (do logu nikdy nepatří).
 *
 * @property dalsiVydaniJeKopie už bylo zapsáno vydání (PDF nebo tisk), další bude označené „KOPIE“
 * @property nouzove vydání se nepodařilo zaznamenat (U17); účtenka nese „KOPIE“
 * @property chybiIco prodejce nemá vyplněné IČO (docs/51 kap. 8.3): jen upozornění, účtenku neblokuje
 * @property systemovyTisk PDF čeká na předání systémovému tisku (obrazovka ho předá a ohlásí `predano`)
 */
data class UctenkaUiState(
    val faze: FazeUctenky = FazeUctenky.NACITANI,
    val uctenka: Uctenka? = null,
    val popis: String = "",
    val neplatnyPopis: Boolean = false,
    val bezi: Boolean = false,
    val nouzove: Boolean = false,
    val dalsiVydaniJeKopie: Boolean = false,
    val chybaVystupu: ChybaVystupu? = null,
    val tisk: TiskUctenky = TiskUctenky(),
    val chybiIco: Boolean = false,
    val systemovyTisk: PdfKTisku? = null,
) {
    /**
     * „Bude označeno KOPIE“: ne během tisku (může vyjíždět originál) a ne podruhé vedle chyby nebo varování, které to
     * už říká.
     */
    val upozornitNaKopii: Boolean
        get() = dalsiVydaniJeKopie && !tisk.tiskne &&
            (tisk.prubeh as? PrubehUctenky.Chyba)?.vydaniZapsano != true &&
            (tisk.prubeh as? PrubehUctenky.Hotovo)?.nepotvrzenyKonec != true

    override fun toString() = "UctenkaUiState(faze=$faze, bezi=$bezi)"
}

/**
 * ViewModel obrazovky Účtenka na žádost (docs/34 kap. 9, U5). Otevření vydá účtenku kanálem DISPLEJ právě jednou
 * za život ViewModelu (rotace ani návrat ze sdílení ho nespustí znovu); „Poslat nebo uložit PDF“ vydá kanálem PDF
 * a PDF předá do sdílení. Dvojí ťuknutí = jedno vydání. Zápis vydání se po selhání PDF ani sdílení nevrací (U23).
 *
 * „Vytisknout přes systém…“ (docs/47 kap. 5.4) vydá kanálem TISK stejně jako PDF (zápis před předáním, U23), z výsledku
 * vytvoří nové PDF a nabídne ho obrazovce k předání systému ([UctenkaUiState.systemovyTisk]).
 *
 * „Vytisknout“ (docs/47 kap. 8) jen zadá úlohu `TiskovaSluzba`: vydání kanálem TISK zapisuje ona, ViewModel pro tisk
 * `vydej` nevolá. Úloha běží v procesu i po opuštění obrazovky; ze stavu služby se bere jen stav této tržby (K1),
 * takže nový ViewModel téže tržby převezme běžící i koncový stav.
 *
 * Do logu nejde nic než `trzba.id` a typ chyby (popis, jméno ani částky ne), do uloženého stavu nic.
 *
 * @param texty popisky účtenky z Compose resources (v testu pevné)
 * @param sdilej předání PDF do systémového sdílení
 * @param tisk `null` = platforma tisk neumí
 * @param nactiPdf přečte hotové PDF pro systémový tisk (`null` = systémový tisk se nenabízí)
 */
@Suppress("TooManyFunctions", "LongParameterList") // kroky jednoho toku: načtení, popis, PDF a tisk
class UctenkaViewModel(
    private val trzbaId: Long,
    private val zdroj: ZdrojJadra,
    private val pdf: PdfUctenky,
    private val texty: suspend () -> TextyUctenky,
    private val sdilej: suspend (String) -> Unit,
    private val logger: Logger? = null,
    private val tisk: TiskPlatformy? = null,
    private val nactiPdf: (suspend (String) -> ByteArray)? = null,
) : ViewModel() {
    private val id = TrzbaId(trzbaId)

    private class Podklad(val poradCis: String, val prostredi: EetEnvironment)

    private val stav = MutableStateFlow(
        UctenkaUiState(
            tisk = TiskUctenky(
                if (tisk == null) DostupnostTisku.NEPODPOROVANO else DostupnostTisku.BEZ_OVERENE,
            ),
        ),
    )
    val uiState: StateFlow<UctenkaUiState> = stav.asStateFlow()

    private var podklad: Podklad? = null

    /** Popis sortimentu zadaný při prvním vydání; předává se i dalším vydáním (core ho u nich ignoruje). */
    private var popisVydani: String? = null
    private var nacitani: Job? = null
    private var cteniTiskarny: Job? = null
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
        if (tisk != null) {
            viewModelScope.launch { tisk.sluzba.stav.collect(::naStavTisku) }
            nactiTiskarnu()
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Načte tržbu a vydá účtenku na displej; také „Zkusit znovu“ po chybě. */
    fun nacti() {
        nacitani?.cancel()
        cteniIca?.cancel()
        stav.update {
            // varování patří i k výsledku tisku, který se zobrazuje dál
            val nouzovyTisk = it.nouzove && it.tisk.prubeh != PrubehUctenky.Nic
            UctenkaUiState(dalsiVydaniJeKopie = it.dalsiVydaniJeKopie, tisk = it.tisk, nouzove = nouzovyTisk)
        }
        nacitani = viewModelScope.launch { zachyt { nactiPrubeh() } }
    }

    /**
     * Návrat z Nastavení › Údaje prodejce: chyběli-li údaje, účtenka se načte znovu; u vydané účtenky se jen znovu
     * zjistí, zda chybí IČO (žádné další vydání). Tiskárna se čte vždy.
     */
    fun poNavratu() {
        nactiTiskarnu()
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

    /** „Vytisknout“. Dvojí ťuknutí = jedna úloha (průběh se nastaví hned). */
    fun vytiskni() {
        val sluzba = tisk?.sluzba ?: return
        val s = stav.value
        if (s.faze == FazeUctenky.HOTOVO && !s.bezi && !s.tisk.tiskne) {
            s.uctenka?.let { zadejTisk(sluzba, ZadaniTisku.Uctenka(id, popisVydani, it)) }
        }
    }

    private fun zadejTisk(sluzba: TiskovaSluzba, zadani: ZadaniTisku.Uctenka) {
        stav.update { it.copy(chybaVystupu = null) }
        nastavPrubeh(PrubehUctenky.Pripojovani)
        // jiná úloha běží, nebo právě skončila (pak se průběh jen vrátí na začátek)
        if (!sluzba.tiskni(zadani)) naStavTisku(sluzba.stav.value)
    }

    fun zrusTisk() {
        if (stav.value.tisk.tiskne) tisk?.sluzba?.zrus()
    }

    public override fun onCleared() = potvrdVlastniTisk()

    private fun nactiTiskarnu() {
        val t = tisk ?: return
        cteniTiskarny?.cancel()
        cteniTiskarny = viewModelScope.launch {
            if (!prectiTiskarnu(t)) {
                // Nastavení › Tiskárna vrací nepotvrzené zrychlení až po svém zavření, tedy i po tomto čtení
                delay(DRUHE_CTENI_TISKARNY_MS)
                prectiTiskarnu(t)
            }
        }
    }

    /** `true` = tiskárna je ověřená. */
    private suspend fun prectiTiskarnu(t: TiskPlatformy): Boolean {
        var overena = false
        zachyt({ }) { overena = t.uloziste.nacti()?.overeno == true }
        stav.update { s ->
            // po zkušebním tisku v Nastavení už hláška o chybějící nebo neověřené tiskárně neplatí
            val zastarala = overena && (s.tisk.prubeh as? PrubehUctenky.Chyba)?.druh in CHYBY_NASTAVENI
            val prubeh = if (zastarala) PrubehUctenky.Nic else s.tisk.prubeh
            val dostupnost = if (overena) DostupnostTisku.OVERENA else DostupnostTisku.BEZ_OVERENE
            s.copy(tisk = TiskUctenky(dostupnost, prubeh))
        }
        return overena
    }

    /** Obsluha povolila oprávnění nebo zapnula Bluetooth: hláška o nich už neplatí. Tisk se sám nespouští. */
    internal fun poZmeneBluetooth(bluetooth: StavBluetoothUi) {
        val chyba = stav.value.tisk.prubeh as? PrubehUctenky.Chyba ?: return
        if (chyba.druh.pominula(bluetooth)) uzavriTisk()
    }

    private fun nastavPrubeh(p: PrubehUctenky) = stav.update { it.copy(tisk = it.tisk.copy(prubeh = p)) }

    private fun naStavTisku(s: StavTisku) {
        val p = s.prubehProTrzbu(id)
        if (p == null) {
            // cizí úloha skončila; vlastní zobrazený výsledek zůstává
            val t = stav.value.tisk
            val cizi = t.prubeh is PrubehUctenky.CiziUloha
            if (t.tiskne || cizi) nastavPrubeh(PrubehUctenky.Nic)
            // cizí úloha mohla ověření tiskárny změnit
            if (cizi) nactiTiskarnu()
            return
        }
        val vydana = when (s) {
            is StavTisku.Hotovo -> s.vydana
            is StavTisku.Chyba -> s.vydana
            else -> null
        }
        nastavPrubeh(p)
        if (vydana == null) return
        // displej ukazuje přesně to, co šlo na papír (jako u PDF)
        stav.update {
            it.copy(
                uctenka = vydana.uctenka,
                nouzove = !vydana.zaznamenano,
                dalsiVydaniJeKopie = it.dalsiVydaniJeKopie || vydana.zaznamenano,
            )
        }
    }

    /** Uzavře v službě jen koncový stav této tržby; běžící tisk neruší. */
    private fun potvrdVlastniTisk() {
        val sluzba = tisk?.sluzba ?: return
        val zadani = sluzba.stav.value.zadani as? ZadaniTisku.Uctenka ?: return
        if (zadani.trzbaId == id) sluzba.potvrd(zadani)
    }

    /** Nový výstup uzavírá výsledek předchozího tisku. */
    private fun uzavriTisk() {
        potvrdVlastniTisk()
        val prubeh = stav.value.tisk.prubeh
        if (prubeh is PrubehUctenky.Hotovo || prubeh is PrubehUctenky.Chyba) nastavPrubeh(PrubehUctenky.Nic)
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
        if (!zacniVystup()) return
        viewModelScope.launch {
            try {
                zachyt({ chyba(ChybaVystupu.PDF) }) {
                    vydejVystup(KanalUctenky.PDF) { cesta ->
                        zachyt({ chyba(ChybaVystupu.SDILENI) }) {
                            sdilej(cesta)
                            sdileno = true
                        }
                    }
                }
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

    /**
     * „Vytisknout přes systém…“ (docs/47 kap. 5.4): vydání TISK se zapíše před předáním, protože systém výsledek
     * spolehlivě nehlásí (U23). PDF vznikne z výsledku tohoto vydání, takže KOPII určí ono. `bezi` drží až do [predano].
     */
    fun vytiskniPresSystem() {
        val nacti = nactiPdf ?: return
        if (!zacniVystup()) return
        viewModelScope.launch {
            var cekaNaPredani = false
            try {
                zachyt({ chyba(ChybaVystupu.PDF) }) {
                    vydejVystup(KanalUctenky.TISK) { cesta ->
                        val pdf = PdfKTisku(nacti(cesta), nazevUlohy(cesta))
                        stav.update { it.copy(systemovyTisk = pdf) }
                        cekaNaPredani = true
                    }
                }
            } finally {
                if (!cekaNaPredani) stav.update { it.copy(bezi = false) }
            }
        }
    }

    /** Obrazovka předala PDF systému ([uspech]), nebo to nešlo. Tlačítka se po předání uvolní až po krátké prodlevě. */
    fun predano(uspech: Boolean) {
        if (stav.value.systemovyTisk == null) return
        stav.update {
            it.copy(systemovyTisk = null, chybaVystupu = if (uspech) null else ChybaVystupu.SYSTEMOVY_TISK)
        }
        viewModelScope.launch {
            try {
                // tiskový dialog se ještě nevykreslil: další ťuknutí by zapsalo KOPII
                if (uspech) delay(PRODLEVA_PO_SDILENI_MS)
            } finally {
                stav.update { it.copy(bezi = false) }
            }
        }
    }

    /** Společný začátek PDF a systémového tisku; `false` = teď nejde (dvojí ťuknutí, běží tisk). */
    private fun zacniVystup(): Boolean {
        val s = stav.value
        if (s.faze != FazeUctenky.HOTOVO || s.bezi || s.tisk.tiskne) return false
        stav.update { it.copy(bezi = true, chybaVystupu = null) }
        uzavriTisk()
        return true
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
                // jen zvyšovat: tisk mohl vydání zapsat až po tomto čtení
                stav.update { it.copy(dalsiVydaniJeKopie = it.dalsiVydaniJeKopie || nahled.jeKopie) }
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
                        // nouzový tisk mohl doběhnout dřív (nový ViewModel téže tržby)
                        nouzove = !v.hodnota.zaznamenano || it.nouzove,
                        neplatnyPopis = false,
                    )
                }
                zjistiChybiIco(j)
            }

            VysledekUctenky.NeplatnyPopis -> stav.update { it.copy(faze = FazeUctenky.POPIS, neplatnyPopis = true) }

            else -> nastavFazi(faze(v))
        }
    }

    /** Vydá kanálem [kanal], z výsledku vytvoří PDF a jeho cestu předá do [predej]. */
    private suspend fun vydejVystup(kanal: KanalUctenky, predej: suspend (String) -> Unit) {
        val j = jadro()
        val p = podklad
        if (j == null || p == null) {
            chyba(ChybaVystupu.ZAPIS)
            return
        }
        val t = texty()
        when (val v = j.uctenky.vydej(id, kanal, popisVydani, t)) {
            is VysledekUctenky.Ok -> {
                val vydana = v.hodnota
                val jeKopie = vydana.jeKopie
                // U23: zápis vydání je hotový před výstupem a zůstává; další PDF je kopie, i když se tohle nepovede
                // displej ukazuje přesně to, co odešlo (stav EET i nouzové vydání se mohly od DISPLEJE změnit)
                stav.update {
                    it.copy(
                        uctenka = vydana.uctenka,
                        dalsiVydaniJeKopie = it.dalsiVydaniJeKopie || vydana.zaznamenano,
                        nouzove = !vydana.zaznamenano,
                    )
                }
                vytvorPdf(vydana, p, jeKopie, t, predej)
            }

            VysledekUctenky.LimitVydani -> chyba(ChybaVystupu.LIMIT)

            else -> {
                logger?.w { "Účtenka: vydání $kanal selhalo (trzba=$trzbaId, ${v::class.simpleName})" }
                chyba(ChybaVystupu.ZAPIS)
            }
        }
    }

    private suspend fun vytvorPdf(
        vydana: VydanaUctenka,
        p: Podklad,
        jeKopie: Boolean,
        t: TextyUctenky,
        predej: suspend (String) -> Unit,
    ) {
        when (val r = pdf.vytvor(vydana.uctenka, p.poradCis, p.prostredi, jeKopie, vydana.poradi, t)) {
            is VysledekPdf.Ok -> predej(r.cesta)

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
        /** Název úlohy tisku = název souboru bez přípony (tvar z [NazvyPdf]: číslo dokladu, test, kopie). */
        fun nazevUlohy(cesta: String) = cesta.substringAfterLast('/').removeSuffix(NazvyPdf.PRIPONA)

        /** Stejný limit jako název položky (`core`, docs/34 kap. 9.1); přesné pravidlo hlídá core. */
        const val MAX_POPIS = 100

        const val DRUHE_CTENI_TISKARNY_MS = 500L

        /** Chyby tisku, které řeší Nastavení › Tiskárna. */
        val CHYBY_NASTAVENI = setOf(ChybaTisku.NEOVERENO, ChybaTisku.BEZ_TISKARNY)

        /** Po úspěšném sdílení zůstane „Poslat nebo uložit PDF“ vypnuté (náhodné ťuknutí těsně po návratu). */
        const val PRODLEVA_PO_SDILENI_MS = 1_500L
    }
}
