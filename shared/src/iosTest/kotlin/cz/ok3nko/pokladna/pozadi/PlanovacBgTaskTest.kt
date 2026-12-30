package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.pozadi.ZaznamOznameni.Volani
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** `PlanovacBgTask` (docs/52 kap. 4.3, 4.9): parametry `odesli`, `povolene`, R7, připomínky, termín 40 h (K2). */
class PlanovacBgTaskTest {
    private val ted = 1_000_000L

    private class S(povolene: Set<cz.ok3nko.eet.api.EetEnvironment>, ceka: Boolean = false, ted: Long) {
        val ulohy = ZaznamUloh()
        val oznameni = ZaznamOznameni()
        val planovac = PlanovacBgTask(ulohy, oznameni, povolene, { ted }, { ceka }, null)
    }

    @Test
    fun naplanujZadaObnovuAPriKratkeProdleveTakZpracovani() {
        val s = S(setOf(PG), ted = ted)
        s.planovac.naplanuj(PG, 20.seconds)
        assertEquals(listOf(DruhUlohy.OBNOVA to 20L, DruhUlohy.ZPRACOVANI to 20L), s.ulohy.odeslano)
        s.ulohy.odeslano.clear()
        s.planovac.naplanuj(PG, 60.seconds)
        assertEquals(2, s.ulohy.odeslano.size, "hranice 60 s ještě i se zpracováním")
        s.ulohy.odeslano.clear()
        s.planovac.naplanuj(PG, 5.minutes)
        assertEquals(listOf(DruhUlohy.OBNOVA to 300L), s.ulohy.odeslano)
    }

    @Test
    fun prostrediMimoPovoleneSeNeplanuje() {
        val s = S(emptySet(), ceka = true, ted = ted)
        s.planovac.naplanuj(PG, 1.seconds)
        s.planovac.naplanuj(PROD, 1.seconds)
        s.planovac.naplanujUpozorneni(PROD, ted + 100)
        s.planovac.znovuPoNeotevreni(PG)
        s.planovac.poStartu(setOf(DB_PG, DB_PROD))
        s.planovac.poDavce(PROD, stavFronty(1))
        s.planovac.priOdchodu(PROD, stavFronty(1))
        assertTrue(s.ulohy.odeslano.isEmpty())
        assertTrue(s.oznameni.volani.isEmpty())
    }

    @Test
    fun playgroundNemaOznameni() {
        val s = S(setOf(PG), ted = ted)
        s.planovac.naplanujUpozorneni(PG, ted + 100)
        s.planovac.vyzvaAktualizace(PG, plati = true)
        s.planovac.poDavce(PG, stavFronty(1))
        s.planovac.priOdchodu(PG, stavFronty(1))
        s.planovac.zrusUpozorneni(PG)
        assertTrue(s.oznameni.volani.isEmpty(), "v PG nic")
    }

