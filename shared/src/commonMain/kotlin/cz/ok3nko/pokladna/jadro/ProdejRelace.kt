package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

/** Typ operace s tržbou nebo rezervací (docs/36 kap. 2.7). Obrazovka reaguje jen na typ, který jí patří. */
enum class TypOperace {
    PRODEJ_HOTOVE,
    QR_REZERVACE,
    QR_ZAPLACENO,
    QR_ZRUSENO,
    PROPADLA_ZAEVIDOVANA,
    PROPADLA_ODMITNUTA,

    /** QR zaplacená před obnovou ze zálohy, „Zaevidovat“ (docs/43 kap. 2.4): vytváří tržbu s časem stisku. */
    QR_PO_OBNOVE_ZAEVIDOVANA,

    /** QR zaplacená před obnovou ze zálohy, „Neevidovat“: tržba nevzniká. */
    QR_PO_OBNOVE_ODMITNUTA,

    /** Potvrzení hodin telefonu (`potvrdCasTelefonu`); tržbu nevytváří. */
    POTVRZENI_CASU,

    /** Storno z Detailu tržby (U4): vytváří zápornou tržbu. */
    STORNO,

    /** Vratka bez vazby na prodej (C3-REQ23): vytváří zápornou tržbu; vlastní typ (Storno obrazovka ji nepřevezme). */
    VRATKA,

    /**
     * Kombinovaná platba, QR nepřišla: zrušení (nebo odmítnutí) QR a prodej převzaté hotovosti (docs/50). Spouští ji
     * QR obrazovka i Prodej, proto ji nese i [HotovostZaQr].
     */
    QR_PRODEJ_HOTOVE,
}

/** Kdo spustil prodej převzaté hotovosti (docs/50 kap. 5); rozhoduje o navigaci a převzetí `Selhal`. */
enum class VlastnikVysledku { QR, PRODEJ }

/** Údaje operace [TypOperace.QR_PRODEJ_HOTOVE]: původní číslo QR a vlastník výsledku. */
data class HotovostZaQr(val poradCis: String, val vlastnik: VlastnikVysledku)

/** Po „Jen zrušit QR“ u kombinace: hotovost [castHotove] z nákupu za [celkem] může být u obsluhy (docs/50 4.2). */
data class PripominkaHotovosti(val castHotove: Halere, val celkem: Halere)

/** Stav operace s tržbou nezávislý na obrazovce (docs/33 kap. 3.3, docs/36 kap. 2.7). */
sealed interface StavProdeje {
    data object Volny : StavProdeje

    data class Probiha(val typ: TypOperace = TypOperace.PRODEJ_HOTOVE, val hotovost: HotovostZaQr? = null) :
        StavProdeje

    /**
     * [dohledana]: tržba se našla až dodatečným čtením (po `Chyba`/`DbNedostupna`), varování nejsou k dispozici.
     * [celkem]: částka prodeje (`null` u dohledané; tu nese `trzba.celkem`, REQ 6).
     */
    data class Hotovo(
        val trzba: HotovaTrzba,
        val dohledana: Boolean,
        val celkem: Halere? = null,
        val typ: TypOperace = TypOperace.PRODEJ_HOTOVE,
        val hotovost: HotovostZaQr? = null,
    ) : StavProdeje

    /** Tržba nevznikla; košík zůstává. */
    data class Selhal(
        val vysledek: ProdejVysledek<Any?>,
        val typ: TypOperace = TypOperace.PRODEJ_HOTOVE,
        val hotovost: HotovostZaQr? = null,
    ) : StavProdeje

    /** Nejde ověřit, zda se operace provedla; nová operace je zakázána, nabízí se [ProdejRelace.overZnovu]. */
    data class Nejasny(val typ: TypOperace = TypOperace.PRODEJ_HOTOVE, val hotovost: HotovostZaQr? = null) :
        StavProdeje
}

/** Odpověď operace, která nevytváří tržbu (rezervace, zrušení, odmítnutí): výsledek, nebo „obsazeno“. */
sealed interface Odpoved<out T> {
    class Hotova<T>(val hodnota: T) : Odpoved<T>

    /** Jiná operace běží nebo čeká na ověření; nic se nezahodilo (docs/36 kap. 2.7). */
    data class Obsazeno(val stav: StavProdeje) : Odpoved<Nothing>
}

