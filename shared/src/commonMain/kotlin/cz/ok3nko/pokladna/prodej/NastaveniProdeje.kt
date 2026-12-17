package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.nastaveni.NastaveniVratky
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Nastavení prodeje pro UI. Pomůcka vrácení je zatím dočasná (TODO-F); limit vratky je v `core`
 * ([NastaveniProdejeJadro]). Výchozí popis zboží tu není: jediným zdrojem je `prodejce.vychozi_popis`
 * (docs/36 REQ 15, [ProdejViewModel]).
 */
interface NastaveniProdeje {
    /**
     * Pomůcka „Přijato → Vrátit“ před potvrzením hotovosti (docs/33 kap. 10, rozhodnutí autora 15. 12. 2026).
     * Výchozí vypnutá: Hotově = jedno ťuknutí, tržba vznikne hned (EET potřebuje jen celkovou částku).
     */
    val pomuckaVraceni: Boolean get() = false

    /**
     * Měkký limit vratky bez dokladu (docs/36 kap. 4.2 bod 7, nastavitelný od 17. 12. 2026): nad ním dialog „Opravdu
     * vrátit X Kč bez dokladu?“. Hodnota ≤ 0 je neplatná a UI použije [VYCHOZI_LIMIT_VRATKY].
     */
    val limitVratkyBezDokladu: StateFlow<Halere> get() = VYCHOZI_TOK

    /** Uloží limit (celé Kč, 1 Kč – 1 000 000 Kč); po úspěchu se [limitVratkyBezDokladu] aktualizuje. */
    suspend fun nastavLimitVratkyBezDokladu(limit: Halere): ProdejVysledek<Unit> = ProdejVysledek.Nenakonfigurovano

    companion object {
        /** Výchozí měkký limit vratky bez dokladu; shodný s `NastaveniVratky.VYCHOZI` v `core`. */
        val VYCHOZI_LIMIT_VRATKY = NastaveniVratky.VYCHOZI

        private val VYCHOZI_TOK: StateFlow<Halere> = MutableStateFlow(VYCHOZI_LIMIT_VRATKY)
    }
}

/** TODO-F: dočasná implementace (pomůcka vrácení vypnutá, limit výchozí a neměnný) pro náhledy a testy. */
class NastaveniProdejeDocasne : NastaveniProdeje

/**
 * [NastaveniProdeje] nad `core.nastaveni` aktuálně otevřeného jádra: limit se načte při každém otevření jádra
 * a po uložení se aktualizuje. Při neotevřeném jádru platí výchozí hodnota. Zápis i aktualizace běží v aplikačním
 * [scope] (zrušení ViewModelu je nepřeruší).
 */
class NastaveniProdejeJadro(private val zdroj: ZdrojJadra, private val scope: CoroutineScope) : NastaveniProdeje {
    private val aktualni = MutableStateFlow(NastaveniProdeje.VYCHOZI_LIMIT_VRATKY)
    override val limitVratkyBezDokladu: StateFlow<Halere> = aktualni.asStateFlow()

    init {
        scope.launch {
            zdroj.stav.collectLatest { s ->
                aktualni.value = if (s is StavJadra.Otevreno) nacti(s.jadro) else NastaveniProdeje.VYCHOZI_LIMIT_VRATKY
            }
        }
    }

    /** Chyba čtení = výchozí hodnota (R10). */
    private suspend fun nacti(jadro: Jadro): Halere = try {
        jadro.nastaveni.limitVratkyBezDokladu()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        NastaveniProdeje.VYCHOZI_LIMIT_VRATKY
    }

    override suspend fun nastavLimitVratkyBezDokladu(limit: Halere): ProdejVysledek<Unit> {
        val jadro = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: return ProdejVysledek.Nenakonfigurovano
        return scope.async {
            val v = jadro.nastaveni.nastavLimitVratkyBezDokladu(limit)
            if (v is ProdejVysledek.Ok) {
                // jádro se mezitím mohlo vyměnit: hodnota patří jen tomu, do kterého se zapsalo
                val soucasne = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro
                when {
                    soucasne === jadro -> aktualni.value = limit
                    soucasne != null -> aktualni.value = nacti(soucasne)
                }
            }
            v
        }.await()
    }
}
