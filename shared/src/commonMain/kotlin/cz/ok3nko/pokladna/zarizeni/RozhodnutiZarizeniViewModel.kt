package cz.ok3nko.pokladna.zarizeni

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.cas.PotvrzeniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasuUi
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PotvrzeniZarizeni
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.VolbaZ
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.random.Random

/** Fáze dialogu rozhodnutí o zařízení (docs/36 kap. 2.5). */
enum class FazeDialogu {
    /** Zjišťuje se pokladna a u `RESTART_RADY` otevřená QR rezervace. */
    NACITAM,

    /** K1: „Přišla platba za QR č. X (Y Kč)?“ před volbou Z. */
    QR_OTAZKA,

    /** Pokladnu nebo rezervaci nešlo přečíst: volba Z se nepustí (fail-closed), jen „Zkusit znovu“. */
    CTENI_SELHALO,

    /** Volba Z (a odpovědi o klonu). */
    VOLBA,
}

/** Hláška v dialogu (text z resources). */
enum class HlaskaZarizeni {
    /** `Neaktualni`: situace se změnila, volba se načte znovu. */
    NEAKTUALNI,
    Z_NENI_VOLNE,
    Z_VYCERPANO,
    ID_POKL_MUSI_BYT_NOVE,
    VYZADUJE_POTVRZENI,
    NEVEROHODNY_CAS,
    NEPLATNE_UDAJE,
    ZNACKA_NEZAPSANA,
    NEPOVOLENO,
    ZAVRENO,
    CHYBA,

    /** `zaplacenoQr` nezapsalo stisk (`NeverohodnyCas`): na `zvolZ` se nepokračuje. */
    QR_NEZAPSANO,
    QR_CHYBA,

    /** Stisk se nezapsal, v telefonu došlo místo. */
    QR_PLNE_ULOZISTE,
}

/**
 * Stav dialogu klonu (docs/36 kap. 2.5). [rozhodnuti] se porovnává identitou (`===`) jako v `core`. [jinyTelefon] je
 * ve výchozím stavu vždy `true` (odpověď „Jiný telefon“); [puvodniProdava] `null` = bez odpovědi (u klonu povinná).
 */
data class DialogZarizeniUi(
    val duvod: DuvodRozhodnuti,
    val puvodniTelefonPovolen: Boolean,
    val faze: FazeDialogu = FazeDialogu.NACITAM,
    val qr: QrRezervace? = null,
    val jinyTelefon: Boolean = true,
    val puvodniProdava: Boolean? = null,
    val idPokl: String = "",
    val volba: VolbaZ? = null,
    val vybraneZ: Int? = null,
    val potvrzeniNeuplne: Boolean = false,
    val prace: Boolean = false,
    val hlaska: HlaskaZarizeni? = null,
    /** Potvrzovací dialog bez PINu před `potvrdPuvodniTelefon`. */
    val potvrzeniPuvodni: Boolean = false,
    /** `zvolZ` vrátilo `VyzadujePotvrzeni` i u úplné volby: zaškrtnutí je pak povinné. */
    val potvrzeniVyzadovano: Boolean = false,
    /** Potvrzovací dialog před „Ne, nepřišla“ (rezervace propadne, nelze to vrátit). */
    val potvrzeniNe: Boolean = false,
    /** Karta a dialog potvrzení času (K1, `NeverohodnyCas` s tokenem). */
    val cas: PotvrzeniCasuUi = PotvrzeniCasuUi(),
    /** Rozhodnutí z `core` (identita `===`); `null` jen v ukázkách (preview). */
    val rozhodnuti: RozhodnutiZarizeni? = null,
    /** Dříve použitá Z (číslice 1–9) a poslední číslo účtenky; jen u [VolbaZ.trezorMuzeBytStary] (docs/54 R-Z1). */
    val drivePouzitaZ: String = "",
    val posledniCislo: String = "",
    val posledniNeplatne: Boolean = false,
    /** Vstupy, se kterými je načtená [volba]; jiné zadané vstupy je třeba nejdřív použít ([udajeNepouzite]). */
    val drivePouzitaZNactena: String = "",
    val posledniCisloNactene: String = "",
) {
    val klon: Boolean
        get() = duvod == DuvodRozhodnuti.JINA_INSTALACE || duvod == DuvodRozhodnuti.ZNACKA_CHYBI

    /** Obsluha zadala čísla, která [volba] ještě nezná: `zvolZ` by je zahodilo. */
    val udajeNepouzite: Boolean
        get() = drivePouzitaZ != drivePouzitaZNactena || posledniCislo != posledniCisloNactene

    /** Volbu se zadanými čísly se nepodařilo načíst: UI nabídne opakování. */
    val nacteniSCislySelhalo: Boolean
        get() = volba == null && !prace && (drivePouzitaZNactena.isNotEmpty() || posledniCisloNactene.isNotEmpty())

    /** Je třeba výslovné potvrzení (neúplná volba z `core`, nebo požadavek `core` po `zvolZ`). */
    val vyzadujePotvrzeni: Boolean get() = volba != null && (!volba.uplne || potvrzeniVyzadovano)

    /** Lze volat `zvolZ`: Z z volných, potvrzená neúplná volba, u klonu zodpovězené „originál prodává dál“. */
    val lzeZvolit: Boolean
        get() = jinyTelefon && !prace && volba != null && vybraneZ != null && vybraneZ in volba.volnaZ &&
            (!vyzadujePotvrzeni || potvrzeniNeuplne) && !udajeNepouzite && (!klon || puvodniProdava != null) &&
            (puvodniProdava != true || idPokl.isNotBlank())
}

