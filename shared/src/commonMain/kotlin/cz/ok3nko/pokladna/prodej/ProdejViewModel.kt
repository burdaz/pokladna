package cz.ok3nko.pokladna.prodej

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.cas.NastaveniCasuUi
import cz.ok3nko.pokladna.cas.OvladaniNastaveniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasu
import cz.ok3nko.pokladna.cas.PotvrzeniCasuUi
import cz.ok3nko.pokladna.cas.SpousteciNastaveni
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.PredvolbaId
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.zaokrouhlenaHotovost
import cz.ok3nko.pokladna.core.qr.QrPlatba
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.HotovaTrzba
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.Odpoved
import cz.ok3nko.pokladna.jadro.ParametryQr
import cz.ok3nko.pokladna.jadro.PripominkaHotovosti
import cz.ok3nko.pokladna.jadro.Pripravenost
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.jadro.QrRezervace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.StavProdeje
import cz.ok3nko.pokladna.jadro.TypOperace
import cz.ok3nko.pokladna.jadro.VlastnikVysledku
import cz.ok3nko.pokladna.jadro.VstupPripravenosti
import cz.ok3nko.pokladna.jadro.VysledekRezervace
import cz.ok3nko.pokladna.jadro.VysledekZruseni
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.chipFronty
import cz.ok3nko.pokladna.jadro.pripravenostProdeje
import cz.ok3nko.pokladna.pozadi.StavPozadi
import cz.ok3nko.pokladna.pozadi.StavPozadiPlatformy
import cz.ok3nko.pokladna.pozadi.StavPozadiVzdyDostupne
import cz.ok3nko.pokladna.predvolby.NactenePredvolby
import cz.ok3nko.pokladna.predvolby.Predvolba
import cz.ok3nko.pokladna.predvolby.PredvolbyZdroj
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Řádek košíku; částky v haléřích (v 4c-1 vždy celé Kč). Ručně zadaná částka nemá [predvolbaId]. */
data class RadekKosiku(val nazev: String, val mnozstvi: Int, val cenaKs: Halere, val predvolbaId: Long? = null) {
    val celkem: Halere get() = Halere(cenaKs.hodnota * mnozstvi)
}

/** Naposledy přidaný řádek košíku; [poradi] odliší dvě stejné události (obrazovka na ni posune). */
data class Pridano(val index: Int, val poradi: Int)

/** `core` bere nejvýš 200 položek (`ValidaceProdeje`); jedno místo zbývá naťukané částce. */
internal const val MAX_RADKU = 199

