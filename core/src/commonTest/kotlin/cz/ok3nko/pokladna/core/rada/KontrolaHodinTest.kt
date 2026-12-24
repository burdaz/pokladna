package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** Čistá kontrola hodin (docs/25 kap. 4.2, 4.3; test `KontrolaHodinTest`). */
class KontrolaHodinTest {
    private val prod = EetEnvironment.PRODUKCE
    private val pg = EetEnvironment.PLAYGROUND

    /** 15. 6. 2027 12:00 Praha. */
    private val ted = EetFormat.parseDateTime("2027-06-15T12:00:00+02:00")!!
    private val rok = 365L * 86_400

    private fun vstupy(
        prostredi: EetEnvironment = prod,
        posledniCasDb: Long? = null,
        rokyVlastni: Int? = null,
        datPrij: Long? = null,
        casFs: Long? = null,
        rokOdl: Int? = null,
        stavy: List<StavRady> = emptyList(),
        datumOvereno: Boolean = true,
        evidencePrazdna: Boolean = false,
    ) = VstupyHodin(prostredi, posledniCasDb, rokyVlastni, datPrij, casFs, rokOdl, stavy, datumOvereno, evidencePrazdna)

    private fun ne(t: Long, v: VstupyHodin) = assertIs<VerdiktHodin.Neverohodne>(KontrolaHodin.vyhodnot(t, v))

    private fun ok(t: Long, v: VstupyHodin) = assertIs<VerdiktHodin.Ok>(KontrolaHodin.vyhodnot(t, v))

    @Test
    fun konstantyOdpovidajiDatum() {
        assertEquals(EetFormat.parseDateTime("2026-12-24T00:00:00+01:00"), KontrolaHodin.MIN_CAS_KODU_S)
        assertEquals(EetFormat.parseDateTime("2027-01-01T00:00:00+01:00"), KontrolaHodin.MIN_DATUM_PRODUKCE_S)
        assertEquals(EetFormat.parseDateTime("2026-07-01T00:00:00+02:00"), KontrolaHodin.MIN_DATUM_PLAYGROUND_S)
    }

    @Test
    fun pravidlo1RokMimoRozsah() {
        val t2100 = EetFormat.parseDateTime("2100-01-01T00:00:00+01:00")!!
        ne(t2100, vstupy()).let {
            assertEquals(DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH, it.duvod)
            assertEquals(false, it.potvrditLze)
        }
        assertEquals(DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH, ne(1_700_000_000, vstupy()).duvod) // 2023
    }

    @Test
    fun pravidlo2PredVerziAplikace() {
        val v = ne(KontrolaHodin.MIN_CAS_KODU_S - 1, vstupy())
        assertEquals(DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE, v.duvod)
        assertEquals(false, v.potvrditLze)
        ok(KontrolaHodin.MIN_CAS_KODU_S, vstupy(prostredi = pg))
    }

