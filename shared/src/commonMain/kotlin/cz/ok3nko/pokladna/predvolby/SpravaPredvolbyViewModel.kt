package cz.ok3nko.pokladna.predvolby

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.jadro.PredvolbaRadek
import cz.ok3nko.pokladna.jadro.PredvolbyPristup
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Důvod, proč operace s předvolbami nevyšla (bez textů; texty z Compose resources). */
enum class ChybaPredvoleb { DB_NEDOSTUPNA, CHYBA, PRILIS_MNOHO, NEEXISTUJE, JEN_OVERENI }

/** Průběh načtení seznamu. */
enum class NacteniPredvoleb { NACITA, HOTOVO, CHYBA }

/**
 * Formulář přidání/úpravy. [id] `null` = nová předvolba. [cenaKc] je text ceny přesně tak, jak ho obsluha zadala;
 * na celé Kč se převede až při uložení ([cenaZeVstupu]). Příznaky `chyba…` pocházejí z `NeplatnyVstup.pole` jádra;
 * [chyba] je ostatní důvod selhání uložení. [puvodniCena] je cena upravované předvolby; má-li haléře (budoucí import),
 * cenu v editoru nelze změnit ([cenaZamcena]) a uloží se beze změny.
 */
data class EditorPredvolby(
    val id: Long? = null,
    val nazev: String = "",
    val cenaKc: String = "",
    val chybaNazvu: Boolean = false,
    val chybaCeny: Boolean = false,
    val chyba: ChybaPredvoleb? = null,
    val puvodniCena: Halere? = null,
) {
    val cenaZamcena: Boolean get() = puvodniCena != null && puvodniCena.hodnota % HALERU_NA_KC != 0L
}

private const val HALERU_NA_KC = 100L

/** Nejvyšší cena 9 999 999 Kč: jeden kus jde ještě zaplatit QR platbou (limit SPAYD). */
private const val MAX_CISLIC = 7

/**
 * Celé Kč → haléře. Cokoli kromě číslic („12,50“, „12 Kč“, mezera), prázdný text a moc číslic dá nulu, kterou jádro
 * odmítne jako neplatnou cenu – spolu s případnou chybou názvu, takže se obě ukážou najednou.
 */
private fun cenaZeVstupu(text: String): Halere {
    val cislice = text.trimStart('0')
    val platna = cislice.length <= MAX_CISLIC && cislice.all { it in '0'..'9' }
    return Halere(if (platna) (cislice.toLongOrNull() ?: 0L) * HALERU_NA_KC else 0L)
}

/** Stav obrazovky Nastavení › Předvolby. */
data class SpravaPredvolbyUiState(
    val nacteni: NacteniPredvoleb = NacteniPredvoleb.NACITA,
    /** Aktivní předvolby v pořadí nabídky. */
    val aktivni: List<PredvolbaRadek> = emptyList(),
    val archivovane: List<PredvolbaRadek> = emptyList(),
    val archivovaneRozbaleno: Boolean = false,
    val editor: EditorPredvolby? = null,
    /** Předvolba čekající na potvrzení archivace. */
    val kArchivaci: PredvolbaRadek? = null,
    /** Probíhá zápis (včetně následného načtení seznamu); další akce se ignorují. */
    val bezi: Boolean = false,
    /** Selhání načtení nebo akce mimo editor. */
    val chyba: ChybaPredvoleb? = null,
)

/**
 * ViewModel správy předvoleb (docs/36 kap. 2.2). Úprava je bez PINu (rozhodnutí autora 16. 12. 2026); archivace má
 * potvrzení. Validaci vstupu dělá jen jádro, UI zobrazí `NeplatnyVstup.pole`. Zápisy se nepřekrývají: příznak
 * `bezi` trvá do znovunačtení seznamu, takže další akce vždy vychází z aktuálního pořadí.
 */
