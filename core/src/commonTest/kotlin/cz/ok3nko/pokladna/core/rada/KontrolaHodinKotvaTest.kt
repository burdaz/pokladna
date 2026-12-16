package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.cas.OdhadFs
import cz.ok3nko.pokladna.core.cas.PotvrzeniOdchylky
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/29 kap. 4.2, 4.4: pravidlo 2a, `kryje`, automatické splnění pravidel 3 a 5 kotvou (čistá funkce). */
class KontrolaHodinKotvaTest {
    private val pg = EetEnvironment.PLAYGROUND
    private val prod = EetEnvironment.PRODUKCE
    private val ted = EetFormat.parseDateTime("2027-06-15T12:00:00+02:00")!!

    private fun odhad(odchylkaMs: Long, n: Long = 1_500, zTohotoBehu: Boolean = true) =
        OdhadFs(odchylkaMs, n, zivy = true, kotvaPokusId = 9, kotvaZTohotoBehu = zTohotoBehu)

    @Suppress("LongParameterList") // test builder vstupů
    private fun vstupy(
        o: OdhadFs? = null,
        prostredi: EetEnvironment = pg,
        posledniCasDb: Long? = null,
        rokyVlastni: Int? = null,
        casFs: Long? = null,
        rokOdl: Int? = null,
        stavy: List<StavRady> = emptyList(),
        potvrzeni: PotvrzeniOdchylky? = null,
        evidencePrazdna: Boolean = false,
        datumOvereno: Boolean = true,
    ) = VstupyHodin(
        prostredi, posledniCasDb, rokyVlastni, null, casFs, rokOdl, stavy, datumOvereno, evidencePrazdna,
        odhadFs = o, potvrzeniOdchylky = potvrzeni,
    )

    private fun ne(v: VstupyHodin) = assertIs<VerdiktHodin.Neverohodne>(KontrolaHodin.vyhodnot(ted, v))

    private fun ok(v: VstupyHodin) = assertIs<VerdiktHodin.Ok>(KontrolaHodin.vyhodnot(ted, v))

