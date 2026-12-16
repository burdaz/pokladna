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
 * Formulář přidání/úpravy. [id] `null` = nová předvolba. [cenaKc] jsou jen číslice (celé Kč). Příznaky `chyba…`
 * pocházejí z `NeplatnyVstup.pole` jádra; [chyba] je ostatní důvod selhání uložení.
 */
data class EditorPredvolby(
    val id: Long? = null,
    val nazev: String = "",
    val cenaKc: String = "",
    val chybaNazvu: Boolean = false,
    val chybaCeny: Boolean = false,
    val chyba: ChybaPredvoleb? = null,
)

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
    /** Probíhá zápis; další akce se ignorují. */
    val bezi: Boolean = false,
    /** Selhání načtení nebo akce mimo editor. */
    val chyba: ChybaPredvoleb? = null,
)

/**
 * ViewModel správy předvoleb (docs/36 kap. 2.2). Úprava je bez PINu (rozhodnutí autora 16. 12. 2026); archivace má
 * potvrzení. Validaci vstupu dělá jen jádro, UI zobrazí `NeplatnyVstup.pole`.
 */
@Suppress("TooManyFunctions") // akce seznamu, editoru a dialogu archivace
class SpravaPredvolbyViewModel(private val zdroj: ZdrojJadra) : ViewModel() {
    private val _uiState = MutableStateFlow(SpravaPredvolbyUiState())
    val uiState: StateFlow<SpravaPredvolbyUiState> = _uiState.asStateFlow()

    init {
        nacti()
    }

    private fun pristup(): PredvolbyPristup? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro?.predvolby

    /** Načte všechny předvolby; selhání = karta chyby se „Zkusit znovu“. */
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
        it.copy(editor = EditorPredvolby(r.id, r.nazev, (r.cena.hodnota / HALERU_NA_KC).toString()))
    }

    fun zavritEditor() = _uiState.update { it.copy(editor = null) }

    fun zmenNazev(nazev: String) = _uiState.update { s ->
        s.copy(editor = s.editor?.copy(nazev = nazev, chybaNazvu = false, chyba = null))
    }

    /** Jen číslice (celé Kč); ostatní znaky se zahodí. */
    fun zmenCenu(cenaKc: String) = _uiState.update { s ->
        val c = cenaKc.filter { it in '0'..'9' }.trimStart('0').take(MAX_CISLIC)
        s.copy(editor = s.editor?.copy(cenaKc = c, chybaCeny = false, chyba = null))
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
        val cena = Halere((e.cenaKc.toLongOrNull() ?: 0L) * HALERU_NA_KC)
        _uiState.update { it.copy(bezi = true) }
        viewModelScope.launch {
            val v = if (e.id == null) p.pridej(e.nazev, cena) else p.uprav(e.id, e.nazev, cena)
            if (v is PredvolbyVysledek.Ok) {
                _uiState.update { it.copy(editor = null, bezi = false) }
                obnovSeznam()
            } else {
                _uiState.update { it.copy(editor = e.sChybou(v), bezi = false) }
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

    fun potvrditArchivaci() {
        val r = _uiState.value.kArchivaci ?: return
        _uiState.update { it.copy(kArchivaci = null) }
        zapis { it.archivuj(r.id) }
    }

    fun obnov(r: PredvolbaRadek) = zapis { it.obnov(r.id) }

    fun prepnoutArchivovane() = _uiState.update { it.copy(archivovaneRozbaleno = !it.archivovaneRozbaleno) }

    fun posunNahoru(r: PredvolbaRadek) = posun(r, -1)

    fun posunDolu(r: PredvolbaRadek) = posun(r, 1)

    private fun posun(r: PredvolbaRadek, o: Int) {
        val ids = _uiState.value.aktivni.map { it.id }.toMutableList()
        val i = ids.indexOf(r.id)
        val j = i + o
        if (i < 0 || j !in ids.indices) return
        ids[i] = ids[j].also { ids[j] = ids[i] }
        zapis { it.serad(ids) }
    }

    /** Zápis jedné operace; po ní vždy znovu načte seznam (i po chybě – ukáže skutečný stav). */
    private fun zapis(operace: suspend (PredvolbyPristup) -> PredvolbyVysledek<*>) {
        if (_uiState.value.bezi) return
        val p = pristup() ?: return _uiState.update { it.copy(chyba = ChybaPredvoleb.DB_NEDOSTUPNA) }
        _uiState.update { it.copy(bezi = true, chyba = null) }
        viewModelScope.launch {
            val v = operace(p)
            _uiState.update { it.copy(bezi = false) }
            obnovSeznam()
            if (v !is PredvolbyVysledek.Ok) _uiState.update { it.copy(chyba = v.naChybu()) }
        }
    }

    private fun PredvolbyVysledek<*>.naChybu(): ChybaPredvoleb = when (this) {
        is PredvolbyVysledek.DbNedostupna -> ChybaPredvoleb.DB_NEDOSTUPNA
        PredvolbyVysledek.PrilisMnoho -> ChybaPredvoleb.PRILIS_MNOHO
        PredvolbyVysledek.Neexistuje -> ChybaPredvoleb.NEEXISTUJE
        PredvolbyVysledek.JenOvereni -> ChybaPredvoleb.JEN_OVERENI
        else -> ChybaPredvoleb.CHYBA
    }

    private companion object {
        const val HALERU_NA_KC = 100L
        const val MAX_CISLIC = 7
    }
}
