package cz.ok3nko.pokladna.cas

import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.jadro.Odpoved
import cz.ok3nko.pokladna.jadro.ProdejRelace
import cz.ok3nko.pokladna.ui.formaty.formatDatumDdMmRrrr
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Hláška u karty času nebo v potvrzovacím dialogu (text z Compose resources). */
enum class HlaskaCasu {
    /** Jiná operace s tržbou běží nebo čeká na ověření. */
    OBSAZENO,

    /** Token už neplatí / stav hodin se změnil: karta ukazuje nový verdikt. */
    STAV_ZMENEN,

    DB,

    CHYBA,
}

/**
 * Potvrzovací dialog času bez PINu (docs/36 kap. 3.1, 3.2). Je to **zmrazený příkaz**: nese token a údaje, které
 * obsluha viděla; `potvrd` provede přesně tento příkaz a nečte stav karty (jedno ověření = jedna akce). [datum] je
 * datum telefonu `DD.MM.RRRR`, které obsluha opisuje.
 */
data class DialogCasu(
    val token: TokenPotvrzeni,
    val duvod: DuvodNeverohodnehoCasu,
    val casPoslednihoZaznamu: Long?,
    val rok: Int?,
    val datum: String,
    val vstup: String = "",
    val bezi: Boolean = false,
    val hlaska: HlaskaCasu? = null,
) {
    /** Potvrdit lze jen při přesné shodě opsaného data s datem telefonu a když nic neběží. */
    val lzePotvrdit: Boolean get() = !bezi && datumSouhlasi(vstup, datum)

    /** Opsáno celé datum, ale nesouhlasí (ukáže se výtka). */
    val nesouhlasi: Boolean get() = vstup.length >= datum.length && !datumSouhlasi(vstup, datum)
}

/** Stav karty času a dialogu pro obrazovku (Prodej, QR, Stav EET). */
data class PotvrzeniCasuUi(
    /** Poslední verdikt `NeverohodnyCas` (`overCas`, prodej, Zaplaceno); `null` = čas v pořádku nebo neznámý. */
    val karta: ProdejVysledek.NeverohodnyCas? = null,
    val dialog: DialogCasu? = null,
    val poznamka: HlaskaCasu? = null,
) {
    /** Karta blokuje Hotově a QR. */
    val blokuje: Boolean get() = karta != null

    /** Lze čas potvrdit (verdikt nese token). */
    val lzePotvrdit: Boolean get() = karta?.potvrzeni != null
}

/**
 * Přesná shoda opsaného [vstup]u s datem [datum] (`DD.MM.RRRR`): vstup se rozloží na den, měsíc a rok a porovná
 * číselně, takže „5.1.2027“ odpovídá „05.01.2027“; čárku bere jako tečku (číselná klávesnice). Cokoli jiného neshoduje.
 */
fun datumSouhlasi(vstup: String, datum: String): Boolean {
    val a = rozloz(vstup)
    return a != null && a == rozloz(datum)
}

private fun rozloz(s: String): Triple<Int, Int, Int>? {
    val casti = s.trim().replace(',', '.').split('.')
    // den, měsíc a čtyřmístný rok, jen číslice (den a měsíc nejvýš dvoumístné)
    val platne = casti.size == CASTI_DATA && casti.all { it.isNotEmpty() && it.all(Char::isDigit) } &&
        casti[0].length <= DEN_CIFER && casti[1].length <= DEN_CIFER && casti[2].length == ROK_CIFER
    return if (platne) Triple(casti[0].toInt(), casti[1].toInt(), casti[2].toInt()) else null
}

private const val CASTI_DATA = 3
private const val ROK_CIFER = 4
private const val DEN_CIFER = 2
private const val MAX_VSTUP = 10

/**
 * Společná logika karty času a potvrzení bez PINu pro Prodej, QR a Stav EET: `overCas` přes [ProdejRelace] (jeden
 * `Mutex`), potvrzení zmrazeným tokenem přes `potvrdCas`. Doménu nerozhoduje (verdikty dodává `core`).
 */
class PotvrzeniCasu(private val relace: ProdejRelace, private val hodiny: () -> Long = ::epochSecondsNow) {
    private val _ui = MutableStateFlow(PotvrzeniCasuUi())
    val ui: StateFlow<PotvrzeniCasuUi> = _ui.asStateFlow()