/** Stav obrazovky Prodej. Bez hotových textů (texty z Compose resources). */
data class ProdejUiState(
    /** Číslice zadané částky v celých Kč (bez úvodních nul). */
    val vstup: String = "",
    /** Jen zapsané položky; naťukaná částka je zvlášť v [rozepsana]. */
    val kosik: List<RadekKosiku> = emptyList(),
    /** Naťukaná částka s výchozím popisem; `null` = nic nenaťukáno. */
    val rozepsana: RadekKosiku? = null,
    /** Poslední přidaný řádek; `null` po odebrání a vyprázdnění. */
    val pridano: Pridano? = null,
    val predvolby: List<Predvolba> = emptyList(),
    /** `false`, dokud se předvolby z databáze nenačetly (prázdný seznam ≠ nenačteno). */
    val predvolbyNactene: Boolean = false,
    /** `null` = jádro (ještě) neběží. */
    val pripravenost: Pripravenost? = null,
    val chip: ChipFronty = ChipFronty.Neznamy,
    val stavProdeje: StavProdeje = StavProdeje.Volny,
    val posledni: HotovaTrzba? = null,
    val sheetOtevren: Boolean = false,
    /** Přijatá hotovost v haléřích; `null` = přesně. */
    val prijato: Halere? = null,
    val chyba: ChybaProdeje? = null,
    val hotovoId: TrzbaId? = null,
    /** Sheet „Další“ se všemi předvolbami (docs/36 kap. 2.1). */
    val predvolbyVse: Boolean = false,
    /** Tlačítko „Nastavit čas“ a/nebo návod (docs/36 kap. 2.1). */
    val nastaveniCasu: NastaveniCasuUi = NastaveniCasuUi.Zadne,
    /** Tlačítko QR je vidět (v playgroundu i v PRODUKCI; v DI `true`, vypínač je `QR_V_PRODUKCI` v core). */
    val qrZapnuto: Boolean = false,
    /** „Zkusit zapsat značku“ právě běží (karta `ZNACKA`). */
    val znackaBezi: Boolean = false,
    /** Poslední pokus o zápis značky neuspěl (`false` z core). */
    val znackaSelhala: Boolean = false,
    val qrHlaska: HlaskaQr? = null,
    val nedokoncenaQr: NedokoncenaQrKarta? = null,
    val propadleQr: List<PropadlaQrKarta> = emptyList(),
    /** Povinné varování před `zaevidujPropadlouQr` (docs/36 kap. 5.4). */
    val dialogPropadla: PropadlaQrKarta? = null,
    /** Potvrzení zrušení nedokončené QR z karty. */
    val dialogZrusitQr: NedokoncenaQrKarta? = null,
    /** Potvrzení nevratného „Platba nepřišla“ (`odmitniPropadlouQr`). */
    val dialogNeprisla: PropadlaQrKarta? = null,
    /** Číslo nevyřízené QR (otevřené nebo propadlé) vzniklé z právě zobrazeného košíku (jinak `null`). */
    val rezervaceKosiku: String? = null,
    /** Od ťuknutí na QR do vzniku rezervace (nebo do ověření, zda vznikla). */
    val qrSePripravuje: Boolean = false,
    /** Od ťuknutí na Hotově do spuštění prodeje (nebo otevření okna): čeká se na ověření času. */
    val hotoveSePripravuje: Boolean = false,
    /** Od ťuknutí na QR do návratu z QR obrazovky: karta nové QR by při každém přechodu jen problikla. */
    val qrSeOtevira: Boolean = false,
    /** Po „Jen zrušit QR“ u kombinace: převzatá hotovost, kterou je třeba vrátit nebo doplatit (docs/50 4.2). */
    val pripominkaHotovosti: PripominkaHotovosti? = null,
    /** Karta času z `overCas`/prodeje a potvrzovací dialog bez PINu (docs/36 kap. 2.1, 3.2). */
    val cas: PotvrzeniCasuUi = PotvrzeniCasuUi(),
    /** Aktualizace na pozadí je vypnutá nebo je úsporný režim (jen iOS, docs/52 kap. 4.6, Q8 A). */
    val pozadiOmezene: Boolean = false,
    /** Počet tržeb čekajících na odeslání (`StavFronty.cekajici`). */
    val cekajici: Int = 0,
) {
    /** Zapsané položky i naťukaná částka: tolik se zaplatí. */
    val celkem: Halere
        get() = Halere(kosik.sumOf { it.celkem.hodnota } + (rozepsana?.celkem?.hodnota ?: 0L))

    /** Výchozí popis se ještě nenačetl: `core` by řádek bez názvu odmítl. */
    val popisChybi: Boolean get() = rozepsana?.nazev?.isBlank() == true

    /** Pruh „Na pozadí se tržby neodesílají“: omezené pozadí a něco čeká; na Androidu nikdy. */
    val pruhPozadi: Boolean get() = pozadiOmezene && cekajici > 0

    /** „Ukládám…“ při prodeji a QR; potvrzení času („Hodiny jsou správné“) se jako ukládání tržby netváří. */
    val probiha: Boolean get() = stavProdeje is StavProdeje.Probiha && stavProdeje.typ != TypOperace.POTVRZENI_CASU
    val nejasny: Boolean get() = stavProdeje is StavProdeje.Nejasny

    /** Nahoře je karta neúspěšné nebo nejasné operace; UI k ní horní část posune. */
    val maKartuVysledku: Boolean get() = nejasny || stavProdeje is StavProdeje.Selhal

    /** Číselník a předvolby jsou aktivní jen při povolené připravenosti a bez rozpracovaného prodeje. */
    val prodejDostupny: Boolean
        get() = pripravenost?.prodejPovolen == true &&
            (stavProdeje is StavProdeje.Volny || stavProdeje is StavProdeje.Selhal)

    /**
     * Košík se nesmí měnit ani zaplatit jinak, dokud není vyřízená QR z něj: zákazník ji mohl zaplatit a totéž zboží
     * by se evidovalo dvakrát (docs/57). Uvolní ho „Zaplaceno“ (košík se vyprázdní) nebo zrušení QR (košík zůstane).
     * QR, která k zobrazenému košíku nepatří, nic neblokuje.
     */
    val kosikZamcen: Boolean get() = rezervaceKosiku != null || qrSePripravuje

    /** Obsluha ťukla na Hotově: prodá se košík z okamžiku ťuknutí, jiná platba ani změna košíku už nejde. */
    private val hotoveBezi: Boolean get() = hotoveSePripravuje || sheetOtevren

    /** Číselník, ⌫, předvolby a „−“. */
    val lzeMenitKosik: Boolean get() = prodejDostupny && !kosikZamcen && !hotoveBezi

    /** Další řádek košíku (předvolby, „Přidat“). */
    val lzePridatRadek: Boolean get() = lzeMenitKosik && kosik.size < MAX_RADKU

    val lzePridat: Boolean get() = lzePridatRadek && rozepsana != null && !popisChybi

    /** K úhradě hotově: [celkem] na celé Kč (pravidlo `core`); QR se platí přesně [celkem]. */
    val celkemHotove: Halere get() = zaokrouhlenaHotovost(celkem)

    /** Hotově i QR stojí, dokud karta času blokuje (hotovost se nesmí převzít dřív, docs/29 kap. 4.3). */
    val hotoveMozne: Boolean
        get() = prodejDostupny && celkemHotove.hodnota > 0 && !popisChybi && !kosikZamcen && !cas.blokuje

    /** Tlačítko Hotově; po ťuknutí se zakáže, rozběhnutý prodej se řídí [hotoveMozne]. */
    val lzeHotove: Boolean get() = hotoveMozne && !hotoveBezi

    val lzePotvrditHotove: Boolean
        get() = hotoveMozne && (prijato == null || prijato.hodnota >= celkemHotove.hodnota)

    /** QR na celek i na část; dokud existuje nedokončená nebo propadlá QR, nový QR nelze (`RezervaceExistuje`). */
    val lzeQr: Boolean
        get() = qrZapnuto && prodejDostupny && celkem.hodnota > 0 && nedokoncenaQr == null && propadleQr.isEmpty() &&
            !popisChybi && !kosikZamcen && !hotoveBezi && !cas.blokuje

    /** Karta QR nad košíkem (nedokončená, propadlá) nebo připomínka převzaté hotovosti. */
    val kartaQrVidet: Boolean
        get() = kartaNedokoncene != null || propadleQr.isNotEmpty() || pripominkaHotovosti != null

    /** Se zobrazeným číselníkem: QR, která nepatří ke košíku a brání nové (nedokončená nebo propadlá). */
    val maCiziQr: Boolean get() = ciselnikVidet && (kartaNedokoncene != null || propadleQr.isNotEmpty())

    /** Zobrazená karta „Nedokončená QR“. */
    val kartaNedokoncene: NedokoncenaQrKarta? get() = nedokoncenaQr.takeUnless { qrSeOtevira }

    /**
     * Číselník a předvolby ustoupí kartě času a připomínce převzaté hotovosti (vrátí se po „Rozumím“). Nedokončené QR
     * ne: s dřívější otevřenou QR se smí dál prodávat hotově. U nejasného výsledku a u QR z tohoto košíku je číselník
     * stejně zakázaný, místo dostane karta s důvodem a tlačítky (ne u `Hotovo` ani `qrSeOtevira`: probliklo by
     * rozložení).
     */
    val ciselnikVidet: Boolean
        get() = !cas.blokuje && !nejasny && (rezervaceKosiku == null || qrSeOtevira) &&
            (pripominkaHotovosti == null || nedokoncenaQr != null)

    /** Vrácené drobné, jen je-li zadáno přijato. */
    val vratit: Halere? get() = prijato?.let { Halere(maxOf(0L, it.hodnota - celkemHotove.hodnota)) }
}

