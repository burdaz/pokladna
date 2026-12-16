package cz.ok3nko.pokladna.qr

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.flow.drop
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

    /** Jiná operace běží nebo čeká na ověření. */
    OBSAZENO,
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
    val probiha: Boolean = false,
    /** Nejde ověřit výsledek operace: nové operace stojí, nabízí se Ověřit znovu. */
    val nejasny: Boolean = false,
    /** `RestartRady`: Zrušit se skryje (rezervace má zapsaný stisk Zaplaceno, docs/36 D2). */
    val zrusitSkryto: Boolean = false,
    /** Playground: pruh „neplaťte“. */
    val test: Boolean = false,
) {
    val lzeJednat: Boolean get() = qr != null && rezervace != null && !probiha && !nejasny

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
) : ViewModel() {
    private data class Lokalni(
        val nacitam: Boolean = true,
        val rezervace: QrRezervace? = null,
        val qr: VysledekQrPlatby.Ok? = null,
        val chyba: ChybaQr? = null,
        val dialog: DialogQr? = null,
        val hlaska: HlaskaZaplaceno? = null,
        val zrusitSkryto: Boolean = false,
    )

    private val test = sestaveni.jeLadici
    private val lokalni = MutableStateFlow(Lokalni())

    /** Stisk „Zaplaceno“ z této obrazovky běží/běžel: jen tehdy se po `Hotovo` otevře Potvrzení. */
    private var iniciovano = false
    private val kanal = Channel<UdalostQr>(Channel.BUFFERED)

    val udalosti: Flow<UdalostQr> = kanal.receiveAsFlow()

    val uiState: StateFlow<QrUiState> = combine(lokalni, relace.stav) { l, s ->
        QrUiState(
            nacitam = l.nacitam,
            rezervace = l.rezervace,
            qr = l.qr,
            chyba = l.chyba,
            dialog = l.dialog,
            hlaska = l.hlaska,
            probiha = s is StavProdeje.Probiha,
            nejasny = s is StavProdeje.Nejasny,
            zrusitSkryto = l.zrusitSkryto,
            test = test,
        )
    }.stateIn(viewModelScope, SharingStarted.Eagerly, QrUiState(test = test))

    private var prvniStart = true

    init {
        nacti()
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
    }

    /**
     * Načte rezervaci a QR (po restartu i pro „Dokončit“); selže-li, ukáže důvod. Dokud se QR nepotvrdí otevřenou
     * rezervací, **není vidět** (zastaralé QR by zákazník mohl zaplatit s neplatným VS).
     */
    fun nacti() {
        lokalni.update { it.copy(nacitam = true, chyba = null, qr = null) }
        viewModelScope.launch {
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
            lokalni.update { it.copy(hlaska = HlaskaZaplaceno.OBSAZENO) }
        }
    }

    fun overZnovu() = relace.overZnovu()

    /** Potvrzené zrušení: košík zůstává, číslo propadne. */
    fun zrus() {
        val r = lokalni.value.rezervace
        lokalni.update { it.copy(dialog = null) }
        viewModelScope.launch {
            when (val o = relace.zrusQr(r?.poradCis ?: poradCis)) {
                is Odpoved.Obsazeno -> lokalni.update { it.copy(hlaska = HlaskaZaplaceno.OBSAZENO) }

                is Odpoved.Hotova -> when (val v = o.hodnota) {
                    VysledekZruseni.Zruseno -> kanal.trySend(UdalostQr.ZpetDoProdeje)

                    is VysledekZruseni.Selhalo -> zobrazVysledek(v.vysledek)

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

    private fun zobrazVysledek(v: ProdejVysledek<Any?>) {
        val h = naHlasku(v)
        lokalni.update { it.copy(hlaska = h, zrusitSkryto = it.zrusitSkryto || h == HlaskaZaplaceno.RESTART_RADY) }
        // rezervace už není otevřená / platba už je vyřízená: QR se skryje a ukáže se „QR už neplatí“
        if (h == HlaskaZaplaceno.REZERVACE_NEPLATNA || h == HlaskaZaplaceno.UZ_VYRIZENO) nacti()
    }

    private fun naHlasku(v: ProdejVysledek<Any?>): HlaskaZaplaceno = when (v) {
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
        else -> HlaskaZaplaceno.CHYBA
    }
}
