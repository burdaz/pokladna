package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * docs/29 kap. 1.1, 1.4, 3.1, 4.2 (tester): hranice mezí přes celý řetězec `zmer` → `vyhodnot` s nejistotou z trvání
 * požadavku (ne jen nad hotovými čísly), vazba labelu pravidla 4 na `jisteDo300`, hranice platnosti potvrzení 2a.
 */
class HraniceCasuTest {
    private val prod = HlidaniCasuZaklad({ _, _ -> }, null, PRODUKCE)
    private val pg = HlidaniCasuZaklad({ _, _ -> }, null, PLAYGROUND)
    private val kontext = KontextCasu(null, uzVyhodnoceno = false)

    /** Měření s hodinami napřed o [napredS] (záporné = pozadu); FS přijal na začátku požadavku. */
    private fun z(h: HlidaniCasuZaklad, napredS: Long, trvaniMs: Long, prostredi: cz.ok3nko.eet.api.EetEnvironment) =
        h.vyhodnot(
            prijeti(
                prostredi = prostredi,
                datPrij = TED - napredS,
                trvaniMs = trvaniMs,
                tedOdpovedi = TED + trvaniMs / 1000,
            ),
            kontext,
        )

    private fun pl(z: ZaverCasu) = z.mereni as Mereni.Platne

    // ---------------------------------------------------------------- nejistota měření (kap. 1.1)

    /**
     * Hodiny napřed: FS přijal kdykoli během požadavku, takže střed i nejistota rostou s trváním stejně a dolní mez
     * `|o| − n` na trvání nezávisí (601 s je ještě `VAROVANI`, 602 s `KRITICKE` i při 22 s).
     */
    @Test
    fun hodinyNapredDolniMezNezavisiNaTrvani() {
        for (t in listOf(0L, 2_000L, 21_998L, 22_000L)) {
            val m601 = pl(z(pg, 601, t, PLAYGROUND))
            assertEquals(600_000, VypocetCasu.dolniMez(m601.odchylkaMs, m601.nejistotaMs), "t=$t")
            assertEquals(PasmoCasu.VAROVANI, z(pg, 601, t, PLAYGROUND).pasmo, "t=$t")
            assertEquals(PasmoCasu.KRITICKE, z(pg, 602, t, PLAYGROUND).pasmo, "t=$t")
        }
    }

    /** Hodiny pozadu: nejistota z trvání se odečte dvakrát (|o| − n = X·1 000 − 2·trvání/2 − 1 000). */
    @Test
    fun hodinyPozaduNejistotaPosouvaHraniciKriticke() {
        // trvání 22 000 ms: |o| = 623 000 − 11 000, n = 12 000 → dolní mez 600 000 → ještě ne KRITICKE ani 2a
        val m = pl(z(pg, -623, 22_000, PLAYGROUND))
        assertEquals(-612_000, m.odchylkaMs)
        assertEquals(12_000, m.nejistotaMs)
        assertEquals(PasmoCasu.VAROVANI, z(pg, -623, 22_000, PLAYGROUND).pasmo)
        assertFalse(VypocetCasu.jisteNad600(m.odchylkaMs, m.nejistotaMs))
        // trvání 21 998 ms (polovina 10 999): dolní mez 600 002 → KRITICKE
        val m2 = pl(z(pg, -623, 21_998, PLAYGROUND))
        assertEquals(600_002, VypocetCasu.dolniMez(m2.odchylkaMs, m2.nejistotaMs))
        assertEquals(PasmoCasu.KRITICKE, z(pg, -623, 21_998, PLAYGROUND).pasmo)
        // bez trvání stačí 602 s
        assertEquals(PasmoCasu.KRITICKE, z(pg, -602, 0, PLAYGROUND).pasmo)
        assertEquals(PasmoCasu.VAROVANI, z(pg, -601, 0, PLAYGROUND).pasmo)
    }

    /** `casFs` (PRODUKCE): |o| + n ≤ 300 000 i s nejistotou z trvání; napřed se trvání počítá 2×, pozadu ne. */
    @Test
    fun casFsHraniceSNejistotou() {
        // napřed, trvání 22 000: |o| + n = X·1 000 + 11 000 + 12 000
        assertTrue(z(prod, 277, 22_000, PRODUKCE).ulozitCasFs) // 300 000
        assertFalse(z(prod, 278, 22_000, PRODUKCE).ulozitCasFs) // 301 000
        // bez trvání: 299 s → 300 000, 300 s → 301 000
        assertTrue(z(prod, 299, 0, PRODUKCE).ulozitCasFs)
        assertFalse(z(prod, 300, 0, PRODUKCE).ulozitCasFs)
        // pozadu: |o| + n = X·1 000 − 11 000 + 12 000 – trvání se vyruší
        assertTrue(z(prod, -299, 22_000, PRODUKCE).ulozitCasFs)
        assertFalse(z(prod, -300, 22_000, PRODUKCE).ulozitCasFs)
        // hodiny pozadu −590 s: ověřený čas FS se nezapíše (jinak by pravidlo 4 blokovalo, dohoda s PR 6)
        assertFalse(z(prod, -590, 0, PRODUKCE).ulozitCasFs)
    }

