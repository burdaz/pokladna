package cz.ok3nko.pokladna.core.predvolby

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.PredvolbaId
import kotlinx.coroutines.flow.Flow

// Předvolby položek (docs/35 kap. 4): konfigurace, ne evidence. Položka tržby nese snímek názvu a ceny, vazba
// `predvolba_id` slouží jen přehledům; použitá předvolba se proto nemaže, jen archivuje [Q7 A].

/** Předvolba položky. [cena] = jednotková cena v haléřích, [poradi] = pořadí v nabídce (0 = první). */
class Predvolba internal constructor(
    val id: PredvolbaId,
    val nazev: String,
    val cena: Halere,
    val poradi: Int,
    val aktivni: Boolean,
) {
    override fun toString() = "Predvolba(${id.hodnota})"
}

/** Vstup pro vložení a úpravu; [nazev] se ořeže a ověří, [cena] musí být 1 až 9 999 999 999 haléřů. */
data class NovaPredvolba(val nazev: String, val cena: Halere)

/** Výsledek operací s předvolbami; [Chyba] nese jen název typu chyby, nikdy její text. */
sealed interface PredvolbyVysledek<out T> {
    data class Ok<T>(val hodnota: T) : PredvolbyVysledek<T>

    /** [pole] = názvy neplatných polí (`nazev`, `cena`, `poradi`). */
    data class NeplatnyVstup(val pole: List<String>) : PredvolbyVysledek<Nothing>

    /** Víc než [Predvolby.MAX_AKTIVNICH] aktivních předvoleb. */
    data object PrilisMnoho : PredvolbyVysledek<Nothing>

    /** Předvolba neexistuje, nebo (u úpravy a řazení) není aktivní. */
    data object Neexistuje : PredvolbyVysledek<Nothing>

    /** Databáze jen pro ověření (playground, R22): konfigurace se nemění. */
    data object JenOvereni : PredvolbyVysledek<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : PredvolbyVysledek<Nothing>

    data class Chyba(val typ: String) : PredvolbyVysledek<Nothing>
}

/**
 * Správa předvoleb. Úprava ceny ani názvu historii nemění (položky tržeb nesou snímek). Zápisy jsou jedna zápisová
 * transakce; limit a pořadí se ověřují v ní, takže souběh dvou zápisů nikdy nepřekročí [MAX_AKTIVNICH] ani nezduplikuje
 * pořadí.
 */
interface Predvolby {
    /** Aktivní předvolby podle pořadí; vydá se při změně tabulky (a hned po přihlášení). Selhání čtení se vynechá. */
    val aktivni: Flow<List<Predvolba>>

    /** Všechny předvolby: nejdřív aktivní podle pořadí, pak archivované. */
    suspend fun vsechny(): PredvolbyVysledek<List<Predvolba>>

    /** Nová předvolba na konec aktivních; nad [MAX_AKTIVNICH] aktivních [PredvolbyVysledek.PrilisMnoho]. */
    suspend fun pridej(p: NovaPredvolba): PredvolbyVysledek<Predvolba>

    /** Úprava jen aktivní předvolby; archivovanou nejdřív [obnov]. */
    suspend fun uprav(id: PredvolbaId, p: NovaPredvolba): PredvolbyVysledek<Predvolba>

    /** Archivace (idempotentní); neexistující id je [PredvolbyVysledek.Neexistuje]. */
    suspend fun archivuj(id: PredvolbaId): PredvolbyVysledek<Unit>

    /** Obnovení na konec aktivních (idempotentní); nad limit [PredvolbyVysledek.PrilisMnoho]. */
    suspend fun obnov(id: PredvolbaId): PredvolbyVysledek<Unit>

    /**
     * Nové pořadí aktivních: [poradi] první, aktivní předvolby, které v seznamu nejsou (vznikly nebo se obnovily
     * souběžně), za nimi v dosavadním pořadí. Duplicitní, neexistující nebo archivované id = `NeplatnyVstup`.
     */
    suspend fun serad(poradi: List<PredvolbaId>): PredvolbyVysledek<Unit>

    companion object {
        /** Nejvíc aktivních předvoleb (docs/35 kap. 14 [D]). */
        const val MAX_AKTIVNICH = 200
    }
}