/** Výsledek operace s tržbou vrácený přímo volajícímu (bez čtení stavu relace). */
sealed interface VysledekZaevidovani {
    class Hotovo(val trzba: HotovaTrzba) : VysledekZaevidovani

    /** Tržba nevznikla; [vysledek] z jádra (např. `NeverohodnyCas`, `ZarizeniNeovereno`, `RezervaceNeplatna`). */
    class Selhalo(val vysledek: ProdejVysledek<Any?>) : VysledekZaevidovani

    /** Nejde ověřit, zda tržba vznikla (stav `Nejasny`). */
    data object Nejasne : VysledekZaevidovani
}

/** Výsledek rezervace QR. */
sealed interface VysledekRezervace {
    /** [dohledana]: `rezervujQr` skončilo nejasně, rezervace se našla až čtením. */
    class Ok(val rezervace: QrRezervace, val dohledana: Boolean = false) : VysledekRezervace

    /** Rezervace nevznikla. */
    class Selhala(val vysledek: ProdejVysledek<Any?>) : VysledekRezervace

    /**
     * Rezervace [rezervace] vznikla, ale QR nejde sestavit. [zruseno] = číslo se zrušilo; `false` = `zrusQr` selhal a
     * rezervace **zůstala otevřená** (UI to řekne a odkáže na kartu „Nedokončená QR“).
     */
    class SestaveniSelhalo(val qr: VysledekQrPlatby?, val zruseno: Boolean, val rezervace: QrRezervace) :
        VysledekRezervace

    /** Nejde ověřit, zda rezervace vznikla (stav `Nejasny`). */
    data object Nejasna : VysledekRezervace
}

/** Výsledek zrušení rezervace. */
sealed interface VysledekZruseni {
    data object Zruseno : VysledekZruseni

    class Selhalo(val vysledek: ProdejVysledek<Any?>) : VysledekZruseni

    data object Nejasne : VysledekZruseni
}

/** Výsledek načtení QR obrazovky nad otevřenou rezervací. */
sealed interface NactenoQr {
    class Ok(val rezervace: QrRezervace, val qr: VysledekQrPlatby) : NactenoQr

    /** Rezervace už není otevřená (nebo je jiná). */
    data object Neni : NactenoQr

    class Chyba(val vysledek: ProdejVysledek<Any?>) : NactenoQr
}

/** Parametry účtu pro sestavení QR (z `prodejce` a `qr.okamzita`); IBAN/číslo účtu je citlivý údaj, ne do logu. */
class ParametryQr(val iban: String?, val zprava: String?, val okamzita: Boolean) {
    override fun toString() = "ParametryQr(okamzita=$okamzita)"
}

/**
 * Operace s tržbou v aplikačním scope (zavření obrazovky ji nezruší). Každá operace jde přes [vykonej] s jedním
 * `Mutex`; instance jádra se bere při každém volání z aktuálního stavu (docs/33 kap. 3.3).
 *
 * Dvě rodiny operací sdílejí jeden stav [stav]: operace, které **vytvářejí tržbu** (prodej hotově, Zaplaceno QR,
 * zaevidování propadlé QR; výsledek je `Hotovo`/`Selhal`/`Nejasny`), a operace nad **rezervací** (rezervace, zrušení,
 * odmítnutí; výsledek dostane volající, stav se vrátí do `Volny`, jen nejasný výsledek zůstane jako `Nejasny`).
 * Žádná operace se tiše nezahodí: jiná běžící dostane odpověď `Obsazeno`.
 */
@Suppress("TooManyFunctions") // operace s tržbou a rezervací jednoho automatu (docs/36 kap. 2.7)
class ProdejRelace(private val zdroj: ZdrojJadra, private val scope: CoroutineScope) {
    private val mutex = Mutex()
    private val _stav = MutableStateFlow<StavProdeje>(StavProdeje.Volny)
    val stav: StateFlow<StavProdeje> = _stav.asStateFlow()

    private val _zmenaRezervace = MutableStateFlow(0)

    /** Zvýší se po každé operaci, která mohla změnit otevřenou rezervaci (obrazovky si ji znovu přečtou). */
    val zmenaRezervace: StateFlow<Int> = _zmenaRezervace.asStateFlow()