    /**
     * Label `datPrijOvereny` (pravidlo 4) bere `|odchylka_casu_s| ≤ 287`; musí být podmnožinou `jisteDo300` pro
     * jakékoli přípustné trvání (nejistota se neukládá). Opačně to neplatí (konzervativně).
     */
    @Test
    fun labelPravidla4JePodmnozinouJisteDo300() {
        for (t in 0L..VypocetCasu.MAX_TRVANI_MS step 250) {
            for (x in -320L..320L) {
                val zz = z(pg, x, t, PLAYGROUND)
                val m = pl(zz)
                val s = assertNotNull(zz.odchylkaPokusuS)
                if (abs(s) <= VypocetCasu.MEZ_DB_S) {
                    assertTrue(VypocetCasu.jisteDo300(m.odchylkaMs, m.nejistotaMs), "x=$x t=$t s=$s")
                }
            }
        }
        // a jedna hodnota, kde měření je jisté, ale label konzervativně ne (288 s po zaokrouhlení)
        val zz = z(prod, 277, 22_000, PRODUKCE)
        assertTrue(zz.ulozitCasFs)
        assertEquals(288L, zz.odchylkaPokusuS)
    }

    /** `odchylka_casu_s` se zaokrouhluje polovinou od nuly (do labelu jde zaokrouhlená hodnota). */
    @Test
    fun odchylkaPokusuSZaokrouhleni() {
        // napřed 287 s, trvání 1 000 → o = 287 500 → 288 (mimo label)
        assertEquals(288L, z(pg, 287, 1_000, PLAYGROUND).odchylkaPokusuS)
        assertEquals(287L, z(pg, 287, 998, PLAYGROUND).odchylkaPokusuS)
        // pozadu −288 s, trvání 1 000 → o = −287 500 → −288
        assertEquals(-288L, z(pg, -288, 1_000, PLAYGROUND).odchylkaPokusuS)
        assertEquals(-287L, z(pg, -288, 1_002, PLAYGROUND).odchylkaPokusuS)
    }

    // ---------------------------------------------------------------- potvrzení 2a (kap. 4.2)

    private val tP = TED
    private val pot = PotvrzeniOdchylky(id = 1, tS = tP, odchylkaMs = 900_000, spotrebovano = false)
    private fun odhad(o: Long, n: Long = 1_500) = OdhadFs(o, n, zivy = true, kotvaPokusId = 1, kotvaZTohotoBehu = true)

    @Test
    fun potvrzeniToleranceDvouMinutPlusNejistota() {
        // |o_teď − o_P| ≤ 120 000 + n
        assertTrue(VypocetCasu.potvrzena(pot, tP, odhad(900_000 + 121_500)))
        assertFalse(VypocetCasu.potvrzena(pot, tP, odhad(900_000 + 121_501)))
        assertTrue(VypocetCasu.potvrzena(pot, tP, odhad(900_000 - 121_500)))
        assertFalse(VypocetCasu.potvrzena(pot, tP, odhad(900_000 - 121_501)))
        // větší nejistota toleranci rozšíří
        assertTrue(VypocetCasu.potvrzena(pot, tP, odhad(900_000 + 130_000, n = 10_000)))
        // opačné znaménko (hodiny pozadu) tutéž odchylku nepotvrzuje
        assertFalse(VypocetCasu.potvrzena(pot, tP, odhad(-900_000)))
    }

    @Test
    fun potvrzeniPlatnostNejvys24hANeDozadu() {
        assertTrue(VypocetCasu.potvrzena(pot, tP, odhad(900_000)))
        assertTrue(VypocetCasu.potvrzena(pot, tP + 86_400, odhad(900_000)))
        assertFalse(VypocetCasu.potvrzena(pot, tP + 86_401, odhad(900_000)))
        assertFalse(VypocetCasu.potvrzena(pot, tP - 1, odhad(900_000)))
        // posun hodin dopředu platnost jen zkrátí: +100 s napřed je pořád v toleranci, ale 24 h vyprší o 100 s dřív
        assertTrue(VypocetCasu.potvrzena(pot, tP + 86_300, odhad(1_000_000)))
        assertFalse(VypocetCasu.potvrzena(pot, tP + 86_401, odhad(1_000_000)))
    }

