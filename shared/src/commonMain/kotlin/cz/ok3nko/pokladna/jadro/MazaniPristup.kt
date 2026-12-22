package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.NavrhMazani
import cz.ok3nko.pokladna.core.mazani.PrehledMazani
import cz.ok3nko.pokladna.core.mazani.RocniMazani
import cz.ok3nko.pokladna.core.mazani.SmazanyRok

/**
 * Návrh smazání pro UI. `NavrhMazani` z `core` má interní konstruktor, proto UI pracuje s touto obálkou (testy `shared`
 * ji umí vyrobit); [puvodni] rozbalí jen [MazaniCore].
 */
class NavrhRoku(
    val prehled: PrehledMazani,
    val kontrolovano: Long,
    val nazevSouboru: String,
    internal val puvodni: NavrhMazani? = null,
) {
    override fun toString() = "NavrhRoku(rok=${prehled.rok})"
}

/** Výřez [RocniMazani], který UI používá (docs/48 kap. 8). Žádná logika. */
interface MazaniPristup {
    suspend fun prehled(rok: Int): MazaniVysledek<PrehledMazani>

    suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray): MazaniVysledek<NavrhRoku>

    suspend fun smaz(navrh: NavrhRoku, opsanyRok: String): MazaniVysledek<SmazanyRok>

    suspend fun smazane(): MazaniVysledek<List<SmazanyRok>>
}

/** Záporný výsledek bez typu hodnoty; všechny větve kromě `Ok` jsou `MazaniVysledek<Nothing>`. */
@Suppress("UNCHECKED_CAST")
internal fun MazaniVysledek<*>.neuspech(): MazaniVysledek<Nothing> =
    if (this is MazaniVysledek.Ok<*>) MazaniVysledek.Chyba("Ok") else this as MazaniVysledek<Nothing>

/** [MazaniPristup] nad `core`. */
class MazaniCore(private val mazani: RocniMazani) : MazaniPristup {
    override suspend fun prehled(rok: Int) = mazani.prehled(rok)

    override suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray): MazaniVysledek<NavrhRoku> =
        when (val v = mazani.navrh(exportId, ulozenaKopie)) {
            is MazaniVysledek.Ok -> v.hodnota.let {
                MazaniVysledek.Ok(NavrhRoku(it.prehled, it.kontrolovano, it.nazevSouboru, it))
            }

            else -> v.neuspech()
        }

    override suspend fun smaz(navrh: NavrhRoku, opsanyRok: String): MazaniVysledek<SmazanyRok> =
        navrh.puvodni?.let { mazani.smaz(it, opsanyRok) } ?: MazaniVysledek.NavrhVyprsel

    override suspend fun smazane() = mazani.smazane()
}

/** Zkušební režim (docs/48 kap. 10): mazání v něm není, ani kdyby se k němu UI dostalo. */
object MazaniVypnute : MazaniPristup {
    override suspend fun prehled(rok: Int) = MazaniVysledek.JenOvereni

    override suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray) = MazaniVysledek.JenOvereni

    override suspend fun smaz(navrh: NavrhRoku, opsanyRok: String) = MazaniVysledek.JenOvereni

    override suspend fun smazane() = MazaniVysledek.Ok(emptyList<SmazanyRok>())
}

/** Mazání pro UI podle režimu: ve zkoušce [MazaniVypnute], jinak skutečné mazání `core` (docs/48 kap. 10). */
internal fun mazaniProUi(zkusebni: Boolean, skutecne: RocniMazani): MazaniPristup =
    if (zkusebni) MazaniVypnute else MazaniCore(skutecne)
