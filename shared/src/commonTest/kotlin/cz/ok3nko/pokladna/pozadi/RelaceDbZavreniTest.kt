package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * docs/56 kap. 4.3, N2: po `zavriNatrvalo` relace zkoušky DB už nikdy neotevře. Zavření otevřeného jádra ověřuje
 * `ZkusebniBehTest` na simulátoru (`Ok` bez `PokladnaCore` nejde vyrobit).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RelaceDbZavreniTest {
    private val pg = PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)
    private val ukoncena = OtevreniVysledek.NeocekavanaChyba("RelaceUkoncena")
    private val chybi = OtevreniVysledek.Chybi(emptyList(), false)

    private var otevreni = 0
    private var uklidy = 0
    private var brana: CompletableDeferred<Unit>? = null

    private fun relace(scope: CoroutineScope) = RelaceDb(
        povolene = setOf(pg),
        produkcePovolena = false,
        scope = scope,
        logger = null,
        startovniUklid = object : StartovniUklid {
            override suspend fun predOtevrenim() {
                uklidy++
            }

            override suspend fun poOtevreni() {
                uklidy++
            }
        },
    ) { _, _ ->
        otevreni++
        brana?.await()
        chybi
    }

    @Test
    fun poZavreniUzNikdyNeotevre() = runTest {
        val r = relace(backgroundScope)
        // protikus: před zavřením se otevírá
        assertEquals(chybi, r.znovuOtevrit())
        assertEquals(1, otevreni)

        repeat(2) { r.zavriNatrvalo() }

        assertEquals(ukoncena, r.otevri(Zalozeni.ZALOZIT))
        assertEquals(ukoncena, r.znovuOtevrit())
        assertEquals(ukoncena, r.otevriProPozadi(pg, Zalozeni.NEZAKLADAT))
        r.poNavratu(odemceno = true) // návrat do popředí by jinak otevření zopakoval
        assertEquals(1, otevreni)
    }

    @Test
    fun zavreniPredPrvnimOtevrenimNesahneAniNaUklid() = runTest {
        val r = relace(backgroundScope)
        r.zavriNatrvalo()
        assertEquals(ukoncena, r.znovuOtevrit())
        assertEquals(0 to 0, otevreni to uklidy)
    }

    /** Zavření počká na běžící otevírání; další ve frontě už se nespustí. */
    @Test
    fun zavreniPockaNaBeziciOteviraniADalsiNepusti() = runTest {
        val r = relace(backgroundScope)
        val b = CompletableDeferred<Unit>().also { brana = it }
        val bezici = async { r.znovuOtevrit() }
        runCurrent()
        val cekajici = async { r.znovuOtevrit() }
        runCurrent()
        val zavreni = launch { r.zavriNatrvalo() }
        runCurrent()
        assertEquals(1, otevreni)
        assertFalse(zavreni.isCompleted)

        b.complete(Unit)
        zavreni.join()
        assertTrue(bezici.isCompleted, "zavření doběhlo až po otevírání")
        assertEquals(chybi, bezici.await())
        assertEquals(ukoncena, cekajici.await())
        assertEquals(1, otevreni)
    }
}
