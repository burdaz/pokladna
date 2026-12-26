package cz.ok3nko.pokladna.nastaveni.tiskarna

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.printing.BleTransport
import cz.ok3nko.pokladna.printing.ChybaTisku
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.KandidatTiskarny
import cz.ok3nko.pokladna.printing.PosunEscJ
import cz.ok3nko.pokladna.printing.PrikazRastru
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.printing.StavBluetoothUi
import cz.ok3nko.pokladna.printing.StavTisku
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.ZadaniTisku
import cz.ok3nko.pokladna.printing.ocistiNazev
import cz.ok3nko.pokladna.printing.pominula
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Nastavení › Tiskárna (docs/47 kap. 7.1): výběr spárované tiskárny, zkušební tisk, průvodce a pokročilé volby.
 * Tisk dělá `TiskovaSluzba`; z jejího stavu se bere jen zkušební stránka, cizí úloha tisk a změny jen zablokuje.
 * Profil se čte a mění přes úložiště, změny z UI jdou po jedné.
 *
 * @param aplikacniScope pro vrácení nepotvrzeného zrychlení po opuštění obrazovky
 */
@Suppress("TooManyFunctions") // jedna obrazovka, jedna akce = jedna funkce
class TiskarnaViewModel(private val tisk: TiskPlatformy, private val aplikacniScope: CoroutineScope) : ViewModel() {
    private val mStav = MutableStateFlow(TiskarnaUiState())
    val uiState: StateFlow<TiskarnaUiState> = mStav.asStateFlow()

    private val zamek = Mutex()
    private var historie = HistoriePruvodce()

    /** Profil, se kterým se tiskla (tiskne) zkušební stránka. */
    private var tisteny: ProfilTiskarny? = null

    /** Nepotvrzené zrychlení nebo textový režim: profil, ke kterému se jinak vrátit. */
    private var navrat: ProfilTiskarny? = null

    /** Co se s [navrat] zkouší; jen neúspěšné zrychlení skryje nabídku (docs/47 kap. 13.7). */
    private var duvod = DuvodPokusu.ZRYCHLENI

    /** Blok spojení z poslední zkušební stránky: ověřený je jen ten. */
    private var blokStranky: Int? = null
    private var sber: Job? = null

    /** Hledání v okolí (BLE); připojení ho vždy nejdřív ukončí. */
    private var sken: Job? = null

    /** Pořadí posledního hledání: konec zrušeného staršího se nepromítne. */
    private var kolaHledani = 0

    init {
        viewModelScope.launch {
            nactiProfil()
            tisk.sluzba.stav.collect(::naStavTisku)
        }
    }

    /** Návrat na obrazovku: profil mohl změnit zkušební režim nebo tisk. */
    fun obnov() = akce { nactiProfil() }

    // Výběr tiskárny

    fun otevriVyber() = mStav.update {
        val lzeHledat = tisk.transporty.any { t -> t.druh == DruhPripojeni.BLE }
        val lzeSparovat = tisk.transporty.any { t -> t.druh == DruhPripojeni.SPP }
        it.copy(vyber = it.vyber.copy(otevreny = true, lzeHledat = lzeHledat, lzeSparovat = lzeSparovat))
    }

    fun zavriVyber() {
        sber?.cancel()
        kolaHledani++ // konec zrušeného hledání se neukáže ani v znovu otevřeném výběru
        sken?.cancel()
        mStav.update { it.copy(vyber = VyberUi(), potvrditKandidata = null) }
    }

    /**
     * Hledání v okolí (BLE, docs/47 kap. 5.3) po dobu [BleTransport.HLEDANI_MS]; volat jen s povoleným hledáním
     * a zapnutým Bluetooth. Za běhu tisku se nehledá (ruší přenos).
     */
    fun hledej() {
        if (mStav.value.tiskBezi || !mStav.value.vyber.otevreny) return
        val transport = tisk.transporty.firstOrNull { it.druh == DruhPripojeni.BLE } ?: return
        // nové kolo dřív, než zrušení doběhne (`finally` staršího hledání může proběhnout hned)
        val kolo = ++kolaHledani
        sken?.cancel()
        mStav.update { it.copy(vyber = it.vyber.copy(hledani = true, chybaHledani = false, okoli = emptyList())) }
        sken = viewModelScope.launch {
            try {
                transport.kandidati(BleTransport.HLEDANI_MS)
                    .catch { mStav.update { s -> s.copy(vyber = s.vyber.copy(chybaHledani = true)) } }
                    .collect { seznam -> mStav.update { it.copy(vyber = it.vyber.copy(okoli = seznam)) } }
            } finally {
                // zrušené starší hledání nepřepíše běžící; zavřený výběr (nový `VyberUi`) zůstane prázdný
                mStav.update {
                    if (kolo == kolaHledani && it.vyber.otevreny) {
                        it.copy(vyber = it.vyber.copy(hledani = false, prohledano = true))
                    } else {
                        it
                    }
                }
            }
        }
    }