    /**
     * Smazaný rok (docs/48 kap. 6) nejde potvrdit ani u obnovené pokladny s už potvrzeným odlehlým rokem a má přednost
     * před potvrditelným pravidlem 3; další rok projde.
     */
    @Test
    fun smazanyRokNejdePotvrdit() {
        fun v(smazany: Int?) = VstupyHodin(
            prod,
            ted + rok,
            null,
            null,
            null,
            null,
            emptyList(),
            datumOvereno = true,
            evidencePrazdna = false,
            poObnove = true,
            rokPotvrzenObsluhou = true,
            rokPotvrzenDo = 2099,
            smazanyRok = smazany,
        )
        for (smazany in listOf(2027, 2028)) {
            val n = ne(ted, v(smazany))
            assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, n.duvod)
            assertEquals(smazany + 1L, n.mez)
            assertEquals(false, n.potvrditLze)
        }
        assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, ne(ted, v(2026)).duvod)
        ok(ted + rok, v(2027))
    }

    @Test
    fun pravidlo3PredPoslednimZaznamemSToleranci() {
        ok(ted, vstupy(posledniCasDb = ted + 300))
        val v = ne(ted, vstupy(posledniCasDb = ted + 301))
        assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, v.duvod)
        assertTrue(v.potvrditLze)
        assertEquals(ted + 1, v.mez)
    }

    /** Oponent 5: jen ověřený čas FS; neověřený (budoucí `dat_prij`) do vstupu vůbec nevstoupí (dotaz ±600 s). */
    @Test
    fun pravidlo4PredCasemFs() {
        ok(ted, vstupy(datPrij = ted + 300))
        assertEquals(DuvodNeverohodnehoCasu.PRED_CASEM_FS, ne(ted, vstupy(datPrij = ted + 301)).duvod)
        assertEquals(DuvodNeverohodnehoCasu.PRED_CASEM_FS, ne(ted, vstupy(casFs = ted + 3_600)).duvod)
        assertEquals(false, ne(ted, vstupy(casFs = ted + 3_600)).potvrditLze)
        // PLAYGROUND bez trezoru: čas FS z trezoru se nepoužije, ověřený dat_prij ano
        ok(ted, vstupy(prostredi = pg, casFs = ted + 3_600))
        assertEquals(DuvodNeverohodnehoCasu.PRED_CASEM_FS, ne(ted, vstupy(prostredi = pg, datPrij = ted + 999)).duvod)
    }

    /** Kontrolor 1 (vypuštěné `ROK_ZA_CASEM_FS`): pauza > 1 rok po posledním čase FS a záznamu → prodej projde. */
    @Test
    fun pauzaDelsiNezRokProjde() {
        val ok = ok(ted + 2 * rok, vstupy(posledniCasDb = ted, rokyVlastni = 2027, datPrij = ted, casFs = ted))
        assertEquals(emptySet(), ok.odlehleRoky)
    }

    @Test
    fun pravidlo5PotvrzenyRokZTriZdroju() {
        // rok 2028 z vlastních čísel → lze potvrdit
        ne(ted, vstupy(rokyVlastni = 2028)).let {
            assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, it.duvod)
            assertTrue(it.potvrditLze)
            assertEquals(2028L, it.mez)
        }
        // z odložených DB → nelze
        assertEquals(false, ne(ted, vstupy(rokOdl = 2028)).potvrditLze)
        // z trezoru (≥ 2 různá Z v roce) → nelze
        val dveZ = listOf(StavRady(2028, 1, 5), StavRady(2028, 2, 1))
        assertEquals(false, ne(ted, vstupy(stavy = dveZ)).potvrditLze)
        // vlastní i jiný zdroj se stejným rokem → nelze (R neplyne jen z vlastních)
        assertEquals(false, ne(ted, vstupy(rokyVlastni = 2028, rokOdl = 2028)).potvrditLze)
        // vlastní 2029 nad odloženými 2028 → lze
        assertTrue(ne(ted, vstupy(rokyVlastni = 2029, rokOdl = 2028)).potvrditLze)
        // PLAYGROUND: trezor se nepoužije
        ok(ted, vstupy(prostredi = pg, stavy = dveZ))
    }

    /** Oponent S1: rok odložených DB nad rok(teď) + 1 (vadná DB s 2099) nic nepotvrzuje – prodej nestojí natrvalo. */
    @Test
    fun rokOdlozenychNadPristimRokemSeIgnoruje() {
        ok(ted, vstupy(rokOdl = 2099))
        ok(ted, vstupy(rokOdl = 2029))
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, ne(ted, vstupy(rokOdl = 2028)).duvod)
    }

    /** Osamělý rok v trezoru (jedno Z) → jen varování ODCHYLKA_CASU, prodej pokračuje (docs/24 6.2). */
    @Test
    fun osamelyRokJeOdlehly() {
        val v = ok(ted, vstupy(stavy = listOf(StavRady(2030, 1, 1), StavRady(2027, 1, 9), StavRady(2026, 2, 3))))
        assertEquals(setOf(2030), v.odlehleRoky)
    }

    @Test
    fun pravidlo6OveritDatumJenProdukce() {
        ne(ted, vstupy(evidencePrazdna = true, datumOvereno = false)).let {
            assertEquals(DuvodNeverohodnehoCasu.OVERIT_DATUM, it.duvod)
            assertTrue(it.potvrditLze)
        }
        ok(ted, vstupy(evidencePrazdna = true, datumOvereno = true))
        ok(ted, vstupy(evidencePrazdna = false, datumOvereno = false))
        ok(ted, vstupy(prostredi = pg, evidencePrazdna = true, datumOvereno = false))
    }

    /** Pořadí: první zásah rozhoduje (1 → 2 → 3 → 4 → 5 → 6). */
    @Test
    fun poradiPravidel() {
        val vse = vstupy(
            posledniCasDb = ted + 10_000,
            rokyVlastni = 2030,
            datPrij = ted + 10_000,
            evidencePrazdna = true,
            datumOvereno = false,
        )
        assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, ne(ted, vse).duvod)
        val bez3 = vstupy(rokyVlastni = 2030, datPrij = ted + 10_000, evidencePrazdna = true, datumOvereno = false)
        assertEquals(DuvodNeverohodnehoCasu.PRED_CASEM_FS, ne(ted, bez3).duvod)
        val bez4 = vstupy(rokyVlastni = 2030, evidencePrazdna = true, datumOvereno = false)
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, ne(ted, bez4).duvod)
        assertEquals(DuvodNeverohodnehoCasu.PRED_VERZI_APLIKACE, ne(KontrolaHodin.MIN_CAS_KODU_S - 1, vse).duvod)
    }

    @Test
    fun predMinimalnimDatemJenVarovani() {
        val pred = EetFormat.parseDateTime("2026-12-31T23:59:59+01:00")!!
        assertTrue(ok(pred, vstupy()).predMinimalnimDatem)
        assertEquals(false, ok(KontrolaHodin.MIN_DATUM_PRODUKCE_S, vstupy()).predMinimalnimDatem)
        assertEquals(false, ok(pred, vstupy(prostredi = pg)).predMinimalnimDatem)
    }
}
