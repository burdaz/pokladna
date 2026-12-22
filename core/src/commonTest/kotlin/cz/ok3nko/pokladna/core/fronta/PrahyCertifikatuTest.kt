@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.konfigurace.FakeSpravaKlicu
import cz.ok3nko.pokladna.core.konfigurace.InfoCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.t
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/49 kap. 2 a 7: prahy a pásmo certifikátu ve [StavFronty]. */
class PrahyCertifikatuTest {
    private val ref = 1_800_000_000L
    private val den = 86_400L

    private suspend fun cz.ok3nko.pokladna.core.PokladnaCore.stav(): StavFronty {
        realne { frontaImpl.prepocitejStav() }
        return fronta.stav.value
    }

    private fun certifikat(platnyOd: Long, platnyDo: Long): (cz.ok3nko.pokladna.core.db.TestDb) -> Unit = { t ->
        t.vlozCertifikat(
            t.certifikatRadek(aktivni = true) + mapOf("platny_od" to "$platnyOd", "platny_do" to "$platnyDo"),
        )
    }

    @Test
    fun hranicePatriDoPrisnejsihoPasma() {
        fun p(zbyva: Long) = PrahyCertifikatu.pasmo(ref + zbyva, ref)
        assertNull(p(30 * den + 1))
        assertEquals(PasmoCertifikatu.BRZY, p(30 * den))
        assertEquals(PasmoCertifikatu.BRZY, p(30 * den - 1))
        assertEquals(PasmoCertifikatu.BRZY, p(7 * den + 1))
        assertEquals(PasmoCertifikatu.VELMI_BRZY, p(7 * den))
        assertEquals(PasmoCertifikatu.VELMI_BRZY, p(7 * den - 1))
        assertEquals(PasmoCertifikatu.VELMI_BRZY, p(601))
        assertEquals(PasmoCertifikatu.NEPOUZITELNY, p(600))
        assertEquals(PasmoCertifikatu.NEPOUZITELNY, p(599))
        assertEquals(PasmoCertifikatu.NEPOUZITELNY, p(-400 * den))
    }

    /** Přepočet po posunu hodin změní pásmo, nic neodešle. */
    @Test
    fun pasmoVeStavuFronty() = sCore { a ->
        val f = FrontaTest(a)
        val konec = f.hodiny.cas + 40 * den
        val c = f.otevri(trzeb = 1, cert = false, priprava = certifikat(1_700_000_000, konec))
        assertNull(c.stav().konecCertifikatu)
        f.hodiny.cas = konec - 30 * den
        assertEquals(KonecCertifikatu(PasmoCertifikatu.BRZY, konec), c.stav().konecCertifikatu)
        f.hodiny.cas = konec - 7 * den
        assertEquals(KonecCertifikatu(PasmoCertifikatu.VELMI_BRZY, konec), c.stav().konecCertifikatu)
        f.hodiny.cas = konec - 601
        val pred = c.stav()
        assertEquals(PasmoCertifikatu.VELMI_BRZY, pred.konecCertifikatu?.pasmo)
        assertTrue(Blokace.CERT_NEPOUZITELNY !in pred.blokace)
        f.hodiny.cas = konec - 600
        val po = c.stav()
        assertEquals(PasmoCertifikatu.NEPOUZITELNY, po.konecCertifikatu?.pasmo)
        assertTrue(Blokace.CERT_NEPOUZITELNY in po.blokace, "NEPOUZITELNY vždy znamená blokaci")
        assertEquals(emptyList(), f.odesilac.odeslane.load())
    }

    /** Ověřený `dat_prij` posune `tedRef` i při hodinách pozadu. */
    @Test
    fun pasmoPodleCasuFsPriHodinachPozadu() = sCore { a ->
        val f = FrontaTest(a)
        val konec = f.hodiny.cas + 20 * den
        val c = f.otevri(trzeb = 0, cert = false, priprava = certifikat(1_700_000_000, konec))
        f.hodiny.cas -= 30 * den
        assertNull(c.stav().konecCertifikatu)
        val t = c.t()
        t.potvrd(t.trzba(), odchylkaCasuS = 0)
        assertEquals(PasmoCertifikatu.BRZY, c.stav().konecCertifikatu?.pasmo)
        assertEquals(PasmoCertifikatu.BRZY, c.aktivniPasmo())
    }

    /** Obrazovka Certifikát nečeká na přepočet fronty. */
    @Test
    fun aktivniMaPasmoPredPrvnimPrepoctem() = sCore { a ->
        val f = FrontaTest(a)
        val konec = f.hodiny.cas + 7 * den
        val c = f.otevri(
            trzeb = 0,
            cert = false,
            nastaveni = NastaveniFronty(pasivni = true),
            priprava = certifikat(1_700_000_000, konec),
        )
        assertEquals(false, c.fronta.stav.value.prepocteno)
        assertEquals(PasmoCertifikatu.VELMI_BRZY, c.aktivniPasmo())
    }