    /** Spárované tiskárny; volat jen s povoleným a zapnutým Bluetooth. */
    fun nactiSparovane() {
        sber?.cancel()
        val transport = tisk.transporty.firstOrNull { it.druh == DruhPripojeni.SPP } ?: return
        sber = viewModelScope.launch {
            mStav.update { it.copy(vyber = it.vyber.copy(chyba = false)) }
            transport.kandidati(0)
                // odebrané oprávnění nebo vypnutý Bluetooth mezi kontrolou a čtením
                .catch { mStav.update { s -> s.copy(vyber = s.vyber.copy(sparovane = emptyList(), chyba = true)) } }
                .collect { seznam -> mStav.update { it.copy(vyber = it.vyber.copy(sparovane = seznam)) } }
        }
    }

    fun zobrazVse() = mStav.update { it.copy(vyber = it.vyber.copy(zobrazitVse = true)) }

    /** Známá tiskárna se tiskne hned, neznámé zařízení až po potvrzení (B1). */
    fun vyber(k: KandidatTiskarny) {
        if (mStav.value.tiskBezi) return
        val ulozena = mStav.value.profil
        val uzPotvrzena = ulozena != null && ulozena.druh == k.druh && ulozena.adresa == k.adresa
        if (k.pravdepodobneTiskarna || uzPotvrzena) {
            pouzij(k)
        } else {
            mStav.update { it.copy(potvrditKandidata = k) }
        }
    }

    fun potvrdKandidata() {
        val k = mStav.value.potvrditKandidata ?: return
        mStav.update { it.copy(potvrditKandidata = null) }
        pouzij(k)
    }

    fun zrusKandidata() = mStav.update { it.copy(potvrditKandidata = null) }

    private fun pouzij(k: KandidatTiskarny) = zmena {
        val ulozeny = tisk.uloziste.nacti()?.takeIf { it.druh == k.druh && it.adresa == k.adresa }
        val profil = ulozeny ?: ProfilTiskarny(druh = k.druh, adresa = k.adresa, nazev = ocistiNazev(k.nazev))
        if (ulozeny == null) {
            historie = HistoriePruvodce()
            navrat = null
        }
        if (!uloz(profil)) return@zmena
        sber?.cancel()
        // hledání BLE ruší připojení (i SPP): skončit dřív, než tisk začne (služba to pojistí znovu)
        sken?.cancelAndJoin()
        mStav.update { it.copy(vyber = VyberUi(), zprava = null, lzeZrychlit = false, pokrocile = null) }
        spustTisk(profil)
    }

    // Zkušební tisk a průvodce

    fun zkusebniTisk() = zmena {
        nactiProfil()
        // tiskárna mezitím zmizela: místo chyby nabídnout výběr
        mStav.update { it.copy(tisk = TiskUi.Nic, zprava = null, lzeZrychlit = false) }
        mStav.value.profil?.let { spustTisk(it) }
    }

    fun zrusTisk() = tisk.sluzba.zrus()

    /**
     * Obsluha povolila oprávnění nebo zapnula Bluetooth: chyba o nich už neplatí (služba ji už potvrdila). Zkušební
     * tisk se sám nespouští, stejně jako tisk účtenky.
     */
    internal fun poZmeneBluetooth(bluetooth: StavBluetoothUi) {
        val chyba = mStav.value.tisk as? TiskUi.Chyba ?: return
        if (chyba.druh.pominula(bluetooth)) mStav.update { if (it.tisk == chyba) it.copy(tisk = TiskUi.Nic) else it }
    }

