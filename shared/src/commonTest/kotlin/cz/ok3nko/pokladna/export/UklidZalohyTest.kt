@file:OptIn(ExperimentalCoroutinesApi::class)

package cz.ok3nko.pokladna.export

import co.touchlab.kermit.Logger
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.testVm
import cz.ok3nko.pokladna.prostredi.ZachytLogu
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Úklid zálohy při startu (docs/41 kap. 3.3): počká na otevření DB, chyba jen do logu jako `simpleName`. */
class UklidZalohyTest {
    @Test
    fun uklidPockaNaOtevreniDbAPakUklidi() = testVm {
        val j = FakeJadro()
        val zdroj = FakeZdroj()
        val job = backgroundScope.launch { uklidZalohyPoOtevreni(zdroj, null) }
        assertEquals(0, j.zaloha.pocetUklid)
        assertTrue(job.isActive)
        zdroj.stavFlow.value = StavJadra.Otevreno(j)
        assertEquals(1, j.zaloha.pocetUklid)
        assertFalse(job.isActive)
    }

    @Test
    fun chybaUklidunespadneAdoLoguJeJenTyp() = testVm {
        val log = mutableListOf<String>()
        val logger = Logger(StaticConfig(logWriterList = listOf(ZachytLogu(log))), "Test")
        val j = FakeJadro()
        j.zaloha.vyjimkaUklid = IllegalStateException("content://tajne/cesta 123")
        uklidZalohyPoOtevreni(FakeZdroj(j), logger)
        val vsechno = log.joinToString("\n")
        assertTrue(vsechno.contains("IllegalStateException"), vsechno)
        assertFalse(vsechno.contains("tajne"), vsechno)
        assertFalse(vsechno.contains("123"), vsechno)
    }
}
