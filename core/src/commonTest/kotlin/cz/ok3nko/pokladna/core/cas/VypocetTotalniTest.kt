package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * docs/29 kap. 13 `VypocetTotalniTest`: property test přes celý rozsah `Long` všech polí `PrijetiFs` a `Kotva` –
 * výpočty jsou totální (nikdy výjimka ani přetečení); měření mimo rozsah se zahodí (`ROZSAH`).
 */
class VypocetTotalniTest {
    private val rnd = Random(29)

    private val krajni = longArrayOf(
        Long.MIN_VALUE, Long.MIN_VALUE + 1, -1, 0, 1, Int.MAX_VALUE.toLong(), Int.MIN_VALUE.toLong(),
        Long.MAX_VALUE, Long.MAX_VALUE - 1, TED, TED * 1000, VypocetCasu.MAX_MONO_MS, VypocetCasu.MAX_MONO_MS + 1,
        VypocetCasu.ROZSAH_OD_S, VypocetCasu.ROZSAH_DO_S, VypocetCasu.ROZSAH_DO_S - 1,
    )

    private fun cislo(): Long = when (rnd.nextInt(4)) {
        0 -> krajni[rnd.nextInt(krajni.size)]
        1 -> rnd.nextLong()
        2 -> TED + rnd.nextLong(-100_000, 100_000)
        else -> rnd.nextLong(0, 200_000)
    }

    private fun prijeti() = PrijetiFs(
        prostredi = if (rnd.nextBoolean()) EetEnvironment.PRODUKCE else EetEnvironment.PLAYGROUND,
        pokusId = cislo(),
        trzbaId = cislo(),
        datOdeslS = cislo(),
        datPrijS = cislo(),
        datTrzbyS = cislo(),
        tedOdeslaniS = cislo(),
        odeslaniMonoMs = cislo(),
        tedOdpovediS = cislo(),
        odpovedMonoMs = cislo(),
        varovaniKody = emptySet(),
        fsNemohlVidet = rnd.nextInt(5) != 0,
        podpisOveren = listOf(true, false, null)[rnd.nextInt(3)],
    )

    private fun kotva() = Kotva(cislo(), cislo(), cislo(), cislo(), cislo())

    @Test
    fun zmerNikdyNehaziAMimoRozsahZahodi() {
        repeat(ITERACI) {
            val p = prijeti()
            val instance = if (rnd.nextInt(10) == 0) EetEnvironment.PLAYGROUND else p.prostredi
            val m = VypocetCasu.zmer(p, instance)
            if (m is Mereni.Platne) {
                assertTrue(p.datPrijS in VypocetCasu.ROZSAH_OD_S until VypocetCasu.ROZSAH_DO_S)
                assertTrue(p.odeslaniMonoMs in 0..VypocetCasu.MAX_MONO_MS)
                assertTrue(m.nejistotaMs in 1_000..VypocetCasu.MAX_NEJISTOTA_MS)
                // dále z platného měření: pásma a meze nehází
                VypocetCasu.pasmo(m.odchylkaMs, m.nejistotaMs, PasmoCasu.entries[rnd.nextInt(4)])
                VypocetCasu.jisteDo300(m.odchylkaMs, m.nejistotaMs)
                VypocetCasu.jisteNad600(m.odchylkaMs, m.nejistotaMs)
            }
        }
    }

    @Test
    fun odhadANesouladNikdyNehazi() {
        repeat(ITERACI) {
            val k = kotva()
            val o = VypocetCasu.odhad(k, cislo(), cislo(), rnd.nextBoolean(), cislo())
            if (o != null) {
                VypocetCasu.pasmo(o.odchylkaMs, o.nejistotaMs, PasmoCasu.OK)
                VypocetCasu.potvrzena(PotvrzeniOdchylky(cislo(), cislo(), cislo(), false), cislo(), o)
            }
            VypocetCasu.nesouladSpanku(k, kotva())
        }
    }

    @Test
    fun platnaMereniSeRoztahnouDoOdhaduBezVyjimek() {
        repeat(ITERACI) {
            val p = prijeti().let { x ->
                // zúžit na rozumný rozsah, aby část měření byla platná
                PrijetiFs(
                    x.prostredi, x.pokusId, x.trzbaId, TED, TED + rnd.nextLong(-5_000, 5_000), TED,
                    TED, rnd.nextLong(0, 1_000_000), TED + rnd.nextLong(0, 30), rnd.nextLong(0, 1_000_000),
                    emptySet(), true, true,
                )
            }
            val m = VypocetCasu.zmer(p, p.prostredi) as? Mereni.Platne ?: return@repeat
            val ted = TED + rnd.nextLong(-1_000, 100_000)
            val mono = m.kotva.monoMs + rnd.nextLong(-5, 100_000_000)
            VypocetCasu.odhad(m.kotva, ted, mono, zivy = true, maxTrzbaIdPriStartu = 0)
        }
    }

    private companion object {
        const val ITERACI = 20_000
    }
}
