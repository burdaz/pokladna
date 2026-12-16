package cz.ok3nko.pokladna.predvolby

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Předvolba prodeje: název a cena v haléřích (na jedno ťuknutí přidá položku do košíku). */
data class Predvolba(val id: Long, val nazev: String, val cena: Halere)

/** Aktivní předvolby a příznak, zda už se z databáze načetly (prázdný seznam ≠ ještě nenačteno). */
data class NactenePredvolby(val seznam: List<Predvolba>, val nacteno: Boolean) {
    companion object {
        val NENACTENO = NactenePredvolby(emptyList(), false)
    }
}

/** Aktivní předvolby pro Prodej; po změně v Nastavení se obnoví sám. Jeden stav = žádný přechodný stav. */
interface PredvolbyZdroj {
    val predvolby: StateFlow<NactenePredvolby>
}

/** Pro náhled a testy: neměnný, už načtený seznam. */
class PredvolbyPevne(seznam: List<Predvolba>) : PredvolbyZdroj {
    override val predvolby: StateFlow<NactenePredvolby> = MutableStateFlow(NactenePredvolby(seznam, true))
}

/** [PredvolbyZdroj] nad `core.predvolby` aktuálně otevřeného jádra (docs/36 kap. 2.1). */
@OptIn(ExperimentalCoroutinesApi::class)
class PredvolbyJadro(zdroj: ZdrojJadra, scope: CoroutineScope) : PredvolbyZdroj {
    override val predvolby: StateFlow<NactenePredvolby> = zdroj.stav.flatMapLatest { s ->
        val toky: Flow<NactenePredvolby> = when (s) {
            is StavJadra.Otevreno ->
                s.jadro.predvolby.aktivni
                    .map { NactenePredvolby(it, true) }
                    // selhání čtení = nenačteno (odkaz „Přidat předvolby“ se neukáže), ne pád aplikace
                    .catch { chyba ->
                        if (chyba is CancellationException) throw chyba
                        emit(NactenePredvolby.NENACTENO)
                    }

            else -> flowOf(NactenePredvolby.NENACTENO)
        }
        toky
    }.stateIn(scope, SharingStarted.Eagerly, NactenePredvolby.NENACTENO)
}
