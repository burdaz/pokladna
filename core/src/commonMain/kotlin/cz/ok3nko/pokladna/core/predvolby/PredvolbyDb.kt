package cz.ok3nko.pokladna.core.predvolby

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.BranaDb
import cz.ok3nko.pokladna.core.db.DbZavrenaException
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.PredvolbaQueries
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.ZapisDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.PredvolbaId
import cz.ok3nko.pokladna.core.prodej.NazvyDoplnku
import cz.ok3nko.pokladna.core.prodej.ValidaceProdeje
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import cz.ok3nko.pokladna.core.db.Predvolba as RadekPredvolby

/**
 * Předvolby nad DB (docs/35 kap. 4). Jediné místo zápisových labelů `predvolbaQueries` (Z20, kontrola SQL).
 * Zápisy běží v zápisové transakci ([ZapisDb]), čtení přes dispečer zápisů a bránu jako ve službách prodeje, takže
 * zavřená nebo poškozená instance vrací typovanou chybu, nikdy prázdný seznam.
 *
 * @param zmeny podnět k (pře)čtení [aktivni]: první signál po registraci posluchače změn tabulky `predvolba`
 *   (`zmenyTabulekSPocatkem`), další po každé změně; bez počátečního signálu by se mohla změna mezi prvním čtením
 *   a registrací ztratit
 */
