package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.certifikat.KotvyFs
import cz.ok3nko.eet.certifikat.naHex
import cz.ok3nko.eet.crypto.Sha256
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Kotlin = Python na všech vektorech [OdpovediFsVektory] (docs/37 kap. 10.2): výsledek [OvereniOdpovediFs] v obou
 * prostředích přesně odpovídá očekávání v souboru; totéž (v hrubém tvaru) ověřuje nezávislá implementace
 * `gen_xsw_vectors.py --kontrola`. XSW a profilové vektory jsou kryptograficky platné (JDK je přijme,
 * `OdpovediFsJdkTest`), odmítnutí je tedy zásluha naší obrany, ne vadného podpisu.
 */
class OdpovediFsVektoryTest {

    private val testKotvy = KotvyFs(
        OdpovediFsVektory.TEST_KOTVY.map { b64 -> Base64.decode(b64).let { Sha256.digest(it).naHex() to it } },
        emptySet(),
    )

    private fun text(v: OdpovediFsVektory.Vektor): String = Base64.decode(
        v.b64 ?: C14nVektory.ODPOVEDI.single { it.nazev == v.zdroj }.b64,
    ).decodeToString()

    private fun kotvy(v: OdpovediFsVektory.Vektor) = if (v.kotvy == "ICA") KotvyFs.VYCHOZI else testKotvy

    private fun popis(p: PodpisOdpovedi): String = when (p) {
        is PodpisOdpovedi.Overen -> if (p.cnZnamy) "OVEREN" else "OVEREN_CN_NEZNAME"
        is PodpisOdpovedi.JineProstredi -> "JINE_PROSTREDI"
        is PodpisOdpovedi.Neoveren -> "NEOVEREN_${p.duvod}"
    }

    @Test
    fun testovaciKotvyNacteny() {
        assertEquals(2, testKotvy.kotvy.size)
        assertEquals(1, KotvyFs.VYCHOZI.kotvy.size)
    }

    @Test
    fun vsechnyVektoryVObouProstredich() {
        assertTrue(OdpovediFsVektory.VEKTORY.size >= 40)
        for (v in OdpovediFsVektory.VEKTORY) {
            val xml = text(v)
            val pripady = listOf(EetEnvironment.PLAYGROUND to v.pg, EetEnvironment.PRODUKCE to v.produkce)
            for ((prostredi, ocekavani) in pripady) {
                val p = OvereniOdpovediFs.over(xml, prostredi, kotvy(v))
                assertEquals(ocekavani, popis(p), "${v.nazev} ($prostredi): $p")
            }
        }
    }

    @Test
    fun pokrytiDuvodu() {
        val duvody = OdpovediFsVektory.VEKTORY.flatMap { listOf(it.pg, it.produkce) }.toSet()
        val bezVektoru = setOf(
            DuvodNeovereni.NEPROVEDENO, // jen parser bez prostředí
            DuvodNeovereni.INTERNI, // pojistka, testy ji zakazují
            DuvodNeovereni.C14N, // komentář/PI/CDATA: OvereniOdpovediFsTest (podpis by stejně neplatil)
            DuvodNeovereni.DIGEST, // změněné Body: OvereniOdpovediFsTest
            DuvodNeovereni.PODPIS, // změněná SignatureValue: OvereniOdpovediFsTest
        )
        for (d in DuvodNeovereni.entries - bezVektoru) assertTrue("NEOVEREN_$d" in duvody, "chybí vektor pro $d")
        assertTrue(listOf("OVEREN", "OVEREN_CN_NEZNAME", "JINE_PROSTREDI").all { it in duvody })
    }

    @Test
    fun overenaHodnotyZPodepsanehoBodyShodneSParserem() {
        // syntetické vektory mění jen certifikát a podpis SignedInfo; Body = a_prijato
        val vzor = OdpovediFsVektory.VEKTORY.single { it.nazev == "a_prijato" }
        val a = assertIs<EetResult.Prijato>(EetResponseParser.parse(200, text(vzor), null, null))
        assertEquals(OdpovediFsVektory.DAT_PRIJ_A, a.datPrij)
        val ocekavane = listOf(a.pok, a.uuidZpravy, a.datPrij, a.test)
        for (v in OdpovediFsVektory.VEKTORY.filter { it.kotvy == "TEST" }) {
            val hodnoty = when (val p = OvereniOdpovediFs.over(text(v), EetEnvironment.PLAYGROUND, testKotvy)) {
                is PodpisOdpovedi.Overen -> listOf(p.pok, p.uuidZpravy, p.datPrij, p.test)
                is PodpisOdpovedi.JineProstredi -> listOf(p.pok, p.uuidZpravy, p.datPrij, p.test)
                is PodpisOdpovedi.Neoveren -> continue
            }
            assertEquals(ocekavane, hodnoty, v.nazev)
        }
    }

    @Test
    fun xswParserVidiPodvrzeneHodnoty() {
        // výchozí parser čte podvržené Body (pok „d…“); ověření ho odmítne, `core` tedy nemá Overen k porovnání.
        // Dvě Body v obálce odmítne už výchozí parser (Nedoruceno).
        val druhe = OdpovediFsVektory.VEKTORY.single { it.nazev == "xsw_druhe_body" }
        assertIs<EetResult.Nedoruceno>(EetResponseParser.parse(200, text(druhe), null, EetEnvironment.PLAYGROUND))
        val podvrzene = setOf("xsw_body_v_headeru", "xsw_body_v_podvrzenem")
        for (v in OdpovediFsVektory.VEKTORY.filter { it.nazev in podvrzene }) {
            val r = EetResponseParser.parse(200, text(v), null, EetEnvironment.PLAYGROUND)
            val p = assertIs<EetResult.Prijato>(r, v.nazev)
            assertTrue(p.pok.startsWith("d"), v.nazev)
            assertIs<PodpisOdpovedi.Neoveren>(p.podpis, v.nazev)
        }
    }

    @Test
    fun produkcniVektorPresParser() {
        // parser používá výchozí kotvy: syntetický produkční certifikát (TEST kotva) neprojde → VYDAVATEL
        val v = OdpovediFsVektory.VEKTORY.single { it.nazev == "synt_produkce" }
        val r = assertIs<EetResult.Prijato>(EetResponseParser.parse(200, text(v), null, EetEnvironment.PRODUKCE))
        assertEquals(DuvodNeovereni.VYDAVATEL, assertIs<PodpisOdpovedi.Neoveren>(r.podpis).duvod)
    }
}