/**
 * ViewModel dialogu rozhodnutí o zařízení (U10a, docs/36 kap. 2.5). Dialog je modální a prodej je do rozhodnutí
 * zakázaný (karta `ZARIZENI_CEKA`). Doménu nerozhoduje: `core` vrací výsledky, UI je jen mapuje na hlášky.
 * `zvolZ` a `potvrdPuvodniTelefon` jdou **mimo `ProdejRelace.vykonej`**, `zaplacenoQr` (K1) přes ni.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // akce dialogu klonu a K1
class RozhodnutiZarizeniViewModel(
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    private val nahoda: Random = Random.Default,
) : ViewModel() {
    private val cas = PotvrzeniCasu(relace)

    private val rozhodnuti: Flow<RozhodnutiZarizeni?> = zdroj.stav.flatMapLatest { s ->
        (s as? StavJadra.Otevreno)?.jadro?.rozhodnutiZarizeni ?: flowOf(null)
    }
    private val lok = MutableStateFlow<DialogZarizeniUi?>(null)

    /** Stav dialogu; `null` = žádné rozhodnutí o zařízení (nebo ho řeší onboarding): dialog se nezobrazí. */
    val stav: StateFlow<DialogZarizeniUi?> = combine(rozhodnuti, lok, cas.ui) { r, l, c ->
        l?.takeIf { r != null && it.rozhodnuti === r }?.copy(cas = c)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** Dosavadní `id_pokl` pokladny (výchozí hodnota u klonu bez změny). */
    private var soucasnyIdPokl = ""

    /** Poslední odpověď K1 (po potvrzení času se stisk zopakuje). */
    private var posledniNe = false

    init {
        viewModelScope.launch { rozhodnuti.collect { prijmi(it) } }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    private suspend fun prijmi(r: RozhodnutiZarizeni?) {
        if (r != null && lok.value?.rozhodnuti === r) return
        // změna i zánik rozhodnutí: starý verdikt času a odpověď K1 nesmí platit pro nové rozhodnutí
        posledniNe = false
        cas.reset()
        if (r == null) {
            lok.value = null
            return
        }
        lok.value = DialogZarizeniUi(r.duvod, r.puvodniTelefonPovolen, rozhodnuti = r)
        uvod(r)
    }

    /**
     * Úvod: `id_pokl` pokladny (nečitelná pokladna = chybová fáze, fail-closed) a u `RESTART_RADY` otevřená QR
     * rezervace (K1), jinak rovnou volba Z. Bez pokladny (onboarding PRODUKCE s `NOVA_DB`) dialog nevzniká.
     */
    @Suppress("ReturnCount") // větve úvodu: bez pokladny, chyba čtení, volba Z
    private suspend fun uvod(r: RozhodnutiZarizeni) {
        when (val p = jadro()?.pokladna()) {
            is CtenaPokladna.Existuje -> soucasnyIdPokl = p.udaje.idPokl

            // onboarding volí Z sám (`nactiVolbuZ(r, …)` + `zalozPokladnu`), dialog by mu zasahoval
            CtenaPokladna.Zadna -> if (r.duvod == DuvodRozhodnuti.NOVA_DB) {
                lok.update { s -> if (s?.rozhodnuti === r) null else s }
                return
            } else {
                // bez pokladny jen u `NOVA_DB`; jiný důvod bez pokladny je nekonzistence → fail-closed
                return upravPro(r) { it.copy(faze = FazeDialogu.CTENI_SELHALO) }
            }

            else -> return upravPro(r) { it.copy(faze = FazeDialogu.CTENI_SELHALO) }
        }
        upravPro(r) { it.copy(idPokl = soucasnyIdPokl) }
        if (r.duvod != DuvodRozhodnuti.RESTART_RADY) return prejdiNaVolbu(r)
        when (val v = relace.nactiRezervaci()) {
            is ProdejVysledek.Ok -> {
                val q = v.hodnota
                if (q == null) {
                    prejdiNaVolbu(r)
                } else {
                    upravPro(r) { it.copy(faze = FazeDialogu.QR_OTAZKA, qr = q) }
                }
            }

            else -> upravPro(r) { it.copy(faze = FazeDialogu.CTENI_SELHALO) }
        }
    }

    /** „Zkusit znovu“ po selhání čtení pokladny nebo rezervace. */
    fun zkusZnovuCteni() {
        val r = lok.value?.rozhodnuti ?: return
        upravPro(r) { it.copy(faze = FazeDialogu.NACITAM, hlaska = null) }
        viewModelScope.launch { uvod(r) }
    }

    private suspend fun prejdiNaVolbu(r: RozhodnutiZarizeni) {
        upravPro(r) { it.copy(faze = FazeDialogu.VOLBA) }
        nactiVolbu(r)
    }

    // --- K1: platba za otevřenou QR ---

    fun qrAno() = qrOdpoved(ne = false)

    /** „Nevím“ = jako „Ano“: nejdřív se zapíše stisk, aby platba nezmizela. */
    fun qrNevim() = qrOdpoved(ne = false)

    /** „Ne, nepřišla“ nejdřív potvrzovací dialog (rezervace propadne a nelze to vrátit). */
    fun qrNe() {
        val s = lok.value ?: return
        if (s.faze == FazeDialogu.QR_OTAZKA && !s.prace) upravPro(s.rozhodnuti) { it.copy(potvrzeniNe = true) }
    }

    fun zavriPotvrzeniNe() {
        val s = lok.value ?: return
        upravPro(s.rozhodnuti) { it.copy(potvrzeniNe = false) }
    }

    /** Potvrzené „Ne“: bez stisku a karty jen u čisté QR (`castkaQr = celkem`); kombinovaná vždy přes stisk. */
    fun potvrdQrNe() {
        val s = lok.value ?: return
        upravPro(s.rozhodnuti) { it.copy(potvrzeniNe = false) }
        qrOdpoved(ne = true)
    }

    @Suppress("ReturnCount") // stráže stavu dialogu před zápisem stisku
    private fun qrOdpoved(ne: Boolean) {
        val s = lok.value ?: return
        val q = s.qr ?: return
        if (s.prace || s.faze != FazeDialogu.QR_OTAZKA) return
        val r = s.rozhodnuti ?: return
        posledniNe = ne
        if (ne && q.castkaQr == q.celkem) {
            viewModelScope.launch { prejdiNaVolbu(r) }
            return
        }
        upravPro(r) { it.copy(prace = true, hlaska = null) }
        viewModelScope.launch {
            val v = try {
                relace.vykonej { it.zaplacenoQr(q.poradCis, q.celkem, q.castHotove) }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                null
            }
            when (v) {
                // `RestartRady` = stisk zapsán; `RezervaceNeplatna` = rezervace už není otevřená (není co zapsat)
                ProdejVysledek.RestartRady, ProdejVysledek.RezervaceNeplatna -> {
                    relace.oznamZmenuRezervace()
                    upravPro(r) { it.copy(prace = false) }
                    prejdiNaVolbu(r)
                }

                // stisk se nezapsal: na `zvolZ` se nepokračuje; s tokenem lze potvrdit čas a stisk zopakovat
                is ProdejVysledek.NeverohodnyCas -> {
                    cas.prijmi(v)
                    upravPro(r) { it.copy(prace = false, hlaska = HlaskaZarizeni.QR_NEZAPSANO) }
                }

                // platba už je vyřízená: rezervace se načte znovu (úvod rozhodne, zda je ještě otevřená)
                is ProdejVysledek.UzVyrizeno -> {
                    relace.oznamZmenuRezervace()
                    upravPro(r) { it.copy(prace = false, faze = FazeDialogu.NACITAM) }
                    uvod(r)
                }

                // jiná chyba: fail-closed (nepokračovat bez zapsaného stisku)
                else -> upravPro(r) { it.copy(prace = false, hlaska = hlaskaStisku(v)) }
            }
        }
    }

    /** Stisk se nezapsal; `null` = nečekaná výjimka. */
    private fun hlaskaStisku(v: ProdejVysledek<*>?): HlaskaZarizeni {
        val plno = (v as? ProdejVysledek.Chyba)?.plneUloziste == true
        return if (plno) HlaskaZarizeni.QR_PLNE_ULOZISTE else HlaskaZarizeni.QR_CHYBA
    }

    // --- potvrzení času u K1 (bez PINu; dialog z U2b) ---

    /** „Hodiny jsou správné“: dialog z posledního verdiktu (`overCas` by za rozhodnutí vrátil `ZarizeniNeovereno`). */
    fun hodinySpravne() = cas.otevriDialogZVerdiktu()

    fun casVstup(v: String) = cas.zmenVstup(v)

    fun casZavri() = cas.zavriDialog()

    /** Potvrdí čas; je-li po potvrzení v pořádku, stisk Zaplaceno se zopakuje. */
    fun casPotvrd() {
        viewModelScope.launch { if (cas.potvrd()) qrOdpoved(ne = posledniNe) }
    }

    // --- odpovědi o zařízení ---

    /** Přepínač „Jiný telefon“ (výchozí) / „Tentýž telefon“; druhá možnost jen při `puvodniTelefonPovolen`. */
    fun vyberJinyTelefon(jiny: Boolean) {
        val s = lok.value ?: return
        if (!jiny && !s.puvodniTelefonPovolen) return
        upravPro(s.rozhodnuti) { it.copy(jinyTelefon = jiny, hlaska = null) }
    }

    fun odpovedPuvodniProdava(prodava: Boolean) {
        val s = lok.value ?: return
        // originál prodává dál → `id_pokl` musí být nové; nabídne se nové, jinak zůstává dosavadní
        upravPro(s.rozhodnuti) {
            it.copy(
                puvodniProdava = prodava,
                idPokl = if (prodava) UdajePokladny.vychoziIdPokl(nahoda) else soucasnyIdPokl,
                hlaska = null,
            )
        }
        if (prodava && s.klon) nactiQrKlonu(s.rozhodnuti)
    }

    /**
     * „Originál prodává dál“: otevřená rezervace tu propadne bez karty, dialog proto upozorní na převzatou hotovost
     * (docs/50 kap. 4.4). Selhání čtení volbu nezdržuje.
     */
    private fun nactiQrKlonu(r: RozhodnutiZarizeni?) {
        viewModelScope.launch {
            val q = (relace.nactiRezervaci() as? ProdejVysledek.Ok)?.hodnota
            upravPro(r) { it.copy(qr = q) }
        }
    }

    fun zmenIdPokl(v: String) {
        val s = lok.value ?: return
        upravPro(s.rozhodnuti) { it.copy(idPokl = v.trim().take(MAX_ID_POKL), hlaska = null) }
    }

    fun vyberZ(z: Int) {
        val s = lok.value ?: return
        if (s.volba?.volnaZ?.contains(z) == true) upravPro(s.rozhodnuti) { it.copy(vybraneZ = z) }
    }

    fun potvrdNeuplnou(ano: Boolean) {
        val s = lok.value ?: return
        upravPro(s.rozhodnuti) { it.copy(potvrzeniNeuplne = ano) }
    }

    fun zmenDrivePouzitaZ(v: String) = zmenUdaje { it.copy(drivePouzitaZ = cislaZ(v)) }

    fun zmenPosledniCislo(v: String) = zmenUdaje { it.copy(posledniCislo = cislicePosledniho(v)) }

    /** Vstup čísel jen u volby, která ho nabízí (iPhone); během práce se ignoruje. */
    private fun zmenUdaje(f: (DialogZarizeniUi) -> DialogZarizeniUi) {
        val s = lok.value ?: return
        if (s.prace || s.volba?.trezorMuzeBytStary != true) return
        upravPro(s.rozhodnuti) { f(it).copy(posledniNeplatne = false, hlaska = null) }
    }

    /** „Použít zadaná čísla“: volba se načte znovu s ručním vyloučením; neplatné číslo účtenky ji nezmění. */
    @Suppress("ReturnCount") // stráže před novým načtením volby
    fun pouzijUdaje() {
        val s = lok.value ?: return
        val r = s.rozhodnuti ?: return
        if (s.prace || !s.udajeNepouzite) return
        if (s.posledniCislo.isNotBlank() && !RucniVylouceni.platneCislo(s.posledniCislo)) {
            return upravPro(r) { it.copy(posledniNeplatne = true) }
        }
        upravPro(r) { it.copy(drivePouzitaZNactena = it.drivePouzitaZ, posledniCisloNactene = it.posledniCislo) }
        viewModelScope.launch { nactiVolbu(r) }
    }

    /** Znovu načte volbu Z (po `Neaktualni`, `ZNeniVolne`). */
    fun nactiZnovu() {
        val r = lok.value?.rozhodnuti ?: return
        upravPro(r) { it.copy(hlaska = null) } // hláška o neúspěchu nesmí zůstat nad nově načtenou volbou
        viewModelScope.launch { nactiVolbu(r) }
    }

    private suspend fun nactiVolbu(r: RozhodnutiZarizeni) {
        val j = jadro() ?: return upravPro(r) { it.copy(hlaska = HlaskaZarizeni.ZAVRENO) }
        upravPro(r) {
            it.copy(prace = true, volba = null, vybraneZ = null, potvrzeniNeuplne = false, potvrzeniVyzadovano = false)
        }
        val volba = try {
            j.zarizeni.nactiVolbuZ(r, rucne(lok.value))
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            null
        }
        upravPro(r) {
            if (volba == null) {
                it.copy(prace = false, hlaska = HlaskaZarizeni.NEAKTUALNI)
            } else {
                it.copy(prace = false, volba = volba, vybraneZ = volba.navrhZ(nahoda))
            }
        }
    }

    /** Ruční vyloučení z použitých (ověřených) vstupů; bez nich prázdné jako na Androidu. */
    private fun rucne(s: DialogZarizeniUi?) = RucniVylouceni(
        drivePouzitaZ = s?.drivePouzitaZNactena.orEmpty().map { it.digitToInt() }.toSet(),
        posledniCislo = s?.posledniCisloNactene?.takeIf { it.isNotBlank() },
    )

    // --- zvolZ a potvrzení původního telefonu (mimo `vykonej`) ---

    @Suppress("ReturnCount", "ComplexCondition") // stráže před jediným voláním `zvolZ`
    fun zvolZ() {
        val s = lok.value ?: return
        val volba = s.volba
        val z = s.vybraneZ
        val j = jadro()
        val r = s.rozhodnuti
        if (!s.lzeZvolit || volba == null || z == null || j == null || r == null) return
        upravPro(r) { it.copy(prace = true, hlaska = null) }
        viewModelScope.launch {
            val v = try {
                j.zarizeni.zvolZ(volba, z, s.idPokl, OdpovediVolby(s.puvodniProdava, s.potvrzeniNeuplne))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                ZmenaZVysledek.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            val h = hlaska(v)
            // zvolZ mohlo propadnout rezervaci (QR obrazovka a karta Nedokončená QR ji znovu přečtou)
            if (v is ZmenaZVysledek.Zmeneno) relace.oznamZmenuRezervace()
            upravPro(r) {
                it.copy(prace = false, hlaska = h, potvrzeniVyzadovano = it.potvrzeniVyzadovano || h == VYZADUJE)
            }
            // `Neaktualni`/`ZNeniVolne`: volba se načte znovu (rozhodnutí může zmizet i změnit se)
            if (v == ZmenaZVysledek.Neaktualni || v == ZmenaZVysledek.ZNeniVolne) nactiVolbu(r)
        }
    }

    /** Otevře potvrzovací dialog bez PINu. */
    fun zeptejSeNaPuvodni() {
        val s = lok.value ?: return
        if (s.puvodniTelefonPovolen && !s.jinyTelefon && !s.prace) {
            upravPro(s.rozhodnuti) { it.copy(potvrzeniPuvodni = true) }
        }
    }

    fun zavriPotvrzeniPuvodni() {
        val s = lok.value ?: return
        upravPro(s.rozhodnuti) { it.copy(potvrzeniPuvodni = false) }
    }

    /** „Tentýž telefon“: jen `puvodniTelefonPovolen`, jen po potvrzovacím dialogu (nikdy výchozí volba). */
    @Suppress("ReturnCount", "ComplexCondition", "CyclomaticComplexMethod") // stráže + mapování `PotvrzeniZarizeni`
    fun potvrdPuvodniTelefon() {
        val s = lok.value ?: return
        val j = jadro()
        val r = s.rozhodnuti ?: return
        if (j == null || !r.puvodniTelefonPovolen || !s.potvrzeniPuvodni || s.prace) return
        upravPro(r) { it.copy(potvrzeniPuvodni = false, prace = true, hlaska = null) }
        viewModelScope.launch {
            val v = try {
                j.zarizeni.potvrdPuvodniTelefon(r)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                PotvrzeniZarizeni.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            val h = when (v) {
                // úspěch: `rozhodnutiZarizeni` se vyprázdní a dialog zmizí; `Potvrzeno(false)` ukáže karta značky
                is PotvrzeniZarizeni.Potvrzeno -> null

                PotvrzeniZarizeni.Neaktualni -> HlaskaZarizeni.NEAKTUALNI

                PotvrzeniZarizeni.Zavreno -> HlaskaZarizeni.ZAVRENO

                is PotvrzeniZarizeni.Chyba -> HlaskaZarizeni.CHYBA
            }
            if (v is PotvrzeniZarizeni.Potvrzeno) relace.oznamZmenuRezervace()
            upravPro(r) { it.copy(prace = false, hlaska = h) }
        }
    }

    @Suppress("CyclomaticComplexMethod") // vyčerpávající mapování `ZmenaZVysledek` (každou větev ošetřit)
    private fun hlaska(v: ZmenaZVysledek): HlaskaZarizeni? = when (v) {
        // dialog zmizí s `rozhodnutiZarizeni = null`; `znackaZapsana = false` ukáže karta Prodeje (značka čeká)
        is ZmenaZVysledek.Zmeneno -> null

        ZmenaZVysledek.Neaktualni -> HlaskaZarizeni.NEAKTUALNI

        ZmenaZVysledek.ZNeniVolne -> HlaskaZarizeni.Z_NENI_VOLNE

        ZmenaZVysledek.VyzadujePotvrzeni -> VYZADUJE

        ZmenaZVysledek.ZVycerpano -> HlaskaZarizeni.Z_VYCERPANO

        ZmenaZVysledek.IdPoklMusiBytNove -> HlaskaZarizeni.ID_POKL_MUSI_BYT_NOVE

        ZmenaZVysledek.ZnackaNezapsana -> HlaskaZarizeni.ZNACKA_NEZAPSANA

        is ZmenaZVysledek.VyzadujePotvrzeniUdaju -> HlaskaZarizeni.CHYBA

        is ZmenaZVysledek.NeverohodnyCas -> HlaskaZarizeni.NEVEROHODNY_CAS

        is ZmenaZVysledek.NeplatneUdaje -> HlaskaZarizeni.NEPLATNE_UDAJE

        ZmenaZVysledek.Nepovoleno -> HlaskaZarizeni.NEPOVOLENO

        ZmenaZVysledek.Zavreno -> HlaskaZarizeni.ZAVRENO

        is ZmenaZVysledek.Chyba -> HlaskaZarizeni.CHYBA
    }

    /** Změna stavu jen pro stále platné rozhodnutí (`===`); po jeho zániku se zpožděný výsledek zahodí. */
    private fun upravPro(r: RozhodnutiZarizeni?, f: (DialogZarizeniUi) -> DialogZarizeniUi) {
        lok.update { s -> if (s != null && s.rozhodnuti === r) f(s) else s }
    }

    private companion object {
        /** `id_pokl` je `STRING20`. */
        const val MAX_ID_POKL = 20

        val VYZADUJE = HlaskaZarizeni.VYZADUJE_POTVRZENI
    }
}