    private val _pripominkaHotovosti = MutableStateFlow<PripominkaHotovosti?>(null)

    /** Připomínka převzaté hotovosti v Prodeji po „Jen zrušit QR“; zmizí s další tržbou nebo novou QR. */
    val pripominkaHotovosti: StateFlow<PripominkaHotovosti?> = _pripominkaHotovosti.asStateFlow()

    fun pripomenHotovost(castHotove: Halere, celkem: Halere) {
        _pripominkaHotovosti.value = PripominkaHotovosti(castHotove, celkem)
    }

    fun zapomenHotovost() {
        _pripominkaHotovosti.value = null
    }

    private val _potvrzeniCasu = MutableStateFlow(0)

    /** Zvýší se po každém úspěšném [potvrdCas]: přechod `Probiha → Volny` může `StateFlow` sloučit a ztratit. */
    val potvrzeniCasu: StateFlow<Int> = _potvrzeniCasu.asStateFlow()

    /** Poslední tržba před pokusem (jen při [StavProdeje.Nejasny]); obal rozlišuje „žádná tržba“ od „neznámo“. */
    private var zaklad: Zaklad = Zaklad(null)

    /** Tržba hledaná při ověření nejasné operace (nová tržba, která odpovídá operaci). */
    private var shodaZnovu: (HotovaTrzba) -> Boolean = { true }

    /** Poslední tržba přečtená před právě běžícím prodejem; `null` = operace ještě nezačala. */
    private var rozpracovany: Zaklad? = null

