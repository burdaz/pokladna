@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.KonecCertifikatu
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** docs/49 kap. 2.2, 3.2 a 7: pruhy certifikátu a opakované chyby 8. */
class UpozorneniObsluzeTest {
    private val klid = TestovaciTovarny.stavFronty { it.copy(posledniPrijeti = 100) }
    private val brzy = KonecCertifikatu(PasmoCertifikatu.BRZY, 1_800_000_000)
    private val prosly = KonecCertifikatu(PasmoCertifikatu.NEPOUZITELNY, 1_800_000_000)

    private fun pruhy(f: StavFronty, cas: StavCasu = StavCasu.NEOVERENO) =
        pripravenostProdeje(VstupPripravenosti(ZdraviDb.OK, false, emptyList(), cas, f, true)).pruhy

    private fun fronta(f: StavFronty) = assertIs<PruhProdeje.Fronta>(pruhy(f).first())

    @Test
    fun certifikatAzZaPruhyFrontyACasu() {
        val cas = StavCasu(PasmoCasu.VAROVANI, 120, 1, true, false, false, null, emptySet())
        val p = pruhy(klid.copy(odmitnute = 1, konecCertifikatu = brzy), cas)
        assertEquals(3, p.size)
        assertIs<PruhProdeje.Fronta>(p[0])
        assertIs<PruhProdeje.CasVarovani>(p[1])
        assertEquals(PruhProdeje.Certifikat(brzy), p[2])
    }

    /** Blokace certifikátu mají přednost – i `CERT_NEPOUZITELNY` z `platny_od` v budoucnu při pásmu `BRZY`. */
    @Test
    fun blokaceCertifikatuSkryjePruhKonce() {
        for (b in listOf(Blokace.CERT_NEPOUZITELNY, Blokace.CERTIFIKAT_ODMITNUT)) {
            for (pasmo in listOf(PasmoCertifikatu.BRZY, PasmoCertifikatu.VELMI_BRZY)) {
                val f = klid.copy(blokace = setOf(b), konecCertifikatu = brzy.copy(pasmo = pasmo))
                assertNull(f.blizkyKonecCertifikatu())
                val p = pruhy(f)
                assertEquals(1, p.size)
                assertNull(assertIs<PruhProdeje.Fronta>(p.single()).konecCertifikatu)
            }
            // i když není hlavní
            val vic = klid.copy(blokace = setOf(Blokace.PROSTREDI_NEPOVOLENO, b), konecCertifikatu = brzy)
            assertNull(vic.blizkyKonecCertifikatu())
        }
        // jiná blokace pruh neschová
        assertEquals(brzy, klid.copy(blokace = setOf(Blokace.EIC), konecCertifikatu = brzy).blizkyKonecCertifikatu())
    }

    @Test
    fun prosslyCertifikatJenPresnyTextBlokace() {
        val f = klid.copy(blokace = setOf(Blokace.CERT_NEPOUZITELNY), konecCertifikatu = prosly)
        assertNull(f.blizkyKonecCertifikatu())
        assertEquals(prosly, fronta(f).konecCertifikatu)
    }

    @Test
    fun opakovana8SlouceniSPruhem24hAPruh48hVzdy() {
        val stejne = fronta(klid.copy(cekajici = 2, po24h = 2, opakovana8 = 2))
        assertEquals(2, stejne.opakovana8)
        assertEquals(0, stejne.po24h)
        val vic = fronta(klid.copy(cekajici = 3, po24h = 3, opakovana8 = 2))
        assertEquals(3, vic.po24h)
        val po48 = fronta(klid.copy(cekajici = 2, po24h = 2, po48h = 2, opakovana8 = 2))
        assertEquals(2, po48.po48h)
        assertEquals(0, po48.po24h)
    }

    /** Stojí-li odesílání, opakovaná 8 nevytvoří pruh a pruh 24 h zůstává. */
    @Test
    fun opakovana8PriStojicimOdesilani() {
        val vypnuta = klid.copy(aktivni = AktivitaFronty.Neaktivni(DuvodNeaktivity.CHYBA), opakovana8 = 2)
        assertTrue(pruhy(vypnuta).isEmpty())
        assertEquals(0, vypnuta.opakovana8KZobrazeni())
        val p = fronta(klid.copy(blokace = setOf(Blokace.EIC), cekajici = 2, po24h = 2, opakovana8 = 2))
        assertEquals(0, p.opakovana8)
        assertEquals(2, p.po24h)
        // blokace, která se v pruhu neukazuje, nesmí nechat prázdný pruh
        val skryta = klid.copy(blokace = setOf(Blokace.PROSTREDI_NEPOVOLENO), opakovana8 = 2)
        assertTrue(pruhy(skryta).isEmpty())
    }

    @Test
    fun certifikatPredUpozornenimiZOtevreni() {
        val u = UpozorneniPriOtevreni.TrezorNedostupny(1)
        val vstup = VstupPripravenosti(
            ZdraviDb.OK,
            false,
            listOf(u),
            StavCasu.NEOVERENO,
            klid.copy(konecCertifikatu = brzy),
            true,
        )
        assertEquals(
            listOf(PruhProdeje.Certifikat(brzy), PruhProdeje.Upozorneni(u)),
            pripravenostProdeje(vstup).pruhy,
        )
    }

    /** Pruh 24 h se vynechá jen tehdy, když opakovaná 8 pokrývá všechny tržby přes 24 h. */
    @Test
    fun hraniceSlouceniSPruhem24h() {
        assertEquals(0, fronta(klid.copy(cekajici = 2, po24h = 1, opakovana8 = 2)).po24h)
        assertEquals(3, fronta(klid.copy(cekajici = 3, po24h = 3, opakovana8 = 2)).po24h)
        // bez opakované 8 pruh 24 h zůstává
        assertEquals(1, fronta(klid.copy(cekajici = 1, po24h = 1)).po24h)
    }

    /** Výzva k aktualizaci (docs/49 kap. 13) jde hned za pruh fronty; ukáže se i bez něj. */
    @Test
    fun vyzvaAktualizaceZaPruhemFronty() {
        assertTrue(pruhy(klid.copy(cekajici = 2)).isEmpty())
        assertEquals(listOf(PruhProdeje.Aktualizace), pruhy(klid.copy(cekajici = 2, vyzvaAktualizace = true)))
        val cas = StavCasu(PasmoCasu.VAROVANI, 120, 1, true, false, false, null, emptySet())
        val p = pruhy(klid.copy(cekajici = 2, po48h = 1, vyzvaAktualizace = true, konecCertifikatu = brzy), cas)
        assertIs<PruhProdeje.Fronta>(p[0])
        assertEquals(PruhProdeje.Aktualizace, p[1])
        assertEquals(4, p.size)
    }

    /** Zkouška (docs/49 kap. 4): náhradní fronta nedá ani pruh certifikátu, ani opakovanou chybu 8. */
    @Test
    fun zkouskaNicNeukaze() {
        val s = ZkusebniFronta().stav.value
        assertNull(s.konecCertifikatu)
        assertEquals(false, s.vyzvaAktualizace)
        assertNull(s.blizkyKonecCertifikatu())
        assertEquals(0, s.opakovana8KZobrazeni())
        assertTrue(pruhy(s).isEmpty())
    }
}
