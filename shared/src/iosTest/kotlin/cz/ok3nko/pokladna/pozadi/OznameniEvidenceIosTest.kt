package cz.ok3nko.pokladna.pozadi

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * `OznameniEvidenceIosSystem` nad falešným centrem oznámení (docs/52 kap. 4.6; O1, O7): pořadí operací, stejný
 * termín čekající nebo doručený (i z předchozího procesu) se znovu nezadá, čekání na zadané operace.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class OznameniEvidenceIosTest {
    /** Falešné centrum: [cekajici] a [dorucene] = id → termíny; [pridano] záznam zadání. */
    private class FakeCentrum : CentrumOznameni {
        val cekajici = mutableMapOf<String, MutableSet<Long>>()
        val dorucene = mutableMapOf<String, MutableSet<Long>>()
        val pridano = mutableListOf<Pair<String, Long>>()
        val odebrano = mutableListOf<String>()
        var brana: CompletableDeferred<Unit>? = null

        override suspend fun terminy(id: String): Set<Long> = cekajici[id].orEmpty() + dorucene[id].orEmpty()

        override suspend fun pridej(id: String, text: TextOznameni, zaS: Long, terminS: Long) {
            brana?.await()
            pridano += id to terminS
            cekajici[id] = mutableSetOf(terminS) // stejné ID nahradí čekající
        }

        override fun odeber(id: String) {
            odebrano += id
            cekajici.remove(id)
            dorucene.remove(id)
        }
    }

    private val r7 = idOznameni(PROD, DruhOznameni.R7)
    private val lhuta = idOznameni(PROD, DruhOznameni.LHUTA)

    private fun kotlinx.coroutines.test.TestScope.system(c: FakeCentrum) =
        OznameniEvidenceIosSystem(backgroundScope, null, c) { TextOznameni("t", "x") }

    /** O7: R7 se stejným termínem po restartu procesu (čeká v systému) se znovu nezadá, jiný termín ano. */
    @Test
    fun stejnyTerminCekajicihoSeNezada() = runTest {
        val c = FakeCentrum()
        c.cekajici[r7] = mutableSetOf(5_000L)
        val o = system(c)
        o.naplanuj(PROD, DruhOznameni.R7, -100, 5_000L)
        o.pockejNaZadane()
        assertTrue(c.pridano.isEmpty(), "${c.pridano}")
        o.naplanuj(PROD, DruhOznameni.R7, 10, 6_000L)
        o.pockejNaZadane()
        assertEquals(listOf(r7 to 6_000L), c.pridano)
    }

    /** O7: doručené oznámení se stejným termínem (už zazvonilo) se znovu nezadá, jinak by zvonilo po každém startu. */
    @Test
    fun stejnyTerminDorucenehoSeNezada() = runTest {
        val c = FakeCentrum()
        c.dorucene[lhuta] = mutableSetOf(7_000L)
        val o = system(c)
        o.naplanuj(PROD, DruhOznameni.LHUTA, 0, 7_000L)
        o.pockejNaZadane()
        assertTrue(c.pridano.isEmpty())
    }

    /** Po zrušení (odebere čekající i doručené) se stejný termín zadá znovu; operace jdou v pořadí zadání. */
    @Test
    fun poZruseniSeStejnyTerminZadaZnovu() = runTest {
        val c = FakeCentrum()
        val o = system(c)
        o.naplanuj(PROD, DruhOznameni.LHUTA, 0, 7_000L)
        o.zrus(PROD, DruhOznameni.LHUTA)
        o.naplanuj(PROD, DruhOznameni.LHUTA, 0, 7_000L)
        o.pockejNaZadane()
        assertEquals(listOf(lhuta to 7_000L, lhuta to 7_000L), c.pridano)
        assertEquals(listOf(lhuta), c.odebrano)
        assertEquals<Set<Long>?>(setOf(7_000L), c.cekajici[lhuta])
    }

    /** O1: `pockejNaZadane` skončí až po provedení dřív zadaných operací (zadání čeká na systém). */
    @Test
    fun pockejNaZadaneCekaNaPredchoziOperace() = runTest {
        val c = FakeCentrum()
        val brana = CompletableDeferred<Unit>()
        c.brana = brana
        val o = system(c)
        o.naplanuj(PROD, DruhOznameni.R7, 10, 5_000L)
        val cekani = async { o.pockejNaZadane() }
        runCurrent()
        assertFalse(cekani.isCompleted)
        brana.complete(Unit)
        runCurrent()
        assertTrue(cekani.isCompleted)
        assertEquals(listOf(r7 to 5_000L), c.pridano)
    }

    /** Operace bez odpovědi systému frontu nezasekne: po stropu 5 s pokračuje další. */
    @Test
    fun zaseknutaOperaceNezablokujeFrontu() = runTest {
        val c = FakeCentrum()
        c.brana = CompletableDeferred() // nikdy
        val o = system(c)
        o.naplanuj(PROD, DruhOznameni.R7, 10, 5_000L)
        o.zrus(PROD, DruhOznameni.LHUTA)
        runCurrent()
        assertTrue(c.odebrano.isEmpty())
        advanceTimeBy(5_001)
        runCurrent()
        assertEquals(listOf(lhuta), c.odebrano)
    }

    @Test
    fun terminZUserInfo() {
        assertEquals(5_000L, terminZUserInfo(mapOf<Any?, Any?>("termin" to "5000")))
        assertNull(terminZUserInfo(emptyMap<Any?, Any?>()), "oznámení bez termínu (starší verze)")
        assertNull(terminZUserInfo(mapOf<Any?, Any?>("termin" to 5_000L)), "jen text")
    }
}
