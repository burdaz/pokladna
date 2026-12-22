package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.PrehledMazani
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import cz.ok3nko.pokladna.core.model.Halere
import kotlinx.coroutines.CompletableDeferred

fun prehledMazani(
    rok: Int = 2027,
    prekazky: Set<PrekazkaMazani> = emptySet(),
    odmitnute: Int = 0,
    odlozeneDb: Int = 0,
) = PrehledMazani(rok, prekazky, odmitnute, 10, 12, 0, 0, odlozeneDb, false, Halere(250_000))

fun smazanyRok(rok: Int = 2027) = SmazanyRok(rok, 10, 12, 1_832_000_000, "trzby_$rok.csv", "3fa81c0e")

/** Fake [MazaniPristup]: řízené výsledky a záznam volání. Úspěšné `smaz` přidá rok do [smazaneRoky] jako `core`. */
class FakeMazani : MazaniPristup {
    val prehledy = HashMap<Int, MazaniVysledek<PrehledMazani>>()
    var navrhVysledek: MazaniVysledek<NavrhRoku>? = null
    var smazVysledek: MazaniVysledek<SmazanyRok>? = null
    val smazaneRoky = mutableListOf<SmazanyRok>()

    /** Je-li nastaveno, `smaz` čeká (mazání běží). */
    var brana: CompletableDeferred<Unit>? = null

    /** `smaz` selže, ale transakce předtím prošla. */
    var smazProslo = false
    var po: () -> Unit = {}

    /** Výjimka z `smaz` (i zrušení korutiny); se [smazProslo] až po zapsané transakci. */
    var smazVyjimka: Throwable? = null

    /** Vynucený výsledek `smazane` (nečitelná evidence). */
    var smazaneVysledek: MazaniVysledek<List<SmazanyRok>>? = null

    /** Je-li nastaveno, `prehled` čeká (pomalé čtení DB). */
    var branaPrehled: CompletableDeferred<Unit>? = null

    val volani = mutableListOf<String>()
    val kopie = mutableListOf<ByteArray>()

    override suspend fun prehled(rok: Int): MazaniVysledek<PrehledMazani> {
        volani += "prehled:$rok"
        branaPrehled?.await()
        return prehledy[rok] ?: MazaniVysledek.Ok(prehledMazani(rok))
    }

    override suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray): MazaniVysledek<NavrhRoku> {
        volani += "navrh:$exportId"
        kopie += ulozenaKopie
        return navrhVysledek
            ?: MazaniVysledek.Ok(NavrhRoku(prehledMazani(), 1_832_000_000, "trzby_2027.csv"))
    }

    override suspend fun smaz(navrh: NavrhRoku, opsanyRok: String): MazaniVysledek<SmazanyRok> {
        volani += "smaz:$opsanyRok"
        brana?.await()
        val v = smazVysledek ?: MazaniVysledek.Ok(smazanyRok(navrh.prehled.rok))
        if ((v is MazaniVysledek.Ok && smazVyjimka == null) || smazProslo) {
            smazaneRoky += smazanyRok(navrh.prehled.rok)
            po()
        }
        smazVyjimka?.let { throw it }
        return v
    }

    override suspend fun smazane(): MazaniVysledek<List<SmazanyRok>> =
        smazaneVysledek ?: MazaniVysledek.Ok(smazaneRoky.toList())
}
