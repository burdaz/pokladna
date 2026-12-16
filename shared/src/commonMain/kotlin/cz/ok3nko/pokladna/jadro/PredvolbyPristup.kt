package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.PredvolbaId
import cz.ok3nko.pokladna.core.predvolby.NovaPredvolba
import cz.ok3nko.pokladna.core.predvolby.Predvolby
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.predvolby.Predvolba
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Řádek správy předvoleb (docs/36 kap. 2.2). `Predvolba` z `core` má interní konstruktor, proto UI pracuje s touto
 * kopií (testy `shared` ji umí vyrobit); převod dělá jen [JadroCore].
 */
data class PredvolbaRadek(val id: Long, val nazev: String, val cena: Halere, val aktivni: Boolean)

/** Výřez `core.predvolby`, který UI používá (docs/35 kap. 4); ID a vstup jsou prosté typy, žádná logika. */
interface PredvolbyPristup {
    /** Aktivní předvolby podle pořadí; vydá se při každé změně tabulky. */
    val aktivni: Flow<List<Predvolba>>

    /** Všechny: nejdřív aktivní podle pořadí, pak archivované. */
    suspend fun vsechny(): PredvolbyVysledek<List<PredvolbaRadek>>

    suspend fun pridej(nazev: String, cena: Halere): PredvolbyVysledek<Unit>

    suspend fun uprav(id: Long, nazev: String, cena: Halere): PredvolbyVysledek<Unit>

    suspend fun archivuj(id: Long): PredvolbyVysledek<Unit>

    suspend fun obnov(id: Long): PredvolbyVysledek<Unit>

    /** Nové pořadí aktivních (id v požadovaném pořadí). */
    suspend fun serad(poradi: List<Long>): PredvolbyVysledek<Unit>
}

/** [PredvolbyPristup] nad skutečnými `core.predvolby`. */
internal class PredvolbyPristupCore(private val core: Predvolby) : PredvolbyPristup {
    override val aktivni: Flow<List<Predvolba>> =
        core.aktivni.map { seznam -> seznam.map { Predvolba(it.id.hodnota, it.nazev, it.cena) } }

    override suspend fun vsechny() = core.vsechny().mapuj { seznam ->
        seznam.map { PredvolbaRadek(it.id.hodnota, it.nazev, it.cena, it.aktivni) }
    }

    override suspend fun pridej(nazev: String, cena: Halere) = core.pridej(NovaPredvolba(nazev, cena)).mapuj { }

    override suspend fun uprav(id: Long, nazev: String, cena: Halere) =
        core.uprav(PredvolbaId(id), NovaPredvolba(nazev, cena)).mapuj { }

    override suspend fun archivuj(id: Long) = core.archivuj(PredvolbaId(id))

    override suspend fun obnov(id: Long) = core.obnov(PredvolbaId(id))

    override suspend fun serad(poradi: List<Long>) = core.serad(poradi.map { PredvolbaId(it) })
}

@Suppress("UNCHECKED_CAST") // každá jiná větev než Ok je PredvolbyVysledek<Nothing>
private inline fun <T, R> PredvolbyVysledek<T>.mapuj(f: (T) -> R): PredvolbyVysledek<R> = when (this) {
    is PredvolbyVysledek.Ok -> PredvolbyVysledek.Ok(f(hodnota))
    else -> this as PredvolbyVysledek<R>
}