    /** Spustí prodej hotově; z jiného stavu než Volny/Selhal se ignoruje (dvojitý tap = jeden prodej). */
    fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere) {
        spustTrzbu(TypOperace.PRODEJ_HOTOVE, celkem, { true }) { p -> p.prodejHotove(polozky, celkem) }
    }

    /**
     * Ruční „Zaplaceno“ u otevřené rezervace. `false` = operace se nespustila (jiná běží, nic se nezahodilo; stav
     * zůstává a UI ukáže „Dokončete předchozí operaci“).
     */
    fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere): Boolean =
        spustTrzbu(TypOperace.QR_ZAPLACENO, celkem, { it.poradCis == poradCis }) { p ->
            p.zaplacenoQr(poradCis, celkem, castHotove)
        }

    /** Obsluha potvrdila platbu propadlé QR po restartu (varování bylo zobrazeno před voláním). */
    fun zaevidujPropadlouQr(poradCis: String, celkem: Halere, castHotove: Halere): Boolean =
        spustTrzbu(TypOperace.PROPADLA_ZAEVIDOVANA, celkem, { it.celkem == celkem }) { p ->
            p.zaevidujPropadlouQr(poradCis, celkem, castHotove)
        }

    /**
     * „Zaevidovat“ QR zaplacené před obnovou (docs/43): jako ostatní operace s tržbou jde přes [Mutex] a stav. Tržba
     * vznikne s `dat_trzby` = [cas] stisku a částkou [celkem]; po nejasném výsledku se dohledá jen tržba **s touto
     * částkou a tímto časem** (hotovostní prodej téže částky ji nezastoupí). `Obsazeno` = jiná operace běží nebo čeká
     * na ověření (včetně nejasného prodeje), nic se nezahodilo a jádro se nevolalo. **Výsledek se vrací volajícímu**
     * ([VysledekZaevidovani]), ne jen přes [stav]: `Selhal` s `NeverohodnyCas` si převezme karta času a hned ho
     * uvolní (`novy`), volající by ho ze stavu nepřečetl.
     */
    suspend fun zaevidujQrPoObnove(poradCis: String, celkem: Halere, cas: Long): Odpoved<VysledekZaevidovani> {
        val vysledek = CompletableDeferred<VysledekZaevidovani>()
        val spusteno = spustTrzbu(
            TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA,
            celkem,
            { it.typ == TypTrzby.PRODEJ && it.celkem == celkem && it.datTrzby == cas },
            vysledek,
        ) { p -> p.zaevidujQrPoObnove(poradCis) }
        return if (spusteno) Odpoved.Hotova(vysledek.await()) else Odpoved.Obsazeno(_stav.value)
    }

    /** „Neevidovat“: platba z [zaevidujQrPoObnove] se odebere ze seznamu; jiná běžící operace dostane `Obsazeno`. */
    suspend fun odmitniQrPoObnove(poradCis: String): Odpoved<ProdejVysledek<Unit>> =
        behRezervace(TypOperace.QR_PO_OBNOVE_ODMITNUTA, ProdejVysledek.Chyba("Nejasne")) { p ->
            p.odmitniQrPoObnove(poradCis)
        }

    /**
     * T3: storno [puvodni] tržby na [castka] (kladná; tržba storna má `celkem = −castka`). Výsledek jde do [stav]
     * (`Hotovo`/`Selhal`/`Nejasny` s typem [TypOperace.STORNO]); `false` = jiná operace běží nebo čeká na ověření,
     * nic se nezahodilo a volání jádra se neprovedlo. Po `Chyba`/`DbNedostupna` se storno dohledá přes
     * `posledniTrzba()`: nová tržba typu `STORNO` s `celkem = −castka` (vazbu `HotovaTrzba` nenese).
     */
    fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni): Boolean {
        val zaporne = Halere(-castka.hodnota)
        return spustTrzbu(TypOperace.STORNO, zaporne, { it.typ == TypTrzby.STORNO && it.celkem == zaporne }) { p ->
            p.storno(puvodni, castka, zpusob)
        }
    }

    /**
     * C3-REQ23: vratka bez vazby (`celkem = −castka`), vlastní typ [TypOperace.VRATKA] (Storno obrazovka ji nepřevezme,
     * Prodej ji nezobrazí); jinak jako [storno]: `false` = jiná operace běží nebo čeká na ověření. Po `Chyba` /
     * `DbNedostupna` se vratka dohledá přes `posledniTrzba()` (nová tržba typu `STORNO` s `celkem = −castka`).
     */
    fun vratkaBezVazby(castka: Halere, zpusob: ZpusobVraceni, duvod: DuvodBezVazby, puvodniPoradCis: String?): Boolean {
        val zaporne = Halere(-castka.hodnota)
        return spustTrzbu(TypOperace.VRATKA, zaporne, { it.typ == TypTrzby.STORNO && it.celkem == zaporne }) { p ->
            p.vratkaBezVazby(castka, zpusob, duvod, puvodniPoradCis)
        }
    }

    /**
     * T2: přidělí číslo a rezervuje QR na [celkem] - [castHotove] (kombinovaná platba: [castHotove] > 0, docs/50).
     * Ihned po rezervaci se sestaví QR; selže-li to, rezervace se v téže operaci zruší (docs/36 kap. 5.1).
     */
    suspend fun rezervujQr(
        polozky: List<NovaPolozka>,
        celkem: Halere,
        ucet: ParametryQr,
        castHotove: Halere = Halere(0),
    ): Odpoved<VysledekRezervace> = behRezervace(TypOperace.QR_REZERVACE, VysledekRezervace.Nejasna) { p ->
        val vysledek = when (val v = p.rezervujQr(polozky, celkem, castHotove)) {
            is ProdejVysledek.Ok -> sestavNeboZrus(p, v.hodnota, ucet)

            // rollback nebo ztracený výsledek: rezervace mohla vzniknout → ověřit čtením
            is ProdejVysledek.Chyba, is ProdejVysledek.DbNedostupna -> when (val o = p.otevrenaRezervace()) {
                is ProdejVysledek.Ok -> dohledana(o.hodnota, celkem, castHotove, v)
                else -> VysledekRezervace.Nejasna
            }

            else -> VysledekRezervace.Selhala(v)
        }
        // neúspěšný pokus o novou QR převzatou hotovost nevyřešil, připomínka zůstává
        if (vysledek is VysledekRezervace.Ok) zapomenHotovost()
        vysledek
    }

    /**
     * Rezervace nalezená po nejasném `rezervujQr` patří tomuto pokusu jen při shodném rozpadu (`celkem` a hotovostní
     * část). Jiná otevřená rezervace (např. z dřívějška) se nepřivlastní: je to `RezervaceExistuje` a převezme ji
     * karta „Nedokončená QR“.
     */
    private fun dohledana(
        r: QrRezervace?,
        celkem: Halere,
        castHotove: Halere,
        puvodni: ProdejVysledek<Any?>,
    ): VysledekRezervace = when {
        r == null -> VysledekRezervace.Selhala(puvodni)
        r.celkem == celkem && r.castHotove == castHotove -> VysledekRezervace.Ok(r, dohledana = true)
        else -> VysledekRezervace.Selhala(ProdejVysledek.RezervaceExistuje(r.poradCis))
    }

    /**
     * Kombinovaná platba, QR nepřišla (docs/50 kap. 2): zruší otevřenou rezervaci [poradCis] a zaeviduje [castHotove]
     * jako hotovostní tržbu. Částku do `core` neposílá (bere ji z rezervace), tady slouží jen k dohledání po nejasném
     * výsledku. Stav nese [HotovostZaQr] s [vlastnik]em; `false` = operace se nespustila.
     */
    fun zrusQrProdejHotove(poradCis: String, castHotove: Halere, vlastnik: VlastnikVysledku): Boolean =
        spustHotovostZaQr(poradCis, castHotove, vlastnik) { p -> p.zrusQrProdejHotove(poradCis) }

    /** Jako [zrusQrProdejHotove] pro QR propadlou po restartu řady (platba nepřišla). */
    fun odmitniPropadlouQrProdejHotove(poradCis: String, castHotove: Halere, vlastnik: VlastnikVysledku): Boolean =
        spustHotovostZaQr(poradCis, castHotove, vlastnik) { p -> p.odmitniPropadlouQrProdejHotove(poradCis) }

    private fun spustHotovostZaQr(
        poradCis: String,
        castHotove: Halere,
        vlastnik: VlastnikVysledku,
        volani: suspend (ProdejPristup) -> ProdejVysledek<HotovaTrzba>,
    ): Boolean = spustTrzbu(
        TypOperace.QR_PRODEJ_HOTOVE,
        castHotove,
        { it.typ == TypTrzby.PRODEJ && it.celkem == castHotove },
        hotovost = HotovostZaQr(poradCis, vlastnik),
        volani = volani,
    )

    private suspend fun sestavNeboZrus(p: ProdejPristup, r: QrRezervace, ucet: ParametryQr): VysledekRezervace {
        val q = p.sestavQr(r, ucet.iban, ucet.zprava, ucet.okamzita)
        val ok = (q as? ProdejVysledek.Ok)?.hodnota is VysledekQrPlatby.Ok
        if (ok) return VysledekRezervace.Ok(r)
        // QR nejde ukázat → číslo se nesmí držet otevřené
        val zruseno = p.zrusQr(r.poradCis) is ProdejVysledek.Ok
        return VysledekRezervace.SestaveniSelhalo((q as? ProdejVysledek.Ok)?.hodnota, zruseno, r)
    }

    /** T2b: zrušení rezervace (číslo propadne). */
    suspend fun zrusQr(poradCis: String): Odpoved<VysledekZruseni> =
        behRezervace(TypOperace.QR_ZRUSENO, VysledekZruseni.Nejasne) { p ->
            when (val v = p.zrusQr(poradCis)) {
                is ProdejVysledek.Ok -> VysledekZruseni.Zruseno

                is ProdejVysledek.Chyba, is ProdejVysledek.DbNedostupna -> when (val o = p.otevrenaRezervace()) {
                    is ProdejVysledek.Ok ->
                        if (o.hodnota?.poradCis == poradCis) VysledekZruseni.Selhalo(v) else VysledekZruseni.Zruseno

                    else -> VysledekZruseni.Nejasne
                }

                else -> VysledekZruseni.Selhalo(v)
            }
        }

    /** Obsluha platbu propadlé QR po restartu odmítla. */
    suspend fun odmitniPropadlouQr(poradCis: String): Odpoved<ProdejVysledek<Unit>> =
        behRezervace(TypOperace.PROPADLA_ODMITNUTA, ProdejVysledek.Chyba("Nejasne")) { p ->
            p.odmitniPropadlouQr(poradCis)
        }

    /**
     * Ověří čas bez vzniku tržby (karta času před převzetím hotovosti, docs/29 kap. 4.3); jen čtení pod stejným
     * `Mutex`, stav operace nemění.
     */
    suspend fun overCas(): ProdejVysledek<Unit> = try {
        vykonej { it.overCas() }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        ProdejVysledek.Chyba(e::class.simpleName ?: "Vyjimka")
    }

    /**
     * Potvrzení hodin telefonu zmrazeným [token]em (jedno ověření = jedna akce): jedna operace pod `Mutex`, jiná běžící
     * operace dostane `Obsazeno`. Opakování po chybě je bezpečné, proto výjimka není `Nejasny`, ale `Chyba`.
     */
    suspend fun potvrdCas(token: TokenPotvrzeni): Odpoved<ProdejVysledek<Unit>> {
        // chybová karta po `Selhal` patří někomu jinému: po potvrzení se vrátí (z Volny zůstane Volny)
        val pred = _stav.value
        if (!zahaj(TypOperace.POTVRZENI_CASU)) return Odpoved.Obsazeno(_stav.value)
        val beh = scope.async {
            val vysledek = try {
                vykonej { it.potvrdCasTelefonu(token) }
            } catch (e: CancellationException) {
                if (!isActive) throw e
                ProdejVysledek.Chyba("Zruseno")
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                ProdejVysledek.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            _stav.value = if (pred is StavProdeje.Selhal) pred else StavProdeje.Volny
            if (vysledek is ProdejVysledek.Ok) _potvrzeniCasu.update { it + 1 }
            vysledek
        }
        return Odpoved.Hotova(beh.await())
    }

    /** Přečte otevřenou rezervaci (karta „Nedokončená QR“); jen čtení, počká na běžící operaci. */
    suspend fun nactiRezervaci(): ProdejVysledek<QrRezervace?> = try {
        vykonej { it.otevrenaRezervace() }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        ProdejVysledek.Chyba(e::class.simpleName ?: "Vyjimka")
    }

    /** Načte rezervaci [poradCis] a sestaví QR; jen čtení. */
    suspend fun nactiQr(poradCis: String, ucet: ParametryQr): NactenoQr = try {
        vykonej { p ->
            when (val o = p.otevrenaRezervace()) {
                is ProdejVysledek.Ok -> {
                    val r = o.hodnota
                    if (r == null || r.poradCis != poradCis) {
                        NactenoQr.Neni
                    } else {
                        when (val q = p.sestavQr(r, ucet.iban, ucet.zprava, ucet.okamzita)) {
                            is ProdejVysledek.Ok -> NactenoQr.Ok(r, q.hodnota)
                            else -> NactenoQr.Chyba(q)
                        }
                    }
                }

                else -> NactenoQr.Chyba(o)
            }
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        NactenoQr.Chyba(ProdejVysledek.Chyba(e::class.simpleName ?: "Vyjimka"))
    }

    /** Znovu ověří nejasnou operaci (jen po [StavProdeje.Nejasny]). */
    fun overZnovu() {
        val s = _stav.value as? StavProdeje.Nejasny ?: return
        if (!_stav.compareAndSet(s, StavProdeje.Probiha(s.typ, s.hotovost))) return
        val z = zaklad
        val shoda = shodaZnovu
        scope.launch {
            if (s.typ.vytvariTrzbu) {
                val konec = try {
                    vykonej { p -> overeni(p, s.typ, z, ProdejVysledek.Chyba("Neulozeno"), shoda) }
                } catch (e: CancellationException) {
                    if (!isActive) throw e
                    Konec.Nejasny(z, s.typ, shoda)
                } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                    Konec.Nejasny(z, s.typ, shoda)
                }
                pouzij(konec, s.hotovost)
                if (s.typ.meniRezervaci) zmenaRezervace()
            } else {
                // operace nad rezervací: stačí, že se rezervace dá přečíst; kartu „Nedokončená QR“ odvodí obrazovka
                val cteni = nactiRezervaci()
                _stav.value = if (cteni is ProdejVysledek.Ok) StavProdeje.Volny else StavProdeje.Nejasny(s.typ)
                zmenaRezervace()
            }
        }
    }

    /** Po potvrzení tržby (nebo zahození chyby) zpět do výchozího stavu; z Probiha a Nejasny se ignoruje. */
    fun novy() {
        while (true) {
            val s = _stav.value
            if (s is StavProdeje.Probiha || s is StavProdeje.Nejasny) return
            if (_stav.compareAndSet(s, StavProdeje.Volny)) return
        }
    }

    /** Poslední tržba (karta po restartu, Potvrzení po restartu); `null` i při chybě čtení. */
    suspend fun nactiPosledni(): HotovaTrzba? = try {
        (vykonej { it.posledniTrzba() } as? ProdejVysledek.Ok)?.hodnota
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        null
    }

    /**
     * Jediný vstup operací s tržbou – jeden [Mutex] pro všechny (prodej, QR, propadlá QR; později storno). Jádro se
     * bere z aktuálního [ZdrojJadra]; není-li otevřené, vznikne `IllegalStateException`.
     */
    internal suspend fun <T> vykonej(op: suspend (ProdejPristup) -> T): T = mutex.withLock {
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: error("Jádro není otevřené")
        op(j.prodej)
    }

    /**
     * Dialog rozhodnutí o zařízení (U10a): zápis stisku Zaplaceno, `zvolZ` nebo `potvrdPuvodniTelefon` mohly změnit
     * rezervaci (po `zvolZ` propadne), proto QR obrazovka a karta Nedokončená QR ji znovu přečtou.
     */
    fun oznamZmenuRezervace() = zmenaRezervace()

    private fun zmenaRezervace() {
        _zmenaRezervace.update { it + 1 }
    }

    private fun zahaj(typ: TypOperace, hotovost: HotovostZaQr? = null): Boolean {
        while (true) {
            val s = _stav.value
            if (s !is StavProdeje.Volny && s !is StavProdeje.Selhal) return false
            if (_stav.compareAndSet(s, StavProdeje.Probiha(typ, hotovost))) return true
        }
    }

    /** Operace, která vytváří tržbu: výsledek `Hotovo`/`Selhal`/`Nejasny` ve stavu; `false` = nespustila se. */
    private fun spustTrzbu(
        typ: TypOperace,
        celkem: Halere,
        shoda: (HotovaTrzba) -> Boolean,
        vysledek: CompletableDeferred<VysledekZaevidovani>? = null,
        hotovost: HotovostZaQr? = null,
        volani: suspend (ProdejPristup) -> ProdejVysledek<HotovaTrzba>,
    ): Boolean {
        if (!zahaj(typ, hotovost)) return false
        rozpracovany = null
        scope.launch {
            val konec = try {
                vykonej { p -> provedTrzbu(p, typ, celkem, shoda, volani) }
            } catch (e: CancellationException) {
                // zrušení celého scope (konec procesu) se propustí; zrušení jen operace (scope žije) = nejistý výsledek
                if (!isActive) throw e
                nejistyNeboSelhal(typ, shoda)
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                // nečekaná výjimka: po přečtení základu nevíme, zda se operace uložila → ověří obsluha
                nejistyNeboSelhal(typ, shoda)
            }
            pouzij(konec, hotovost)
            vysledek?.complete(konec.naVysledek())
            if (typ.meniRezervaci) zmenaRezervace()
        }
        return true
    }

    private fun Konec.naVysledek(): VysledekZaevidovani = when (this) {
        is Konec.Hotovo -> VysledekZaevidovani.Hotovo(trzba)
        is Konec.Selhal -> VysledekZaevidovani.Selhalo(vysledek)
        is Konec.Nejasny -> VysledekZaevidovani.Nejasne
    }

    /**
     * Operace nad rezervací: výsledek dostane volající, stav se vrací do `Volny` (nejasný výsledek = `Nejasny`).
     * Operace běží v aplikačním scope, takže ji zavření obrazovky nezruší.
     */
    private suspend fun <T> behRezervace(typ: TypOperace, nejasny: T, blok: suspend (ProdejPristup) -> T): Odpoved<T> {
        if (!zahaj(typ)) return Odpoved.Obsazeno(_stav.value)
        val beh = scope.async {
            val vysledek = try {
                vykonej(blok)
            } catch (e: CancellationException) {
                if (!isActive) throw e
                nejasny
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                nejasny
            }
            _stav.value = if (vysledek === nejasny) StavProdeje.Nejasny(typ) else StavProdeje.Volny
            zmenaRezervace()
            vysledek
        }
        return Odpoved.Hotova(beh.await())
    }

    /** Po přečtení základu je výsledek nejistý, před ním se nic nezačalo (operace nevznikla). */
    private fun nejistyNeboSelhal(typ: TypOperace, shoda: (HotovaTrzba) -> Boolean): Konec =
        rozpracovany?.let { Konec.Nejasny(it, typ, shoda) }
            ?: Konec.Selhal(ProdejVysledek.Chyba("Vyjimka"), typ)

    private fun pouzij(k: Konec, hotovost: HotovostZaQr?) {
        // jen prodej tohoto nákupu; storno, vratka ani zaevidování jiné platby převzatou hotovost neřeší
        if (k is Konec.Hotovo && k.typ.resiPrevzatou) zapomenHotovost()
        _stav.value = when (k) {
            is Konec.Hotovo -> StavProdeje.Hotovo(k.trzba, k.dohledana, k.celkem, k.typ, hotovost)

            is Konec.Selhal -> StavProdeje.Selhal(k.vysledek, k.typ, hotovost)

            is Konec.Nejasny -> {
                zaklad = k.zaklad
                shodaZnovu = k.shoda
                StavProdeje.Nejasny(k.typ, hotovost)
            }
        }
    }

    private suspend fun provedTrzbu(
        p: ProdejPristup,
        typ: TypOperace,
        celkem: Halere,
        shoda: (HotovaTrzba) -> Boolean,
        volani: suspend (ProdejPristup) -> ProdejVysledek<HotovaTrzba>,
    ): Konec {
        // poslední tržba před operací; nejde-li přečíst, operace se nezačne
        val pred = p.posledniTrzba()
        if (pred !is ProdejVysledek.Ok) return Konec.Selhal(pred, typ)
        val z = Zaklad(pred.hodnota?.id)
        rozpracovany = z
        return when (val v = volani(p)) {
            is ProdejVysledek.Ok -> Konec.Hotovo(v.hodnota, false, celkem, typ)

            // rollback transakce → tržba nevznikla, přesto konzervativně ověřit
            is ProdejVysledek.Chyba, is ProdejVysledek.DbNedostupna -> overeni(p, typ, z, v, shoda)

            else -> Konec.Selhal(v, typ)
        }
    }

    private suspend fun overeni(
        p: ProdejPristup,
        typ: TypOperace,
        z: Zaklad,
        puvodni: ProdejVysledek<Any?>,
        shoda: (HotovaTrzba) -> Boolean,
    ): Konec = when (val d = p.posledniTrzba()) {
        is ProdejVysledek.Ok -> {
            val t = d.hodnota
            if (t != null && t.id != z.id && shoda(t)) {
                Konec.Hotovo(t.copy(varovani = emptyList()), true, null, typ)
            } else {
                Konec.Selhal(puvodni, typ)
            }
        }

        else -> Konec.Nejasny(z, typ, shoda)
    }

    private class Zaklad(val id: TrzbaId?)

    private sealed interface Konec {
        class Hotovo(val trzba: HotovaTrzba, val dohledana: Boolean, val celkem: Halere?, val typ: TypOperace) : Konec

        class Selhal(val vysledek: ProdejVysledek<Any?>, val typ: TypOperace) : Konec

        class Nejasny(val zaklad: Zaklad, val typ: TypOperace, val shoda: (HotovaTrzba) -> Boolean) : Konec
    }
}

private val TypOperace.vytvariTrzbu: Boolean
    get() = this == TypOperace.PRODEJ_HOTOVE || this == TypOperace.QR_ZAPLACENO ||
        this == TypOperace.PROPADLA_ZAEVIDOVANA || this == TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA ||
        this == TypOperace.STORNO || this == TypOperace.VRATKA || this == TypOperace.QR_PRODEJ_HOTOVE

/** Úspěch operace ukončí připomínku převzaté hotovosti. */
private val TypOperace.resiPrevzatou: Boolean
    get() = this == TypOperace.PRODEJ_HOTOVE || this == TypOperace.QR_ZAPLACENO ||
        this == TypOperace.QR_PRODEJ_HOTOVE

/** Operace, po které se znovu čte otevřená rezervace (ne prodej hotově, storno ani vratka). */
private val TypOperace.meniRezervaci: Boolean
    get() = this != TypOperace.PRODEJ_HOTOVE && this != TypOperace.STORNO && this != TypOperace.VRATKA
