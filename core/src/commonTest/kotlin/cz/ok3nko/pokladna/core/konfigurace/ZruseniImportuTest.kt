@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Review 4b (op 1): zrušení volajícího během transakce aktivace. Commit proběhne a kroky po něm (úklid, háček)
 * taky – ztratí se jen návratová hodnota (vzor `ProdejServiceImpl.transakce`).
 */
class ZruseniImportuTest {

    @Test
    fun zruseniBehemTransakceNezahodiKrokyPoCommitu() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        val k = FakeSpravaKlicu()
        val zmena = AtomicReference<ZmenaCertifikatu?>(null)
        c.poAktivaciCertifikatu = PoAktivaciCertifikatu { zmena.store(it) }
        val s = assertIs<SpravaCertifikatuImpl>(c.spravaCertifikatu(k))
        val vTransakci = AtomicBoolean(false)
        val pustit = AtomicBoolean(false)
        s.hakVTransakci = {
            vTransakci.store(true)
            while (!pustit.load()) {
                // blokující čekání na zápisovém dispečeru, než test zruší volajícího
            }
        }
        val job = CoroutineScope(Dispatchers.Default).launch { s.importuj(PG_A) }
        cekejNa { vTransakci.load() }
        job.cancel()
        pustit.store(true)
        realne { job.join() }
        assertTrue(job.isCancelled)
        // commit proběhl a háček (krok po commitu) byl zavolán s přesnou změnou ještě před dokončením zrušení
        assertNotNull(c.aktivniId())
        assertEquals(ZmenaCertifikatu.NOVY, zmena.load())
    }
}
