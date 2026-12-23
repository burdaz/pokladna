@file:Suppress("MagicNumber") // kódové body Unicode (rozsahy znaků, náhradní páry UTF-16)

package cz.ok3nko.pokladna.nastaveni.uctenka

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.uctenka.ChybaVzhledu
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.MistoTextu
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.ValidaceVzhledu
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.VysledekVzhledu
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Fáze editoru textu na konci účtenky. */
enum class FazeEditoru {
    NACITANI,

    /** Čtení uloženého textu selhalo (≠ prázdný text): editor se neukáže a neukládá, nabídne se Zkusit znovu. */
    NACTENI_SELHALO,
    EDITACE,
}

/** Odstavec v editoru. [id] je stabilní klíč karty; `toString` bez textu (může nést kontaktní údaje). */
data class OdstavecEditoru(
    val id: Int,
    val text: String = "",
    val velikost: VelikostTextu = VelikostTextu.M,
    val tucne: Boolean = false,
    val zarovnani: Zarovnani = Zarovnani.STRED,
) {
    internal fun naOdstavec() = OdstavecTextu(text, velikost, tucne, zarovnani)

    override fun toString() = "OdstavecEditoru(id=$id, znaku=${text.length})"
}

/** Chyba jednoho odstavce pro UI; pozice jsou od 1. */
sealed interface ChybaOdstavceUi {
    /** [znak] se nedá vytisknout (prázdný mimo text); [kod] = neviditelný znak, [znak] je jeho `U+XXXX`. */
    data class ZnakMimoSadu(val pozice: Int, val znak: String, val kod: Boolean = false) : ChybaOdstavceUi

    data class KombinujiciZnak(val pozice: Int) : ChybaOdstavceUi

    data object Dlouhy : ChybaOdstavceUi
}

/** Výsledek uložení, který se ukáže pruhem nad tlačítkem Uložit. */
enum class VysledekUlozeniTextu {
    ULOZENO,

    /** Playground v režimu jen pro ověření: nic se neukládá (R22). */
    JEN_OVERENI,

    /** `core` odmítl údaje (nemělo by nastat, editor validuje průběžně stejnou funkcí). */
    NEPLATNE_UDAJE,
    DB_NEDOSTUPNA,
    CHYBA,
}

/**
 * Stav editoru. `toString` bez textů a účtenky (do logu nikdy nepatří).
 *
 * @property chyby chyby znaků a délky po odstavcích (klíč = [OdstavecEditoru.id])
 * @property radku výstupní řádky po zalomení na 58 mm (odhad `core`), limit [MAX_RADKU]
 * @property nahled vzor účtenky s rozpracovaným textem (docs/51 kap. 8.2); `null`, dokud se nenačetl
 * @property fokusId odstavec, který má dostat fokus (právě přidaný); UI ho po převzetí vynuluje
 * @property dialogOdchodu dialog „Zahodit změny?“
 * @property odejit editor se má zavřít (bez změn, nebo po zahození)
 */
data class UctenkaTextyUiState(
    val faze: FazeEditoru = FazeEditoru.NACITANI,
    val odstavce: List<OdstavecEditoru> = emptyList(),
    val poskozeno: Boolean = false,
    val chyby: Map<Int, List<ChybaOdstavceUi>> = emptyMap(),
    val chybaZnaku: Boolean = false,
    val radku: Int = 0,
    val znaku: Int = 0,
    /** Délka normalizovaného textu každé karty (klíč = id), stejně jako ji počítá `core`. */
    val znakyKaret: Map<Int, Int> = emptyMap(),
    val zmeneno: Boolean = false,
    val uklada: Boolean = false,
    val vysledek: VysledekUlozeniTextu? = null,
    val nahled: Uctenka? = null,
    val fokusId: Int? = null,
    val dialogOdchodu: Boolean = false,
    val odejit: Boolean = false,
) {
    val lzePridat: Boolean get() = faze == FazeEditoru.EDITACE && !uklada && odstavce.size < MAX_ODSTAVCU
    val prekrocenRadku: Boolean get() = radku > MAX_RADKU
    val prekrocenZnaku: Boolean get() = chybaZnaku
    val bezChyb: Boolean get() = chyby.isEmpty() && !prekrocenRadku && !prekrocenZnaku

    /** Poškozený text jde nahradit i prázdným (uložit bez změny); jinak se ukládá jen změna. */
    val lzeUlozit: Boolean get() = faze == FazeEditoru.EDITACE && (zmeneno || poskozeno) && bezChyb && !uklada

    override fun toString() = "UctenkaTextyUiState(faze=$faze, odstavcu=${odstavce.size}, zmeneno=$zmeneno)"

    companion object {
        val MAX_ODSTAVCU = MistoTextu.KONEC.maxOdstavcu
        val MAX_RADKU = MistoTextu.KONEC.maxRadku
        val MAX_ZNAKU = MistoTextu.KONEC.maxZnaku
        const val MAX_ZNAKU_ODSTAVCE = ChybaVzhledu.MAX_ODSTAVEC
    }
}

