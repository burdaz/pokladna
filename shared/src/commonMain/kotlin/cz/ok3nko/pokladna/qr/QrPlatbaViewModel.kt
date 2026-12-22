package cz.ok3nko.pokladna.qr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.cas.OvladaniNastaveniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasuUi
import cz.ok3nko.pokladna.cas.SpousteciNastaveni
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.NactenoQr
import cz.ok3nko.pokladna.jadro.Odpoved
import cz.ok3nko.pokladna.jadro.ParametryQr
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.VysledekZruseni
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Důvod, proč QR obrazovka nemá co ukázat. */
enum class ChybaQr { UCET_NENASTAVEN, UCET_NEPLATNY, SESTAVENI, CTENI, NENI_OTEVRENA }

/** Výsledek „Zaplaceno“, který zůstává na QR obrazovce (rezervace zůstává otevřená, docs/36 kap. 5.3). */
enum class HlaskaZaplaceno {
    /** `NeverohodnyCas`: pozdní evidence, opravte hodiny ihned. */
    NEVEROHODNY_CAS,

    /** `RestartRady`: platba je potvrzená, nejdřív zvolit Z a zaevidovat; Zrušit je skryté. */
    RESTART_RADY,
    UZ_VYRIZENO,
    NESOULAD_CASTKY,
    REZERVACE_NEPLATNA,
    ZARIZENI_NEOVERENO,
    JEN_OVERENI,
    NENAKONFIGUROVANO,
    NELZE_DOKONCIT,
    DB_NEDOSTUPNA,
    CHYBA,

    /** V telefonu došlo místo; rezervace zůstává, po uvolnění místa jde „Zaplaceno“ zopakovat. */
    PLNE_ULOZISTE,

    /** Jiná operace běží nebo čeká na ověření. */
    OBSAZENO,

    /** `ProstrediNepovoleno` (zavřená brána B-2; vypnutý `QR_V_PRODUKCI` se netýká existující rezervace). */
    PROSTREDI_NEPOVOLENO,

    /** `zrusQr` odmítnuto: platba byla potvrzena před restartem řady; Zrušit je skryté, nabídne se Zaplaceno. */
    ZAPLACENO_PRED_RESTARTEM,

    /** `zrusQr` skončil chybou a rezervace zůstala otevřená. */
    ZRUSENI_SELHALO,

    /** Jako [ZRUSENI_SELHALO], v telefonu došlo místo. */
    ZRUSENI_PLNE_ULOZISTE,
}

/** Dialogy QR obrazovky; Zpět nikdy nezahodí rezervaci (docs/36 kap. 5.3). */
enum class DialogQr {
    /** „Zákazník zaplatil X Kč?“ [D]. */
    ZAPLACENO,

    /** Zpět: Zaplaceno / Zrušit / Zůstat. */
    ZPET,

    /** Potvrzení zrušení (číslo dokladu propadne). */
    ZRUSIT,
}

data class QrUiState(
    val nacitam: Boolean = true,
    val rezervace: QrRezervace? = null,
    /** Sestavený QR (matice, částka, VS, plné číslo účtu); texty pod QR pocházejí z téže instance jako SPAYD. */
    val qr: VysledekQrPlatby.Ok? = null,
    val chyba: ChybaQr? = null,
    val dialog: DialogQr? = null,
    val hlaska: HlaskaZaplaceno? = null,
    /** [hlaska] patří k neúspěšnému „Zrušit“ (jiný titulek než u „Zaplaceno“). */
    val hlaskaZruseni: Boolean = false,
    val probiha: Boolean = false,
    /** „Ukládám…“ jen u operací s tržbou (potvrzení času tržbu nevytváří). */
    val ukladam: Boolean = false,
    /** Nejde ověřit výsledek operace: nové operace stojí, nabízí se Ověřit znovu. */
    val nejasny: Boolean = false,
    /** `RestartRady`: Zrušit se skryje (rezervace má zapsaný stisk Zaplaceno, docs/36 D2). */
    val zrusitSkryto: Boolean = false,
    /** Playground: pruh „neplaťte“. */
    val test: Boolean = false,
    /** Karta času (`NeverohodnyCas` po „Zaplaceno“) a potvrzovací dialog bez PINu (docs/36 kap. 3.2). */
    val cas: PotvrzeniCasuUi = PotvrzeniCasuUi(),
    val nastaveniCasu: NastaveniCasuUi = NastaveniCasuUi.Zadne,
) {
    val lzeJednat: Boolean get() = qr != null && rezervace != null && !probiha && !nejasny

    /** Pod QR kódem je karta s výsledkem; UI k ní obsah posune. */
    val maVysledek: Boolean get() = hlaska != null || nejasny

    /**
     * Obrazovka nemá co ukázat (načítání, chyba čtení, zavřené jádro, rezervace už není): Zpět nabídne „Zpět do
     * prodeje“. Otevřená rezervace zůstane a převezme ji karta „Nedokončená QR“ v Prodeji.
     */
    val lzeOdejit: Boolean get() = rezervace == null || chyba != null
}

