package cz.ok3nko.pokladna.nastaveni.uctenka.logo

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.PrevodLoga
import cz.ok3nko.pokladna.core.uctenka.VysledekVzhledu
import cz.ok3nko.pokladna.export.CteniSouboru
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.export.VybraneUmisteni
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/** Stavy editoru loga (docs/51 kap. 7.4) + počáteční čtení uloženého loga. */
enum class FazeLogo {
    NACITANI,

    /** Čtení uloženého loga selhalo (≠ žádné logo): sekce nabídne Zkusit znovu. */
    NACTENI_SELHALO,
    NECINNY,

    /** Systémový výběr souboru je otevřený. */
    VYBER,
    CTENI,
    DEKODOVANI,

    /** Úprava: posuvník tmavosti a náhled přesně ukládaných bitů. */
    UPRAVA,

    /** Ukládání nové nebo odebrání stávajícího loga. */
    UKLADANI,

    /** Obrázek se nepodařilo použít, viz [LogoUiState.chyba]; po OK zpět do [NECINNY]. */
    CHYBA,
}

/** Proč se vybraný obrázek nedá použít (hlášky v resources). */
enum class ChybaLoga {
    PRILIS_VELKY_SOUBOR,
    NEPODPOROVANY_FORMAT,
    PRILIS_VELKE_ROZMERY,
    POSKOZENY,
    CAS_VYPRSEL,
    ZANEPRAZDNENO,
}

/** Výsledek uložení nebo odebrání loga; ukáže se pruhem. */
enum class VysledekLoga {
    ULOZENO,
    ODEBRANO,

    /** Playground v režimu jen pro ověření: nic se neukládá (R22). */
    JEN_OVERENI,
    DB_NEDOSTUPNA,
    CHYBA,
}

/**
 * Stav editoru loga. `toString` bez bitů loga.
 *
 * @property ulozene uložené logo (přesné bity z DB), `null` = žádné
 * @property poskozeneLogo uložené logo se nedalo přečíst (jde odebrat, ne zobrazit)
 * @property nahled v úpravě logo přesně v podobě, v jaké se uloží (výsledek [PrevodLoga.preved])
 * @property tmavost posuvník −50..+50, 0 = automatický práh
 */
data class LogoUiState(
    val faze: FazeLogo = FazeLogo.NACITANI,
    val podporovano: Boolean = false,
    val ulozene: LogoUctenky? = null,
    val poskozeneLogo: Boolean = false,
    val nahled: LogoUctenky? = null,
    val tmavost: Int = 0,
    val prazdne: Boolean = false,
    val prilisCerne: Boolean = false,
    val chyba: ChybaLoga? = null,
    val vysledek: VysledekLoga? = null,
    val dialogZahodit: Boolean = false,
    val dialogOdebrat: Boolean = false,
) {
    /** Je otevřená obrazovka Úprava (i při ukládání upraveného loga). */
    val vUprave: Boolean get() = nahled != null && (faze == FazeLogo.UPRAVA || faze == FazeLogo.UKLADANI)

    /** Logo, které se má ukázat ve vzoru účtenky: rozpracované, jinak uložené. */
    val logoProVzor: LogoUctenky? get() = nahled ?: ulozene

    /** Sekce Logo se skryje, když nejde nic vybrat ani odebrat (iOS bez dekodéru a bez uloženého loga). */
    val viditelna: Boolean get() = podporovano || ulozene != null || poskozeneLogo

    /** Je co odebrat: uložené logo, nebo poškozená uložená hodnota. */
    val lzeOdebrat: Boolean get() = ulozene != null || poskozeneLogo

    val zaneprazdneno: Boolean
        get() = faze == FazeLogo.CTENI || faze == FazeLogo.DEKODOVANI || faze == FazeLogo.UKLADANI

    override fun toString() =
        "LogoUiState(faze=$faze, ulozene=${ulozene != null}, nahled=${nahled != null}, tmavost=$tmavost)"
}