    @Test
    fun hranice2aJeDolniMezNad600() {
        // |o| − n > 600 000: 601 500 − 1 500 = 600 000 ještě projde, 601 501 blokuje
        ok(vstupy(odhad(601_500)))
        val v = ne(vstupy(odhad(601_501)))
        assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, v.duvod)
        assertTrue(v.potvrditLze)
        assertEquals(601_501L, v.odchylkaMs)
        assertEquals(9L, v.kotvaPokusId)
        // záporná odchylka (hodiny pozadu) blokuje stejně
        assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, ne(vstupy(odhad(-700_000))).duvod)
    }

    @Test
    fun ocekavanyCasJeOdhadFs() {
        val v = ne(vstupy(odhad(900_000)))
        assertEquals(ted - 900, v.ocekavanyCas)
        assertEquals(ted - 900, v.mez)
    }

    @Test
    fun pravidlo1A2PredchaziPred2a() {
        val v = KontrolaHodin.vyhodnot(KontrolaHodin.MIN_CAS_KODU_S - 1, vstupy(odhad(900_000)))
        assertEquals(DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE, assertIs<VerdiktHodin.Neverohodne>(v).duvod)
    }

    @Test
    fun kryjePravidlo3() {
        // 2a + pravidlo 3: jedno potvrzení pokryje obě; token ponese kryje = {3}
        val v = ne(vstupy(odhad(900_000), posledniCasDb = ted + 3_600))
        assertEquals(DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS, v.duvod)
        assertEquals(setOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM), v.kryje)
        // REQ 9: mez kryté pravidla pro údaje v UI (poslední záznam − tolerance)
        assertEquals(mapOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM to ted + 3_600 - 300), v.mezeKryje)
    }

    @Test
    fun kryjePravidlo5JenVlastniCisla() {
        val vlastni = ne(vstupy(odhad(900_000), rokyVlastni = 2028))
        assertEquals(setOf(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM), vlastni.kryje)
        assertEquals(mapOf(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM to 2028L), vlastni.mezeKryje)
        assertTrue(vlastni.potvrditLze)
        // rok z trezoru (≥ 2 Z): nepotvrditelné pravidlo 5 má přednost, bez tokenu
        val trezor = ne(
            vstupy(odhad(900_000), prostredi = prod, stavy = listOf(StavRady(2028, 1, 1), StavRady(2028, 2, 1))),
        )
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, trezor.duvod)
        assertFalse(trezor.potvrditLze)
    }

    @Test
    fun pravidlo4NepotvrditelnePrednostPred2aBezTokenu() {
        val v = ne(vstupy(odhad(900_000), prostredi = prod, casFs = ted + 3_600, posledniCasDb = ted + 7_200))
        assertEquals(DuvodNeverohodnehoCasu.PRED_CASEM_FS, v.duvod)
        assertFalse(v.potvrditLze)
    }

    @Test
    fun potvrzena2aSeNepouzije() {
        val p = PotvrzeniOdchylky(id = 5, tS = ted - 60, odchylkaMs = 900_000, spotrebovano = false)
        val v = ok(vstupy(odhad(950_000), potvrzeni = p))
        assertEquals(950L, v.odchylkaS) // dál varuje
        // spotřebované potvrzení neplatí
        ne(vstupy(odhad(950_000), potvrzeni = p.copy(spotrebovano = true)))
        // jiná odchylka (mimo ±120 s + n)
        ne(vstupy(odhad(1_100_000), potvrzeni = p))
        // starší než 24 h
        ne(vstupy(odhad(900_000), potvrzeni = p.copy(tS = ted - 86_401)))
        // `ted` před potvrzením
        ne(vstupy(odhad(900_000), potvrzeni = p.copy(tS = ted + 1)))
    }

    @Test
    fun autoSplneniPravidla3KotvouVOkPasmu() {
        // hodiny opraveny: |o| + n ≤ 120 s, kotva z tržby tohoto běhu, pravidlo 3 zasahuje
        val v = ok(vstupy(odhad(5_000), posledniCasDb = ted + 3_600))
        assertEquals(setOf(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM), v.automatickePotvrzeni)
        assertEquals(9L, v.kotvaPokusId)
        // hranice 120 000
        ok(vstupy(odhad(118_500), posledniCasDb = ted + 3_600)).let {
            assertTrue(it.automatickePotvrzeni.isNotEmpty())
        }
        ne(vstupy(odhad(118_501), posledniCasDb = ted + 3_600)).let {
            assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, it.duvod)
        }
        // kotva z obnovené kopie (tržba před startem) nepotvrzuje (H9)
        ne(vstupy(odhad(5_000, zTohotoBehu = false), posledniCasDb = ted + 3_600))
        // bez kotvy dál PIN
        ne(vstupy(posledniCasDb = ted + 3_600))
    }

    @Test
    fun autoSplneniPravidla5JenVlastniCisla() {
        val v = ok(vstupy(odhad(5_000), rokyVlastni = 2028))
        assertEquals(setOf(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM), v.automatickePotvrzeni)
        // rok z trezoru nepotvrditelný ani kotvou
        val t = ne(
            vstupy(odhad(5_000), prostredi = prod, stavy = listOf(StavRady(2028, 1, 1), StavRady(2028, 2, 1))),
        )
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, t.duvod)
    }

    @Test
    fun autoSplneniNeniProNepotvrditelnaAPravidlo6() {
        // pravidlo 4 kotva nesplní
        ne(vstupy(odhad(5_000), prostredi = prod, casFs = ted + 3_600)).let {
            assertEquals(DuvodNeverohodnehoCasu.PRED_CASEM_FS, it.duvod)
        }
        // pravidlo 6 (OVERIT_DATUM) kotva nesplní – splní ho jen existující PRIJATO
        ne(vstupy(odhad(5_000), prostredi = prod, evidencePrazdna = true, datumOvereno = false)).let {
            assertEquals(DuvodNeverohodnehoCasu.OVERIT_DATUM, it.duvod)
        }
        // splnění 3 kotvou a zároveň zasáhne 4 → blokuje 4, nic se automaticky nepotvrdí
        ne(vstupy(odhad(5_000), prostredi = prod, casFs = ted + 3_600, posledniCasDb = ted + 3_600)).let {
            assertEquals(DuvodNeverohodnehoCasu.PRED_CASEM_FS, it.duvod)
        }
    }

    @Test
    fun varovaniOdchylkyJenZOdhadu() {
        assertNull(ok(vstupy()).odchylkaS)
        val v = ok(vstupy(odhad(130_000)))
        assertEquals(130L, v.odchylkaS) // 130 − 1,5 > 120 → varování
        assertNull(ok(vstupy(odhad(121_000))).odchylkaS) // dolní mez 119,5 s
    }
}