    fun odpovez(odpoved: OdpovedTisku) = zmena {
        val vytisteny = tisteny
        when {
            mStav.value.tisk !is TiskUi.Otazka || vytisteny == null -> Unit
            odpoved == OdpovedTisku.V_PORADKU -> potvrdVPoradku(vytisteny)
            else -> dalsiPokus(vytisteny, odpoved)
        }
    }

    /**
     * Po zkušební stránce „Zrychlit tisk“ se nejdřív ověří jednotka `ESC J` (docs/47 kap. 13.4, O3): jen když se
     * skutečně zkouší přeskakování (návrat na předchozí profil existuje) a jednotka ještě není ověřená.
     */
    private fun ptatSeNaZnacky(vytisteny: ProfilTiskarny): Boolean = navrat != null &&
        vytisteny.rezim == RezimTisku.RASTR && vytisteny.preskakovatPrazdne &&
        vytisteny.posunEscJ == PosunEscJ.NEOVERENO

    /**
     * Odpověď na „Jsou mezery stejně velké?“: stejné = jednotka sedí, různé = přeskakování se vrací a nenabízí,
     * nečitelná stránka = vrátí se předchozí profil a jednotka zůstane neověřená (docs/47 kap. 13.6).
     */
    fun odpovezZnacky(odpoved: OdpovedZnacek) = zmena {
        val otazka = mStav.value.tisk as? TiskUi.OtazkaZnacek ?: return@zmena
        val vytisteny = tisteny ?: return@zmena
        when (odpoved) {
            OdpovedZnacek.STEJNE -> potvrdJednotku(vytisteny, otazka)

            OdpovedZnacek.RUZNE -> zamitniJednotku(vytisteny)

            // nepodařené vrácení nechá otázku, odpověď jde zopakovat (zkoušený profil nesmí zůstat bez povšimnutí)
            OdpovedZnacek.NECITELNE ->
                if (vrat(nepovedlo = true)) mStav.update { it.copy(tisk = TiskUi.Nic, lzeZrychlit = false) }
        }
    }

    private suspend fun potvrdJednotku(vytisteny: ProfilTiskarny, otazka: TiskUi.OtazkaZnacek) {
        val ulozeno = tisk.uloziste.uprav { aktualni ->
            if (aktualni.stejnyTisk(vytisteny)) aktualni.copy(posunEscJ = PosunEscJ.SEDI) else null
        }
        if (!ulozeno) {
            // otázka zůstane, odpověď jde zopakovat
            mStav.update { it.copy(chybaUlozeni = true) }
            return
        }
        // další kroky (odpověď „V pořádku“, návrat) srovnávají s tím, co je teď uložené
        tisteny = vytisteny.copy(posunEscJ = PosunEscJ.SEDI)
        navrat = navrat?.copy(posunEscJ = PosunEscJ.SEDI)
        nactiProfil()
        mStav.update { it.copy(tisk = TiskUi.Otazka(otazka.dobaMs, otazka.nepotvrzenyKonec), chybaUlozeni = false) }
    }

    private suspend fun zamitniJednotku(vytisteny: ProfilTiskarny) {
        val puvodni = navrat
        if (puvodni != null) {
            // i přeskakování zapnuté ručně v Pokročilých: s touto jednotkou zužuje mezery
            navrat = puvodni.copy(posunEscJ = PosunEscJ.NESEDI, preskakovatPrazdne = false)
            // různé mezery o bloku nic neříkají, nabídka zůstane
            vrat(nepovedlo = false)
        } else {
            tisk.uloziste.uprav { aktualni ->
                if (aktualni.stejnyTisk(vytisteny)) {
                    aktualni.copy(preskakovatPrazdne = false, posunEscJ = PosunEscJ.NESEDI, overeno = false)
                } else {
                    null
                }
            }
            nactiProfil()
        }
        mStav.update {
            it.copy(
                tisk = TiskUi.Nic,
                // BLE s blokem pod 180 B: ověřenému profilu zbývá větší blok; jinak už není co zrychlit
                lzeZrychlit = it.profil?.let { p ->
                    p.overeno && PruvodceTisku.zrychli(p, it.blokNedostupny) != null
                } == true,
                zprava = if (it.chybaUlozeni) it.zprava else ZpravaTiskarny.JednotkaNesedi,
            )
        }
    }

