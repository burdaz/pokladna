package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.di.platformaPozadi
import cz.ok3nko.pokladna.di.platformniModulPovoleno
import cz.ok3nko.pokladna.prostredi.DruhProcesu
import cz.ok3nko.pokladna.prostredi.ID_LADICI
import cz.ok3nko.pokladna.prostredi.ID_PRODUKCE
import cz.ok3nko.pokladna.prostredi.InstalaceIos
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import cz.ok3nko.pokladna.prostredi.StavStartu
import cz.ok3nko.pokladna.prostredi.VstupyPojistky
import cz.ok3nko.pokladna.prostredi.modulyGrafu
import cz.ok3nko.pokladna.zkouska.TestovaciDomov
import cz.ok3nko.pokladna.zkouska.vRealnemCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.runTest
import org.koin.core.Koin
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Adaptér grafu Koinu pro obsluhu úlohy (`KoinZdrojKontextuUlohy`, docs/52 kap. 4.5): bez grafu, při blokaci
 * pojistky nebo bez iOS plánovače žádný kontext (→ `zrusVse` + `dokonci(false)`); otevření DB na pozadí vždy
 * s `Zalozeni.NEZAKLADAT` a mapování výsledků otevření na K1 / trvalý stav. DB, kterou platforma
 * otevřít nesmí (E8), se zruší bez sondy a bez otevření.
 */
class KoinZdrojKontextuUlohyTest {
    private val pg = OvereneProstredi.vyhodnot(VstupyPojistky(ladiciBinarka = true, idAplikace = ID_LADICI))
    private val prod = OvereneProstredi.vyhodnot(
        VstupyPojistky(false, ID_PRODUKCE, null, DruhProcesu.HLAVNI, InstalaceIos.OBCHOD, zkouskaVGrafu = true),
    )
    private val blok = OvereneProstredi.vyhodnot(VstupyPojistky(ladiciBinarka = true, idAplikace = ID_PRODUKCE))

    private class Relace(scope: CoroutineScope, povolene: Set<PovolenaDb> = setOf(DB_PG)) {
        val volani = mutableListOf<Pair<PovolenaDb, Zalozeni>>()
        var vysledek: OtevreniVysledek = OtevreniVysledek.NedostupnaDoOdemceni
        val relace = RelaceDb(povolene, produkcePovolena = false, scope = scope, logger = null) { db, z ->
            volani += db to z
            vysledek
        }
    }

    private fun koin(stav: StavStartu, planovac: PlanovacPozadi?, relace: RelaceDb?): Koin = koinApplication {
        modules(
            module {
                single<StavStartu> { stav }
                if (planovac != null) single<PlanovacPozadi> { planovac }
                if (relace != null) single { relace }
            },
        )
    }.koin

    private fun planovac(ulohy: ZaznamUloh = ZaznamUloh()) =
        PlanovacBgTask(ulohy, ZaznamOznameni(), setOf(PG), { 1_000_000L }, { false }, null)

    @Test
    fun bezKoinuZadnyKontext() {
        assertNull(KoinZdrojKontextuUlohy { null }.kontext())
    }

    @Test
    fun blokacePojistkyZadnyKontext() = runTest {
        assertIs<StavStartu.Zablokovano>(blok)
        val r = Relace(backgroundScope)
        assertNull(KoinZdrojKontextuUlohy { koin(blok, planovac(), r.relace) }.kontext())
        // i graf blokace tak, jak ho skládá start (bez plánovače a relace)
        val app = koinApplication { modules(modulyGrafu(blok)) }
        try {
            assertNull(KoinZdrojKontextuUlohy { app.koin }.kontext())
        } finally {
            app.close()
        }
    }

    @Test
    fun bezIosPlanovaceNeboBezRelaceZadnyKontext() = runTest {
        val r = Relace(backgroundScope)
        assertNull(KoinZdrojKontextuUlohy { koin(pg, PlanovacPozadiLog(null), r.relace) }.kontext(), "jiný plánovač")
        assertNull(KoinZdrojKontextuUlohy { koin(pg, null, r.relace) }.kontext(), "bez plánovače")
        assertNull(KoinZdrojKontextuUlohy { koin(pg, planovac(), null) }.kontext(), "bez relace")
    }

    @Test
    fun povolenyGrafDaKontextSPlanovacemAJedinouPlnouDb() = runTest {
        val r = Relace(backgroundScope)
        val p = planovac()
        val k = assertNotNull(KoinZdrojKontextuUlohy { koin(pg, p, r.relace) }.kontext())
        assertSame(p, k.planovac)
        assertEquals(DB_PG, k.jedinaPlna())
        assertTrue(r.volani.isEmpty(), "kontext sám DB neotvírá (bez I/O)")
    }