/**
 * ViewModel Prodeje (docs/33 kap. 2.2, 3.3). Doménu nerozhoduje: skládá vstup do `NovaPolozka`, volá
 * [ProdejRelace] a zobrazuje, co `core` zveřejňuje. Košík se vyprázdní při `Hotovo`, při `Selhal` zůstane.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Suppress("TooManyFunctions") // akce číselníku, košíku a Hotově (docs/33 kap. 5.1)
class ProdejViewModel internal constructor(
    private val zdroj: ZdrojJadra,
    private val relace: ProdejRelace,
    predvolby: PredvolbyZdroj,
    private val nastaveni: NastaveniProdeje,
    private val logger: Logger? = null,
    spoustec: SpousteciNastaveni? = null,
    /** Zobrazení tlačítka QR; DI předává `true` (i v PRODUKCI). Při vypnutém `QR_V_PRODUKCI` rezervaci odmítne core. */
    private val qrZapnuto: Boolean = false,
    /** Popis položky zadané jen částkou, když ho prodejce nemá (text z Compose resources, docs/06 kap. 5.3). */
    private val vychoziPopisZdroj: suspend () -> String = { "" },
    hodiny: () -> Long = ::epochSecondsNow,
    /** Omezení práce na pozadí (iOS); jinde vždy dostupné. */
    stavPozadi: StavPozadiPlatformy = StavPozadiVzdyDostupne,
) : ViewModel() {
    private val nastaveniCasu = OvladaniNastaveniCasu(spoustec)
    private val cas = PotvrzeniCasu(relace, hodiny)

    private data class Lokalni(
        val vstup: String = "",
        val kosik: List<RadekKosiku> = emptyList(),
        val pridano: Pridano? = null,
        /** Počítadlo pro [Pridano]; nikdy se nenuluje. */
        val poradi: Int = 0,
        val sheetOtevren: Boolean = false,
        val prijato: Halere? = null,
        val posledni: HotovaTrzba? = null,
        val predvolbyVse: Boolean = false,
        /** Výchozí popis z `prodejce.vychozi_popis`; do načtení (nebo bez prodejce) z resources. */
        val vychoziPopis: String = "",
        val qrHlaska: HlaskaQr? = null,
        /** Otevřená rezervace přečtená z DB; `null` = žádná nebo čtení selhalo (pak karta z upozornění). */
        val rezervace: QrRezervace? = null,
        /** Rezervace vzniklá z aktuálního košíku (po Zaplaceno se košík vyprázdní jen u ní); do vyřízení ho zamyká. */
        val vazba: Vazba? = null,
        /** Od ťuknutí na QR do výsledku rezervace; proti dvojímu ťuknutí a změně košíku mezitím. */
        val qrBezi: Boolean = false,
        /** Od ťuknutí na Hotově do spuštění prodeje: drží košík, než se ověří čas. */
        val hotoveBezi: Boolean = false,
        /** Odeslaná navigace na QR obrazovku; ruší ji návrat na Prodej ([priNavratuDoPopredi]). */
        val otviraSeQr: Boolean = false,
        /** Rezervace z aktuálního košíku skončila nejasně; rozhodne nejbližší úspěšné čtení ([nactiRezervaci]). */
        val hledana: Hledana? = null,
        /** Číslo propadlé QR, kterou obsluha právě zaevidovává (tržba dostane nové číslo). */
        val evidovanaPropadla: String? = null,
        val dialogPropadla: PropadlaQrKarta? = null,
        val dialogZrusitQr: NedokoncenaQrKarta? = null,
        val dialogNeprisla: PropadlaQrKarta? = null,
        val pripominka: PripominkaHotovosti? = null,
        val znackaBezi: Boolean = false,
        val znackaSelhala: Boolean = false,
    )

    private class Externi(
        val pripravenost: Pripravenost?,
        val chip: ChipFronty,
        val upozorneni: List<UpozorneniPriOtevreni>,
        val cekajici: Int = 0,
        val pozadiOmezene: Boolean = false,
    )

    private val lokalni = MutableStateFlow(Lokalni())

    private val kanalPotvrzeni = Channel<Long>(Channel.BUFFERED)

    /**
     * Jednorázová událost „otevři Potvrzení tržby (id)“ po přechodu Probiha → Hotovo u prodeje hotově a zaevidované
     * propadlé QR. Potvrzení po „Zaplaceno“ otevírá QR obrazovka (je na ní, docs/36 kap. 2.7).
     */
    val otevreniPotvrzeni: Flow<Long> = kanalPotvrzeni.receiveAsFlow()

    private val kanalQr = Channel<String>(Channel.BUFFERED)

    /** Jednorázová událost „otevři QR obrazovku (číslo rezervace)“ po rezervaci nebo ťuknutí na „Dokončit“. */
    val otevreniQr: Flow<String> = kanalQr.receiveAsFlow()

    /** Do logu jen typ výsledku (nikdy data); chyba programu a rollback jsou pro vývojáře. */
    private fun zalogujSelhani(s: StavProdeje.Selhal) {
        val c = s.vysledek.naChybu()
        if (c in LOGOVANE_CHYBY) {
            logger?.w(tag = "Prodej") { "prodej selhal: ${s.vysledek::class.simpleName} ($c)" }
        }
    }

    private val externi: Flow<Externi> = combine(
        zdroj.stav.flatMapLatest { s ->
            when (s) {
                is StavJadra.Otevreno -> externiZJadra(s.jadro)
                else -> flowOf(Externi(null, ChipFronty.Neznamy, emptyList()))
            }
        },
        stavPozadi.stav,
    ) { e, pozadi -> Externi(e.pripravenost, e.chip, e.upozorneni, e.cekajici, pozadi == StavPozadi.OMEZENE) }

    private val casUi = combine(nastaveniCasu.ui, cas.ui) { nc, c -> nc to c }

    val uiState: StateFlow<ProdejUiState> = combine(
        lokalni,
        externi,
        predvolby.predvolby,
        relace.stav,
        casUi,
    ) { l, e, p, sp, c -> sestav(l, e, p, sp, c.first, c.second) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ProdejUiState())

    init {
        // změna hodin na otevřené obrazovce obnoví kartu času (docs/29 kap. 4.3)
        cas.sledujZmenyHodin(viewModelScope, zdroj)
        // Hotovo → vyprázdnit košík (při Selhal zůstává); jen prodej hotově a QR vzniklá z tohoto košíku
        viewModelScope.launch {
            var predchozi: StavProdeje = relace.stav.value
            relace.stav.collect { s ->
                if (s is StavProdeje.Hotovo) {
                    if (vyprazdniKosik(s)) {
                        lokalni.update {
                            it.copy(
                                vstup = "",
                                kosik = emptyList(),
                                pridano = null,
                                sheetOtevren = false,
                                prijato = null,
                                vazba = null,
                            )
                        }
                    }
                    // jednorázová událost: jen přechod Probiha → Hotovo (ne každé překreslení); Potvrzení po
                    // „Zaplaceno“ otevírá QR obrazovka (docs/36 kap. 2.7: odběratel podle typu operace)
                    val navigujeProdej = s.typ == TypOperace.PRODEJ_HOTOVE ||
                        s.typ == TypOperace.PROPADLA_ZAEVIDOVANA || s.typ == TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA ||
                        s.hotovost?.vlastnik == VlastnikVysledku.PRODEJ
                    if (predchozi is StavProdeje.Probiha && navigujeProdej) kanalPotvrzeni.trySend(s.trzba.id.hodnota)
                }
                if (s is StavProdeje.Selhal) prevezmiSelhani(s)
                if (s is StavProdeje.Volny) nactiPosledni()
                predchozi = s
            }
        }
        viewModelScope.launch {
            // po restartu: karta Poslední tržba a nedokončená QR (jakmile je jádro otevřené)
            zdroj.stav.collect {
                if (it is StavJadra.Otevreno) {
                    nactiPosledni()
                    nactiRezervaci()
                    nactiPopis()
                    overCas()
                }
            }
        }
        // každá operace nad rezervací (rezervace, zrušení, Zaplaceno, odmitnutí) → znovu přečíst otevřenou rezervaci
        viewModelScope.launch { relace.zmenaRezervace.collect { nactiRezervaci() } }
        viewModelScope.launch {
            relace.pripominkaHotovosti.collect { p -> lokalni.update { it.copy(pripominka = p) } }
        }
    }

    /**
     * `NeverohodnyCas` z prodeje (hodiny se změnily mezi otevřením obrazovky a ťuknutím) se převezme do karty času a
     * stav se uvolní (košík zůstává); QR „Zaplaceno“ patří QR obrazovce. Ostatní selhání se jen zalogují.
     */
    private fun prevezmiSelhani(s: StavProdeje.Selhal) {
        val v = s.vysledek
        when {
            // storno patří Storno obrazovce: Prodej ho nepřevezme, nezobrazí ani nezaloguje
            s.typ == TypOperace.STORNO || s.typ == TypOperace.VRATKA -> Unit

            // prodej převzaté hotovosti spuštěný na QR obrazovce řeší ona (docs/50 kap. 5)
            s.hotovost?.vlastnik == VlastnikVysledku.QR -> Unit

            v is ProdejVysledek.NeverohodnyCas && s.typ != TypOperace.QR_ZAPLACENO -> {
                cas.prijmi(v)
                relace.novy()
            }

            else -> zalogujSelhani(s)
        }
    }

    /** Selhání QR „Zaplaceno“, storna a vratky patří jejich obrazovkám (Prodej je nezobrazí ani nezaloguje částku). */
    private fun patriJinemu(s: StavProdeje.Selhal) =
        s.typ == TypOperace.QR_ZAPLACENO || s.typ == TypOperace.STORNO || s.typ == TypOperace.VRATKA ||
            s.typ == TypOperace.QR_PO_OBNOVE_ZAEVIDOVANA || s.hotovost?.vlastnik == VlastnikVysledku.QR ||
            s.vysledek is ProdejVysledek.NeverohodnyCas

    /** `overCas()` před převzetím hotovosti: karta času musí být vidět dřív než prodej (docs/29 kap. 4.3). */
    private fun overCas() {
        viewModelScope.launch { cas.over() }
    }

    /**
     * [uzavrena] = rezervace už v databázi otevřená není: košík se odemkne, ale vazba trvá do jeho první změny.
     * Čtení může předběhnout stav `Hotovo` a „Zaplaceno“ musí košík vyprázdnit i tak.
     */
    private data class Vazba(val rezervace: QrRezervace, val uzavrena: Boolean = false) {
        val poradCis: String get() = rezervace.poradCis
    }

    /** Rozpad hledané rezervace (stejné pravidlo shody jako v [ProdejRelace]). */
    private data class Hledana(val celkem: Halere, val castHotove: Halere)

    /** Zámek od QR; blokuje i rozběhnuté Hotově. */
    private fun zamceno(l: Lokalni) = l.qrBezi || l.hledana != null || l.vazba?.uzavrena == false

    /** Zámek od QR nebo od Hotově (ťuknutí, otevřené okno): košík nejde měnit a další platba nezačne. */
    private fun kosikDrzi(l: Lokalni) = zamceno(l) || l.hotoveBezi || l.sheetOtevren

    /** Jediná cesta, kterou obsluha mění košík; zámek se čte přímo z [lokalni], `uiState` může být o krok pozadu. */
    private fun zmenKosik(zmena: (Lokalni) -> Lokalni) {
        if (!uiState.value.lzeMenitKosik) return
        lokalni.update { l ->
            if (kosikDrzi(l)) return@update l
            val novy = zmena(l)
            // změněný košík už vyřízené rezervaci nepatří
            if (novy.vstup == l.vstup && novy.kosik == l.kosik) novy else novy.copy(vazba = null)
        }
    }

    private fun vyprazdniKosik(s: StavProdeje.Hotovo): Boolean = when (s.typ) {
        TypOperace.PRODEJ_HOTOVE -> true

        TypOperace.QR_ZAPLACENO -> patriKosiku(s.trzba.poradCis)

        // tržba má nové číslo, košík patří původnímu číslu QR
        TypOperace.QR_PRODEJ_HOTOVE -> patriKosiku(s.hotovost?.poradCis)

        TypOperace.PROPADLA_ZAEVIDOVANA -> patriKosiku(lokalni.value.evidovanaPropadla)

        else -> false
    }

    private fun patriKosiku(poradCis: String?) = poradCis != null && poradCis == lokalni.value.vazba?.poradCis

    private fun externiZJadra(j: Jadro): Flow<Externi> {
        val pokladna = flow { emit(pokladnaExistuje(j)) }
        val zaklad = combine(j.zdravi, j.rozhodnutiZarizeni, j.upozorneni, j.cas, j.fronta.stav) { z, r, u, c, f ->
            VstupPripravenosti(z, r != null, u, c, f, null, produkce = j.prostredi == EetEnvironment.PRODUKCE)
        }
        return combine(zaklad, pokladna, j.upozorneni) { v, p, u ->
            val vstup = v.copy(pokladnaExistuje = p)
            Externi(pripravenostProdeje(vstup), chipFronty(vstup.fronta, vstup.zdravi), u, vstup.fronta.cekajici)
        }
    }

    private suspend fun pokladnaExistuje(j: Jadro): Boolean? = when (j.pokladna()) {
        CtenaPokladna.Zadna -> false
        is CtenaPokladna.Existuje -> true
        CtenaPokladna.Nedostupna -> null // chyba čtení ≠ prázdná DB
    }

    private fun sestav(
        l: Lokalni,
        e: Externi,
        p: NactenePredvolby,
        sp: StavProdeje,
        nc: NastaveniCasuUi,
        c: PotvrzeniCasuUi,
    ): ProdejUiState {
        // výsledek „Zaplaceno“ QR patří QR obrazovce a `NeverohodnyCas` kartě času; chyba se v Prodeji neukazuje
        val vlastni = if (sp is StavProdeje.Selhal && patriJinemu(sp)) StavProdeje.Volny else sp
        // relace je volná, ale čtení rezervace selhalo: košík je zamčený, karta „Ověřit znovu“ musí zůstat
        val stav = if (vlastni is StavProdeje.Volny && l.hledana != null) {
            StavProdeje.Nejasny(TypOperace.QR_REZERVACE)
        } else {
            vlastni
        }
        val propadle = e.upozorneni.filterIsInstance<UpozorneniPriOtevreni.PropadlaQrPoRestartu>()
            .map { PropadlaQrKarta(it.poradCis, it.pridelen, Halere(it.castkaQr), Halere(it.celkem)) }
        // po volbě nového čísla zařízení rezervace propadne, zákazník ji ale mohl zaplatit: košík drží dál
        val nevyrizena = l.vazba?.takeIf { v -> !v.uzavrena || propadle.any { it.poradCis == v.poradCis } }
        return ProdejUiState(
            vstup = l.vstup,
            kosik = l.kosik,
            rozepsana = rozepsana(l),
            pridano = l.pridano,
            predvolby = p.seznam,
            predvolbyNactene = p.nacteno,
            pripravenost = e.pripravenost,
            chip = e.chip,
            stavProdeje = stav,
            posledni = l.posledni,
            sheetOtevren = l.sheetOtevren,
            prijato = l.prijato,
            chyba = (stav as? StavProdeje.Selhal)?.vysledek?.naChybu(),
            hotovoId = (stav as? StavProdeje.Hotovo)?.trzba?.id,
            // sheet jen při povoleném prodeji (po ztrátě připravenosti se sám skryje)
            predvolbyVse = l.predvolbyVse && e.pripravenost?.prodejPovolen == true,
            nastaveniCasu = nc,
            qrZapnuto = qrZapnuto,
            znackaBezi = l.znackaBezi,
            znackaSelhala = l.znackaSelhala,
            qrHlaska = l.qrHlaska,
            nedokoncenaQr = nedokoncena(l, e.upozorneni),
            rezervaceKosiku = nevyrizena?.poradCis,
            qrSePripravuje = l.qrBezi || l.hledana != null,
            qrSeOtevira = l.qrBezi || l.otviraSeQr,
            hotoveSePripravuje = l.hotoveBezi,
            dialogNeprisla = l.dialogNeprisla,
            pripominkaHotovosti = l.pripominka,
            propadleQr = propadle,
            dialogPropadla = l.dialogPropadla,
            dialogZrusitQr = l.dialogZrusitQr,
            cas = c,
            pozadiOmezene = e.pozadiOmezene,
            cekajici = e.cekajici,
        )
    }

    /**
     * Karta z přečtené rezervace, jinak z otevřené vazby (zamčený košík musí mít kartu, která ho uvolní, i když čtení
     * selže), jinak z upozornění `NedokoncenaQr` (částky mohou chybět).
     */
    private fun nedokoncena(l: Lokalni, u: List<UpozorneniPriOtevreni>): NedokoncenaQrKarta? =
        (l.rezervace ?: l.vazba?.takeIf { !it.uzavrena }?.rezervace)
            ?.let { NedokoncenaQrKarta(it.poradCis, it.pridelen, it.castkaQr, it.celkem) }
            ?: u.filterIsInstance<UpozorneniPriOtevreni.NedokoncenaQr>().firstOrNull()?.let {
                NedokoncenaQrKarta(it.poradCis, it.pridelen, it.castkaQr?.let(::Halere), it.celkem?.let(::Halere))
            }

    /** Naťukaná částka z číselníku jako řádek s výchozím popisem. */
    private fun rozepsana(l: Lokalni): RadekKosiku? {
        val kc = l.vstup.toLongOrNull() ?: 0L
        return if (kc > 0) RadekKosiku(l.vychoziPopis, 1, Halere(kc * HALERU_NA_KC)) else null
    }

    /** Co se zaplatí: zapsané položky a naťukaná částka jako poslední. */
    private fun radkyKPlatbe(l: Lokalni): List<RadekKosiku> = l.kosik + listOfNotNull(rozepsana(l))

    // --- číselník a košík ---

    fun cislice(c: Char) {
        if (c !in '0'..'9') return
        zmenKosik {
            val novy = (it.vstup + c).trimStart('0')
            if (novy.length > MAX_CISLIC) it else it.copy(vstup = novy)
        }
    }

    fun dveNuly() {
        cislice('0')
        cislice('0')
    }

    fun smazPosledni() {
        zmenKosik { it.copy(vstup = it.vstup.dropLast(1)) }
    }

    /** „Přidat“: naťukanou částku zapíše do košíku jako vlastní řádek (i vedle stejné částky). */
    fun pridat() {
        zmenKosik { l ->
            val r = rozepsana(l) ?: return@zmenKosik l
            if (r.nazev.isBlank() || l.kosik.size >= MAX_RADKU) return@zmenKosik l
            l.copy(vstup = "", kosik = l.kosik + r).oznac(l.kosik.size)
        }
    }

    private fun Lokalni.oznac(index: Int) = copy(poradi = poradi + 1, pridano = Pridano(index, poradi + 1))

    /** Ťuk na předvolbu: přidá jednu položku (stejná předvolba zvýší množství). */
    fun pridejPredvolbu(p: Predvolba) {
        zmenKosik { l ->
            // sloučit jen při shodě id, ceny i názvu: po změně předvolby se stará cena nesmí dostat do EET
            val i = l.kosik.indexOfFirst { it.predvolbaId == p.id && it.cenaKs == p.cena && it.nazev == p.nazev }
            if (i < 0 && l.kosik.size >= MAX_RADKU) return@zmenKosik l
            val novy = if (i < 0) {
                l.kosik + RadekKosiku(p.nazev, 1, p.cena, p.id)
            } else {
                l.kosik.toMutableList().also { it[i] = it[i].copy(mnozstvi = it[i].mnozstvi + 1) }
            }
            l.copy(kosik = novy, predvolbyVse = false).oznac(if (i < 0) l.kosik.size else i)
        }
    }

    /** Odebere jednu jednotku řádku košíku. */
    fun odeberJednotku(index: Int) {
        zmenKosik { l ->
            val r = l.kosik.getOrNull(index) ?: return@zmenKosik l
            val novy = l.kosik.toMutableList()
            if (r.mnozstvi > 1) novy[index] = r.copy(mnozstvi = r.mnozstvi - 1) else novy.removeAt(index)
            l.copy(kosik = novy, pridano = null)
        }
    }

    // --- Hotově ---

    /**
     * Tlačítko Hotově: bez pomůcky vrácení (výchozí) tržba vznikne hned jedním ťuknutím; s pomůckou se otevře
     * sheet „Přijato → Vrátit“ (rozhodnutí autora 15. 12. 2026, docs/33 kap. 10).
     */
    fun hotove() = zahajHotove { if (nastaveni.pomuckaVraceni) otevriSheetHotove() else potvrditHotove() }

    fun otevriHotove() = zahajHotove(::otevriSheetHotove)

    /**
     * Čas se ověří těsně před převzetím hotovosti: karta s tokenem, ne až generická chyba. Ověření čeká na databázi,
     * proto se košík zamkne hned v ťuknutí (jinak by se prodalo i to, co obsluha ťukne potom). Mezi uvolněním a
     * prodejem mezera není: [ProdejRelace.prodejHotove] nastaví `Probiha` synchronně.
     */
    private fun zahajHotove(pokracuj: () -> Unit) {
        val volno = relace.stav.value.let { it is StavProdeje.Volny || it is StavProdeje.Selhal }
        if (!volno || kosikDrzi(lokalni.value)) return
        lokalni.update { it.copy(hotoveBezi = true) }
        viewModelScope.launch {
            try {
                if (overPredHotovosti()) pokracuj()
            } finally {
                lokalni.update { it.copy(hotoveBezi = false) }
            }
        }
    }

    /** `overCas()` a rozhodnutí, zda je Hotově (stále) povoleno. */
    private suspend fun overPredHotovosti(): Boolean {
        cas.over()
        return !cas.ui.value.blokuje
    }

    private fun otevriSheetHotove() {
        if (!uiState.value.hotoveMozne || zamceno(lokalni.value)) return
        lokalni.update { it.copy(sheetOtevren = true, prijato = null) }
    }

    fun zavriHotove() {
        lokalni.update { it.copy(sheetOtevren = false, prijato = null) }
    }

    /** `null` = přesně. */
    fun nastavPrijato(prijato: Halere?) {
        lokalni.update { it.copy(prijato = prijato) }
    }

    /** Potvrdit hotově: položky do `NovaPolozka`, prodej v aplikačním scope; UI nečeká na síť. */
    fun potvrditHotove() {
        val s = uiState.value
        if (!s.lzePotvrditHotove || zamceno(lokalni.value)) return
        val polozky = polozkyKosiku()
        lokalni.update { it.copy(sheetOtevren = false) }
        // součet položek na celé Kč; rozdíl doplní core jako položku „Zaokrouhlení“
        relace.prodejHotove(polozky, zaokrouhlenaHotovost(soucet(polozky)))
    }

    private fun polozkyKosiku(): List<NovaPolozka> = radkyKPlatbe(lokalni.value).map { r ->
        NovaPolozka(r.nazev, r.mnozstvi * TISICIN, r.cenaKs, r.celkem, r.predvolbaId?.let(::PredvolbaId))
    }

    private fun soucet(polozky: List<NovaPolozka>) = Halere(polozky.sumOf { it.cenaCelkem.hodnota })

    // --- QR (docs/36 kap. 5) ---

    /**
     * Tlačítko QR: celá částka košíku, nebo zbytek po [castHotove] (docs/50). Pořadí: účet → `overPredRezervaci` na
     * QR část → `rezervujQr` (jeden `Mutex` v [ProdejRelace]) → QR obrazovka. UI nečeká na EET.
     */
    fun qr(castHotove: Halere = Halere(0)) {
        val s = uiState.value
        // dvojí ťuknutí: druhé se zahodí hned (jinak by vyskočil zastaralý dialog „Dokončete předchozí operaci“)
        if (!s.lzeQr || kosikDrzi(lokalni.value)) return
        val polozky = polozkyKosiku()
        val celkem = soucet(polozky)
        if (castHotove.hodnota < 0 || castHotove.hodnota >= celkem.hodnota) return
        lokalni.update { it.copy(qrBezi = true) }
        viewModelScope.launch {
            try {
                rezervuj(polozky, celkem, castHotove)
            } finally {
                lokalni.update { it.copy(qrBezi = false) }
            }
        }
    }

    @Suppress("ReturnCount") // předčasné návraty = hlášky před spotřebováním čísla
    private suspend fun rezervuj(polozky: List<NovaPolozka>, celkem: Halere, castHotove: Halere) {
        val j = jadro() ?: return
        // QR jen s věrohodným časem: karta s tokenem dřív než číslo dokladu
        if (!overPredHotovosti()) return
        val prodejce = when (val p = j.nastaveni.prodejce()) {
            is ProdejVysledek.Ok -> p.hodnota
            else -> return hlaska(HlaskaQr.Chyba(p.naChybu()))
        }
        // bez účtu, s neplatným účtem nebo s nepřípustnou částkou se číslo vůbec nespotřebuje
        when (QrPlatba.overPredRezervaci(prodejce?.iban, Halere(celkem.hodnota - castHotove.hodnota))) {
            null -> Unit
            VysledekQrPlatby.UcetNenastaven -> return hlaska(HlaskaQr.BezUctu)
            VysledekQrPlatby.UcetNeplatny -> return hlaska(HlaskaQr.UcetNeplatny)
            is VysledekQrPlatby.Spayd -> return hlaska(HlaskaQr.CastkaMimoRozsah)
            else -> return hlaska(HlaskaQr.SestaveniSelhalo)
        }
        lokalni.update { it.copy(qrHlaska = null) }
        val ucet = ParametryQr(prodejce?.iban, prodejce?.qrZprava, j.nastaveni.qrOkamzita())
        when (val o = relace.rezervujQr(polozky, celkem, ucet, castHotove)) {
            is Odpoved.Obsazeno -> hlaska(HlaskaQr.Obsazeno)
            is Odpoved.Hotova -> zpracujRezervaci(o.hodnota, Hledana(celkem, castHotove))
        }
    }

    /** `rezervujQr` + sestavení QR; vazba na košík jen pro rezervaci se shodnou částkou (garantuje [ProdejRelace]). */
    private fun zpracujRezervaci(v: VysledekRezervace, hledana: Hledana) {
        when (v) {
            is VysledekRezervace.Ok -> {
                lokalni.update { it.copy(vazba = Vazba(v.rezervace), otviraSeQr = true) }
                kanalQr.trySend(v.rezervace.poradCis)
            }

            is VysledekRezervace.Selhala -> selhalaRezervace(v.vysledek)

            is VysledekRezervace.SestaveniSelhalo -> if (v.zruseno) {
                hlaska(HlaskaQr.SestaveniSelhalo)
            } else {
                // `zrusQr` selhal: rezervace zůstala otevřená z tohoto košíku (karta „Nedokončená QR“ ji nabídne)
                lokalni.update { it.copy(vazba = Vazba(v.rezervace)) }
                hlaska(HlaskaQr.SestaveniSelhaloOtevrena)
            }

            // stav Nejasny: karta „Nejde ověřit“ s tlačítkem Ověřit znovu; vznikla-li rezervace, patří tomuto košíku
            VysledekRezervace.Nejasna -> lokalni.update { it.copy(hledana = hledana) }
        }
    }

    /** `NeverohodnyCas` z `rezervujQr` (hodiny se změnily po `overCas`) ukáže kartu času, ne obecnou chybu. */
    private fun selhalaRezervace(v: ProdejVysledek<Any?>) {
        when (v) {
            is ProdejVysledek.NeverohodnyCas -> cas.prijmi(v)

            is ProdejVysledek.RezervaceExistuje -> hlaska(HlaskaQr.RezervaceExistuje)

            // jediný zdroj u rezervace je vypnutý `QR_V_PRODUKCI` (zavřená brána B-2 by vracela totéž)
            ProdejVysledek.ProstrediNepovoleno -> hlaska(HlaskaQr.NedostupnaVProdukci)

            else -> hlaska(HlaskaQr.Chyba(v.naChybu()))
        }
    }

    private fun hlaska(h: HlaskaQr) = lokalni.update { it.copy(qrHlaska = h) }

    /**
     * Karta `ZNACKA`: „Zkusit zapsat značku“ (`core.zkusZapsatZnacku`). `true` → karta zmizí sama (core aktualizuje
     * `upozorneni`); `false` → hláška, zápis se zopakuje i při dalším otevření. Dvojí ťuk se zahodí.
     */
    fun zkusZapsatZnacku() {
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: return
        if (lokalni.value.znackaBezi) return
        lokalni.update { it.copy(znackaBezi = true, znackaSelhala = false) }
        viewModelScope.launch {
            val ok = try {
                j.zarizeni.zkusZapsatZnacku()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                false
            }
            lokalni.update { it.copy(znackaBezi = false, znackaSelhala = !ok) }
        }
    }

    fun zavriHlaskuQr() = lokalni.update { it.copy(qrHlaska = null) }

    /** „Dokončit“ u nedokončené QR: otevře QR obrazovku nad rezervací. */
    fun dokonciQr(poradCis: String) {
        if (!uiState.value.prodejDostupny) return
        kanalQr.trySend(poradCis)
    }

    fun zeptejSeNaZruseniQr(k: NedokoncenaQrKarta) = lokalni.update { it.copy(dialogZrusitQr = k) }

    fun zavriZruseniQr() = lokalni.update { it.copy(dialogZrusitQr = null) }

    /** Potvrzené zrušení nedokončené QR z karty; košík zůstává. */
    fun zrusQr() {
        val k = lokalni.value.dialogZrusitQr ?: return
        lokalni.update { it.copy(dialogZrusitQr = null) }
        viewModelScope.launch {
            when (val o = relace.zrusQr(k.poradCis)) {
                is Odpoved.Obsazeno -> hlaska(HlaskaQr.Obsazeno)

                is Odpoved.Hotova -> when (val v = o.hodnota) {
                    VysledekZruseni.Zruseno -> {
                        pripomen(k)
                        lokalni.update { it.copy(vazba = null) }
                    }

                    is VysledekZruseni.Selhalo -> hlaska(v.vysledek.naChybu().naHlaskuZruseni())

                    // zrušení mohlo proběhnout: připomínka se ukáže, jen když karta QR zmizí
                    VysledekZruseni.Nejasne -> pripomen(k)
                }
            }
        }
    }

    private fun pripomen(k: NedokoncenaQrKarta) {
        val hotove = k.castHotove ?: return
        val celkem = k.celkem ?: return
        if (hotove.hodnota > 0) relace.pripomenHotovost(hotove, celkem)
    }

    fun zavriPripominku() = relace.zapomenHotovost()

    /** QR nepřišla: z karty zrušit a zaevidovat převzatou hotovost (docs/50 kap. 4.2). */
    fun prodatZaHotove() {
        val k = lokalni.value.dialogZrusitQr ?: return
        val hotove = k.castHotove?.takeIf { it.hodnota > 0 } ?: return
        lokalni.update { it.copy(dialogZrusitQr = null) }
        if (!relace.zrusQrProdejHotove(k.poradCis, hotove, VlastnikVysledku.PRODEJ)) hlaska(HlaskaQr.Obsazeno)
    }

    /** Totéž pro propadlou QR po restartu řady (odmítnutí a prodej hotovosti, kap. 4.3). */
    fun prodatPropadlouZaHotove() {
        val k = lokalni.value.dialogNeprisla ?: return
        if (k.castHotove.hodnota <= 0) return
        lokalni.update { it.copy(dialogNeprisla = null) }
        if (!relace.odmitniPropadlouQrProdejHotove(k.poradCis, k.castHotove, VlastnikVysledku.PRODEJ)) {
            hlaska(HlaskaQr.Obsazeno)
        }
    }

    /** „Platba přišla“: nejdřív povinné varování (čas přidělení, jiná kopie), teprve potvrzení zavolá `core`. */
    fun zeptejSeNaPropadlou(k: PropadlaQrKarta) = lokalni.update { it.copy(dialogPropadla = k) }

    fun zavriPropadlou() = lokalni.update { it.copy(dialogPropadla = null) }

    /** Potvrzení po varování → `zaevidujPropadlouQr`; Potvrzení tržby se otevře po `Hotovo`. */
    fun zaevidujPropadlou() {
        val k = lokalni.value.dialogPropadla ?: return
        val predchozi = lokalni.value.evidovanaPropadla
        lokalni.update { it.copy(dialogPropadla = null, evidovanaPropadla = k.poradCis) }
        val castHotove = Halere(k.celkem.hodnota - k.castkaQr.hodnota)
        if (!relace.zaevidujPropadlouQr(k.poradCis, k.celkem, castHotove)) {
            // nespustilo se: platí číslo operace, která ještě běží nebo čeká na ověření
            lokalni.update { it.copy(evidovanaPropadla = predchozi) }
            hlaska(HlaskaQr.Obsazeno)
        }
    }

    /** „Platba nepřišla“ je nevratná: nejdřív potvrzení s číslem a částkou. */
    fun zeptejSeNaNeprislou(k: PropadlaQrKarta) = lokalni.update { it.copy(dialogNeprisla = k) }

    fun zavriNeprislou() = lokalni.update { it.copy(dialogNeprisla = null) }

    /** Potvrzené „Platba nepřišla“ → `odmitniPropadlouQr`. */
    fun potvrdNeprislou() {
        val k = lokalni.value.dialogNeprisla ?: return
        lokalni.update { it.copy(dialogNeprisla = null) }
        odmitniPropadlou(k)
    }

    private fun odmitniPropadlou(k: PropadlaQrKarta) {
        viewModelScope.launch {
            when (val o = relace.odmitniPropadlouQr(k.poradCis)) {
                is Odpoved.Obsazeno -> hlaska(HlaskaQr.Obsazeno)

                is Odpoved.Hotova -> if (o.hodnota !is ProdejVysledek.Ok) {
                    hlaska(o.hodnota.naChybu().naHlaskuOdmitnuti())
                }
            }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /**
     * Otevřená rezervace z DB (karta „Nedokončená QR“) a stav vazby na košík. Selhání čtení košík neodemkne a karta
     * vznikne z vazby nebo z upozornění `NedokoncenaQr`.
     */
    private fun nactiRezervaci() {
        // výsledek smí rozhodnout jen o tom, co platilo už před čtením
        val pred = lokalni.value
        viewModelScope.launch {
            val cteni = relace.nactiRezervaci()
            lokalni.update {
                if (cteni is ProdejVysledek.Ok) poCteni(it, pred, cteni.hodnota) else it.copy(rezervace = null)
            }
        }
    }

    private fun poCteni(l: Lokalni, pred: Lokalni, r: QrRezervace?): Lokalni {
        if (l.hledana != null && l.hledana == pred.hledana) {
            val nase = r?.takeIf { Hledana(it.celkem, it.castHotove) == l.hledana }
            return l.copy(rezervace = r, vazba = nase?.let { Vazba(it) }, hledana = null)
        }
        val vazba = l.vazba?.takeIf { it.poradCis == pred.vazba?.poradCis && it.poradCis != r?.poradCis }
        return l.copy(rezervace = r, vazba = vazba?.copy(uzavrena = true) ?: l.vazba)
    }

    /**
     * Výchozí popis zboží jen z `prodejce.vychozi_popis` (docs/36 REQ 15); bez něj text z Compose resources
     * ([vychoziPopisZdroj], ne z Kotlinu).
     */
    private fun nactiPopis() {
        val j = jadro() ?: return
        viewModelScope.launch {
            val popis = ((j.nastaveni.prodejce() as? ProdejVysledek.Ok)?.hodnota?.vychoziPopis)
                ?.takeIf { it.isNotBlank() }
            lokalni.update { it.copy(vychoziPopis = popis ?: vychoziPopisZdroj()) }
        }
    }

    // --- stavy ---

    /** „Nastavit čas“: otevře systémové nastavení, jinak se ukáže návod. */
    fun nastavitCas(kontext: Any?) = nastaveniCasu.otevri(kontext)

    /** „Hodiny jsou správné“: otevře potvrzovací dialog bez PINu (jen s tokenem). */
    fun hodinySpravne() {
        viewModelScope.launch { cas.otevriDialog() }
    }

    fun zmenVstupCasu(vstup: String) = cas.zmenVstup(vstup)

    fun zavriDialogCasu() = cas.zavriDialog()

    /** Potvrzení času zmrazeným příkazem: jedno ťuknutí = jedno volání `potvrdCasTelefonu`, pak znovu `overCas`. */
    fun potvrdCas() {
        viewModelScope.launch { cas.potvrd() }
    }

    fun otevriPredvolby() = lokalni.update { if (kosikDrzi(it)) it else it.copy(predvolbyVse = true) }

    fun zavriPredvolby() = lokalni.update { it.copy(predvolbyVse = false) }

    fun overZnovu() {
        // relace už ověřila, čeká se jen na čtení rezervace tohoto košíku
        val overeno = relace.stav.value.let { it is StavProdeje.Volny || it is StavProdeje.Selhal }
        if (overeno && lokalni.value.hledana != null) nactiRezervaci()
        relace.overZnovu()
    }

    /** Zavře kartu chyby po `Selhal` (košík zůstane). */
    fun zahodChybu() = relace.novy()

    fun novyProdej() = relace.novy()

    /** Při návratu do popředí (ON_START/ON_RESUME) – hodiny se přepočítají (docs/33 kap. 2.2). */
    fun priNavratuDoPopredi() {
        (zdroj.stav.value as? StavJadra.Otevreno)?.jadro?.prepocitejCas()
        prodejZobrazen()
        // popis a rezervace se mohly změnit v Nastavení nebo na QR obrazovce; čas po návratu z „Nastavit čas“
        nactiPopis()
        nactiRezervaci()
        overCas()
    }

    /** Prodej je zpátky na obrazovce (ON_START i ON_RESUME): karta zamčeného košíku se smí ukázat. */
    fun prodejZobrazen() = lokalni.update { it.copy(otviraSeQr = false) }

    /** „Rozumím“ u jednorázového upozornění; trvalá `core` ignoruje. */
    fun zavriUpozorneni(u: UpozorneniPriOtevreni) {
        (zdroj.stav.value as? StavJadra.Otevreno)?.jadro?.potvrd(u)
    }

    private fun nactiPosledni() {
        viewModelScope.launch {
            val t = relace.nactiPosledni()
            lokalni.update { it.copy(posledni = t) }
        }
    }

    private companion object {
        val LOGOVANE_CHYBY = setOf(
            ChybaProdeje.CHYBA_PROGRAMU,
            ChybaProdeje.CHYBA,
            ChybaProdeje.PLNE_ULOZISTE,
            ChybaProdeje.NELZE_DOKONCIT,
        )
        const val MAX_CISLIC = 7
        const val HALERU_NA_KC = 100L
        const val TISICIN = 1_000L
    }
}