@Suppress("TooManyFunctions") // akce seznamu, editoru a dialogu archivace
class SpravaPredvolbyViewModel(private val zdroj: ZdrojJadra) : ViewModel() {
    private val _uiState = MutableStateFlow(SpravaPredvolbyUiState())
    val uiState: StateFlow<SpravaPredvolbyUiState> = _uiState.asStateFlow()

    init {
        // jádro se může otevírat až po vstupu na obrazovku: do otevření se jen čeká, chyba jen při selhání otevření
        viewModelScope.launch {
            zdroj.stav.collect { s ->
                when (s) {
                    is StavJadra.Otevreno -> obnovSeznam()

                    is StavJadra.Chyba -> _uiState.update {
                        it.copy(nacteni = NacteniPredvoleb.CHYBA, chyba = ChybaPredvoleb.DB_NEDOSTUPNA)
                    }

                    else -> _uiState.update { it.copy(nacteni = NacteniPredvoleb.NACITA, chyba = null) }
                }
            }
        }
    }

    private fun pristup(): PredvolbyPristup? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro?.predvolby

    /** „Zkusit znovu“: znovu načte všechny předvolby. */
    fun nacti() {
        _uiState.update {
            val nacteni = if (it.nacteni == NacteniPredvoleb.CHYBA) NacteniPredvoleb.NACITA else it.nacteni
            it.copy(chyba = null, nacteni = nacteni)
        }
        viewModelScope.launch { obnovSeznam() }
    }

    private suspend fun obnovSeznam() {
        val p = pristup()
        if (p == null) {
            _uiState.update { it.copy(nacteni = NacteniPredvoleb.CHYBA, chyba = ChybaPredvoleb.DB_NEDOSTUPNA) }
            return
        }
        when (val v = p.vsechny()) {
            is PredvolbyVysledek.Ok -> _uiState.update {
                it.copy(
                    nacteni = NacteniPredvoleb.HOTOVO,
                    aktivni = v.hodnota.filter { r -> r.aktivni },
                    archivovane = v.hodnota.filter { r -> !r.aktivni },
                    chyba = null,
                )
            }

            else -> _uiState.update { it.copy(nacteni = NacteniPredvoleb.CHYBA, chyba = v.naChybu()) }
        }
    }

    // --- editor ---

    fun pridat() = _uiState.update { it.copy(editor = EditorPredvolby()) }

    fun upravit(r: PredvolbaRadek) = _uiState.update {
        val kc = r.cena.hodnota / HALERU_NA_KC
        it.copy(editor = EditorPredvolby(r.id, r.nazev, kc.toString(), puvodniCena = r.cena))
    }

    fun zavritEditor() = _uiState.update { it.copy(editor = null) }

    fun zmenNazev(nazev: String) = _uiState.update { s ->
        s.copy(editor = s.editor?.copy(nazev = nazev, chybaNazvu = false, chyba = null))
    }

    /** Text ceny beze změny; vadný zápis odmítne až [ulozit]. U ceny s haléři se změna ignoruje. */
    fun zmenCenu(cenaKc: String) = _uiState.update { s ->
        val e = s.editor
        if (e == null || e.cenaZamcena) return@update s
        s.copy(editor = e.copy(cenaKc = cenaKc, chybaCeny = false, chyba = null))
    }

    fun ulozit() {
        val s = _uiState.value
        val e = s.editor
        if (e == null || s.bezi) return
        val p = pristup()
        if (p == null) {
            _uiState.update { it.copy(editor = e.copy(chyba = ChybaPredvoleb.DB_NEDOSTUPNA)) }
            return
        }
        val cena = e.puvodniCena?.takeIf { e.cenaZamcena } ?: cenaZeVstupu(e.cenaKc)
        _uiState.update { it.copy(bezi = true) }
        viewModelScope.launch {
            val v = if (e.id == null) p.pridej(e.nazev, cena) else p.uprav(e.id, e.nazev, cena)
            if (v is PredvolbyVysledek.Ok) {
                _uiState.update { it.copy(editor = null) }
                obnovSeznam()
                _uiState.update { it.copy(bezi = false) }
            } else if (v == PredvolbyVysledek.Neexistuje) {
                // upravovaná předvolba mezitím zmizela: editor se zavře, seznam se obnoví a hláška je v seznamu
                _uiState.update { it.copy(editor = null) }
                obnovSeznam()
                _uiState.update { it.copy(bezi = false, chyba = ChybaPredvoleb.NEEXISTUJE) }
            } else {
                // chybu zapsat jen do stále otevřeného editoru téže předvolby (zavřený se znovu neotevře)
                _uiState.update {
                    val ed = it.editor
                    it.copy(editor = if (ed != null && ed.id == e.id) ed.sChybou(v) else ed, bezi = false)
                }
            }
        }
    }