    private suspend fun dalsiPokus(vytisteny: ProfilTiskarny, odpoved: OdpovedTisku) {
        // zrychlení a textový režim se nezkoušejí dál, jen se vrátí; nepodařené vrácení nechá otázku
        if (navrat != null) {
            if (vrat(nepovedlo = true)) mStav.update { it.copy(tisk = TiskUi.Nic) }
            return
        }
        mStav.update { it.copy(tisk = TiskUi.Nic) }
        val profil = tisk.uloziste.nacti() ?: return
        if (profil.stejnyTisk(vytisteny)) {
            proved(profil, odpoved)
        } else {
            mStav.update { it.sProfilem(profil).copy(zprava = ZpravaTiskarny.ProfilZmenen) }
        }
    }

    private suspend fun proved(profil: ProfilTiskarny, odpoved: OdpovedTisku) {
        when (val krok = PruvodceTisku.dalsiKrok(profil, odpoved, historie)) {
            is KrokPruvodce.Zkusit -> if (uloz(krok.profil)) {
                historie = krok.historie
                mStav.update { it.copy(zprava = ZpravaTiskarny.Zkousim(krok.zmena)) }
                spustTisk(krok.profil)
            }

            is KrokPruvodce.RucniSirka -> if (uloz(krok.profil)) {
                historie = historie.copy(puvodniSirka = null)
                mStav.update { it.copy(zprava = ZpravaTiskarny.RucniSirka) }
            }

            is KrokPruvodce.NicNepomuze -> if (uloz(krok.profil)) {
                historie = HistoriePruvodce()
                mStav.update { it.copy(zprava = ZpravaTiskarny.NicNepomuze) }
            }
        }
    }

    private suspend fun potvrdVPoradku(vytisteny: ProfilTiskarny) {
        // ověřený je jen blok, po kterém stránka opravdu jela (docs/47 kap. 13.7); SPP se nemění
        val paketB = blokStranky?.takeIf { vytisteny.druh == DruhPripojeni.BLE }
            ?.let { minOf(vytisteny.paketB, it) } ?: vytisteny.paketB
        var shoda = false
        val ulozeno = tisk.uloziste.uprav { aktualni ->
            shoda = aktualni.stejnyTisk(vytisteny)
            if (shoda) aktualni.copy(overeno = true, paketB = paketB) else null
        }
        if (!ulozeno) {
            // otázka zůstane, odpověď jde zopakovat
            mStav.update { it.copy(chybaUlozeni = true) }
            return
        }
        navrat = null
        historie = HistoriePruvodce()
        tisteny = vytisteny.copy(paketB = paketB)
        nactiProfil()
        mStav.update {
            it.copy(
                tisk = TiskUi.Nic,
                chybaUlozeni = false,
                zprava = if (shoda) ZpravaTiskarny.Overeno else ZpravaTiskarny.ProfilZmenen,
                lzeZrychlit = shoda && it.profil?.let { p -> PruvodceTisku.zrychli(p, it.blokNedostupny) } != null,
                // textová stránka je malá a o bloku nic neříká
                zrychleniSelhalo = it.zrychleniSelhalo && !(shoda && vytisteny.rezim == RezimTisku.RASTR),
            )
        }
    }

    fun zrychlit() = zkusit(DuvodPokusu.ZRYCHLENI) { PruvodceTisku.zrychli(it, mStav.value.blokNedostupny) }

