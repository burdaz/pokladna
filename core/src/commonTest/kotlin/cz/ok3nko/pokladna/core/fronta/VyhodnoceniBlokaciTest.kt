package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavPokusu
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/28 kap. 5.1: tabulka blokací – čistá funkce nad snímkem (vznik, uvolnění, verze, N14, řez certifikátu). */
class VyhodnoceniBlokaciTest {
    private val ted = 2_000_000_000L
    private val cert = CertifikatStav(1, ted - 1000, ted + 100_000)
    private val verze = 7

    private fun rel(
        id: Long,
        stav: StavPokusu,
        duvod: DuvodPokusu? = null,
        kod: Int? = null,
        cert: Long = 1,
        uk: Long = ted -
            10,
    ) = RelevantniPokus(id, stav, duvod, kod, cert, 100 + id, uk)

    private fun pos(
        id: Long,
        duvod: DuvodPokusu,
        s: Spoustec = Spoustec.PRODEJ,
        stav: StavPokusu = StavPokusu.LOKALNI_CHYBA,
    ) = PosledniPokus(id, stav, duvod, s, ted - 100 + id)

    private fun audit(b: Blokace, pokus: Long, zdroj: AuditFronty.Zdroj = AuditFronty.Zdroj.POKUS, v: Int = verze) =
        AuditBlokace(b, zdroj.name, pokus, v)

    private fun snimek(
        rel: List<RelevantniPokus> = emptyList(),
        pos: List<PosledniPokus> = emptyList(),
        audity: List<AuditBlokace> = emptyList(),
        maxPrijato: Long = 0,
        c: CertifikatStav? = cert,
        eicTrzby: String? = "CZ1212121218",
        politika: Blokace? = null,
    ) = SnimekBlokaci(0, rel, pos, audity, maxPrijato, c, "CZ1212121218", eicTrzby, politika)

    private fun b(s: SnimekBlokaci, t: Long = ted) = VyhodnoceniBlokaci.vyhodnot(s, t, t, verze)

    @Test
    fun bezBlokace() = assertEquals(emptySet(), b(snimek()).blokace)