/**
 * ViewModel Nastavení › Účtenka (docs/51 kap. 8.2): editor vlastního textu na konci účtenky a náhled VZOR. Doménu
 * nerozhoduje: znaky, limity a zalamování hlídá `core` ([ValidaceVzhledu]), ukládá [Jadro.vzhledUctenky] jednou
 * transakcí; ViewModel drží rozpracované odstavce, počítá chyby a kontroluje neuložené změny. Nic se neukládá do
 * `SavedStateHandle` ani do logu (text může nést kontaktní údaje); rotace ho zachová, protože ViewModel žije dál.
 *
 * Náhled nikdy nevydává účtenku ani nepřiděluje číslo dokladu: čte jen prodejce a skládá účtenku v paměti.
 *
 * @param texty popisky vzoru z Compose resources (v testu pevné)
 * @param hodiny čas fiktivní tržby ve vzoru, epoch s
 */
@Suppress("TooManyFunctions") // jeden editor: úpravy odstavců, validace, uložení, odchod
class UctenkaTextyViewModel(
    private val zdroj: ZdrojJadra,
    private val texty: suspend () -> TextyVzoru,
    private val hodiny: () -> Long = ::epochSecondsNow,
) : ViewModel() {
    private val _stav = MutableStateFlow(UctenkaTextyUiState())
    val stav: StateFlow<UctenkaTextyUiState> = _stav.asStateFlow()

    /** Naposledy načtený nebo uložený text (základ pro „neuložené změny“). */
    private var zaklad: List<OdstavecTextu> = emptyList()
    private var prodejce: UdajeProdejce? = null
    private var textyVzoru: TextyVzoru? = null
    private var logo: LogoUctenky? = null
    private var dalsiId = 0
    private var nacitaSe = false

    init {
        // evidence se může otevírat; editor se načte, až je otevřená
        viewModelScope.launch {
            zdroj.stav.first { it is StavJadra.Otevreno }
            nacti()
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Načte uložený text a prodejce pro náhled (jednou; „Zkusit znovu“ po selhání). */
    fun nacti() {
        if (nacitaSe || _stav.value.faze == FazeEditoru.EDITACE) return
        val j = jadro()
        if (j == null) {
            // jádro se mezitím zavřelo (nebo se ještě neotevřelo): ukáže se selhání s „Zkusit znovu“, ne věčné načítání
            _stav.update { it.copy(faze = FazeEditoru.NACTENI_SELHALO) }
            return
        }
        nacitaSe = true
        _stav.update { it.copy(faze = FazeEditoru.NACITANI) }
        viewModelScope.launch {
            val v = try {
                j.vzhledUctenky.nacti()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                VysledekVzhledu.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            if (v is VysledekVzhledu.Ok) {
                nactiPodklady(j)
                zaklad = v.hodnota.konec
                val odstavce = zOdstavcu(zaklad)
                _stav.update { s ->
                    prepocti(s.copy(faze = FazeEditoru.EDITACE, odstavce = odstavce, poskozeno = v.hodnota.poskozeno))
                }
            } else {
                _stav.update { it.copy(faze = FazeEditoru.NACTENI_SELHALO) }
            }
            nacitaSe = false
        }
    }

    /** Prodejce a popisky pro náhled; selhání nevadí, náhled pak ukáže náhradní údaje. */
    private suspend fun nactiPodklady(j: Jadro) {
        prodejce = try {
            (j.nastaveni.prodejce() as? ProdejVysledek.Ok)?.hodnota
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            null
        }
        textyVzoru = try {
            texty()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            null
        }
    }

    private fun zOdstavcu(o: List<OdstavecTextu>): List<OdstavecEditoru> =
        o.map { OdstavecEditoru(dalsiId++, it.text, it.velikost, it.tucne, it.zarovnani) }

    /** Přidá prázdný odstavec (M, netučně, na střed) a dá mu fokus; nejvýš [UctenkaTextyUiState.MAX_ODSTAVCU]. */
    fun pridej() = uprav(zrusVysledek = true) { s ->
        if (!s.lzePridat) return@uprav s
        val novy = OdstavecEditoru(dalsiId++)
        s.copy(odstavce = s.odstavce + novy, fokusId = novy.id)
    }

    fun smaz(id: Int) = uprav(zrusVysledek = true) { s ->
        if (s.uklada) s else s.copy(odstavce = s.odstavce.filter { it.id != id })
    }

    fun zmenText(id: Int, text: String) = zmenOdstavec(id) { it.copy(text = text.take(MAX_VSTUP)) }

    fun zmenVelikost(id: Int, velikost: VelikostTextu) = zmenOdstavec(id) { it.copy(velikost = velikost) }

    fun zmenTucne(id: Int, tucne: Boolean) = zmenOdstavec(id) { it.copy(tucne = tucne) }

    fun zmenZarovnani(id: Int, zarovnani: Zarovnani) = zmenOdstavec(id) { it.copy(zarovnani = zarovnani) }

    /**
     * Logo do náhledu VZOR: uložené, nebo rozpracované v úpravě (řídí ho `LogoViewModel`, spojuje je obrazovka).
     * Mění jen náhled, ne neuložené změny textu.
     */
    fun nastavLogo(nove: LogoUctenky?) {
        if (nove == logo) return
        logo = nove
        _stav.update { if (it.faze == FazeEditoru.EDITACE) prepocti(it) else it }
    }

    /** UI převzalo fokus na nový odstavec. */
    fun fokusPrevzat() = _stav.update { it.copy(fokusId = null) }

    private fun zmenOdstavec(id: Int, f: (OdstavecEditoru) -> OdstavecEditoru) = uprav(zrusVysledek = true) { s ->
        if (s.uklada) s else s.copy(odstavce = s.odstavce.map { if (it.id == id) f(it) else it })
    }

    private fun uprav(zrusVysledek: Boolean = false, f: (UctenkaTextyUiState) -> UctenkaTextyUiState) {
        _stav.update { s ->
            if (s.faze != FazeEditoru.EDITACE) return@update s
            val n = f(s)
            if (n === s) s else prepocti(if (zrusVysledek) n.copy(vysledek = null) else n)
        }
    }

    /** Odvozené hodnoty: chyby, počítadla, příznak změny a náhled. Rozpracovaný stav i při chybách. */
    private fun prepocti(s: UctenkaTextyUiState): UctenkaTextyUiState {
        val koncept = s.odstavce.map { it.naOdstavec() }
        val v = ValidaceVzhledu.odstavce(koncept, MistoTextu.KONEC)
        val neprazdne = koncept.filter { it.text.isNotBlank() }
        val pouzite = v.odstavce ?: neprazdne.map { it.copy(text = it.text.trim()) }
        val znakyKaret = s.odstavce.associate { it.id to delkaNormalizovana(it) }
        return s.copy(
            chyby = chybyOdstavcu(s.odstavce, v.chyby),
            chybaZnaku = v.chyby.any { it is ChybaVzhledu.PrilisZnaku },
            radku = ValidaceVzhledu.radku(neprazdne),
            znakyKaret = znakyKaret,
            znaku = znakyKaret.values.sum(),
            zmeneno = pouzite.map { it.copy(text = it.text.trim()) } != zaklad.map { it.copy(text = it.text.trim()) },
            nahled = nahled(pouzite),
        )
    }

    /** Délka textu odstavce po normalizaci `core` (ořez okrajů a mezer na koncích řádků); chybný text jako surový. */
    private fun delkaNormalizovana(o: OdstavecEditoru): Int {
        val v = ValidaceVzhledu.odstavce(listOf(o.naOdstavec()), MistoTextu.KONEC)
        return v.odstavce?.firstOrNull()?.text?.length ?: o.text.trim().length
    }

    private fun nahled(konec: List<OdstavecTextu>): Uctenka? =
        textyVzoru?.let { VzorUctenky.sestav(prodejce, konec, it, hodiny(), logo) }

    /** Uloží text (jedna transakce v `core`); jen když není chyba a je co ukládat. */
    fun uloz() {
        val s = _stav.value
        val j = jadro()
        val konec = ValidaceVzhledu.odstavce(s.odstavce.map { it.naOdstavec() }, MistoTextu.KONEC).odstavce
        when {
            !s.lzeUlozit || konec == null -> Unit
            j == null -> _stav.update { it.copy(vysledek = VysledekUlozeniTextu.DB_NEDOSTUPNA) }
            else -> odesli(j, konec)
        }
    }

    private fun odesli(j: Jadro, konec: List<OdstavecTextu>) {
        _stav.update { it.copy(uklada = true, vysledek = null) }
        viewModelScope.launch {
            val vysledek = try {
                j.vzhledUctenky.ulozTexty(konec)
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                VysledekVzhledu.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            zpracujUlozeni(vysledek, konec)
        }
    }

    private fun zpracujUlozeni(v: VysledekVzhledu<Unit>, konec: List<OdstavecTextu>) {
        _stav.update { s ->
            when (v) {
                is VysledekVzhledu.Ok -> {
                    zaklad = konec
                    prepocti(
                        s.copy(
                            odstavce = zachovejId(s.odstavce, konec),
                            poskozeno = false,
                            uklada = false,
                            vysledek = VysledekUlozeniTextu.ULOZENO,
                        ),
                    )
                }

                VysledekVzhledu.JenOvereni -> s.copy(uklada = false, vysledek = VysledekUlozeniTextu.JEN_OVERENI)

                is VysledekVzhledu.NeplatneUdaje -> s.copy(
                    uklada = false,
                    vysledek = VysledekUlozeniTextu.NEPLATNE_UDAJE,
                    chyby = chybyOdstavcu(s.odstavce, v.chyby),
                )

                is VysledekVzhledu.DbNedostupna -> s.copy(uklada = false, vysledek = VysledekUlozeniTextu.DB_NEDOSTUPNA)

                is VysledekVzhledu.Chyba -> s.copy(uklada = false, vysledek = VysledekUlozeniTextu.CHYBA)
            }
        }
    }

    /**
     * Po uložení nahradí texty normalizovanými, ale karty zůstanou (id, tedy i fokus a pozice): vypustí se jen ty,
     * které `core` při uložení vynechal (prázdné). Nesedí-li počty, postaví se karty znovu.
     */
    private fun zachovejId(stare: List<OdstavecEditoru>, konec: List<OdstavecTextu>): List<OdstavecEditoru> {
        val zustavaji = stare.filter { delkaNormalizovana(it) > 0 }
        if (zustavaji.size != konec.size) return zOdstavcu(konec)
        return zustavaji.zip(konec) { o, k -> o.copy(text = k.text) }
    }

    /** Zpět / Zavřít: s neuloženými změnami se nejdřív zeptá, jinak se editor zavře. */
    fun pozadavekZpet() {
        _stav.update { s ->
            when {
                s.uklada -> s
                s.zmeneno -> s.copy(dialogOdchodu = true)
                else -> s.copy(odejit = true)
            }
        }
    }

    fun zrusOdchod() = _stav.update { it.copy(dialogOdchodu = false) }

    fun zahodZmeny() = _stav.update { it.copy(dialogOdchodu = false, odejit = true) }

    private companion object {
        /** Víc než nejdelší povolený odstavec: dlouhý vložený text se nezkracuje potichu pod limit, ale hlásí chybu. */
        const val MAX_VSTUP = 2_000
    }
}

/** Chyby `core` přepsané na odstavce editoru; indexy odstavců v chybách odpovídají pořadí v [odstavce]. */
internal fun chybyOdstavcu(
    odstavce: List<OdstavecEditoru>,
    chyby: List<ChybaVzhledu>,
): Map<Int, List<ChybaOdstavceUi>> {
    val vysledek = LinkedHashMap<Int, MutableList<ChybaOdstavceUi>>()
    fun pridej(index: Int, c: ChybaOdstavceUi) {
        val o = odstavce.getOrNull(index) ?: return
        vysledek.getOrPut(o.id) { mutableListOf() } += c
    }
    for (c in chyby) {
        when (c) {
            is ChybaVzhledu.ZnakMimoSadu ->
                pridej(c.odstavec, znakNa(odstavce, c))

            is ChybaVzhledu.KombinujiciZnak -> pridej(c.odstavec, ChybaOdstavceUi.KombinujiciZnak(c.pozice + 1))

            is ChybaVzhledu.OdstavecDlouhy -> pridej(c.odstavec, ChybaOdstavceUi.Dlouhy)

            is ChybaVzhledu.PrilisOdstavcu, is ChybaVzhledu.PrilisZnaku, is ChybaVzhledu.PrilisRadku -> Unit
        }
    }
    return vysledek
}

/**
 * Znak (celý kódový bod) na pozici chyby; pozice je UTF-16 index po převodu konců řádků na LF. Neviditelné, řídicí,
 * oddělovací a značkové znaky (bidi, nulová šířka, tag) se v textu nedají poznat, proto se ukážou jako `U+XXXX`.
 */
private fun znakNa(odstavce: List<OdstavecEditoru>, c: ChybaVzhledu.ZnakMimoSadu): ChybaOdstavceUi.ZnakMimoSadu {
    val text = odstavce.getOrNull(c.odstavec)?.text?.replace("\r\n", "\n")?.replace('\r', '\n').orEmpty()
    val pozice = c.pozice + 1
    if (c.pozice !in text.indices) return ChybaOdstavceUi.ZnakMimoSadu(pozice, "")
    val dvojice = text[c.pozice].isHighSurrogate() && c.pozice + 1 < text.length
    val znak = text.substring(c.pozice, if (dvojice) c.pozice + 2 else c.pozice + 1)
    val bod = if (dvojice) 0x10000 + ((znak[0].code - 0xD800) shl 10) + (znak[1].code - 0xDC00) else znak[0].code
    return if (jeNeviditelny(bod, znak)) {
        ChybaOdstavceUi.ZnakMimoSadu(pozice, "U+" + bod.toString(16).uppercase().padStart(4, '0'), kod = true)
    } else {
        ChybaOdstavceUi.ZnakMimoSadu(pozice, znak)
    }
}

private val NEVIDITELNE = setOf(
    CharCategory.CONTROL,
    CharCategory.FORMAT,
    CharCategory.SURROGATE,
    CharCategory.PRIVATE_USE,
    CharCategory.UNASSIGNED,
    CharCategory.SPACE_SEPARATOR,
    CharCategory.LINE_SEPARATOR,
    CharCategory.PARAGRAPH_SEPARATOR,
    CharCategory.NON_SPACING_MARK,
    CharCategory.ENCLOSING_MARK,
    CharCategory.COMBINING_SPACING_MARK,
)

private fun jeNeviditelny(bod: Int, znak: String): Boolean =
    if (bod > Char.MAX_VALUE.code) bod in 0xE0000..0xE0FFF else znak[0].category in NEVIDITELNE