    fun rychlyTisk() = zkusit(DuvodPokusu.TEXTOVY_REZIM) {
        it.copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY, overeno = false)
    }

    /** Zkusí jiné nastavení; bez „V pořádku“ se vrátí to předchozí. */
    private fun zkusit(proc: DuvodPokusu, uprava: (ProfilTiskarny) -> ProfilTiskarny?) = zmena {
        val puvodni = tisk.uloziste.nacti() ?: return@zmena
        val novy = uprava(puvodni) ?: return@zmena
        zkusNastaveni(proc, puvodni, novy)
    }

    private suspend fun zkusNastaveni(proc: DuvodPokusu, puvodni: ProfilTiskarny, novy: ProfilTiskarny) {
        if (!uloz(novy)) return
        navrat = puvodni
        duvod = proc
        mStav.update { it.copy(zprava = null, lzeZrychlit = false, pokrocile = null) }
        // nespustilo se: zkoušené nastavení nesmí zůstat uložené
        if (!spustTisk(novy)) vrat(nepovedlo = false)
    }

    /**
     * Zpět na tisk s diakritikou; ověří se novou zkušební stránkou. U BLE po 20 B rovnou s větším blokem a bez
     * „V pořádku“ se vrátí textový režim (docs/47 kap. 13.7).
     */
    fun sDiakritikou() = zmena {
        val profil = tisk.uloziste.nacti() ?: return@zmena
        val s = mStav.value
        val rychly = NabidkaZrychleni.sDiakritikouSBlokem(profil, s.zrychleniSelhalo, s.blokNedostupny)
        historie = HistoriePruvodce()
        if (rychly != null) {
            zkusNastaveni(DuvodPokusu.ZRYCHLENI, profil, rychly)
            return@zmena
        }
        val novy = profil.copy(rezim = RezimTisku.RASTR, overeno = false)
        if (!uloz(novy)) return@zmena
        mStav.update { it.copy(zprava = null, lzeZrychlit = false) }
        spustTisk(novy)
    }

    /**
     * `false` = zápis se nepodařil: zůstal zkoušený profil a „vráceno“ se neukáže (jen chyba uložení).
     *
     * @param nepovedlo stránka se zkoušeným nastavením nevyšla (ne jen nezkusila)
     */
    private suspend fun vrat(nepovedlo: Boolean): Boolean {
        val puvodni = navrat ?: return true
        val selhalo = nepovedlo && duvod == DuvodPokusu.ZRYCHLENI
        val ulozeno = vratUlozeny(puvodni, tisteny, rozsypano = selhalo)
        if (ulozeno) navrat = null
        nactiProfil()
        val zprava = when {
            !selhalo -> ZpravaTiskarny.Vraceno
            puvodni.rezim == RezimTisku.TEXT_BEZ_DIAKRITIKY -> ZpravaTiskarny.ZustavaText
            else -> ZpravaTiskarny.ZrychleniSelhalo
        }
        mStav.update {
            it.copy(
                zprava = if (ulozeno) zprava else it.zprava,
                chybaUlozeni = !ulozeno,
                zrychleniSelhalo = it.zrychleniSelhalo || selhalo,
            )
        }
        return ulozeno
    }

    /**
     * Vrátí předchozí profil, jen když je uložený pořád ten zkoušený.
     *
     * @param rozsypano stránka po větších blocích nevyšla (nebo se to neví): BLE tiskárna může čekat na zbytek
     * pruhu, i když přenos skončil bez chyby. Další úloha proto začne výplní.
     */
    private suspend fun vratUlozeny(puvodni: ProfilTiskarny, zkouseny: ProfilTiskarny?, rozsypano: Boolean): Boolean =
        tisk.uloziste.uprav { aktualni ->
            if (zkouseny != null && aktualni.stejnyTisk(zkouseny)) {
                // příznaky, které mění služba při tisku, se nevracejí
                puvodni.copy(
                    mozneRozpracovano = aktualni.mozneRozpracovano ||
                        (rozsypano && aktualni.druh == DruhPripojeni.BLE),
                    potvrzujeKonec = aktualni.potvrzujeKonec,
                )
            } else {
                null
            }
        }

    private fun spustTisk(profil: ProfilTiskarny): Boolean {
        tisteny = profil
        val spusteno = tisk.sluzba.tiskni(ZadaniTisku.ZkusebniStranka)
        // hned, ať druhé ťuknutí nestihne změnit profil dřív, než dorazí stav služby
        mStav.update { it.copy(tisk = if (spusteno) TiskUi.Pripojovani else TiskUi.CiziUloha) }
        return spusteno
    }

    private suspend fun naStavTisku(s: StavTisku) {
        val zadani = s.zadani
        if (zadani != null && zadani != ZadaniTisku.ZkusebniStranka) {
            cizi(bezi = s !is StavTisku.Hotovo && s !is StavTisku.Chyba)
            return
        }
        when (s) {
            StavTisku.Necinny -> cizi(bezi = false)
            is StavTisku.Pripojovani -> prubeh(TiskUi.Pripojovani)
            is StavTisku.Odesilani -> prubeh(TiskUi.Odesilani(s.radek, s.radku))
            is StavTisku.Dotisk -> prubeh(TiskUi.Dotisk(s.cekaNaPotvrzeni))
            is StavTisku.Hotovo -> hotovo(s)
            is StavTisku.Chyba -> chyba(s)
        }
    }

    /** Cizí úloha jen blokuje; její koncový stav neuzavíráme. */
    private fun cizi(bezi: Boolean) = mStav.update {
        when {
            bezi -> it.copy(tisk = TiskUi.CiziUloha)
            it.tisk == TiskUi.CiziUloha -> it.copy(tisk = TiskUi.Nic)
            else -> it
        }
    }

    private fun prubeh(t: TiskUi) = mStav.update { it.copy(tisk = t) }

    /**
     * Otázka jen ke stránce, kterou spustil tento ViewModel: po opuštění obrazovky se neví, s jakým nastavením se
     * tiskla (nepotvrzené zrychlení se mezitím vrátilo), a „V pořádku“ by mohlo ověřit jiné.
     */
    private suspend fun hotovo(s: StavTisku.Hotovo) = zamek.withLock {
        val ulozeny = tisk.uloziste.nacti()
        val vytisteny = tisteny?.let { po(it, ulozeny) }
        tisteny = vytisteny
        blokStranky = s.blokB
        val blok = s.blokB
        if (vytisteny != null && vytisteny.druh == DruhPripojeni.BLE && blok != null) {
            if (!NabidkaZrychleni.jeMalyBlok(blok)) {
                mStav.update { it.copy(blokNedostupny = false) }
            } else if (!NabidkaZrychleni.jeKrokBloku(vytisteny)) {
                mStav.update { it.copy(blokNedostupny = true) }
            }
        }
        tisk.sluzba.potvrd(ZadaniTisku.ZkusebniStranka)
        val dalsi = when {
            vytisteny == null -> TiskUi.Nic
            ptatSeNaZnacky(vytisteny) -> TiskUi.OtazkaZnacek(s.dobaMs, s.nepotvrzenyKonec)
            else -> TiskUi.Otazka(s.dobaMs, s.nepotvrzenyKonec)
        }
        mStav.update { it.sProfilem(ulozeny).copy(tisk = dalsi).bezZkousim() }
    }

    private suspend fun chyba(s: StavTisku.Chyba) = zamek.withLock {
        tisk.sluzba.potvrd(ZadaniTisku.ZkusebniStranka)
        // jen tehdy se zkoušené nastavení opravdu vyzkoušelo (spící tiskárna, Bluetooth nebo zrušení ne)
        vrat(nepovedlo = s.druh == ChybaTisku.PRERUSENO || s.druh == ChybaTisku.JINA)
        nactiProfil()
        mStav.update { it.copy(tisk = TiskUi.Chyba(s.druh)).bezZkousim() }
    }

    /** U BLE smí cíl zápisu během zkušebního tisku doplnit služba; jinou změnu nepřebíráme. */
    private fun po(pred: ProfilTiskarny, ulozeny: ProfilTiskarny?): ProfilTiskarny {
        val cil = ulozeny?.ble ?: return pred
        return if (ulozeny.stejnyTisk(pred.sCilem(cil))) ulozeny else pred
    }

    // Pokročilé a zapomenutí

    fun prepniPokrocile() = mStav.update { s ->
        val profil = s.profil
        s.copy(pokrocile = if (s.pokrocile != null || profil == null) null else PokrocileUi(texty(profil)))
    }

    fun zmenPole(pole: PoleProfilu, text: String) = mStav.update { s ->
        val p = s.pokrocile ?: return@update s
        val cislice = text.filter { it in '0'..'9' }.take(MAX_CISLIC)
        s.copy(pokrocile = PokrocileUi(p.texty + (pole to cislice), p.chyby - pole))
    }

    /** Uloží ručně zadané hodnoty; chybná pole označí a neuloží nic. */
    fun ulozPole() {
        val p = mStav.value.pokrocile ?: return
        val hodnoty = PoleProfilu.entries.associateWith { p.texty[it]?.toIntOrNull() ?: -1 }
        val chyby = PoleProfilu.entries.filterNot { platne(it, hodnoty.getValue(it)) }.toSet()
        if (chyby.isNotEmpty()) {
            mStav.update { it.copy(pokrocile = p.copy(chyby = chyby)) }
            return
        }
        uprav {
            it.copy(
                sirkaBodu = hodnoty.getValue(PoleProfilu.SIRKA),
                znakuNaRadek = hodnoty.getValue(PoleProfilu.ZNAKU),
                paketB = hodnoty.getValue(PoleProfilu.BLOK),
                prodlevaMs = hodnoty.getValue(PoleProfilu.PRODLEVA),
            )
        }
    }

    private fun platne(pole: PoleProfilu, h: Int): Boolean = when (pole) {
        PoleProfilu.SIRKA -> h in ProfilTiskarny.SIRKA_MIN..ProfilTiskarny.SIRKA_MAX && h % NASOBEK_SIRKY == 0
        PoleProfilu.ZNAKU -> h in ProfilTiskarny.ZNAKU_MIN..ProfilTiskarny.ZNAKU_MAX
        PoleProfilu.BLOK -> h in ProfilTiskarny.PAKET_MIN..ProfilTiskarny.PAKET_MAX
        PoleProfilu.PRODLEVA -> h in 0..ProfilTiskarny.PRODLEVA_MAX
    }

    fun predvolbaSirky(sirka80: Boolean) = uprav {
        if (sirka80) {
            it.copy(sirkaBodu = ProfilTiskarny.SIRKA_80, znakuNaRadek = ProfilTiskarny.ZNAKU_80)
        } else {
            it.copy(sirkaBodu = ProfilTiskarny.SIRKA_58, znakuNaRadek = ProfilTiskarny.ZNAKU_58)
        }
    }

    fun nastavRezim(rezim: RezimTisku) = uprav { it.copy(rezim = rezim) }

    /** Přechod na `ESC *` u SPP zpomalí přenos; když se blok nebo prodleva opravdu změnily, ukáže to věta. */
    fun nastavPrikaz(prikaz: PrikazRastru) = zmena {
        var pomalyPrenos = false
        val ulozeno = upravProfil { p ->
            p.sPrikazem(prikaz).also { pomalyPrenos = it.paketB != p.paketB || it.prodlevaMs != p.prodlevaMs }
        }
        if (ulozeno && pomalyPrenos) {
            mStav.update { s -> s.copy(pokrocile = s.pokrocile?.copy(pomalyPrenos = true)) }
        }
    }

    fun nastavPreskakovani(zapnuto: Boolean) = uprav { it.copy(preskakovatPrazdne = zapnuto) }

    /** BLE: typ zápisu ke zjištěnému cíli; nenabízí-li ho tiskárna, vybere se při tisku znovu (docs/47 kap. 5.1). */
    fun nastavZapisSOdezvou(sOdezvou: Boolean) = uprav { p ->
        val cil = p.ble
        // stejná hodnota nic nemění (ani ověření)
        if (p.druh == DruhPripojeni.BLE && cil != null && cil.sOdezvou != sOdezvou) {
            p.sCilem(cil.copy(sOdezvou = sOdezvou))
        } else {
            p
        }
    }

    /** Ruční změna: `overeno=false` a průvodce začíná znovu. */
    private fun uprav(uprava: (ProfilTiskarny) -> ProfilTiskarny) = zmena { upravProfil(uprava) }

    /** `true` = zápis se podařil (nebo nebylo co zapsat). */
    private suspend fun upravProfil(uprava: (ProfilTiskarny) -> ProfilTiskarny): Boolean {
        var zmeneno = false
        val ulozeno = tisk.uloziste.uprav { aktualni ->
            val novy = uprava(aktualni)
            zmeneno = novy != aktualni
            if (zmeneno) novy.copy(overeno = false) else null
        }
        if (ulozeno && zmeneno) {
            historie = HistoriePruvodce()
            navrat = null
        }
        nactiProfil()
        mStav.update { s ->
            s.copy(
                chybaUlozeni = !ulozeno,
                pokrocile = if (ulozeno) s.profil?.let { PokrocileUi(texty(it)) } else s.pokrocile,
                // otázka ani nabídka po změně profilu už neplatí
                tisk = if (zmeneno) TiskUi.Nic else s.tisk,
                zprava = if (zmeneno) null else s.zprava,
                lzeZrychlit = s.lzeZrychlit && !zmeneno,
                zrychleniSelhalo = s.zrychleniSelhalo && !zmeneno,
                blokNedostupny = s.blokNedostupny && !zmeneno,
            )
        }
        return ulozeno
    }

    fun chciZapomenout() = mStav.update { it.copy(potvrditZapomenuti = true) }

    fun nezapominat() = mStav.update { it.copy(potvrditZapomenuti = false) }

    fun zapomen() {
        mStav.update { it.copy(potvrditZapomenuti = false) }
        zmena {
            tisk.uloziste.zapomen()
            historie = HistoriePruvodce()
            navrat = null
            tisteny = null
            val zbyl = tisk.uloziste.nacti()
            mStav.value = TiskarnaUiState(nacteno = true, profil = zbyl, chybaUlozeni = zbyl != null)
        }
    }

    public override fun onCleared() {
        val stav = tisk.sluzba.stav.value
        if (stav is StavTisku.Hotovo || stav is StavTisku.Chyba) tisk.sluzba.potvrd(ZadaniTisku.ZkusebniStranka)
        // zrychlení bez potvrzení nesmí zůstat
        val puvodni = navrat ?: return
        val zkouseny = tisteny
        val rozsypano = mStav.value.maOtazku && duvod == DuvodPokusu.ZRYCHLENI
        aplikacniScope.launch { vratUlozeny(puvodni, zkouseny, rozsypano) }
    }

    private suspend fun nactiProfil() {
        val profil = tisk.uloziste.nacti()
        mStav.update { it.sProfilem(profil).copy(nacteno = true) }
    }

    /** Uloží profil a ukáže ho; `false` = chyba zápisu je ve stavu. */
    private suspend fun uloz(p: ProfilTiskarny): Boolean {
        val ok = tisk.uloziste.uloz(p)
        mStav.update { (if (ok) it.sProfilem(p) else it).copy(chybaUlozeni = !ok) }
        return ok
    }

    private fun akce(blok: suspend () -> Unit) {
        viewModelScope.launch { zamek.withLock { blok() } }
    }

    /** Akce, která mění profil nebo tiskne: za běhu tisku se zahodí. */
    private fun zmena(blok: suspend () -> Unit) = akce { if (!mStav.value.tiskBezi) blok() }

    private companion object {
        const val MAX_CISLIC = 4
        const val NASOBEK_SIRKY = 8
    }
}