    @Test
    fun politikaACertifikat() {
        assertEquals(setOf(Blokace.PROSTREDI_NEPOVOLENO), b(snimek(politika = Blokace.PROSTREDI_NEPOVOLENO)).blokace)
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY), b(snimek(c = null)).blokace)
        // N15: platny_do ≤ tedRef + 600 → nepoužitelný; o sekundu víc projde
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY), b(snimek(c = CertifikatStav(1, 0, ted + 600))).blokace)
        assertEquals(emptySet(), b(snimek(c = CertifikatStav(1, 0, ted + 601))).blokace)
        // ještě neplatný
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY), b(snimek(c = CertifikatStav(1, ted + 1, ted + 100_000))).blokace)
    }

    /** Q-4b-2 A: `cekaNaPlatnostOd` jen tehdy, když `CERT_NEPOUZITELNY` zakládá výhradně `platny_od > ted`. */
    @Test
    fun cekaNaPlatnostOd() {
        assertEquals(ted + 7_200, b(snimek(c = CertifikatStav(1, ted + 7_200, ted + 100_000))).cekaNaPlatnostOd)
        // platný certifikát, bez certifikátu, nebo končící (platny_do ≤ tedRef + 600) → nic k plánování
        assertEquals(null, b(snimek()).cekaNaPlatnostOd)
        assertEquals(null, b(snimek(c = CertifikatStav(1, ted, ted + 100_000))).cekaNaPlatnostOd)
        assertEquals(null, b(snimek(c = null)).cekaNaPlatnostOd)
        assertEquals(null, b(snimek(c = CertifikatStav(1, ted + 1, ted + 600))).cekaNaPlatnostOd)
        // proti hodinám telefonu (ted), ne tedRef
        val s = snimek(c = CertifikatStav(1, ted + 10, ted + 100_000))
        assertEquals(ted + 10, VyhodnoceniBlokaci.vyhodnot(s, ted, ted + 20, verze).cekaNaPlatnostOd)
    }

    @Test
    fun podpisZR1JenSAktivnimCertifikatem() {
        val s = snimek(rel = listOf(rel(5, StavPokusu.LOKALNI_CHYBA, DuvodPokusu.KLIC_CHYBI)))
        assertEquals(setOf(Blokace.PODPIS), b(s).blokace)
        // změna certifikátu uvolní (řez certifikátu)
        val jiny = snimek(rel = listOf(rel(5, StavPokusu.LOKALNI_CHYBA, DuvodPokusu.PODPIS, cert = 2)))
        assertEquals(emptySet(), b(jiny).blokace)
        assertTrue(VyhodnoceniBlokaci.platiProAktivniCertifikat(5, 1, 1, 0))
        assertFalse(VyhodnoceniBlokaci.platiProAktivniCertifikat(5, 1, 2, 0))
        assertFalse(VyhodnoceniBlokaci.platiProAktivniCertifikat(5, 1, null, 0))
        // řez: pokus s id ≤ řez neplatí (docs/31 5.7)
        assertFalse(VyhodnoceniBlokaci.platiProAktivniCertifikat(5, 1, 1, 5))
        assertTrue(VyhodnoceniBlokaci.platiProAktivniCertifikat(6, 1, 1, 5))
    }

    /** docs/31 5.7 body 3–5: řez aktivace (kód 4) a klíče (PODPIS ze všech zdrojů); EIC, SYSTEMOVA beze změny. */
    @Test
    fun rezCertifikatu() {
        val kod4 = listOf(rel(5, StavPokusu.ODMITNUTO, kod = 4))
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), b(snimek(rel = kod4)).blokace)
        assertEquals(emptySet(), b(snimek(rel = kod4).sRezem(aktivace = 5, klic = 5)).blokace)
        // řez klíče kód 4 neuvolní
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), b(snimek(rel = kod4).sRezem(aktivace = 0, klic = 9)).blokace)
        val klic = listOf(rel(5, StavPokusu.LOKALNI_CHYBA, DuvodPokusu.KLIC_CHYBI))
        assertEquals(emptySet(), b(snimek(rel = klic).sRezem(aktivace = 0, klic = 5)).blokace)
        assertEquals(setOf(Blokace.PODPIS), b(snimek(rel = klic).sRezem(aktivace = 0, klic = 4)).blokace)
        // D-f a 6× ZASTARALA jen z pokusů po řezu klíče
        val df = listOf(pos(2, DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY), pos(1, DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY))
        assertEquals(emptySet(), b(snimek(pos = df).sRezem(0, 1)).blokace)
        val z6 = (6L downTo 1L).map { pos(it, DuvodPokusu.ZASTARALA) }
        assertEquals(emptySet(), b(snimek(pos = z6).sRezem(0, 3)).blokace)
        // EIC a SYSTEMOVA řez certifikátu nemění
        val eic = listOf(rel(5, StavPokusu.ODMITNUTO, kod = 6))
        assertEquals(setOf(Blokace.EIC), b(snimek(rel = eic).sRezem(9, 9)).blokace)
        val sys = listOf(rel(4, StavPokusu.ODMITNUTO, kod = 3), rel(3, StavPokusu.ODMITNUTO, kod = 3))
        val a = listOf(audit(Blokace.SYSTEMOVA, 4))
        assertEquals(setOf(Blokace.SYSTEMOVA), b(snimek(rel = sys, audity = a).sRezem(9, 9)).blokace)
    }

    @Test
    fun rezZAudituFailClosed() {
        assertEquals(12L, VyhodnoceniBlokaci.rezZAuditu("id=1;predchozi=-;zmena=NOVY;pokus=12"))
        assertEquals(0L, VyhodnoceniBlokaci.rezZAuditu("id=1;pokus=-5"))
        assertEquals(0L, VyhodnoceniBlokaci.rezZAuditu("id=1;pokus=+5"))
        assertEquals(0L, VyhodnoceniBlokaci.rezZAuditu("id=1;pokus=1e3"))
        assertEquals(0L, VyhodnoceniBlokaci.rezZAuditu("id=1;pokus=1234567890123456789"))
        assertEquals(0L, VyhodnoceniBlokaci.rezZAuditu("id=1"))
        assertEquals(0L, VyhodnoceniBlokaci.rezZAuditu(null))
    }

    private fun SnimekBlokaci.sRezem(aktivace: Long, klic: Long) = SnimekBlokaci(
        rez, relevantni, posledni, audity, maxPrijato, certifikat, eicPokladny, eicR1, politika, aktivace, klic,
    )

    @Test
    fun n14AutomatickyPokus() {
        val uk = ted - 100
        val s = snimek(rel = listOf(rel(5, StavPokusu.LOKALNI_CHYBA, DuvodPokusu.KLIC_CHYBI, uk = uk)))
        assertFalse(b(s).automatickyPokusPovolen)
        assertEquals(uk, b(s).podpisOd)
        assertFalse(b(s, uk + 899).automatickyPokusPovolen)
        assertTrue(b(s, uk + 900).automatickyPokusPovolen)
        assertTrue(b(s, uk + 900).automat)
        // hodiny zpět (ted < t) = lhůta uplynula (bz 9)
        assertTrue(b(s, uk - 5000).automatickyPokusPovolen)
        // s jinou blokací automat ne
        val s2 = snimek(rel = listOf(rel(5, StavPokusu.LOKALNI_CHYBA, DuvodPokusu.KLIC_CHYBI, uk = uk)), c = null)
        assertFalse(b(s2, uk + 1000).automat)
    }

    @Test
    fun dfASmyckaZastarala() {
        val df =
            snimek(
                pos = listOf(
                    pos(2, DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY),
                    pos(1, DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY, Spoustec.RUCNE),
                ),
            )
        assertEquals(setOf(Blokace.PODPIS), b(df).blokace)
        // spouštěč z pozadí D-f nezakládá
        val pozadi =
            snimek(
                pos = listOf(
                    pos(2, DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY, Spoustec.PLAN),
                    pos(1, DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY),
                ),
            )
        assertEquals(emptySet(), b(pozadi).blokace)
        val z5 = snimek(pos = (5L downTo 1L).map { pos(it, DuvodPokusu.ZASTARALA) })
        assertEquals(emptySet(), b(z5).blokace)
        val z6 = snimek(pos = (6L downTo 1L).map { pos(it, DuvodPokusu.ZASTARALA) })
        assertEquals(setOf(Blokace.PODPIS), b(z6).blokace)
    }

    @Test
    fun certifikatOdmitnutAEic() {
        assertEquals(
            setOf(Blokace.CERTIFIKAT_ODMITNUT),
            b(snimek(rel = listOf(rel(3, StavPokusu.ODMITNUTO, kod = 4)))).blokace,
        )
        assertEquals(emptySet(), b(snimek(rel = listOf(rel(3, StavPokusu.ODMITNUTO, kod = 4, cert = 9)))).blokace)
        assertEquals(setOf(Blokace.EIC), b(snimek(rel = listOf(rel(3, StavPokusu.ODMITNUTO, kod = 6)))).blokace)
        // změna EIČ uvolní
        assertEquals(
            emptySet(),
            b(snimek(rel = listOf(rel(3, StavPokusu.ODMITNUTO, kod = 6)), eicTrzby = "CZ00000019")).blokace,
        )
    }

    @Test
    fun systemovaR29AVerze() {
        val dve = listOf(rel(4, StavPokusu.ODMITNUTO, kod = 3), rel(3, StavPokusu.ODMITNUTO, kod = 3))
        // bez auditu aktuální verze neplatí (aktualizace uvolní)
        assertEquals(emptySet(), b(snimek(rel = dve)).blokace)
        assertEquals(
            setOf(Blokace.SYSTEMOVA),
            b(snimek(rel = dve, audity = listOf(audit(Blokace.SYSTEMOVA, 4)))).blokace,
        )
        assertEquals(emptySet(), b(snimek(rel = dve, audity = listOf(audit(Blokace.SYSTEMOVA, 4, v = 6)))).blokace)
        // různé kódy, jeden kód nebo kód mimo 2/3/7 → ne
        val ruzne = listOf(rel(4, StavPokusu.ODMITNUTO, kod = 3), rel(3, StavPokusu.ODMITNUTO, kod = 2))
        assertEquals(emptySet(), b(snimek(rel = ruzne, audity = listOf(audit(Blokace.SYSTEMOVA, 4)))).blokace)
        val jiny = listOf(rel(4, StavPokusu.ODMITNUTO, kod = 99), rel(3, StavPokusu.ODMITNUTO, kod = 99))
        assertEquals(null, VyhodnoceniBlokaci.zPokusu(jiny[0], jiny[1], RezCertifikatu(1, 0, 0), null, null))
        // 2× FAULT_CLIENT
        val fc = listOf(
            rel(4, StavPokusu.ODMITNUTO, DuvodPokusu.FAULT_CLIENT),
            rel(3, StavPokusu.ODMITNUTO, DuvodPokusu.FAULT_CLIENT),
        )
        assertEquals(Blokace.SYSTEMOVA, VyhodnoceniBlokaci.zPokusu(fc[0], fc[1], RezCertifikatu(1, 0, 0), null, null))
        // VELIKOST/SESTAVENI
        val vel = listOf(rel(4, StavPokusu.LOKALNI_CHYBA, DuvodPokusu.SESTAVENI))
        assertEquals(
            setOf(Blokace.SYSTEMOVA),
            b(snimek(rel = vel, audity = listOf(audit(Blokace.SYSTEMOVA, 4)))).blokace,
        )
    }

    @Test
    fun systemovaZeZapisuRusiPozdejsiPrijato() {
        val a = listOf(audit(Blokace.SYSTEMOVA, 10, AuditFronty.Zdroj.ZAPIS))
        assertEquals(setOf(Blokace.SYSTEMOVA), b(snimek(audity = a, maxPrijato = 9)).blokace)
        assertEquals(setOf(Blokace.SYSTEMOVA), b(snimek(audity = a, maxPrijato = 10)).blokace)
        assertEquals(emptySet(), b(snimek(audity = a, maxPrijato = 11)).blokace) // op 9
        val o = listOf(audit(Blokace.SYSTEMOVA, 10, AuditFronty.Zdroj.ODESLI, v = 6))
        assertEquals(emptySet(), b(snimek(audity = o)).blokace) // jiná verze
    }

    @Test
    fun odpovedProstredi() {
        val r = listOf(rel(8, StavPokusu.NEPLATNA_ODPOVED, DuvodPokusu.TEST_PRIZNAK))
        assertEquals(emptySet(), b(snimek(rel = r)).blokace)
        assertEquals(
            setOf(Blokace.ODPOVED_PROSTREDI),
            b(snimek(rel = r, audity = listOf(audit(Blokace.ODPOVED_PROSTREDI, 8)))).blokace,
        )
        // PRIJATO jako r1 ruší
        val p = listOf(rel(9, StavPokusu.PRIJATO), r[0])
        assertEquals(emptySet(), b(snimek(rel = p, audity = listOf(audit(Blokace.ODPOVED_PROSTREDI, 8)))).blokace)
    }

    @Test
    fun hlavniBlokacePodlePriority() {
        val s =
            b(
                snimek(
                    c = null,
                    politika = Blokace.PROSTREDI_NEPOVOLENO,
                    rel = listOf(rel(3, StavPokusu.ODMITNUTO, kod = 6)),
                ),
            )
        assertEquals(Blokace.PROSTREDI_NEPOVOLENO, s.hlavni)
        assertEquals(3, s.blokace.size)
    }

    @Test
    fun parsovaniAuditu() {
        val a = VyhodnoceniBlokaci.audit("blokace=SYSTEMOVA;zdroj=ZAPIS;pokus=12;verze=3")
        assertEquals(Blokace.SYSTEMOVA, a.blokace)
        assertEquals("ZAPIS", a.zdroj)
        assertEquals(12L, a.pokus)
        assertEquals(3, a.verze)
        val vadny = VyhodnoceniBlokaci.audit("blokace=NECO;pokus=x")
        assertEquals(null, vadny.blokace)
        assertEquals(null, vadny.pokus)
    }
}
