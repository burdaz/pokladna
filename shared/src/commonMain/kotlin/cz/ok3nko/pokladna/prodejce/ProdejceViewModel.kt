package cz.ok3nko.pokladna.prodejce

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.konfigurace.VarovaniUctu
import cz.ok3nko.pokladna.core.nastaveni.ChybaPoleProdejce
import cz.ok3nko.pokladna.core.nastaveni.PoleProdejce
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.nastaveni.VysledekProdejce
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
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

/**
 * Obsah formuláře údajů prodejce a účtu pro QR (docs/34 kap. 3.2). Nikdy se neukládá do `SavedStateHandle` ani do
 * logu (jméno, adresa a účet jsou osobní údaje); `toString` je maskuje.
 */
data class FormularProdejce(
    val jmeno: String = "",
    val adresa: String = "",
    val ico: String = "",
    val provozovna: String = "",
    val textPaticka: String = "",
    val vychoziPopis: String = "",
    val ucet: String = "",
    val qrZprava: String = "",
    val okamzita: Boolean = true,
) {
    override fun toString() = "FormularProdejce(okamzita=$okamzita)"
}

/** Pole formuláře (včetně těch, která `core` neoznačuje v `PoleProdejce`). */
enum class PoleFormulare { JMENO, ADRESA, ICO, PROVOZOVNA, PATICKA, POPIS, UCET, QR_ZPRAVA }

/** Výsledek uložení, který se ukáže kartou (ne chybou pole). */
enum class VysledekUlozeni {
    /** Playground v režimu jen pro ověření: nic se neukládá (R22). */
    JEN_OVERENI,

    /** Údaje prodejce se uložily, ale `nastavQrOkamzita` selhalo. */
    OKAMZITA_NEULOZENA,

    /** IČO není vyplněné: nic se neuložilo (karta dole, protože pole může být odscrollované). */
    CHYBI_ICO,

    /** Některé pole je neplatné (např. dřív uložené IČO s překlepem): nic se neuložilo, chyba je u pole. */
    NEPLATNE_UDAJE,
    DB_NEDOSTUPNA,
    CHYBA,
    ZAVRENO,
}

data class ProdejceUiState(
    val nacitam: Boolean = true,
    /** Čtení údajů selhalo (≠ prázdná DB): formulář se nepředvyplní a neukládá, nabídne se Zkusit znovu. */
    val nacteniSelhalo: Boolean = false,
    val formular: FormularProdejce = FormularProdejce(),
    val chyby: Map<PoleProdejce, ChybaPoleProdejce> = emptyMap(),
    /** Varování účtu po uložení (nebrání uložení; obsluha je potvrdí tlačítkem). */
    val varovaniUctu: Set<VarovaniUctu> = emptySet(),
    val uklada: Boolean = false,
    val vysledek: VysledekUlozeni? = null,
    /** Údaje uloženy (a varování případně potvrzena) → pokračovat/zpět. */
    val hotovo: Boolean = false,
) {
    val lzeUlozit: Boolean get() = !nacitam && !nacteniSelhalo && !uklada && varovaniUctu.isEmpty()
}

/**
 * ViewModel formuláře Nastavení › Prodejce a kroku onboardingu „Prodejce a účet pro QR“ (docs/36 kap. 1, REQ 16 bez
 * PINu a auditu: autor 16. 12. 2026). Doménu nerozhoduje: validace a normalizace jsou v `core`
 * (`NastaveniPokladny.ulozProdejce`), ViewModel jen posílá **všechna pole** (úplná náhrada řádku) a zobrazuje chyby.
 * Výjimka: povinné IČO hlídá jen formulář (docs/51 kap. 2, `core` ho prázdné přijímá kvůli ukázkovým datům zkoušky).
 */
class ProdejceViewModel(private val zdroj: ZdrojJadra) : ViewModel() {
    private val _stav = MutableStateFlow(ProdejceUiState())
    val stav: StateFlow<ProdejceUiState> = _stav.asStateFlow()

    private var nacteno = false

