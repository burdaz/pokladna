package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.maSouboryProstredi
import cz.ok3nko.pokladna.core.db.ulozisteDb
import cz.ok3nko.pokladna.core.db.ulozisteDbZkousky
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.pozadi.FakeFronta
import cz.ok3nko.pokladna.pozadi.FakeZdrojAplikace
import cz.ok3nko.pokladna.pozadi.OKNO_SITE_IOS_MS
import cz.ok3nko.pokladna.pozadi.PG
import cz.ok3nko.pokladna.pozadi.PROD
import cz.ok3nko.pokladna.pozadi.PokracovaniNaPozadi
import cz.ok3nko.pokladna.pozadi.SitIos
import cz.ok3nko.pokladna.pozadi.SystemovePozadi
import cz.ok3nko.pokladna.pozadi.ZdrojSite
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertSame

/**
 * docs/56 kap. 9.2: opakované zkoušky se skutečnou DB vedle otevřené ostré evidence. Ostré jádro přežije všechny,
 * posluchači ostrého grafu dál volají jeho frontu a zkušební DB se po každém konci uvolní.
 */
class CykleniZkouskyIosTest {
    private val domov = TestovaciDomov()

    @AfterTest
    fun uklid() = domov.smaz()

    private class Sit : ZdrojSite {
        var zmena: (Boolean) -> Unit = {}

        override fun spust(poZmene: (dostupna: Boolean) -> Unit) {
            zmena = poZmene
        }

        override fun zastav() = Unit
    }

    private object SystemPovoli : SystemovePozadi {
        override fun zacni(priVypsreni: () -> Unit): ULong = 1uL

        override fun skonci(id: ULong) = Unit

        override fun zbyvaS(): Double = 30.0
    }

    /** Posluchači ostrého grafu jako v `spustPraciNaPozadiIos`; frontu dostanou jen s otevřenou ostrou DB. */
    private class Posluchaci(private val graf: OstryGrafIos) {
        private val scope = CoroutineScope(Dispatchers.Unconfined)
        private val aplikace = FakeZdrojAplikace()
        private val sit = Sit()
        private var mono = 0L
        val fronta = FakeFronta()
        val poSiti = mutableListOf<Int>()
        private var cyklus = 0

        init {
            aplikace.pripoj(
                SitIos(
                    zdroj = sit,
                    scope = scope,
                    prostredi = setOf(PG),
                    vPopredi = { graf.popredi.stav.value.viditelne },
                    maOtevrenou = { graf.relace.otevrena(it) != null },
                    zpracujSit = { poSiti += cyklus },
                    monoMs = { mono },
                    logger = null,
                ),
            )
            aplikace.pripoj(
                PokracovaniNaPozadi(
                    system = SystemPovoli,
                    scope = scope,
                    prostredi = setOf(PG),
                    fronta = { p -> fronta.takeIf { graf.relace.otevrena(p) != null } },
                    planovac = graf.planovac,
                    zmenaSite = { false },
                    logger = null,
                ),
            )
        }

        /** Jedna obnova sítě v popředí a jeden odchod na pozadí. */
        fun udalosti(i: Int) {
            cyklus = i
            mono += OKNO_SITE_IOS_MS
            aplikace.aktivace()
            sit.zmena(false)
            sit.zmena(true)
            aplikace.naPozadi()
        }
    }

    @Test
    fun ostraEvidencePrezijeDvacetZkousek() = vRealnemCase {
        val graf = OstryGrafIos()
        val ostra = graf.otevri()
        ostra.prodejKavu()
        val posluchaci = Posluchaci(graf)

        repeat(CYKLU) { i ->
            val beh = graf.zacniZkousku(nova = i % 4 != 1)
            if (i % 2 == 0) {
                val zkouska = beh.cekejNaJadro()
                zkouska.prodejKavu()
                assertEquals(1, zkouska.pocetTrzeb(), "nová zkouška začíná prázdná ($i)")
                posluchaci.udalosti(i)
                beh.koin.get<KonecZkousky>().ukonci()
                graf.cekejNaUvolneni(beh)
                assertEquals(ZdraviDb.ZAVRENA, zkouska.zdravi.value)
            } else {
                // konec uprostřed otevírání (N2)
                posluchaci.udalosti(i)
                graf.ukonciZkousku()
                graf.cekejNaUvolneni(beh)
            }
            assertSame(ostra, graf.relace.otevrena(PG), "ostré jádro ($i)")
            assertEquals(1, ostra.pocetTrzeb(), "ostrá evidence ($i)")
        }

        // každá událost došla do ostré fronty právě jednou, za běhu zkoušky i po ní
        posluchaci.udalosti(CYKLU)
        assertEquals((0..CYKLU).toList(), posluchaci.poSiti)
        assertEquals(List(CYKLU + 1) { Spoustec.PLAN }, posluchaci.fronta.volani.map { it.first })
        ostra.prodejKavu()
        assertEquals(2, ostra.pocetTrzeb())
        graf.zavri()
    }

    /** „Zpět do zkoušky“ pokračuje se stejnými daty, nová zkouška je smaže; ostrou DB nevidí ani jedna. */
    @Test
    fun pokracovaniZachovaZkusebniDataANovaJeSmaze() = vRealnemCase {
        val graf = OstryGrafIos()
        val ostra = graf.otevri()
        for ((nova, ocekavano) in listOf(true to 1, false to 2, true to 1)) {
            val beh = graf.zacniZkousku(nova)
            val zkouska = beh.cekejNaJadro()
            zkouska.prodejKavu()
            assertEquals(ocekavano, zkouska.pocetTrzeb(), "nová=$nova")
            graf.ukonciZkousku()
            graf.cekejNaUvolneni(beh)
        }
        assertEquals(0, ostra.pocetTrzeb())
        for (u in listOf(ulozisteDb(), ulozisteDbZkousky())) {
            assertEquals(true, u.maSouboryProstredi(PG))
            assertFalse(u.maSouboryProstredi(PROD) ?: true)
        }
        graf.zavri()
    }

    private companion object {
        const val CYKLU = 20
    }
}
