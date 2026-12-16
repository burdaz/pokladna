package cz.ok3nko.pokladna.predvolby

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Předvolba prodeje: název a cena v haléřích (na jedno ťuknutí přidá položku do košíku). */
data class Predvolba(val id: Long, val nazev: String, val cena: Halere)

/** Aktivní předvolby pro Prodej; po změně v Nastavení se seznam obnoví sám (Flow z `core`). */
interface PredvolbyZdroj {
    val predvolby: StateFlow<List<Predvolba>>

    /** `false`, dokud se seznam z databáze nenačetl (prázdný seznam ≠ ještě nenačteno). */
    val nacteno: StateFlow<Boolean> get() = JE_NACTENO
}

private val JE_NACTENO: StateFlow<Boolean> = MutableStateFlow(true)

/** [PredvolbyZdroj] nad `core.predvolby` aktuálně otevřeného jádra (docs/36 kap. 2.1). */
@OptIn(ExperimentalCoroutinesApi::class)
class PredvolbyJadro(zdroj: ZdrojJadra, scope: CoroutineScope) : PredvolbyZdroj {
    private class Nacteno(val seznam: List<Predvolba>, val nacteno: Boolean)

    private val data: StateFlow<Nacteno> = zdroj.stav.flatMapLatest { s ->
        val toky: Flow<Nacteno> = when (s) {
            is StavJadra.Otevreno -> s.jadro.predvolby.aktivni.map { Nacteno(it, true) }
            else -> flowOf(Nacteno(emptyList(), false))
        }
        toky
    }.stateIn(scope, SharingStarted.Eagerly, Nacteno(emptyList(), false))

    override val predvolby: StateFlow<List<Predvolba>> =
        data.map { it.seznam }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    override val nacteno: StateFlow<Boolean> =
        data.map { it.nacteno }.stateIn(scope, SharingStarted.Eagerly, false)
}