    init {
        // formulář se předvyplní, jakmile je evidence otevřená (onboarding může začít dřív)
        viewModelScope.launch {
            zdroj.stav.first { it is StavJadra.Otevreno }
            nacti()
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Načte uložené údaje (jednou; opakované volání formulář nepřepisuje, jen „Zkusit znovu“). */
    fun nacti() {
        if (nacteno) return
        val j = jadro() ?: return
        nacteno = true
        _stav.update { it.copy(nacitam = true, nacteniSelhalo = false) }
        viewModelScope.launch {
            val prodejce = try {
                j.nastaveni.prodejce()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                ProdejVysledek.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            val okamzita = j.nastaveni.qrOkamzita()
            _stav.update { s ->
                when (prodejce) {
                    is ProdejVysledek.Ok -> s.copy(
                        nacitam = false,
                        formular = prodejce.hodnota?.naFormular(okamzita) ?: FormularProdejce(okamzita = okamzita),
                    )

                    else -> {
                        nacteno = false // „Zkusit znovu“
                        s.copy(nacitam = false, nacteniSelhalo = true)
                    }
                }
            }
        }
    }

    fun zmen(pole: PoleFormulare, hodnota: String) = zmenFormular(pole) { f ->
        when (pole) {
            PoleFormulare.JMENO -> f.copy(jmeno = hodnota)
            PoleFormulare.ADRESA -> f.copy(adresa = hodnota)
            PoleFormulare.ICO -> f.copy(ico = hodnota.filter(Char::isDigit))
            PoleFormulare.PROVOZOVNA -> f.copy(provozovna = hodnota)
            PoleFormulare.PATICKA -> f.copy(textPaticka = hodnota)
            PoleFormulare.POPIS -> f.copy(vychoziPopis = hodnota)
            PoleFormulare.UCET -> f.copy(ucet = hodnota)
            PoleFormulare.QR_ZPRAVA -> f.copy(qrZprava = hodnota)
        }
    }

    fun nastavOkamzitou(zapnuto: Boolean) = zmenFormular(null) { it.copy(okamzita = zapnuto) }

    private fun zmenFormular(pole: PoleFormulare?, f: (FormularProdejce) -> FormularProdejce) {
        _stav.update { s ->
            s.copy(
                formular = f(s.formular),
                chyby = pole?.naPoleCore()?.let { s.chyby - it } ?: s.chyby,
                vysledek = null,
                varovaniUctu = emptySet(),
                hotovo = false,
            )
        }
    }

    /** Uloží údaje; účet je volitelný (prázdný účet = bez QR). Bez PINu a auditu. */
    fun uloz() = ulozFormular(_stav.value.formular)

    /** „Přeskočit účet“ (onboarding): uloží povinné údaje (jméno, IČO, sídlo) bez účtu. */
    fun preskocUcet() {
        val f = _stav.value.formular.copy(ucet = "")
        _stav.update { it.copy(formular = f) }
        ulozFormular(f)
    }

    /** Potvrzení varování účtu: údaje už jsou uloženy, pokračovat. */
    fun potvrdVarovani() {
        _stav.update { it.copy(varovaniUctu = emptySet(), hotovo = true) }
    }

    private fun ulozFormular(f: FormularProdejce) {
        val s = _stav.value
        if (s.nacitam || s.nacteniSelhalo || s.uklada) return
        val j = jadro() ?: return _stav.update { it.copy(vysledek = VysledekUlozeni.ZAVRENO) }
        if (f.ico.isBlank()) _stav.update { it.odmitnutoBezIca(f) } else odesli(j, f)
    }

    private fun odesli(j: Jadro, f: FormularProdejce) {
        _stav.update { it.copy(uklada = true, vysledek = null, chyby = emptyMap(), varovaniUctu = emptySet()) }
        viewModelScope.launch {
            val v = try {
                j.nastaveni.ulozProdejce(f.naUdaje())
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                VysledekProdejce.Chyba(e::class.simpleName ?: "Vyjimka")
            }
            zpracuj(j, f, v)
        }
    }

    private suspend fun zpracuj(j: Jadro, f: FormularProdejce, v: VysledekProdejce) {
        when (v) {
            is VysledekProdejce.Ulozeno -> {
                // okamžitá platba je samostatné nastavení (`qr.okamzita`); až po uložení prodejce
                val ok = j.nastaveni.nastavQrOkamzita(f.okamzita) is ProdejVysledek.Ok
                _stav.update { s ->
                    when {
                        // prodejce je uložen (včetně varování účtu), jen okamžitá platba ne: nic se nezahazuje
                        !ok -> s.copy(
                            uklada = false,
                            vysledek = VysledekUlozeni.OKAMZITA_NEULOZENA,
                            varovaniUctu = v.varovaniUctu,
                        )

                        v.varovaniUctu.isNotEmpty() -> s.copy(uklada = false, varovaniUctu = v.varovaniUctu)

                        else -> s.copy(uklada = false, hotovo = true)
                    }
                }
            }

            is VysledekProdejce.NeplatneUdaje -> _stav.update {
                it.copy(uklada = false, chyby = v.chyby, vysledek = VysledekUlozeni.NEPLATNE_UDAJE)
            }

            VysledekProdejce.JenOvereni -> _stav.update {
                it.copy(uklada = false, vysledek = VysledekUlozeni.JEN_OVERENI)
            }

            is VysledekProdejce.DbNedostupna ->
                _stav.update { it.copy(uklada = false, vysledek = VysledekUlozeni.DB_NEDOSTUPNA) }

            is VysledekProdejce.Chyba -> _stav.update { it.copy(uklada = false, vysledek = VysledekUlozeni.CHYBA) }
        }
    }
}

/** Bez IČO se `core` nevolá; chyby ostatních prázdných povinných polí se ukážou najednou. */
private fun ProdejceUiState.odmitnutoBezIca(f: FormularProdejce): ProdejceUiState {
    val prazdna = listOf(
        PoleProdejce.JMENO to f.jmeno,
        PoleProdejce.ICO to f.ico,
        PoleProdejce.ADRESA to f.adresa,
    ).filter { it.second.isBlank() }
    return copy(
        chyby = prazdna.associate { (pole, _) -> pole to ChybaPoleProdejce.Povinne },
        vysledek = VysledekUlozeni.CHYBI_ICO,
        varovaniUctu = emptySet(),
        hotovo = false,
    )
}

private fun UdajeProdejce.naFormular(okamzita: Boolean) = FormularProdejce(
    jmeno = jmeno,
    adresa = adresa,
    ico = ico.orEmpty(),
    provozovna = provozovna.orEmpty(),
    textPaticka = textPaticka.orEmpty(),
    vychoziPopis = vychoziPopis.orEmpty(),
    ucet = iban.orEmpty(),
    qrZprava = qrZprava.orEmpty(),
    okamzita = okamzita,
)

/** Úplná náhrada řádku: všechna pole, volitelná prázdná = `null` (smazat). */
private fun FormularProdejce.naUdaje() = UdajeProdejce(
    jmeno = jmeno,
    ico = ico.ifBlank { null },
    adresa = adresa,
    provozovna = provozovna.ifBlank { null },
    textPaticka = textPaticka.ifBlank { null },
    vychoziPopis = vychoziPopis.ifBlank { null },
    iban = ucet.ifBlank { null },
    qrZprava = qrZprava.ifBlank { null },
)

internal fun PoleFormulare.naPoleCore(): PoleProdejce? = when (this) {
    PoleFormulare.JMENO -> PoleProdejce.JMENO
    PoleFormulare.ADRESA -> PoleProdejce.ADRESA
    PoleFormulare.ICO -> PoleProdejce.ICO
    PoleFormulare.PROVOZOVNA -> PoleProdejce.PROVOZOVNA
    PoleFormulare.PATICKA -> PoleProdejce.TEXT_PATICKA
    PoleFormulare.POPIS -> PoleProdejce.VYCHOZI_POPIS
    PoleFormulare.UCET -> PoleProdejce.IBAN
    PoleFormulare.QR_ZPRAVA -> null
}
