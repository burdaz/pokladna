package cz.ok3nko.pokladna.predvolby

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Předvolba prodeje: název a cena v haléřích (na jedno ťuknutí přidá položku do košíku). */
data class Predvolba(val id: Long, val nazev: String, val cena: Halere)

/**
 * TODO-F: dočasné rozhraní v `shared`; nahradí schéma „predvolba“ (session Schéma, uzávěrka, export). Mění se jen
 * vazba v Koinu (docs/33 kap. 4).
 */
interface PredvolbyZdroj {
    val predvolby: StateFlow<List<Predvolba>>
}

/**
 * TODO-F: dočasné vzorové předvolby. **Jen v ladicím sestavení**; v release je seznam prázdný (vzorová data se
 * nikdy neukážou).
 */
class PredvolbyDocasne(sestaveni: SestaveniInfo) : PredvolbyZdroj {
    override val predvolby: StateFlow<List<Predvolba>> = MutableStateFlow(
        if (sestaveni.jeLadici) VZOROVE else emptyList(),
    ).asStateFlow()

    private companion object {
        val VZOROVE = listOf(
            Predvolba(1, "Med květový 500 g", Halere(18_000)),
            Predvolba(2, "Propolis", Halere(25_000)),
            Predvolba(3, "Svíčka", Halere(9_000)),
            Predvolba(4, "Perník", Halere(4_500)),
            Predvolba(5, "Mýdlo", Halere(12_000)),
            Predvolba(6, "Čaj", Halere(8_000)),
        )
    }
}