/**
 * ViewModel editoru loga v Nastavení › Účtenka (docs/51 kap. 7, 8.2). Doménu nerozhoduje: dekódování obrázku dělá
 * [DekoderObrazku] (platforma), převod na 1 bit [PrevodLoga] a ukládá [Jadro.vzhledUctenky]. Původní jas obrázku drží
 * jen v paměti (po zabití procesu se rozpracovaná úprava ztratí); soubor, jeho URI ani název se neukládají ani
 * nelogují. Rotace stav zachová, protože ViewModel žije dál.
 *
 * @param prevod vlákno pro převod jasu na bity při posunu posuvníku (mimo hlavní vlákno)
 */
@Suppress("TooManyFunctions") // jeden stavový automat: výběr, čtení, úprava, uložení, odebrání, dialogy
class LogoViewModel(
    private val zdroj: ZdrojJadra,
    private val dekoder: DekoderObrazku,
    private val soubory: SouboryExportu,
    private val prevod: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val _stav = MutableStateFlow(LogoUiState(podporovano = dekoder.podporovano))
    val stav: StateFlow<LogoUiState> = _stav.asStateFlow()

    /** Původní obrázek jako 8bitový jas rámečku loga; jen v paměti, jen v úpravě. */
    private var jas: ByteArray? = null
    private var jasSirka = 0
    private var jasVyska = 0
    private var prepocet: Job? = null
    private var nacitaSe = false

    init {
        viewModelScope.launch {
            zdroj.stav.first { it is StavJadra.Otevreno }
            nacti()
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Načte uložené logo (jednou; „Zkusit znovu“ po selhání). */
    fun nacti() {
        if (nacitaSe || _stav.value.faze !in setOf(FazeLogo.NACITANI, FazeLogo.NACTENI_SELHALO)) return
        val j = jadro()
        if (j == null) {
            _stav.update { it.copy(faze = FazeLogo.NACTENI_SELHALO) }
            return
        }
        nacitaSe = true
        _stav.update { it.copy(faze = FazeLogo.NACITANI) }
        viewModelScope.launch {
            val v = try {
                j.vzhledUctenky.nacti()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                VysledekVzhledu.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            _stav.update {
                if (v is VysledekVzhledu.Ok) {
                    it.copy(faze = FazeLogo.NECINNY, ulozene = v.hodnota.logo, poskozeneLogo = v.hodnota.poskozeneLogo)
                } else {
                    it.copy(faze = FazeLogo.NACTENI_SELHALO)
                }
            }
            nacitaSe = false
        }
    }

    /** Ťuk na „Vybrat obrázek“: UI otevře systémový výběr. Z [FazeLogo.VYBER] jde znovu (po rotaci se mohl ztratit). */
    fun vybrat() = _stav.update {
        if (it.podporovano && (it.faze == FazeLogo.NECINNY || it.faze == FazeLogo.VYBER)) {
            it.copy(faze = FazeLogo.VYBER, vysledek = null)
        } else {
            it
        }
    }

    /** Výsledek systémového výběru: `null` = zrušeno. Soubor se přečte (limit 10 MiB) a dekóduje. */
    fun vybrano(umisteni: VybraneUmisteni?) {
        val s = _stav.value
        if (!s.podporovano || (s.faze != FazeLogo.VYBER && s.faze != FazeLogo.NECINNY)) return
        if (umisteni == null) {
            _stav.update { if (it.faze == FazeLogo.VYBER) it.copy(faze = FazeLogo.NECINNY) else it }
            return
        }
        _stav.update { it.copy(faze = FazeLogo.CTENI, vysledek = null) }
        viewModelScope.launch {
            try {
                zpracuj(umisteni)
            } finally {
                // zrušené čekání (odchod z obrazovky) nesmí nechat stav viset ve čtení nebo dekódování
                _stav.update {
                    if (it.faze == FazeLogo.CTENI ||
                        it.faze == FazeLogo.DEKODOVANI
                    ) {
                        it.copy(faze = FazeLogo.NECINNY)
                    } else {
                        it
                    }
                }
            }
        }
    }

    private suspend fun zpracuj(umisteni: VybraneUmisteni) {
        val cteni = try {
            soubory.precti(umisteni, LIMIT_SOUBORU_LOGA)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            CteniSouboru.Chyba(e::class.simpleName ?: "Vyjimka")
        }
        val bajty = when (cteni) {
            is CteniSouboru.Ok -> cteni.bajty
            CteniSouboru.PrilisVelky -> return chyba(ChybaLoga.PRILIS_VELKY_SOUBOR)
            CteniSouboru.NeplatnyCil, is CteniSouboru.Chyba -> return chyba(ChybaLoga.POSKOZENY)
        }
        _stav.update { it.copy(faze = FazeLogo.DEKODOVANI) }
        val dekodovano = try {
            dekoder.dekoduj(bajty)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            VysledekDekodovani.Poskozeny
        }
        when (dekodovano) {
            is VysledekDekodovani.Ok -> zahajUpravu(dekodovano)
            else -> chyba(chybaDekodovani(dekodovano))
        }
    }

    private fun chybaDekodovani(v: VysledekDekodovani): ChybaLoga = when (v) {
        VysledekDekodovani.NepodporovanyFormat -> ChybaLoga.NEPODPOROVANY_FORMAT
        VysledekDekodovani.PrilisVelkeRozmery -> ChybaLoga.PRILIS_VELKE_ROZMERY
        VysledekDekodovani.CasVyprsel -> ChybaLoga.CAS_VYPRSEL
        VysledekDekodovani.Zaneprazdneno -> ChybaLoga.ZANEPRAZDNENO
        VysledekDekodovani.Poskozeny, is VysledekDekodovani.Ok -> ChybaLoga.POSKOZENY
    }

    private fun chyba(c: ChybaLoga) = _stav.update { it.copy(faze = FazeLogo.CHYBA, chyba = c) }

    private suspend fun zahajUpravu(d: VysledekDekodovani.Ok) {
        val nahled = try {
            withContext(prevod) { PrevodLoga.preved(d.jas, d.sirka, d.vyska, 0) }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: IllegalArgumentException) {
            // dekodér vrátil rozměry nebo jas mimo smlouvu: jako poškozený obrázek
            return chyba(ChybaLoga.POSKOZENY)
        }
        jas = d.jas
        jasSirka = d.sirka
        jasVyska = d.vyska
        _stav.update { nahledStav(it.copy(faze = FazeLogo.UPRAVA, tmavost = 0, chyba = null), nahled) }
    }

    private fun nahledStav(s: LogoUiState, nahled: LogoUctenky) = s.copy(
        nahled = nahled,
        prazdne = PrevodLoga.jePrazdne(nahled),
        prilisCerne = PrevodLoga.jePrilisCerne(nahled),
    )

    /** Posuvník Tmavost (−50..+50): převod se přepočítá mimo hlavní vlákno, starší nedokončený se zruší. */
    fun zmenTmavost(hodnota: Int) {
        val t = hodnota.coerceIn(PrevodLoga.MIN_TMAVOST, PrevodLoga.MAX_TMAVOST)
        val data = jas
        if (_stav.value.faze != FazeLogo.UPRAVA || data == null) return
        _stav.update { it.copy(tmavost = t) }
        prepocet?.cancel()
        val sirka = jasSirka
        val vyska = jasVyska
        prepocet = viewModelScope.launch {
            val nahled = withContext(prevod) { PrevodLoga.preved(data, sirka, vyska, t) }
            _stav.update { if (it.faze == FazeLogo.UPRAVA && it.tmavost == t) nahledStav(it, nahled) else it }
        }
    }

    /** Uloží náhled loga; při chybě zůstane Úprava s hláškou. */
    fun uloz() {
        val s = _stav.value
        if (s.faze != FazeLogo.UPRAVA || s.nahled == null) return
        val data = jas
        val sirka = jasSirka
        val vyska = jasVyska
        val t = s.tmavost
        _stav.update { it.copy(faze = FazeLogo.UKLADANI, vysledek = null) }
        viewModelScope.launch {
            // rozpracovaný přepočet se zahodí; ukládá se logo přepočtené z jasu podle poslední polohy posuvníku
            prepocet?.cancel()
            val logo = if (data != null) withContext(prevod) { PrevodLoga.preved(data, sirka, vyska, t) } else s.nahled
            if (logo == null) return@launch
            val vysledek = zapis(logo)
            if (vysledek == VysledekLoga.ULOZENO) {
                zahodJas()
                _stav.update {
                    LogoUiState(FazeLogo.NECINNY, it.podporovano, ulozene = logo, vysledek = VysledekLoga.ULOZENO)
                }
            } else {
                _stav.update { nahledStav(it.copy(faze = FazeLogo.UPRAVA, vysledek = vysledek), logo) }
            }
        }
    }

    private suspend fun zapis(logo: LogoUctenky?): VysledekLoga {
        val j = jadro() ?: return VysledekLoga.DB_NEDOSTUPNA
        val v = try {
            j.vzhledUctenky.ulozLogo(logo)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            VysledekVzhledu.Chyba(e::class.simpleName ?: "Vyjimka")
        }
        return when (v) {
            is VysledekVzhledu.Ok -> if (logo == null) VysledekLoga.ODEBRANO else VysledekLoga.ULOZENO
            VysledekVzhledu.JenOvereni -> VysledekLoga.JEN_OVERENI
            is VysledekVzhledu.DbNedostupna -> VysledekLoga.DB_NEDOSTUPNA
            is VysledekVzhledu.NeplatneUdaje, is VysledekVzhledu.Chyba -> VysledekLoga.CHYBA
        }
    }

    /** Zpět v úpravě: vždy se zeptá („Zahodit úpravy?“); jinde se neřeší (Zpět obrazovky řídí editor textu). */
    fun pozadavekZpet() = _stav.update {
        if (it.faze == FazeLogo.UPRAVA) it.copy(dialogZahodit = true) else it
    }

    fun zrusZahozeni() = _stav.update { it.copy(dialogZahodit = false) }

    /** Zahodí rozpracované logo i původní obrázek v paměti; uložené logo se nemění. */
    fun zahodUpravy() {
        if (_stav.value.faze != FazeLogo.UPRAVA) return
        prepocet?.cancel()
        zahodJas()
        _stav.update {
            LogoUiState(FazeLogo.NECINNY, it.podporovano, ulozene = it.ulozene, poskozeneLogo = it.poskozeneLogo)
        }
    }

    private fun zahodJas() {
        jas = null
        jasSirka = 0
        jasVyska = 0
    }

    /** Potvrzení chyby (OK) a pruhu s výsledkem. */
    fun potvrdChybu() = _stav.update {
        if (it.faze == FazeLogo.CHYBA) it.copy(faze = FazeLogo.NECINNY, chyba = null) else it
    }

    fun zavriVysledek() = _stav.update { it.copy(vysledek = null) }

    /** Ťuk na „Odebrat“: potvrzovací dialog. */
    fun odebrat() = _stav.update {
        if (it.faze == FazeLogo.NECINNY && it.lzeOdebrat) it.copy(dialogOdebrat = true, vysledek = null) else it
    }

    fun zrusOdebrani() = _stav.update { it.copy(dialogOdebrat = false) }

    fun potvrdOdebrani() {
        val s = _stav.value
        if (s.faze != FazeLogo.NECINNY || !s.dialogOdebrat) return
        _stav.update { it.copy(faze = FazeLogo.UKLADANI, dialogOdebrat = false, vysledek = null) }
        viewModelScope.launch {
            val vysledek = zapis(null)
            _stav.update {
                it.copy(
                    faze = FazeLogo.NECINNY,
                    ulozene = if (vysledek == VysledekLoga.ODEBRANO) null else it.ulozene,
                    poskozeneLogo = it.poskozeneLogo && vysledek != VysledekLoga.ODEBRANO,
                    vysledek = vysledek,
                )
            }
        }
    }
}