    private fun EditorPredvolby.sChybou(v: PredvolbyVysledek<*>): EditorPredvolby {
        if (v is PredvolbyVysledek.NeplatnyVstup) {
            val nazev = "nazev" in v.pole
            val cena = "cena" in v.pole
            // jiné pole než název a cena (pořadí) = chyba programu
            return copy(
                chybaNazvu = nazev,
                chybaCeny = cena,
                chyba = if (nazev || cena) null else ChybaPredvoleb.CHYBA,
            )
        }
        return copy(chyba = v.naChybu())
    }

    // --- archivace, obnovení, pořadí ---

    fun pozadatArchivaci(r: PredvolbaRadek) = _uiState.update { it.copy(kArchivaci = r) }

    fun zrusitArchivaci() = _uiState.update { it.copy(kArchivaci = null) }

    /** Za běžícího zápisu se nic neděje a dialog zůstane (potvrzení je v UI zakázané). */
    fun potvrditArchivaci() {
        val s = _uiState.value
        val r = s.kArchivaci
        if (r == null || s.bezi) return
        _uiState.update { it.copy(kArchivaci = null) }
        zapis { it.archivuj(r.id) }
    }

    fun obnov(r: PredvolbaRadek) = zapis { it.obnov(r.id) }

    fun prepnoutArchivovane() = _uiState.update { it.copy(archivovaneRozbaleno = !it.archivovaneRozbaleno) }

    fun posunNahoru(r: PredvolbaRadek) = posun(r, -1)

    fun posunDolu(r: PredvolbaRadek) = posun(r, 1)

    private fun posun(r: PredvolbaRadek, o: Int) {
        if (_uiState.value.bezi) return
        val ids = _uiState.value.aktivni.map { it.id }.toMutableList()
        val i = ids.indexOf(r.id)
        val j = i + o
        if (i < 0 || j !in ids.indices) return
        ids[i] = ids[j].also { ids[j] = ids[i] }
        zapis { it.serad(ids) }
    }

    /**
     * Zápis jedné operace; po ní vždy znovu načte seznam (i po chybě – ukáže skutečný stav) a teprve potom uvolní
     * [SpravaPredvolbyUiState.bezi].
     */
    private fun zapis(operace: suspend (PredvolbyPristup) -> PredvolbyVysledek<*>) {
        if (_uiState.value.bezi) return
        val p = pristup() ?: return _uiState.update { it.copy(chyba = ChybaPredvoleb.DB_NEDOSTUPNA) }
        _uiState.update { it.copy(bezi = true, chyba = null) }
        viewModelScope.launch {
            val v = operace(p)
            obnovSeznam()
            _uiState.update { it.copy(bezi = false, chyba = if (v is PredvolbyVysledek.Ok) it.chyba else v.naChybu()) }
        }
    }

    private fun PredvolbyVysledek<*>.naChybu(): ChybaPredvoleb = when (this) {
        is PredvolbyVysledek.DbNedostupna -> ChybaPredvoleb.DB_NEDOSTUPNA
        PredvolbyVysledek.PrilisMnoho -> ChybaPredvoleb.PRILIS_MNOHO
        PredvolbyVysledek.Neexistuje -> ChybaPredvoleb.NEEXISTUJE
        PredvolbyVysledek.JenOvereni -> ChybaPredvoleb.JEN_OVERENI
        else -> ChybaPredvoleb.CHYBA
    }
}
