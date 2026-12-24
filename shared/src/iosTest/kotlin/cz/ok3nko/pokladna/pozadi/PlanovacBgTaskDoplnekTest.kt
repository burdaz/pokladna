package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.pozadi.ZaznamOznameni.Volani
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

/**
 * Doplněk k `PlanovacBgTaskTest` (docs/52 kap. 4.2, 4.3, 4.6): hranice prodlev, `poStartu` jen PLNY a povolené,
 * výjimky systémových vrstev, hranice termínu 40 h (8 h před 48 h), R7 v minulosti a oddělení prostředí.
 */
class PlanovacBgTaskDoplnekTest {
    private val ted = 1_800_000_000L

    private class S(
        povolene: Set<EetEnvironment>,
        ted: Long,
        ceka: (EetEnvironment) -> Boolean = { false },
        ulohy: PlanovacUlohIos? = null,
        oznameni: OznameniEvidenceIos? = null,
    ) {
        val zaznamUloh = ZaznamUloh()
        val zaznamOznameni = ZaznamOznameni()
        val planovac = PlanovacBgTask(
            ulohy ?: zaznamUloh,
            oznameni ?: zaznamOznameni,
            povolene,
            { ted },
            ceka,
            null,
        )
    }

    private val hazeUlohy = object : PlanovacUlohIos {
        var pokusy = 0

        override fun odesli(druh: DruhUlohy, zaS: Long): Boolean {
            pokusy++
            error("submit")
        }

        override fun zrusVse() = error("cancel")
    }

    private val hazeOznameni = object : OznameniEvidenceIos {
        var pokusy = 0

        override fun naplanuj(p: EetEnvironment, druh: DruhOznameni, zaS: Long, terminS: Long) {
            pokusy++
            error("add")
        }

        override fun zrus(p: EetEnvironment, druh: DruhOznameni) {
            pokusy++
            error("remove")
        }

        override suspend fun pockejNaZadane() = error("wait")
    }

    @Test
    fun zapornaNeboNulovaProdlevaJeHned() {
        val s = S(setOf(PG), ted)
        s.planovac.naplanuj(PG, (-30).seconds)
        s.planovac.naplanuj(PG, Duration.ZERO)
        assertEquals(
            List(2) { listOf(DruhUlohy.OBNOVA to 0L, DruhUlohy.ZPRACOVANI to 0L) }.flatten(),
            s.zaznamUloh.odeslano,
        )
    }

    @Test
    fun hraniceZpracovaniSeSitiJe60s() {
        val s = S(setOf(PG), ted)
        s.planovac.naplanuj(PG, 61.seconds)
        assertEquals(listOf(DruhUlohy.OBNOVA to 61L), s.zaznamUloh.odeslano, "nad 60 s jen OBNOVA")
    }

    /** `poStartu`: jen PLNY DB, jen prostředí z `povolene` a jen při čekajících tržbách (P7). */
    @Test
    fun poStartuJenPlnaPovolenaACekajici() {
        val dotazy = mutableListOf<EetEnvironment>()
        val s = S(setOf(PG), ted, ceka = {
            dotazy += it
            true
        })
        s.planovac.poStartu(setOf(PovolenaDb(PG, RezimDb.JEN_OVERENI), DB_PROD))
        assertTrue(s.zaznamUloh.odeslano.isEmpty(), "JEN_OVERENI ani nepovolená PRODUKCE: ${s.zaznamUloh.odeslano}")
        assertTrue(PROD !in dotazy, "nepovolené prostředí se ani nedotazuje")
        s.planovac.poStartu(setOf(DB_PG, DB_PROD))
        assertEquals(listOf(DruhUlohy.OBNOVA to 900L), s.zaznamUloh.odeslano)
    }