    /** Pozadí DB nikdy nezakládá (ani v PG, kde popředí zakládá): `Zalozeni.NEZAKLADAT`. */
    @Test
    fun otevreniNaPozadiNezakladaAMapujeVysledky() = runTest {
        val r = Relace(backgroundScope)
        val k = assertNotNull(KoinZdrojKontextuUlohy { koin(pg, planovac(), r.relace) }.kontext())
        val ocekavane = listOf(
            OtevreniVysledek.NedostupnaDoOdemceni to OtevreniProUlohu.NedostupnaDoOdemceni,
            OtevreniVysledek.ChybaIo(5) to OtevreniProUlohu.ChybaIo,
            OtevreniVysledek.ChybaIo(28, cekaPriznak = true) to OtevreniProUlohu.ChybaIo,
            OtevreniVysledek.Chybi(emptyList(), prazdnySouborExistoval = false) to OtevreniProUlohu.Trvale,
            OtevreniVysledek.Poskozena("x", odlozeniDokonceno = true) to OtevreniProUlohu.Trvale,
            OtevreniVysledek.NovejsiSchema(99) to OtevreniProUlohu.Trvale,
            OtevreniVysledek.MigraceSelhala(1, 2) to OtevreniProUlohu.Trvale,
            OtevreniVysledek.NeocekavanaChyba("x") to OtevreniProUlohu.Trvale,
        )
        for ((v, o) in ocekavane) {
            r.vysledek = v
            assertEquals(o, k.otevri(DB_PG), "$v")
        }
        assertEquals(ocekavane.size, r.volani.size)
        assertTrue(r.volani.all { it == (DB_PG to Zalozeni.NEZAKLADAT) }, "${r.volani}")
    }

    /** Celá obsluha nad grafem: PG, DB před odemčením → OBNOVA i ZPRACOVANI za 15 min (K1), otevřeno bez založení. */
    @Test
    fun obsluhaNadGrafemPredOdemcenimZnovuNaplanuje() = runTest {
        val r = Relace(backgroundScope)
        val ulohy = ZaznamUloh()
        val koin = koin(pg, planovac(ulohy), r.relace)
        val d = FakeDokonceni()
        ObsluhaUlohy(KoinZdrojKontextuUlohy { koin }, ulohy, { null }, { 0 }, null).obsluz(DruhUlohy.OBNOVA, d.uloha)
        assertEquals(listOf(DB_PG to Zalozeni.NEZAKLADAT), r.volani)
        assertEquals(listOf(DruhUlohy.OBNOVA to 900L, DruhUlohy.ZPRACOVANI to 900L), ulohy.odeslano)
        assertEquals(0, ulohy.zruseno)
        assertEquals(listOf(true), d.konce)
    }

    /** Blokace pojistky nad grafem: zrušit vše, `dokonci(false)`, sonda ani otevření. */
    @Test
    fun obsluhaPriBlokaciZrusiVse() = runTest {
        val r = Relace(backgroundScope)
        val ulohy = ZaznamUloh()
        val koin = koin(blok, planovac(ulohy), r.relace)
        val d = FakeDokonceni()
        var sonda = 0
        val sondaFn = {
            sonda++
            true
        }
        ObsluhaUlohy(KoinZdrojKontextuUlohy { koin }, ulohy, sondaFn, { 0 }, null).obsluz(DruhUlohy.ZPRACOVANI, d.uloha)
        assertEquals(1, ulohy.zruseno)
        assertTrue(ulohy.odeslano.isEmpty())
        assertEquals(0, sonda)
        assertTrue(r.volani.isEmpty())
        assertEquals(listOf(false), d.konce)
    }

    /**
     * Skutečný release graf iOS s PRODUKCÍ, ve kterém si obsluha ostrou pokladnu ještě nenastavila: úloha DB nezaloží
     * (`NEZAKLADAT`), nic neplánuje a hned skončí.
     */
    @Test
    fun releaseGrafBezPokladnyUlohaNicNezalozi() = vRealnemCase {
        val domov = TestovaciDomov()
        val povoleno = assertIs<StavStartu.Povoleno>(prod)
        val app = koinApplication {
            modules(
                modulyGrafu(prod) +
                    platformniModulPovoleno(prod, platformaPozadi(povoleno.overene.povoleneDb()), emptyList()),
            )
        }
        try {
            val k = assertNotNull(KoinZdrojKontextuUlohy { app.koin }.kontext())
            assertEquals(DB_PROD, k.jedinaPlna())
            assertEquals(setOf(DB_PROD.prostredi), k.planovac.povolene)
            val ulohy = ZaznamUloh()
            val d = FakeDokonceni()
            ObsluhaUlohy(KoinZdrojKontextuUlohy { app.koin }, ulohy, { true }, { 0 }, null)
                .obsluz(DruhUlohy.OBNOVA, d.uloha)
            assertEquals(0, ulohy.zruseno)
            assertTrue(ulohy.odeslano.isEmpty())
            assertEquals(listOf(true), d.konce)
            assertFalse(domov.existuje("pokladna/pokladna-produkce.db"))
        } finally {
            app.close()
            domov.smaz()
        }
    }
}