    /** Verdikt `NeverohodnyCas` z prodeje nebo Zaplaceno: ukáže se karta. */
    fun prijmi(v: ProdejVysledek.NeverohodnyCas) {
        _ui.update { it.copy(karta = v, poznamka = null) }
    }

    /**
     * `overCas()`: `NeverohodnyCas` → karta; `Ok` a ostatní věcné výsledky (zařízení, řada…) → karta zmizí (čas
     * nic nenamítá, o prodeji rozhodují jiné karty); `DbNedostupna` a `Chyba` stav neznámý → karta zůstává.
     */
    suspend fun over() {
        when (val v = relace.overCas()) {
            is ProdejVysledek.NeverohodnyCas -> prijmi(v)
            is ProdejVysledek.DbNedostupna, is ProdejVysledek.Chyba -> Unit
            else -> _ui.update { it.copy(karta = null, poznamka = null) }
        }
    }

    /** „Hodiny jsou správné“: otevře dialog nad aktuálním verdiktem (jen s tokenem). */
    fun otevriDialog() {
        _ui.update { s ->
            val k = s.karta ?: return@update s
            val token = k.potvrzeni ?: return@update s
            // datum telefonu z hodin, s nimiž se kontrola vyhodnotila; jinak z hodin aplikace
            val cas = k.aktualniCas.takeIf { it != 0L } ?: hodiny()
            s.copy(
                dialog = DialogCasu(token, k.duvod, k.casPoslednihoZaznamu, k.rok, formatDatumDdMmRrrr(cas)),
                poznamka = null,
            )
        }
    }

    fun zmenVstup(vstup: String) {
        val cisty = vstup.filter { it.isDigit() || it == '.' || it == ',' }.take(MAX_VSTUP)
        _ui.update { s ->
            val d = s.dialog
            if (d == null || d.bezi) s else s.copy(dialog = d.copy(vstup = cisty, hlaska = null))
        }
    }

    fun zavriDialog() {
        _ui.update { s -> if (s.dialog?.bezi == true) s else s.copy(dialog = null) }
    }

    fun zavriPoznamku() {
        _ui.update { it.copy(poznamka = null) }
    }

    /**
     * Potvrdí zmrazený příkaz z dialogu: **jedno volání** `potvrdCasTelefonu` (dvojí ťuk se zahodí), po úspěchu znovu
     * `overCas()`. Vrací `true`, jen když je po potvrzení čas v pořádku (karta zmizela).
     */
    suspend fun potvrd(): Boolean {
        val d = zmrazDialog() ?: return false
        return when (val o = relace.potvrdCas(d.token)) {
            is Odpoved.Obsazeno -> {
                ukazHlasku(HlaskaCasu.OBSAZENO)
                false
            }

            is Odpoved.Hotova -> zpracuj(o.hodnota)
        }
    }

    /** Dialog po přepnutí do stavu „běží“; `null` = nelze potvrdit nebo už běží jiné ťuknutí (atomicky). */
    private fun zmrazDialog(): DialogCasu? {
        val stav = _ui.value
        val d = stav.dialog?.takeIf { it.lzePotvrdit } ?: return null
        return d.takeIf { _ui.compareAndSet(stav, stav.copy(dialog = d.copy(bezi = true, hlaska = null))) }
    }

    private suspend fun zpracuj(v: ProdejVysledek<Unit>): Boolean {
        if (v is ProdejVysledek.Ok) {
            _ui.update { it.copy(dialog = null, poznamka = null) }
            over()
            return _ui.value.karta == null
        }
        when (v) {
            // token neplatí nebo se stav změnil: dialog se zavře a karta ukáže nový verdikt
            is ProdejVysledek.NeverohodnyCas ->
                _ui.update { it.copy(dialog = null, karta = v, poznamka = HlaskaCasu.STAV_ZMENEN) }

            is ProdejVysledek.DbNedostupna -> ukazHlasku(HlaskaCasu.DB)

            else -> ukazHlasku(HlaskaCasu.CHYBA)
        }
        return false
    }

    private fun ukazHlasku(h: HlaskaCasu) {
        _ui.update { s -> s.copy(dialog = s.dialog?.copy(bezi = false, hlaska = h)) }
    }
}