    /** „Žádná metoda nehází“: výjimky systémového plánovače i oznámení se pohltí. */
    @Test
    fun vyjimkySystemovychVrstevSePohlti() {
        val s = S(setOf(PROD), ted, ulohy = hazeUlohy, oznameni = hazeOznameni)
        s.planovac.naplanuj(PROD, 1.seconds)
        s.planovac.znovuPoNeotevreni(PROD)
        s.planovac.naplanujUpozorneni(PROD, ted + 10)
        s.planovac.zrusUpozorneni(PROD)
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted))
        s.planovac.poDavce(PROD, stavFronty(0))
        s.planovac.priOdchodu(PROD, stavFronty(1, nejstarsi = ted))
        s.planovac.priNavratu(PROD)
        assertEquals(2, hazeUlohy.pokusy, "naplanuj i znovuPoNeotevreni se pokusily o submit")
        assertTrue(hazeOznameni.pokusy >= 6, "každá metoda oznámení se zkusila: ${hazeOznameni.pokusy}")
    }

    /** Termín „lhůta končí“ je vždy 8 h před hranicí 48 h od nejstarší čekající tržby. */
    @Test
    fun lhutaJeOsmHodinPredHranici48h() {
        for (stari in listOf(0L, 1L, 3_600L, 39 * 3_600L + 3_599)) {
            val s = S(setOf(PROD), ted)
            s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - stari))
            val zaS = s.zaznamOznameni.naplanovano(DruhOznameni.LHUTA).single().zaS
            assertEquals(40.hours.inWholeSeconds, zaS + stari, "stáří $stari s")
            assertEquals(48.hours.inWholeSeconds - 8.hours.inWholeSeconds, zaS + stari)
        }
    }

    /** Na hranici 40 h hned, sekundu před za 1 s; po hranici 48 h se „lhůta končí“ už nezadává (O7, R7 zůstává). */
    @Test
    fun lhutaPresneNaHraniciASekunduPred() {
        val s = S(setOf(PROD), ted)
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 40 * 3_600))
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 40 * 3_600 + 1))
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 48 * 3_600 + 1))
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 48 * 3_600))
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 48 * 3_600 - 1))
        assertEquals(listOf(0L, 1L, 0L), s.zaznamOznameni.naplanovano(DruhOznameni.LHUTA).map { it.zaS })
        assertTrue(s.zaznamOznameni.volani.none { it is Volani.Zrus }, "po 48 h se nic neruší")
    }

    /** Tržba v budoucnosti (hodiny šly zpět): termín se posune o to, o co je tržba novější. */
    @Test
    fun lhutaTrzbyVBudoucnosti() {
        val s = S(setOf(PROD), ted)
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted + 600))
        assertEquals(40L * 3_600 + 600, s.zaznamOznameni.naplanovano(DruhOznameni.LHUTA).single().zaS)
    }

    /** Po dávce se R7 nikdy neruší ani neplánuje (to dělá jen `core`), ani při prázdné frontě. */
    @Test
    fun poDavceNesahaNaR7() {
        val s = S(setOf(PROD), ted)
        s.planovac.poDavce(PROD, stavFronty(0))
        s.planovac.poDavce(PROD, stavFronty(3, nejstarsi = ted - 100))
        s.planovac.priOdchodu(PROD, stavFronty(0))
        assertTrue(s.zaznamOznameni.volani.none { (it as? Volani.Zrus)?.druh == DruhOznameni.R7 })
        assertTrue(s.zaznamOznameni.naplanovano(DruhOznameni.R7).isEmpty())
    }

    /** Odchod s prázdnou frontou: připomínka i lhůta se zruší, nic se neplánuje. */
    @Test
    fun odchodSPrazdnouFrontouJenRusi() {
        val s = S(setOf(PROD), ted)
        s.planovac.priOdchodu(PROD, stavFronty(0))
        assertTrue(s.zaznamOznameni.volani.none { it is Volani.Naplanuj })
        assertEquals(
            setOf(Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA), Volani.Zrus(PROD, DruhOznameni.LHUTA)),
            s.zaznamOznameni.volani.toSet(),
        )
    }

    /** Připomínka 2 h jen bez blokace – každá blokace (i jen „měkká“ jako `PODPIS`) ji potlačí, 40 h zůstane. */
    @Test
    fun pripominkaPotlacenaKazdouBlokaci() {
        for (b in Blokace.entries) {
            val s = S(setOf(PROD), ted)
            s.planovac.priOdchodu(PROD, stavFronty(1, nejstarsi = ted - 10, blokace = setOf(b)))
            assertTrue(s.zaznamOznameni.naplanovano(DruhOznameni.PRIPOMINKA).isEmpty(), "$b")
            assertEquals(1, s.zaznamOznameni.naplanovano(DruhOznameni.LHUTA).size, "$b")
        }
    }

    /** Jen odmítnuté (`cekajici = 0`): připomínka ani lhůta se neplánují (opakování nepomůže). */
    @Test
    fun odchodJenSOdmitnutymiBezPripominky() {
        val s = S(setOf(PROD), ted)
        s.planovac.priOdchodu(PROD, stavFronty(0).copy(odmitnute = 2, nejstarsiBezPok = ted - 100_000))
        assertTrue(s.zaznamOznameni.volani.none { it is Volani.Naplanuj }, "${s.zaznamOznameni.volani}")
    }

    /** R7 s časem v minulosti se předá jako záporný odstup (systémová vrstva ho zarovná na „hned“). */
    @Test
    fun r7VMinulostiJeZapornyOdstup() {
        val s = S(setOf(PROD), ted)
        s.planovac.naplanujUpozorneni(PROD, ted - 3_600)
        assertEquals(listOf(-3_600L), s.zaznamOznameni.naplanovano(DruhOznameni.R7).map { it.zaS })
    }

    /** Oddělení prostředí: oznámení jen PRODUKCE, i když je v `povolene` i PG (ladicí sestavení v budoucnu). */
    @Test
    fun oznameniJenProdukceIPriObouPovolenych() {
        val s = S(setOf(PG, PROD), ted)
        s.planovac.naplanujUpozorneni(PG, ted + 10)
        s.planovac.poDavce(PG, stavFronty(1, nejstarsi = ted))
        s.planovac.priOdchodu(PG, stavFronty(1, nejstarsi = ted))
        s.planovac.priNavratu(PG)
        s.planovac.zrusUpozorneni(PG)
        assertTrue(s.zaznamOznameni.volani.isEmpty(), "${s.zaznamOznameni.volani}")
        s.planovac.naplanujUpozorneni(PROD, ted + 10)
        assertTrue(s.zaznamOznameni.volani.all { (it as Volani.Naplanuj).p == PROD })
    }

    /** Deduplikace R7 je zvlášť podle prostředí. */
    @Test
    fun dedupR7ZvlastProProstredi() {
        val s = S(setOf(PROD), ted)
        s.planovac.naplanujUpozorneni(PROD, ted + 10)
        s.planovac.naplanujUpozorneni(PG, ted + 10)
        s.planovac.naplanujUpozorneni(PROD, ted + 10)
        assertEquals(1, s.zaznamOznameni.naplanovano(DruhOznameni.R7).size)
    }
}