    @Test
    fun potvrzeniBezOdhaduSpotrebovaneAMimoRozsahNeplati() {
        assertFalse(VypocetCasu.potvrzena(null, tP, odhad(900_000)))
        assertFalse(VypocetCasu.potvrzena(pot, tP, null))
        assertFalse(VypocetCasu.potvrzena(pot.copy(spotrebovano = true), tP, odhad(900_000)))
        // `t_P` a `ted` mimo [2020, 2100) – totální, bez přetečení
        assertFalse(VypocetCasu.potvrzena(pot.copy(tS = Long.MIN_VALUE), tP, odhad(900_000)))
        assertFalse(VypocetCasu.potvrzena(pot, Long.MAX_VALUE, odhad(900_000)))
        assertFalse(VypocetCasu.potvrzena(pot.copy(odchylkaMs = Long.MIN_VALUE), tP, odhad(Long.MAX_VALUE)))
    }

    // ---------------------------------------------------------------- paměť (kap. 2.2, 3.2)

    /** Starší měření (nižší mono, např. T5 dřívějšího požadavku dokončená později) kotvu nenahradí. */
    @Test
    fun starsiMereniKotvuNenahradi() {
        val nova = platne(odchylkaMs = 0, mono = 200_000, pokus = 2)
        val stara = platne(odchylkaMs = 900_000, mono = 150_000, pokus = 1)
        fun zaver(m: Mereni.Platne) = ZaverCasu(emptyList(), false, 0, mereni = m, pasmo = PasmoCasu.OK)
        val s = SnimekPameti().po(zaver(nova), prijeti(pokusId = 2), 0).po(zaver(stara), prijeti(pokusId = 1), 0)
        assertEquals(2, assertNotNull(s.kotva).pokusId)
        // rovnost mono: pozdější zápis vyhrává
        val stejna = platne(odchylkaMs = 5_000, mono = 200_000, pokus = 3)
        assertEquals(3, assertNotNull(s.po(zaver(stejna), prijeti(pokusId = 3), 0).kotva).pokusId)
    }

    /** Zahozené měření kotvu ani pásmo nemění; `OPAKOVANI` řadu zahození nepřeruší ani nezapočte. */
    @Test
    fun zahozeneMereniNemeniKotvuAniPasmo() {
        val k = platne(odchylkaMs = 0, mono = 100_000)
        var s = SnimekPameti().po(ZaverCasu(emptyList(), false, 0, mereni = k, pasmo = PasmoCasu.OK), prijeti(), 0)
        for (d in DuvodZahozeni.entries) {
            val pred = s
            s = s.po(ZaverCasu(emptyList(), false, null, mereni = Mereni.Zahozene(d)), prijeti(), 0)
            assertEquals(pred.kotva, s.kotva, "$d")
            assertEquals(PasmoCasu.OK, s.pasmo, "$d")
            assertEquals(pred.posledniMereni, s.posledniMereni, "$d")
        }
        fun zahoz(d: DuvodZahozeni) = ZaverCasu(emptyList(), false, null, mereni = Mereni.Zahozene(d))
        val z1 = SnimekPameti().po(zahoz(DuvodZahozeni.TRVANI), prijeti(), 0)
        val z2 = z1.po(zahoz(DuvodZahozeni.OPAKOVANI), prijeti(), 0)
        assertEquals(1, z2.zahozeniPocet)
        assertEquals(DuvodZahozeni.TRVANI, z2.zahozeniDuvod)
    }

    /** Potvrzení 2a nespotřebuje zahozené měření ani `KRITICKE`; spotřebuje `OK`/`VAROVANI` a `mono=NESPOLEHLIVE`. */
    @Test
    fun spotrebaPotvrzeniVPameti() {
        val s0 = SnimekPameti(potvrzeni = pot)
        fun po(z: ZaverCasu) = assertNotNull(s0.po(z, prijeti(), 0).potvrzeni).spotrebovano
        assertFalse(po(ZaverCasu(emptyList(), false, null, mereni = Mereni.Zahozene(DuvodZahozeni.OPAKOVANI))))
        assertFalse(po(ZaverCasu(emptyList(), false, null, mereni = Mereni.Zahozene(DuvodZahozeni.PODPIS))))
        assertFalse(po(ZaverCasu(emptyList(), false, 900, mereni = platne(900_000), pasmo = PasmoCasu.KRITICKE)))
        assertTrue(po(ZaverCasu(emptyList(), false, 0, mereni = platne(0), pasmo = PasmoCasu.OK)))
        assertTrue(po(ZaverCasu(emptyList(), false, 300, mereni = platne(300_000), pasmo = PasmoCasu.VAROVANI)))
        val mono = ZaverCasu(
            emptyList(),
            false,
            900,
            mereni = platne(900_000),
            pasmo = PasmoCasu.KRITICKE,
            monoNespolehlive = true,
        )
        assertTrue(po(mono))
    }
}