    private suspend fun cz.ok3nko.pokladna.core.PokladnaCore.aktivniPasmo(): PasmoCertifikatu? {
        val v = realne { spravaCertifikatu(FakeSpravaKlicu()).aktivni() }
        return assertIs<ProdejVysledek.Ok<InfoCertifikatu?>>(v).hodnota?.pasmo
    }

    /** Blokace z jiného důvodu (bez certifikátu, `platny_od` v budoucnu) pásmo `NEPOUZITELNY` nedává. */
    @Test
    fun blokaceBezKoncePlatnosti() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, cert = false)
        assertEquals(VysledekDavky.Blokovano(Blokace.CERT_NEPOUZITELNY), realne { c.fronta.zpracuj(Spoustec.PLAN) })
        val s = c.stav()
        assertTrue(Blokace.CERT_NEPOUZITELNY in s.blokace)
        assertNull(s.konecCertifikatu)
    }

    @Test
    fun platnyOdVBudoucnuBezPasma() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val c = f.otevri(trzeb = 1, cert = false, priprava = certifikat(od, 1_900_000_000))
        val s = c.stav()
        assertTrue(Blokace.CERT_NEPOUZITELNY in s.blokace)
        assertNull(s.konecCertifikatu)
    }

    /** `platny_od` v budoucnu s koncem do 30 dnů: pásmo i blokace zároveň, přednost řeší UI (docs/49 kap. 2.2). */
    @Test
    fun platnyOdVBudoucnuSBlizkymKoncem() = sCore { a ->
        val f = FrontaTest(a)
        val od = f.hodiny.cas + 7_200
        val konec = f.hodiny.cas + 20 * den
        val c = f.otevri(trzeb = 1, cert = false, priprava = certifikat(od, konec))
        val s = c.stav()
        assertTrue(Blokace.CERT_NEPOUZITELNY in s.blokace)
        assertEquals(KonecCertifikatu(PasmoCertifikatu.BRZY, konec), s.konecCertifikatu)
    }

    /** Už jednou odeslaná čekající tržba: přepočet po posunu hodin změní pásmo, znovu ji neodešle. */
    @Test
    fun prepocetPoPosunuHodinNezvysiPocetOdeslani() = sCore { a ->
        val f = FrontaTest(a)
        f.odesilac.skript(docasna(8))
        val konec = f.hodiny.cas + 30 * den + 10
        val c = f.otevri(trzeb = 1, cert = false, priprava = certifikat(1_700_000_000, konec))
        realne { c.fronta.zpracuj(Spoustec.PLAN) }
        assertEquals(1, f.odesilac.pocet)
        assertNull(c.stav().konecCertifikatu)
        f.hodiny.cas += 10 // pásmo se mění, backoff tržby (≥ 1 min) ještě neuplynul
        assertEquals(PasmoCertifikatu.BRZY, c.stav().konecCertifikatu?.pasmo)
        assertEquals(1, c.stav().cekajici)
        assertEquals(1, f.odesilac.pocet)
    }

    /** `aktivni()` nečte trezor (docs/49 kap. 2.1): ani v PRODUKCI, kde čtení trezoru selhává. */
    @Test
    fun aktivniNecekaNaTrezor() = sCore { a ->
        val f = FrontaTest(a, EetEnvironment.PRODUKCE)
        val konec = f.hodiny.cas + 20 * den
        val c = f.otevri(
            trzeb = 0,
            cert = false,
            nastaveni = NastaveniFronty(pasivni = true),
            priprava = certifikat(1_700_000_000, konec),
        )
        val trezor = f.o.trezor
        trezor.stavyVysledek = Trezor.Nedostupny(1)
        trezor.casFsVysledek = Trezor.Nedostupny(1)
        val pred = trezor.cteniStavu to trezor.cteniCasuFs
        assertEquals(PasmoCertifikatu.BRZY, c.aktivniPasmo())
        assertEquals(pred, trezor.cteniStavu to trezor.cteniCasuFs)
    }

    /** Čas FS už načtený z trezoru do paměti se pro pásmo použije i při hodinách pozadu. */
    @Test
    fun aktivniBereNactenyCasFs() = sCore { a ->
        val f = FrontaTest(a, EetEnvironment.PRODUKCE)
        val konec = f.hodiny.cas + 20 * den
        val c = f.otevri(
            trzeb = 0,
            cert = false,
            nastaveni = NastaveniFronty(pasivni = true),
            priprava = certifikat(1_700_000_000, konec),
        )
        f.hodiny.cas -= 30 * den // podle hodin telefonu zbývá 50 dnů
        assertNull(c.aktivniPasmo())
        realne { c.stavRady.nactiJednou() }
        assertEquals(PasmoCertifikatu.BRZY, c.aktivniPasmo())
    }
}