internal class PredvolbyDb(
    private val zapis: ZapisDb,
    db: PokladnaDb,
    private val brana: BranaDb,
    private val rezim: RezimDb,
    private val zmeny: Flow<Unit>,
    private val ted: () -> Long,
    private val log: Logger? = null,
) : Predvolby {
    private val q: PredvolbaQueries = db.predvolbaQueries

    override val aktivni: Flow<List<Predvolba>> = flow {
        zmeny.collect {
            // selhání čtení se vynechá (typ chyby je v logu); seznam se vydá jen z platného čtení
            val r = cteni { aktivniRadky().map { model(it) } }
            if (r is PredvolbyVysledek.Ok) emit(r.hodnota)
        }
    }

    override suspend fun vsechny(): PredvolbyVysledek<List<Predvolba>> =
        cteni { q.vsechny().executeAsList().map { model(it) } }

    override suspend fun pridej(p: NovaPredvolba): PredvolbyVysledek<Predvolba> {
        val (nazev, cena) = ValidacePredvolby.over(p)
            ?: return PredvolbyVysledek.NeplatnyVstup(ValidacePredvolby.neplatnaPole(p))
        return zapisuj {
            if (pocetAktivnich().executeAsOne() >= Predvolby.MAX_AKTIVNICH) return@zapisuj PredvolbyVysledek.PrilisMnoho
            val cas = ted()
            vlozit(nazev, cena, dalsiPoradi(cas), cas, cas)
            val id = vlozenoId().executeAsOne()
            PredvolbyVysledek.Ok(model(checkNotNull(podleId(id).executeAsOneOrNull()) { "Předvolba se neuložila" }))
        }
    }

    override suspend fun uprav(id: PredvolbaId, p: NovaPredvolba): PredvolbyVysledek<Predvolba> {
        val (nazev, cena) = ValidacePredvolby.over(p)
            ?: return PredvolbyVysledek.NeplatnyVstup(ValidacePredvolby.neplatnaPole(p))
        return zapisuj {
            if (upravit(nazev, cena, ted(), id.hodnota).value == 0L) return@zapisuj PredvolbyVysledek.Neexistuje
            PredvolbyVysledek.Ok(model(checkNotNull(podleId(id.hodnota).executeAsOneOrNull())))
        }
    }

    override suspend fun archivuj(id: PredvolbaId): PredvolbyVysledek<Unit> = zapisuj {
        archivovat(ted(), id.hodnota) // už archivovaná nebo neexistující: beze změny
        val existuje = podleId(id.hodnota).executeAsOneOrNull() != null
        if (existuje) PredvolbyVysledek.Ok(Unit) else PredvolbyVysledek.Neexistuje
    }

    override suspend fun obnov(id: PredvolbaId): PredvolbyVysledek<Unit> = zapisuj {
        val radek = podleId(id.hodnota).executeAsOneOrNull() ?: return@zapisuj PredvolbyVysledek.Neexistuje
        when {
            radek.aktivni == 1L -> PredvolbyVysledek.Ok(Unit)

            pocetAktivnich().executeAsOne() >= Predvolby.MAX_AKTIVNICH -> PredvolbyVysledek.PrilisMnoho

            else -> {
                val cas = ted()
                obnovit(dalsiPoradi(cas), cas, id.hodnota)
                PredvolbyVysledek.Ok(Unit)
            }
        }
    }

    override suspend fun serad(poradi: List<PredvolbaId>): PredvolbyVysledek<Unit> {
        val ids = poradi.map { it.hodnota }
        if (ids.size > Predvolby.MAX_AKTIVNICH || ids.toSet().size != ids.size) {
            return PredvolbyVysledek.NeplatnyVstup(listOf("poradi"))
        }
        return zapisuj {
            val dosavadni = aktivniRadky().map { it.id }
            if (!dosavadni.containsAll(ids)) return@zapisuj PredvolbyVysledek.NeplatnyVstup(listOf("poradi"))
            val cas = ted()
            (ids + dosavadni.filter { it !in ids }).forEachIndexed { i, id -> nastavitPoradi(i.toLong(), cas, id) }
            PredvolbyVysledek.Ok(Unit)
        }
    }

    private fun PredvolbaQueries.aktivniRadky(): List<RadekPredvolby> = aktivni().executeAsList()

    /**
     * Pořadí na konec aktivních. Po vyčerpání rozsahu (`poradi` ≤ 9999: archivace a přidávání dokola) se aktivní
     * přečíslují od 0 v dosavadním pořadí.
     */
    private fun PredvolbaQueries.dalsiPoradi(cas: Long): Long {
        val dalsi = maxPoradi().executeAsOne() + 1
        if (dalsi <= MAX_PORADI) return dalsi
        val dosavadni = aktivniRadky()
        dosavadni.forEachIndexed { i, r -> nastavitPoradi(i.toLong(), cas, r.id) }
        return dosavadni.size.toLong()
    }

    private suspend fun <T> zapisuj(blok: PredvolbaQueries.() -> PredvolbyVysledek<T>): PredvolbyVysledek<T> {
        if (rezim == RezimDb.JEN_OVERENI) return PredvolbyVysledek.JenOvereni
        return osetri { zapis.zapis { q.blok() } }
    }

    private suspend fun <T> cteni(blok: PredvolbaQueries.() -> T): PredvolbyVysledek<T> = osetri {
        PredvolbyVysledek.Ok(
            withContext(zapis.dispatcher) { brana.operace { brana.hlidej { q.blok() } } },
        )
    }

    private suspend fun <T> osetri(blok: suspend () -> PredvolbyVysledek<T>): PredvolbyVysledek<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("SwallowedException") e: DbZavrenaException) {
        PredvolbyVysledek.DbNedostupna(brana.zdravi.value)
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        // zpráva SQLite může nést hodnoty → jen typ
        log?.w { "Předvolby selhaly: ${e::class.simpleName}" }
        if (brana.zdravi.value != ZdraviDb.OK) {
            PredvolbyVysledek.DbNedostupna(brana.zdravi.value)
        } else {
            PredvolbyVysledek.Chyba(e::class.simpleName ?: "?")
        }
    }

    private companion object {
        const val MAX_PORADI = 9_999L

        fun model(r: RadekPredvolby) =
            Predvolba(PredvolbaId(r.id), r.nazev, Halere(r.cena_jednotkova), r.poradi.toInt(), r.aktivni == 1L)
    }
}

/** Validace vstupu předvolby: pravidla položky prodeje ([ValidaceProdeje]) a vyhrazené názvy doplňku (U10). */
internal object ValidacePredvolby {
    /** Ořezaný název a cena, nebo `null` při jakékoli vadě. */
    fun over(p: NovaPredvolba): Pair<String, Long>? {
        val nazev = nazev(p.nazev)
        return if (nazev != null && cenaOk(p)) nazev to p.cena.hodnota else null
    }

    /** Názvy neplatných polí (`nazev`, `cena`) v tomto pořadí. */
    fun neplatnaPole(p: NovaPredvolba): List<String> =
        listOfNotNull("nazev".takeIf { nazev(p.nazev) == null }, "cena".takeIf { !cenaOk(p) })

    private fun nazev(nazev: String): String? =
        ValidaceProdeje.ocistiPopis(nazev)?.takeUnless { NazvyDoplnku.jeDoplnek(it) }

    private fun cenaOk(p: NovaPredvolba) = ValidaceProdeje.castkaOk(p.cena)
}