    @Test
    fun r7StejnyCasNicJinyCasZnovuZruseniVsechnaOznameni() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.naplanujUpozorneni(PROD, ted + 3_600)
        s.planovac.naplanujUpozorneni(PROD, ted + 3_600)
        assertEquals<List<Volani>>(listOf(Volani.Naplanuj(PROD, DruhOznameni.R7, 3_600)), s.oznameni.volani)
        s.planovac.naplanujUpozorneni(PROD, ted + 7_200)
        assertEquals(2, s.oznameni.naplanovano(DruhOznameni.R7).size)
        s.oznameni.volani.clear()
        s.planovac.zrusUpozorneni(PROD)
        assertEquals(
            (DruhOznameni.entries - DruhOznameni.AKTUALIZACE).map { Volani.Zrus(PROD, it) }.toSet(),
            s.oznameni.volani.toSet(),
            "zruší R7 i připomínky, výzvu k aktualizaci ne",
        )
        s.planovac.naplanujUpozorneni(PROD, ted + 7_200)
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.R7).size, "po zrušení se stejný čas naplánuje znovu")
    }

    @Test
    fun vyzvaAktualizaceHnedAPriOdchoduJednou() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.vyzvaAktualizace(PROD, plati = true)
        repeat(2) { s.planovac.priOdchodu(PROD, stavFronty(1)) }
        val hned = Volani.Naplanuj(PROD, DruhOznameni.AKTUALIZACE, 0)
        assertEquals(listOf(hned, hned), s.oznameni.naplanovano(DruhOznameni.AKTUALIZACE))
        assertTrue(TERMIN_AKTUALIZACE in s.oznameni.terminy)
        s.planovac.vyzvaAktualizace(PROD, plati = false)
        assertEquals(1, s.oznameni.zrusene(DruhOznameni.AKTUALIZACE).size)
        s.planovac.priOdchodu(PROD, stavFronty(1))
        assertEquals(2, s.oznameni.naplanovano(DruhOznameni.AKTUALIZACE).size, "bez výzvy nic")
        s.planovac.vyzvaAktualizace(PROD, plati = true)
        assertEquals(3, s.oznameni.naplanovano(DruhOznameni.AKTUALIZACE).size, "nová výzva se zadá znovu")
    }

    @Test
    fun poStartuPlanujeJenPriCekajicichTrzbach() {
        val bez = S(setOf(PG), ceka = false, ted = ted)
        bez.planovac.poStartu(setOf(DB_PG))
        assertTrue(bez.ulohy.odeslano.isEmpty())
        val ceka = S(setOf(PG), ceka = true, ted = ted)
        ceka.planovac.poStartu(setOf(DB_PG))
        assertEquals(listOf(DruhUlohy.OBNOVA to 900L), ceka.ulohy.odeslano)
    }

    @Test
    fun poObnoveSiteNicNedela() {
        val s = S(setOf(PG), ted = ted)
        s.planovac.poObnoveSite(PG)
        assertTrue(s.ulohy.odeslano.isEmpty() && s.oznameni.volani.isEmpty())
    }

    @Test
    fun znovuPoNeotevreniZadaObaDruhyZa15Minut() {
        val s = S(setOf(PG), ted = ted)
        s.planovac.znovuPoNeotevreni(PG)
        assertEquals(listOf(DruhUlohy.OBNOVA to 900L, DruhUlohy.ZPRACOVANI to 900L), s.ulohy.odeslano)
    }

    @Test
    fun selhaniSystemoveVrstvyNehazi() {
        val s = S(setOf(PG), ted = ted)
        s.ulohy.vysledek = false
        s.planovac.naplanuj(PG, 1.seconds)
        s.planovac.znovuPoNeotevreni(PG)
    }

    /** K2: termín 40 h = nejstarší `dat_trzby` mezi `CEKA` + 40 h (včetně blokované), v minulosti → hned. */
    @Test
    fun lhutaKonciCtyricetHodinOdNejstarsiCekajici() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.poDavce(PROD, stavFronty(2, nejstarsi = ted - 3_600))
        assertEquals<List<Volani>>(
            listOf(Volani.Naplanuj(PROD, DruhOznameni.LHUTA, 40L * 3_600 - 3_600)),
            s.oznameni.volani,
        )
    }

    /** K2 + K-D2: lhůta i z blokovaných tržeb; dávka, která skončila s blokací, zruší připomínku 2 h. */
    @Test
    fun lhutaSeBereIZBlokovanychTrzeb() {
        val s = S(setOf(PROD), ted = ted)
        val blokovana = stavFronty(1, nejstarsi = ted - 7_200, blokace = setOf(Blokace.CERT_NEPOUZITELNY))
        s.planovac.poDavce(PROD, blokovana)
        assertEquals<List<Volani>>(
            listOf(
                Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA),
                Volani.Naplanuj(PROD, DruhOznameni.LHUTA, 40L * 3_600 - 7_200),
            ),
            s.oznameni.volani,
        )
    }

    /** K-D2: připomínka „až budete mít signál“ zůstane jen bez blokace; dávka bez blokace ji nechá. */
    @Test
    fun poDavceSBlokaciZrusiPripominkuBezBlokaceNe() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 100))
        assertTrue(s.oznameni.zrusene(DruhOznameni.PRIPOMINKA).isEmpty())
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 100, blokace = setOf(Blokace.PODPIS)))
        assertEquals(1, s.oznameni.zrusene(DruhOznameni.PRIPOMINKA).size)
    }

    /** O1: stav bez přepočtu (`prepocteno = false`) po dávce ani při odchodu nic neruší ani neplánuje. */
    @Test
    fun stavBezPrepoctuNicNemeni() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.poDavce(PROD, StavFronty.POCATECNI)
        s.planovac.priOdchodu(PROD, StavFronty.POCATECNI)
        assertTrue(s.oznameni.volani.isEmpty(), "${s.oznameni.volani}")
    }

    /** O7 (K-D3): stejný termín lhůty se znovu nezadá (opakovaná dávka), jiný ano, po zrušení znovu. */
    @Test
    fun lhutaStejnyTerminZnovuNezada() {
        val s = S(setOf(PROD), ted = ted)
        val st = stavFronty(1, nejstarsi = ted - 3_600)
        s.planovac.poDavce(PROD, st)
        s.planovac.poDavce(PROD, st)
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.LHUTA).size)
        assertEquals(ted - 3_600 + 40 * 3_600L, s.oznameni.terminy.first(), "termín první (a jediné) lhůty")
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 1_800))
        assertEquals(2, s.oznameni.naplanovano(DruhOznameni.LHUTA).size, "jiný termín")
        s.planovac.poDavce(PROD, stavFronty(0))
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 1_800))
        assertEquals(3, s.oznameni.naplanovano(DruhOznameni.LHUTA).size, "po zrušení stejný termín znovu")
    }

    /** Termín (s od epochy) se předává vrstvě oznámení (O7: kontrola čekajících a doručených i po restartu). */
    @Test
    fun terminOznameniSePredava() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.naplanujUpozorneni(PROD, ted + 3_600)
        s.planovac.priOdchodu(PROD, stavFronty(1, nejstarsi = ted - 100))
        val druhy = s.oznameni.volani.filterIsInstance<Volani.Naplanuj>().map { it.druh }
        assertEquals(
            listOf(DruhOznameni.R7, DruhOznameni.PRIPOMINKA, DruhOznameni.R7, DruhOznameni.LHUTA),
            druhy,
            "R7 při odchodu znovu, stejný termín",
        )
        assertEquals(listOf(ted + 3_600, ted + 7_200, ted + 3_600, ted - 100 + 40 * 3_600L), s.oznameni.terminy)
    }

    /** Oznámení povolená až po vzniku čekající tržby: budoucí termíny se při odchodu zadají znovu, prošlé ne. */
    @Test
    fun priOdchoduSeBudouciTerminyZadajiZnovu() {
        var t = ted
        val oznameni = ZaznamOznameni()
        val planovac = PlanovacBgTask(ZaznamUloh(), oznameni, setOf(PROD), { t }, { false }, null)
        val r7 = ted + 24 * 3_600L
        val lhuta = ted + 40 * 3_600L
        val stav = stavFronty(1, nejstarsi = ted)
        planovac.naplanujUpozorneni(PROD, r7)
        planovac.poDavce(PROD, stav)

        fun zadanoPriOdchodu(): List<Pair<DruhOznameni, Long>> {
            oznameni.volani.clear()
            oznameni.terminy.clear()
            planovac.priOdchodu(PROD, stav)
            return (oznameni.volani.filterIsInstance<Volani.Naplanuj>().map { it.druh } zip oznameni.terminy)
                .filter { it.first != DruhOznameni.PRIPOMINKA }
        }
        repeat(2) {
            assertEquals(listOf(DruhOznameni.R7 to r7, DruhOznameni.LHUTA to lhuta), zadanoPriOdchodu())
        }
        t = r7
        assertEquals(listOf(DruhOznameni.LHUTA to lhuta), zadanoPriOdchodu(), "prošlá R7 se neopakuje")
        t = lhuta
        assertEquals(emptyList(), zadanoPriOdchodu(), "prošlá lhůta se neopakuje")
        // po odeslání všeho a zrušení se nic nevrací
        t = ted
        planovac.zrusUpozorneni(PROD)
        oznameni.volani.clear()
        planovac.priOdchodu(PROD, stavFronty(0))
        assertEquals(emptyList(), oznameni.volani.filterIsInstance<Volani.Naplanuj>())
    }

    /**
     * O9: `naplanujNejvyse` nepřepíše kratší plán zadaný od začátku dávky; plán zadaný před dávkou (spotřebovaný
     * touto úlohou) ano; delší plán z core kratší plán po dávce nezablokuje.
     */
    @Test
    fun naplanujNejvyseNeprepiseKratsiPlan() {
        var t = ted
        val ulohy = ZaznamUloh()
        val planovac = PlanovacBgTask(ulohy, ZaznamOznameni(), setOf(PG), { t }, { false }, null)
        planovac.naplanuj(PG, 10.seconds) // před dávkou
        t += 5
        val zacatek = t
        ulohy.odeslano.clear()
        planovac.naplanujNejvyse(PG, 30.seconds, zacatek)
        assertEquals(listOf(DruhUlohy.OBNOVA to 30L, DruhUlohy.ZPRACOVANI to 30L), ulohy.odeslano, "plán před dávkou")
        ulohy.odeslano.clear()
        planovac.naplanuj(PG, 5.seconds) // core během dávky
        ulohy.odeslano.clear()
        planovac.naplanujNejvyse(PG, 30.seconds, zacatek)
        assertTrue(ulohy.odeslano.isEmpty(), "kratší plán core zůstane: ${ulohy.odeslano}")
        planovac.naplanuj(PG, 5.minutes) // core během dávky, delší (jen OBNOVA)
        ulohy.odeslano.clear()
        planovac.naplanujNejvyse(PG, 30.seconds, zacatek)
        assertEquals(listOf(DruhUlohy.OBNOVA to 30L), ulohy.odeslano, "OBNOVA zkrácena, ZPRACOVANI 5 s zůstane")
    }

    @Test
    fun lhutaVMinulostiSeNaplanujeHned() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.poDavce(PROD, stavFronty(1, nejstarsi = ted - 41 * 3_600))
        assertEquals<List<Volani>>(listOf(Volani.Naplanuj(PROD, DruhOznameni.LHUTA, 0L)), s.oznameni.volani)
    }

    /** `ODMITNUTA` bez `CEKA` se do 40 h nepočítá (§ 20 se na odmítnuté nevztahuje). */
    @Test
    fun jenOdmitnuteTrzbyLhutuNeplanuji() {
        val s = S(setOf(PROD), ted = ted)
        val jenOdmitnute: StavFronty = stavFronty(0).copy(odmitnute = 3, nejstarsiBezPok = ted - 100_000)
        s.planovac.poDavce(PROD, jenOdmitnute)
        assertEquals(
            setOf(Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA), Volani.Zrus(PROD, DruhOznameni.LHUTA)),
            s.oznameni.volani.toSet(),
        )
        assertTrue(s.oznameni.naplanovano(DruhOznameni.LHUTA).isEmpty())
    }

    /** P8: prázdná fronta zruší připomínky (i po restartu procesu, kdy plánovač o ničem neví). */
    @Test
    fun praznaFrontaZrusiPripominky() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.poDavce(PROD, stavFronty(0))
        assertEquals(
            setOf(Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA), Volani.Zrus(PROD, DruhOznameni.LHUTA)),
            s.oznameni.volani.toSet(),
        )
    }

    @Test
    fun pripominkaZa2HodinyJenBezBlokace() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.priOdchodu(PROD, stavFronty(1, nejstarsi = ted - 100))
        assertEquals(
            listOf(Volani.Naplanuj(PROD, DruhOznameni.PRIPOMINKA, 7_200)),
            s.oznameni.naplanovano(DruhOznameni.PRIPOMINKA),
        )
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.LHUTA).size)
        s.oznameni.volani.clear()
        // jiná nejstarší tržba = jiný termín lhůty (stejný by se znovu nezadal, O7)
        s.planovac.priOdchodu(PROD, stavFronty(1, nejstarsi = ted - 200, blokace = setOf(Blokace.PODPIS)))
        assertTrue(s.oznameni.naplanovano(DruhOznameni.PRIPOMINKA).isEmpty(), "blokace: bez připomínky")
        assertEquals<List<Volani>>(
            listOf(Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA)),
            s.oznameni.zrusene(DruhOznameni.PRIPOMINKA),
        )
        assertEquals(1, s.oznameni.naplanovano(DruhOznameni.LHUTA).size, "40 h se počítá i s blokací")
    }

    @Test
    fun navratZrusiPripominku() {
        val s = S(setOf(PROD), ted = ted)
        s.planovac.priNavratu(PROD)
        assertEquals<List<Volani>>(listOf(Volani.Zrus(PROD, DruhOznameni.PRIPOMINKA)), s.oznameni.volani)
    }

    @Test
    fun identifikatoryOznameniJsouProProstredi() {
        assertEquals("eet-r7-PRODUKCE", idOznameni(PROD, DruhOznameni.R7))
        assertEquals("eet-pripominka-PRODUKCE", idOznameni(PROD, DruhOznameni.PRIPOMINKA))
        assertEquals("eet-lhuta-PRODUKCE", idOznameni(PROD, DruhOznameni.LHUTA))
    }
}