/** Stejná tiskárna a parametry tisku; příznaky, které mění služba při tisku, a ověření se neporovnávají. */
internal fun ProfilTiskarny.stejnyTisk(jiny: ProfilTiskarny): Boolean = bezStavu() == jiny.bezStavu()

/**
 * Nový profil i s texty v otevřených Pokročilých: staré hodnoty by se při „Uložit hodnoty“ vrátily přes změnu
 * průvodce. Beze změny parametrů zůstane rozepsaný text.
 */
private fun TiskarnaUiState.sProfilem(p: ProfilTiskarny?): TiskarnaUiState {
    val stejny = p != null && profil?.stejnyTisk(p) == true
    val novePokrocile = if (stejny || pokrocile == null) pokrocile else p?.let { PokrocileUi(texty(it)) }
    // příznaky o zrychlení patří jedné tiskárně
    val jinaTiskarna = profil != null && (profil.druh != p?.druh || profil.adresa != p.adresa)
    return copy(
        profil = p,
        pokrocile = novePokrocile,
        zrychleniSelhalo = zrychleniSelhalo && !jinaTiskarna,
        blokNedostupny = blokNedostupny && !jinaTiskarna,
    )
}

/** Co se zkouší s možností vrácení. */
private enum class DuvodPokusu { ZRYCHLENI, TEXTOVY_REZIM }

/** „Zkouším: …“ patří jen k běžícímu tisku. */
private fun TiskarnaUiState.bezZkousim() = if (zprava is ZpravaTiskarny.Zkousim) copy(zprava = null) else this

private fun texty(p: ProfilTiskarny) = mapOf(
    PoleProfilu.SIRKA to p.sirkaBodu.toString(),
    PoleProfilu.ZNAKU to p.znakuNaRadek.toString(),
    PoleProfilu.BLOK to p.paketB.toString(),
    PoleProfilu.PRODLEVA to p.prodlevaMs.toString(),
)

private fun ProfilTiskarny.bezStavu() =
    copy(overeno = false, mozneRozpracovano = false, zmerenoBps = null, potvrzujeKonec = false)
