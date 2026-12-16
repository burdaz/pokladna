package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PripravenostProdejeTest {
    private fun vstup(
        zdravi: ZdraviDb = ZdraviDb.OK,
        rozhodnuti: Boolean = false,
        upozorneni: List<UpozorneniPriOtevreni> = emptyList(),
        cas: StavCasu = StavCasu.NEOVERENO,
        fronta: StavFronty = StavFronty.POCATECNI,
        pokladna: Boolean? = true,
    ) = VstupPripravenosti(zdravi, rozhodnuti, upozorneni, cas, fronta, pokladna)

    private fun cas(
        pasmo: PasmoCasu,
        zivy: Boolean = true,
        blokuje: Boolean = false,
        potvrzeno: Boolean = false,
        odchylkaS: Long? = 120,
    ) = StavCasu(pasmo, odchylkaS, 1, zivy, blokuje, potvrzeno, null, emptySet())

    @Test
    fun vsePripravenoProdejPovolen() {
        val p = pripravenostProdeje(vstup())
        assertNull(p.karta)
        assertTrue(p.prodejPovolen)
        assertTrue(p.pruhy.isEmpty())
    }

    @Test
    fun dbNedostupnaMaPrednostPredVsim() {
        val p = pripravenostProdeje(
            vstup(
                zdravi = ZdraviDb.POSKOZENA,
                rozhodnuti = true,
                cas = cas(PasmoCasu.KRITICKE, blokuje = true),
                pokladna = false,
            ),
        )
        assertEquals(KartaProdeje.DB_NEDOSTUPNA, p.karta)
        assertFalse(p.prodejPovolen)
    }

    @Test
    fun poradiRadku() {
        assertEquals(KartaProdeje.ZARIZENI_CEKA, pripravenostProdeje(vstup(rozhodnuti = true, pokladna = false)).karta)
        val trezor = listOf(UpozorneniPriOtevreni.TrezorNedostupny(1, blokuje = true))
        assertEquals(KartaProdeje.TREZOR, pripravenostProdeje(vstup(upozorneni = trezor, pokladna = false)).karta)
        val znacka = listOf(UpozorneniPriOtevreni.ZnackaNezapsana(blokuje = true))
        // značka má vlastní kartu s „Zkusit zapsat značku“; trezor zůstává TREZOR a má přednost
        assertEquals(KartaProdeje.ZNACKA, pripravenostProdeje(vstup(upozorneni = znacka)).karta)
        assertEquals(KartaProdeje.TREZOR, pripravenostProdeje(vstup(upozorneni = trezor + znacka)).karta)
        assertTrue(pripravenostProdeje(vstup(upozorneni = znacka)).pruhy.isEmpty())
        assertEquals(
            KartaProdeje.ONBOARDING,
            pripravenostProdeje(vstup(pokladna = false, cas = cas(PasmoCasu.KRITICKE, blokuje = true))).karta,
        )
        assertEquals(
            KartaProdeje.CAS_BLOKUJE,
            pripravenostProdeje(vstup(cas = cas(PasmoCasu.KRITICKE, blokuje = true))).karta,
        )
    }

    @Test
    fun neblokujiciTrezorJenPruh() {
        val p = pripravenostProdeje(vstup(upozorneni = listOf(UpozorneniPriOtevreni.TrezorNedostupny(1))))
        assertTrue(p.prodejPovolen)
        assertTrue(p.pruhy.single() is PruhProdeje.Upozorneni)
    }

    @Test
    fun nenactenaPokladnaNeniOnboarding() {
        assertNull(pripravenostProdeje(vstup(pokladna = null)).karta)
    }

    @Test
    fun prostrediNepovolenoZakazujeProdej() {
        val f = StavFronty.POCATECNI.copy(blokace = setOf(Blokace.PROSTREDI_NEPOVOLENO))
        val p = pripravenostProdeje(vstup(fronta = f))
        assertEquals(KartaProdeje.PROSTREDI_NEPOVOLENO, p.karta)
        assertTrue(p.pruhy.isEmpty())
    }

    @Test
    fun produkceBezPrepoctuFrontyZakazujeProdejFailClosed() {
        val produkce = vstup().copy(produkce = true)
        assertFalse(pripravenostProdeje(produkce).prodejPovolen)
        assertEquals(KartaProdeje.PROSTREDI_NEPOVOLENO, pripravenostProdeje(produkce).karta)
        // po přepočtu bez blokace se prodej odemkne (zamyká ho jen core přes blokace)
        val prepocteno = produkce.copy(fronta = StavFronty.POCATECNI.copy(prepocteno = true))
        assertTrue(pripravenostProdeje(prepocteno).prodejPovolen)
        // PG beze změny
        assertTrue(pripravenostProdeje(vstup()).prodejPovolen)
    }

    @Test
    fun jinaBlokacePruhProdejPovolen() {
        val f = StavFronty.POCATECNI.copy(blokace = setOf(Blokace.CERT_NEPOUZITELNY), odmitnute = 1, po24h = 2)
        val p = pripravenostProdeje(vstup(fronta = f))
        assertTrue(p.prodejPovolen)
        val pruh = p.pruhy.filterIsInstance<PruhProdeje.Fronta>().single()
        assertEquals(Blokace.CERT_NEPOUZITELNY, pruh.blokace)
        assertEquals(1, pruh.odmitnute)
        assertEquals(2, pruh.po24h)
    }

    @Test
    fun odmitnuteBezBlokacePruh() {
        val p = pripravenostProdeje(vstup(fronta = StavFronty.POCATECNI.copy(odmitnute = 1)))
        assertTrue(p.prodejPovolen)
        assertEquals(1, p.pruhy.size)
    }

    @Test
    fun casVarovaniPruh() {
        val p = pripravenostProdeje(vstup(cas = cas(PasmoCasu.VAROVANI, odchylkaS = 3_600)))
        assertTrue(p.prodejPovolen)
        val pruh = p.pruhy.single() as PruhProdeje.CasVarovani
        assertEquals(NapovedaCasu.CeleHodiny(1), pruh.napoveda)
    }

    @Test
    fun kritickeBezZiveKotvyProdejPovolen() {
        val p = pripravenostProdeje(vstup(cas = cas(PasmoCasu.KRITICKE, zivy = false)))
        assertTrue(p.prodejPovolen)
        assertTrue(p.pruhy.single() is PruhProdeje.CasPosledniMereni)
    }

    @Test
    fun kritickePotvrzenoPruh() {
        val p = pripravenostProdeje(vstup(cas = cas(PasmoCasu.KRITICKE, potvrzeno = true)))
        assertTrue(p.prodejPovolen)
        assertEquals(PruhProdeje.CasPotvrzen, p.pruhy.single())
    }

    @Test
    fun neovereneAOkBezPruhu() {
        assertTrue(pripravenostProdeje(vstup(cas = cas(PasmoCasu.NEOVERENO, zivy = false))).pruhy.isEmpty())
        assertTrue(pripravenostProdeje(vstup(cas = cas(PasmoCasu.OK))).pruhy.isEmpty())
    }

    @Test
    fun upozorneniJakoPruhy() {
        val u = listOf(UpozorneniPriOtevreni.PrerusenePokusy(2), UpozorneniPriOtevreni.OdchylkaPoPotvrzeniCasu)
        val p = pripravenostProdeje(vstup(upozorneni = u))
        assertEquals(2, p.pruhy.size)
        assertTrue(p.prodejPovolen)
    }
}
