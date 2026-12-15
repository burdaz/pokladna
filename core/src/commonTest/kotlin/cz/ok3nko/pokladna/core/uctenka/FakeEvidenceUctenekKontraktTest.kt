package cz.ok3nko.pokladna.core.uctenka

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** Kontrakt portu nad fake v paměti (stejnou sadu spustí docs/35 nad DB) a testy jen pro fake. */
class FakeEvidenceUctenekKontraktTest : EvidenceUctenekKontrakt() {
    override suspend fun priprava(): PripravaUctenek = FakeEvidenceUctenek()

    /** Kaskáda při mazání tržby (P1): nad DB ji nejde vyvolat přímým DELETE (trigger `trzba_nemazat`). */
    @Test
    fun kaskadaPriMazaniTrzby() = runTest {
        val f = FakeEvidenceUctenek()
        val t = f.trzba()
        assertIs<VysledekUctenky.Ok<Vydani>>(f.zaznamenejVydani(t, KanalUctenky.PDF, 1L, null))
        f.smaz(t)
        assertEquals(VysledekUctenky.TrzbaNeexistuje, f.nacti(t))
        assertEquals(VysledekUctenky.TrzbaNeexistuje, f.zaznamenejVydani(t, KanalUctenky.PDF, 1L, null))
        val dalsi = f.trzba()
        val v = assertIs<VysledekUctenky.Ok<Vydani>>(f.zaznamenejVydani(dalsi, KanalUctenky.PDF, 1L, null))
        assertEquals(1, v.hodnota.poradi)
    }

    /** Pořadí vydání nejvýš 9999 (P7). */
    @Test
    fun desetTisicatePoradiVratiLimitVydani() = runTest {
        val f = FakeEvidenceUctenek()
        val t = f.trzba()
        repeat(9_999) {
            assertIs<VysledekUctenky.Ok<Vydani>>(f.zaznamenejVydani(t, KanalUctenky.DISPLEJ, 1L, null))
        }
        assertEquals(VysledekUctenky.LimitVydani, f.zaznamenejVydani(t, KanalUctenky.DISPLEJ, 1L, null))
    }
}