/** Jednorázové události navigace. */
sealed interface UdalostQr {
    data class Potvrzeni(val trzbaId: Long) : UdalostQr

    /** Rezervace zrušena nebo už není otevřená → zpět do Prodeje (košík zůstává). */
    data object ZpetDoProdeje : UdalostQr
}

/**
 * ViewModel QR obrazovky (docs/36 kap. 5). Doménu nerozhoduje: načte otevřenou rezervaci a QR přes [ProdejRelace]
 * (jeden `Mutex`), „Zaplaceno“ a „Zrušit“ volají operace relace v aplikačním scope. Texty skládá UI z resources.
 */
@Suppress("TooManyFunctions") // akce dialogů a operací QR obrazovky (docs/36 kap. 5.3)
class QrPlatbaViewModel(
    private val poradCis: String,
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    sestaveni: SestaveniInfo,
    spoustec: SpousteciNastaveni? = null,
    hodiny: () -> Long = ::epochSecondsNow,
) : ViewModel() {
    private val nastaveniCasu = OvladaniNastaveniCasu(spoustec)
    private val cas = PotvrzeniCasu(relace, hodiny)

    private data class Lokalni(
        val nacitam: Boolean = true,
        val rezervace: QrRezervace? = null,
        val qr: VysledekQrPlatby.Ok? = null,
        val chyba: ChybaQr? = null,
        val dialog: DialogQr? = null,
        val hlaska: HlaskaZaplaceno? = null,
        val hlaskaZruseni: Boolean = false,
        val zrusitSkryto: Boolean = false,
    )

    private val test = sestaveni.jeTest
    private val lokalni = MutableStateFlow(Lokalni())

    /** Stisk „Zaplaceno“ z této obrazovky běží/běžel: jen tehdy se po `Hotovo` otevře Potvrzení. */
    private var iniciovano = false
    private val kanal = Channel<UdalostQr>(Channel.BUFFERED)

    val udalosti: Flow<UdalostQr> = kanal.receiveAsFlow()

    val uiState: StateFlow<QrUiState> = combine(lokalni, relace.stav, cas.ui, nastaveniCasu.ui) { l, s, c, nc ->
        QrUiState(
            nacitam = l.nacitam,
            rezervace = l.rezervace,
            qr = l.qr,
            chyba = l.chyba,
            dialog = l.dialog,
            hlaska = l.hlaska,
            hlaskaZruseni = l.hlaskaZruseni,
            probiha = s is StavProdeje.Probiha,
            ukladam = s is StavProdeje.Probiha && s.typ != TypOperace.POTVRZENI_CASU,
            nejasny = s is StavProdeje.Nejasny,
            zrusitSkryto = l.zrusitSkryto,
            test = test,
            cas = c,
            nastaveniCasu = nc,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, QrUiState(test = test))

    private var prvniStart = true

    init {
        // Po zabití procesu se VM může vytvořit dřív, než je DB otevřená: do otevření se ukazuje načítání a po
        // přechodu načte jednou; skutečná chyba otevření (`Chyba`, `ZadnaDb`) skončí `ChybaQr.CTENI`
        viewModelScope.launch {
            zdroj.stav.collect { if (!ceka(it)) nacti() }
        }
        // změna hodin na otevřené obrazovce obnoví kartu; zmizí-li, zmizí i hláška o pozdní evidenci
        cas.sledujZmenyHodin(viewModelScope, zdroj)
        viewModelScope.launch {
            cas.ui.map { it.karta == null }.distinctUntilChanged().collect { bezKarty ->
                if (bezKarty && lokalni.value.hlaska == HlaskaZaplaceno.NEVEROHODNY_CAS) zavriHlasku()
            }
        }
        viewModelScope.launch {
            relace.stav.collect { s ->
                when {
                    // nepřevzatý Hotovo (VM obnoven po otočení/procesu): Potvrzení se otevře i bez našeho stisku
                    s is StavProdeje.Hotovo && s.typ == TypOperace.QR_ZAPLACENO && s.trzba.poradCis == poradCis -> {
                        iniciovano = false
                        kanal.trySend(UdalostQr.Potvrzeni(s.trzba.id.hodnota))
                    }

                    s is StavProdeje.Selhal && s.typ == TypOperace.QR_ZAPLACENO && iniciovano -> {
                        iniciovano = false
                        zobrazVysledek(s.vysledek)
                    }
                }
            }
        }
        // nejasné zrušení, Ověřit znovu, jiná operace: QR se vždy znovu ověří proti otevřené rezervaci (D2)
        viewModelScope.launch { relace.zmenaRezervace.drop(1).collect { nacti() } }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** DB se teprve otevírá (nebo se otevření ještě nezačalo): není to chyba, jen se čeká. */
    private fun ceka(s: StavJadra) = s is StavJadra.Neotevreno || s is StavJadra.Otevira

    /**
     * Návrat do popředí (`ON_START`): znovu načte rezervaci a QR, takže oprava účtu v Prodejci obnoví QR a zrušená
     * rezervace přestane ukazovat platné QR. První `ON_START` se přeskočí (načtení už běží z `init`).
     */
    fun priNavratu() {
        if (prvniStart) {
            prvniStart = false
            return
        }
        nacti()
        overCasPoNavratu()
    }

    /** Po návratu z „Nastavit čas“: karta času se znovu ověří; je-li čas v pořádku, hláška o času zmizí. */
    private fun overCasPoNavratu() {
        if (lokalni.value.hlaska != HlaskaZaplaceno.NEVEROHODNY_CAS) return
        viewModelScope.launch {
            cas.over()
            if (cas.ui.value.karta == null && lokalni.value.hlaska == HlaskaZaplaceno.NEVEROHODNY_CAS) zavriHlasku()
        }
    }

    // --- čas ---

    /** „Nastavit čas“: otevře systémové nastavení, jinak se ukáže návod. */
    fun nastavitCas(kontext: Any?) = nastaveniCasu.otevri(kontext)

    /** „Hodiny jsou správné“: otevře potvrzovací dialog bez PINu (jen s tokenem). */
    fun hodinySpravne() {
        viewModelScope.launch { cas.otevriDialog() }
    }

    fun zmenVstupCasu(vstup: String) = cas.zmenVstup(vstup)

    fun zavriDialogCasu() = cas.zavriDialog()

    /**
     * Potvrzení času zmrazeným příkazem (jedno ťuknutí = jedno volání `potvrdCasTelefonu`). Je-li čas pak v pořádku,
     * „Zaplaceno“ se zopakuje nad stejnou rezervací (obsluha ho už potvrdila dialogem).
     */
    fun potvrdCas() {
        viewModelScope.launch {
            if (cas.potvrd()) {
                lokalni.update { it.copy(hlaska = null) }
                potvrdZaplaceno()
            }
        }
    }

    /**
     * Načte rezervaci a QR (po restartu i pro „Dokončit“); selže-li, ukáže důvod. Dokud se QR nepotvrdí otevřenou
     * rezervací, **není vidět** (zastaralé QR by zákazník mohl zaplatit s neplatným VS).
     */
    fun nacti() {
        lokalni.update { it.copy(nacitam = true, chyba = null, qr = null) }
        viewModelScope.launch {
            if (ceka(zdroj.stav.value)) {
                // sleduje init: po otevření DB se načte samo
                lokalni.update { it.copy(nacitam = true) }
                return@launch
            }
            val j = jadro()
            val prodejce = j?.nastaveni?.prodejce()
            if (j == null || prodejce !is ProdejVysledek.Ok) {
                // chyba čtení prodejce není „chybí účet“ (ta by vedla k přepisu účtu)
                lokalni.update { it.copy(nacitam = false, chyba = ChybaQr.CTENI) }
                return@launch
            }
            val p = prodejce.hodnota
            val ucet = ParametryQr(p?.iban, p?.qrZprava, j.nastaveni.qrOkamzita())
            when (val n = relace.nactiQr(poradCis, ucet)) {
                is NactenoQr.Ok -> lokalni.update { l ->
                    when (val q = n.qr) {
                        is VysledekQrPlatby.Ok -> l.copy(nacitam = false, rezervace = n.rezervace, qr = q)

                        VysledekQrPlatby.UcetNenastaven ->
                            l.copy(nacitam = false, rezervace = n.rezervace, chyba = ChybaQr.UCET_NENASTAVEN)

                        VysledekQrPlatby.UcetNeplatny ->
                            l.copy(nacitam = false, rezervace = n.rezervace, chyba = ChybaQr.UCET_NEPLATNY)

                        else -> l.copy(nacitam = false, rezervace = n.rezervace, chyba = ChybaQr.SESTAVENI)
                    }
                }

                NactenoQr.Neni ->
                    lokalni.update { it.copy(nacitam = false, rezervace = null, chyba = ChybaQr.NENI_OTEVRENA) }

                is NactenoQr.Chyba -> lokalni.update { it.copy(nacitam = false, chyba = ChybaQr.CTENI) }
            }
        }
    }

    // --- dialogy ---

    /** Systémové Zpět i šipka: rezervace se nezahazuje, ukáže se volba. */
    fun zpet() = lokalni.update { it.copy(dialog = DialogQr.ZPET) }

    fun zaplaceno() = lokalni.update { it.copy(dialog = DialogQr.ZAPLACENO, hlaska = null) }

    fun zeptejSeNaZruseni() = lokalni.update { it.copy(dialog = DialogQr.ZRUSIT) }

    fun zavriDialog() = lokalni.update { it.copy(dialog = null) }

    fun zavriHlasku() {
        lokalni.update { it.copy(hlaska = null) }
        // po Selhal se stav vrátí do Volny (Selhal QR už nikdo nepotřebuje)
        if ((relace.stav.value as? StavProdeje.Selhal)?.typ == TypOperace.QR_ZAPLACENO) relace.novy()
    }

    // --- operace ---

    /** Potvrzené „Zaplaceno“: `zaplacenoQr` s částkami rezervace (QR jen na celou částku). */
    fun potvrdZaplaceno() {
        val r = lokalni.value.rezervace ?: return
        lokalni.update { it.copy(dialog = null, hlaska = null) }
        iniciovano = true
        if (!relace.zaplacenoQr(r.poradCis, r.celkem, r.castHotove)) {
            iniciovano = false
            lokalni.update { it.copy(hlaska = HlaskaZaplaceno.OBSAZENO, hlaskaZruseni = false) }
        }
    }

    fun overZnovu() = relace.overZnovu()

    /** Potvrzené zrušení: košík zůstává, číslo propadne. */
    fun zrus() {
        val r = lokalni.value.rezervace
        lokalni.update { it.copy(dialog = null) }
        viewModelScope.launch {
            when (val o = relace.zrusQr(r?.poradCis ?: poradCis)) {
                is Odpoved.Obsazeno ->
                    lokalni.update { it.copy(hlaska = HlaskaZaplaceno.OBSAZENO, hlaskaZruseni = true) }

                is Odpoved.Hotova -> when (val v = o.hodnota) {
                    VysledekZruseni.Zruseno -> kanal.trySend(UdalostQr.ZpetDoProdeje)

                    is VysledekZruseni.Selhalo -> zobrazVysledek(v.vysledek, zruseni = true)

                    // stav Nejasny: nabídne se Ověřit znovu
                    VysledekZruseni.Nejasne -> Unit
                }
            }
        }
    }

    /** Rezervace už není otevřená (zpracovaná jinde / po Ověřit znovu): návrat do Prodeje. */
    fun zpetDoProdeje() {
        kanal.trySend(UdalostQr.ZpetDoProdeje)
    }

    private fun zobrazVysledek(v: ProdejVysledek<Any?>, zruseni: Boolean = false) {
        val h = if (zruseni) naHlaskuZruseni(v) else naHlasku(v)
        if (v is ProdejVysledek.NeverohodnyCas) cas.prijmi(v)
        lokalni.update {
            it.copy(hlaska = h, hlaskaZruseni = zruseni, zrusitSkryto = it.zrusitSkryto || skryjeZrusit(h))
        }
        // rezervace už není otevřená / platba už je vyřízená: QR se skryje a ukáže se „QR už neplatí“
        if (h == HlaskaZaplaceno.REZERVACE_NEPLATNA || h == HlaskaZaplaceno.UZ_VYRIZENO) nacti()
    }

    private fun skryjeZrusit(h: HlaskaZaplaceno) =
        h == HlaskaZaplaceno.RESTART_RADY || h == HlaskaZaplaceno.ZAPLACENO_PRED_RESTARTEM

    /** Neúspěšné „Zrušit“: chyba jádra má vlastní text, odmítnutí s významem (už vyřízeno, restart) zůstávají. */
    private fun naHlaskuZruseni(v: ProdejVysledek<Any?>): HlaskaZaplaceno = when (val h = naHlasku(v)) {
        HlaskaZaplaceno.PLNE_ULOZISTE -> HlaskaZaplaceno.ZRUSENI_PLNE_ULOZISTE
        HlaskaZaplaceno.CHYBA, HlaskaZaplaceno.DB_NEDOSTUPNA -> HlaskaZaplaceno.ZRUSENI_SELHALO
        else -> h
    }

    @Suppress("CyclomaticComplexMethod") // mapování výsledků na hlášky
    internal fun naHlasku(v: ProdejVysledek<Any?>): HlaskaZaplaceno = when (v) {
        ProdejVysledek.ProstrediNepovoleno -> HlaskaZaplaceno.PROSTREDI_NEPOVOLENO
        ProdejVysledek.ZaplacenoPredRestartem -> HlaskaZaplaceno.ZAPLACENO_PRED_RESTARTEM
        is ProdejVysledek.NeverohodnyCas -> HlaskaZaplaceno.NEVEROHODNY_CAS
        ProdejVysledek.RestartRady -> HlaskaZaplaceno.RESTART_RADY
        is ProdejVysledek.UzVyrizeno -> HlaskaZaplaceno.UZ_VYRIZENO
        ProdejVysledek.NesouladCastky -> HlaskaZaplaceno.NESOULAD_CASTKY
        ProdejVysledek.RezervaceNeplatna -> HlaskaZaplaceno.REZERVACE_NEPLATNA
        is ProdejVysledek.ZarizeniNeovereno -> HlaskaZaplaceno.ZARIZENI_NEOVERENO
        ProdejVysledek.JenOvereni -> HlaskaZaplaceno.JEN_OVERENI
        ProdejVysledek.Nenakonfigurovano -> HlaskaZaplaceno.NENAKONFIGUROVANO
        ProdejVysledek.NeplatnaData, ProdejVysledek.RadaVycerpana -> HlaskaZaplaceno.NELZE_DOKONCIT
        is ProdejVysledek.DbNedostupna -> HlaskaZaplaceno.DB_NEDOSTUPNA
        is ProdejVysledek.Chyba -> if (v.plneUloziste) HlaskaZaplaceno.PLNE_ULOZISTE else HlaskaZaplaceno.CHYBA
        else -> HlaskaZaplaceno.CHYBA
    }
}
