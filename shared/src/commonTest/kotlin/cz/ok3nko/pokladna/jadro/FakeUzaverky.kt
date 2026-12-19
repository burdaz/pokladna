@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.core.uzaverka.Uzaverky
import kotlinx.coroutines.CompletableDeferred
import kotlin.time.Duration

/** Fake `Uzaverky` (docs/40 kap. 8): řízené výsledky, počítadla a brány pro souběh. */
class FakeUzaverky : Uzaverky {
    data class UzavriVolani(val navrh: NavrhUzaverky, val pocatek: Halere?, val konec: Halere?)

    /** Výsledky `navrh` v pořadí volání; poslední se opakuje. */
    var navrhy: MutableList<UzaverkaVysledek<NavrhUzaverky>> =
        mutableListOf(UzaverkaVysledek.Ok(TestovaciTovarny.navrhUzaverky()))
    val navrhVolani = mutableListOf<Duration?>()

    /** Je-li nastaveno, `navrh` čeká (doslání tržeb trvá). */
    var branaNavrhu: CompletableDeferred<Unit>? = null

    var uzavriVysledek: UzaverkaVysledek<Uzaverka> = UzaverkaVysledek.Ok(TestovaciTovarny.uzaverka(id = 7))
    val uzavriVolani = mutableListOf<UzavriVolani>()
    var branaUzavri: CompletableDeferred<Unit>? = null

    var dnes: UzaverkaVysledek<SouhrnTrzeb> = UzaverkaVysledek.Ok(TestovaciTovarny.souhrnTrzeb())
    var pocetPrehleduDne = 0

    val ulozene = mutableListOf<Uzaverka>()
    var seznamVynucen: UzaverkaVysledek<List<Uzaverka>>? = null
    val seznamVolani = mutableListOf<Pair<Long?, Int>>()
    var podleIdVynucen: UzaverkaVysledek<Uzaverka?>? = null
    val podleIdVolani = mutableListOf<Long>()

    fun nastavNavrh(v: UzaverkaVysledek<NavrhUzaverky>) {
        navrhy = mutableListOf(v)
    }

    /** Je-li nastaveno, `navrh`, `prehledDne`, `seznam` a `podleId` tuto výjimku vyhodí (chyba programu v `core`). */
    var vyjimka: Throwable? = null

    override suspend fun prehled(od: Long, doExkl: Long): UzaverkaVysledek<SouhrnTrzeb> = dnes

    override suspend fun prehledDne(ted: Long): UzaverkaVysledek<SouhrnTrzeb> {
        pocetPrehleduDne++
        vyjimka?.let { throw it }
        return dnes
    }

    override suspend fun navrh(limitDoslani: Duration?): UzaverkaVysledek<NavrhUzaverky> {
        navrhVolani += limitDoslani
        vyjimka?.let { throw it }
        branaNavrhu?.await()
        return if (navrhy.size > 1) navrhy.removeAt(0) else navrhy.first()
    }

    override suspend fun uzavri(
        navrh: NavrhUzaverky,
        hotovostPocatek: Halere?,
        hotovostKonec: Halere?,
    ): UzaverkaVysledek<Uzaverka> {
        uzavriVolani += UzavriVolani(navrh, hotovostPocatek, hotovostKonec)
        branaUzavri?.await()
        return uzavriVysledek
    }

    override suspend fun seznam(predId: Long?, limit: Int): UzaverkaVysledek<List<Uzaverka>> {
        seznamVolani += predId to limit
        vyjimka?.let { throw it }
        seznamVynucen?.let { return it }
        val stranka = ulozene.sortedByDescending { it.id }.filter { predId == null || it.id < predId }.take(limit)
        return UzaverkaVysledek.Ok(stranka)
    }

    override suspend fun podleId(id: Long): UzaverkaVysledek<Uzaverka?> {
        podleIdVolani += id
        vyjimka?.let { throw it }
        return podleIdVynucen ?: UzaverkaVysledek.Ok(ulozene.firstOrNull { it.id == id })
    }
}
