package cz.ok3nko.eet.xml

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.certifikat.KontrolaCertifikatuFs
import cz.ok3nko.eet.certifikat.KotvyFs
import cz.ok3nko.eet.certifikat.naHex
import cz.ok3nko.eet.crypto.Sha256
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Kotlin = Python na všech vektorech a mutacích [OdpovediFsVektory] (docs/37 kap. 10.2): výsledek [OvereniOdpovediFs]
 * v obou prostředích přesně odpovídá očekávání v souboru; totéž (v hrubém tvaru) ověřuje nezávislá implementace
 * `gen_xsw_vectors.py --kontrola`. XSW a profilové vektory jsou kryptograficky platné (JDK je přijme,
 * `OdpovediFsJdkTest`), odmítnutí je tedy zásluha naší obrany, ne vadného podpisu.
 *
 * Mutace (diferenciální fuzz): změny pravé odpovědi PG s podpisem FS beze změny – pojmenované (přesun Body, `wsu:Id`,
 * druhá Signature, Reference, algoritmy, Transform, KeyInfo, token, atributy, nepodepsané změny) a náhodné se semínkem.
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

    /** Hodnoty `Prijato` základu mutací (pravá odpověď PG a_prijato). */
    private val hodnotyZakladu: List<Any?> by lazy {
        hodnoty(assertIs<EetResult.Prijato>(EetResponseParser.parse(200, ZAKLAD_MUTACI.decodeToString(), null, null)))
    }

    private fun popis(p: PodpisOdpovedi): String = when (p) {
        is PodpisOdpovedi.Overen -> if (p.cnZnamy) "OVEREN" else "OVEREN_CN_NEZNAME"
        is PodpisOdpovedi.JineProstredi -> "JINE_PROSTREDI"
        is PodpisOdpovedi.Neoveren -> "NEOVEREN_${p.duvod}"
    }

    private fun hruby(s: String) = if (s.startsWith("NEOVEREN")) "NEOVEREN" else s

    private fun hodnoty(p: EetResult.Prijato): List<Any?> = listOf(p.pok, p.uuidZpravy, p.datPrij, p.test)

    /** Ověřené hodnoty (see what is signed); null u Neoveren. */
    private fun hodnoty(p: PodpisOdpovedi): List<Any?>? = when (p) {
        is PodpisOdpovedi.Overen -> listOf(p.pok, p.uuidZpravy, p.datPrij, p.test)
        is PodpisOdpovedi.JineProstredi -> listOf(p.pok, p.uuidZpravy, p.datPrij, p.test)
        is PodpisOdpovedi.Neoveren -> null
    }

    private val prostredi = listOf(EetEnvironment.PLAYGROUND, EetEnvironment.PRODUKCE)

    @Test
    fun obnovenaKotvaPrvniNeplatnaKDatPrij() {
        // ke D3: dvě kotvy se stejným subjektem, klíčem a SKI; první (stará) k dat_prij neplatí → použije se druhá
        val v = OdpovediFsVektory.VEKTORY.single { it.nazev == "synt_kotva_obnovena" }
        val (stara, nova) = OdpovediFsVektory.TEST_KOTVY.takeLast(2).map { b64 ->
            Base64.decode(b64).let { Sha256.digest(it).naHex() to it }
        }
        fun over(vararg k: Pair<String, ByteArray>) =
            OvereniOdpovediFs.over(text(v), EetEnvironment.PLAYGROUND, KotvyFs(k.toList(), emptySet()))
        assertTrue(assertIs<PodpisOdpovedi.Overen>(over(stara, nova)).cnZnamy)
        assertIs<PodpisOdpovedi.Overen>(over(nova, stara))
        assertEquals(DuvodNeovereni.PLATNOST, assertIs<PodpisOdpovedi.Neoveren>(over(stara)).duvod)
    }

    @Test
    fun testovaciKotvyNacteny() {
        // všechny syntetické kotvy projdou pinem a parserem (žádná se tiše nevynechá)
        assertTrue(OdpovediFsVektory.TEST_KOTVY.size >= 7)
        assertEquals(OdpovediFsVektory.TEST_KOTVY.size, testKotvy.kotvy.size)
        assertEquals(1, KotvyFs.VYCHOZI.kotvy.size)
    }

    @Test
    fun vsechnyVektoryVObouProstredich() {
        assertTrue(OdpovediFsVektory.VEKTORY.size >= 65)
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
        val duvody = (
            OdpovediFsVektory.VEKTORY.flatMap { listOf(it.pg, it.produkce) } +
                OdpovediFsVektory.MUTACE.flatMap { listOf(it.pg, it.produkce) }
            ).toSet()
        val bezVektoru = setOf(
            DuvodNeovereni.NEPROVEDENO, // jen parser bez prostředí
            DuvodNeovereni.INTERNI, // pojistka, testy ji zakazují
        )
        for (d in DuvodNeovereni.entries - bezVektoru) assertTrue("NEOVEREN_$d" in duvody, "chybí vektor pro $d")
        assertTrue(listOf("OVEREN", "OVEREN_CN_NEZNAME", "JINE_PROSTREDI").all { it in duvody })
    }

    @Test
    fun overenaHodnotyZPodepsanehoBodyShodneSParserem() {
        // see what is signed: Overen/JineProstredi nese tytéž hodnoty, jaké z téhož textu přečte parser (Prijato);
        // vektory bez změny Body mají hodnoty a_prijato
        val vzor = OdpovediFsVektory.VEKTORY.single { it.nazev == "a_prijato" }
        val a = assertIs<EetResult.Prijato>(EetResponseParser.parse(200, text(vzor), null, null))
        assertEquals(OdpovediFsVektory.DAT_PRIJ_A, a.datPrij)
        var overenych = 0
        for (v in OdpovediFsVektory.VEKTORY) {
            val xml = text(v)
            for (env in prostredi) {
                val h = hodnoty(OvereniOdpovediFs.over(xml, env, kotvy(v))) ?: continue
                overenych++
                val r = assertIs<EetResult.Prijato>(EetResponseParser.parse(200, xml, null, null), v.nazev)
                assertEquals(hodnoty(r), h, "${v.nazev} ($env)")
                if (!v.nazev.startsWith("synt_body_") && v.zdroj == null) assertEquals(hodnoty(a), h, v.nazev)
            }
        }
        assertTrue(overenych >= 40, "ověřených případů $overenych")
    }

    @Test
    fun casDatPrijKMezimPlatnosti() {
        // R8: obě meze včetně; dat_prij v SEČ (+01:00), SELČ (+02:00) i Z = týž okamžik; zlomek sekundy se zahodí
        fun datPrij(nazev: String): Long? {
            val v = OdpovediFsVektory.VEKTORY.single { it.nazev == nazev }
            return (OvereniOdpovediFs.over(text(v), EetEnvironment.PLAYGROUND, testKotvy) as? PodpisOdpovedi.Overen)
                ?.datPrij
        }
        val a = OdpovediFsVektory.DAT_PRIJ_A
        assertEquals(a, datPrij("synt_plat_do_rovno"))
        assertEquals(a, datPrij("synt_plat_od_rovno"))
        assertEquals(a, datPrij("synt_body_selc_na_notafter"))
        assertEquals(a, datPrij("synt_body_utc_na_notbefore"))
        assertEquals(a, datPrij("synt_body_zlomek_na_notafter"))
        assertEquals(1_782_900_000L, datPrij("synt_body_letni_cas")) // 2026-07-01T12:00:00+02:00
        for (n in listOf("synt_prosly", "synt_budouci", "synt_body_selc_po_notafter", "synt_body_utc_pred_notbefore")) {
            val v = OdpovediFsVektory.VEKTORY.single { it.nazev == n }
            val p = OvereniOdpovediFs.over(text(v), EetEnvironment.PLAYGROUND, testKotvy)
            assertEquals(DuvodNeovereni.PLATNOST, assertIs<PodpisOdpovedi.Neoveren>(p, n).duvod, n)
        }
    }

    @Test
    fun detailVydavateleOcistenyAOmezeny() {
        // bz N7: CN vydavatele z certifikátu ze sítě (C0, DEL, C1, bidi, ZWSP, LS, emoji na hranici) jde do logu
        // a pokus.text jen očištěné, nejvýš 120 kódových bodů, bez osamoceného surogátu
        val v = OdpovediFsVektory.VEKTORY.single { it.nazev == "synt_vydavatel_ridici_znaky" }
        val n = assertIs<PodpisOdpovedi.Neoveren>(OvereniOdpovediFs.over(text(v), EetEnvironment.PLAYGROUND, testKotvy))
        assertEquals(DuvodNeovereni.VYDAVATEL, n.duvod)
        val d = n.detail!!
        assertTrue(d.startsWith("vydavatel TEST vydavatel [31m obraceny Ž"), d)
        var kodoveBody = 0
        var i = 0
        while (i < d.length) {
            val c = d[i]
            val par = c.isHighSurrogate() && i + 1 < d.length && d[i + 1].isLowSurrogate()
            assertTrue(par || !c.isSurrogate(), "osamocený surogát na $i")
            assertTrue(c.code >= 0x20 && c.code !in 0x7F..0x9F, "řídicí znak U+${c.code.toString(16)}")
            assertTrue(c.code !in 0x200B..0x200F && c.code !in 0x2028..0x202E, "formátovací znak U+${c.code}")
            kodoveBody++
            i += if (par) 2 else 1
        }
        assertTrue(kodoveBody <= KontrolaCertifikatuFs.MAX_DETAIL, "detail má $kodoveBody kódových bodů")
        assertTrue(!d.contains("  ") && d == d.trim(), "nesloučené mezery: „$d“")
    }

    @Test
    fun mutaceKotlinRovnaSePythonu() {
        assertEquals(OdpovediFsVektory.ZAKLAD_MUTACI_SHA256, Sha256.digest(ZAKLAD_MUTACI).naHex())
        val nahodne = OdpovediFsVektory.MUTACE.filter { it.popis.isEmpty() }
        assertTrue(OdpovediFsVektory.MUTACE.size - nahodne.size >= 150)
        assertTrue(nahodne.size >= 200)
        val rozdily = mutableListOf<String>()
        for (m in OdpovediFsVektory.MUTACE) {
            val xml = m.bajty().decodeToString()
            for ((env, ocekavani) in listOf(EetEnvironment.PLAYGROUND to m.pg, EetEnvironment.PRODUKCE to m.produkce)) {
                val p = OvereniOdpovediFs.over(xml, env)
                val skutecne = popis(p)
                val shoda = if (ocekavani == "NEOVEREN") hruby(skutecne) == ocekavani else skutecne == ocekavani
                if (!shoda || skutecne == "NEOVEREN_INTERNI") rozdily += "${m.nazev} ($env): $skutecne × $ocekavani"
                // nepodepsaná změna nemění ověřené hodnoty
                hodnoty(p)?.let { if (it != hodnotyZakladu) rozdily += "${m.nazev} ($env): hodnoty $it" }
            }
        }
        assertTrue(rozdily.isEmpty(), "Kotlin ≠ Python (${rozdily.size}):\n" + rozdily.joinToString("\n"))
    }

    @Test
    fun hodnotyJenZPodepsanychBajtu() {
        // přes parser (jako KtorEetOdesilac.mapuj): u Prijato s Overen/JineProstredi se ověřené hodnoty rovnají
        // Prijato; u mutací a_prijato navíc hodnotám pravé odpovědi – nepodepsaná změna (Header, token,
        // SignatureValue, obálka) je nezmění
        var overenych = 0
        val vstupy = OdpovediFsVektory.MUTACE.map { Triple(it.nazev, it.bajty().decodeToString(), true) } +
            OdpovediFsVektory.VEKTORY.filter { it.kotvy == "ICA" }.map { Triple(it.nazev, text(it), false) }
        for ((nazev, xml, mutace) in vstupy) {
            for (env in prostredi) {
                val r = EetResponseParser.parse(200, xml, "tx", env)
                val h = (r as? EetResult.Prijato)?.let { hodnoty(it.podpis) }
                if (r is EetResult.Prijato && h != null) {
                    overenych++
                    assertEquals(hodnoty(r), h, "$nazev ($env)")
                    if (mutace) assertEquals(hodnotyZakladu, h, "$nazev ($env)")
                }
            }
        }
        assertTrue(overenych >= 100, "ověřených případů $overenych")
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

    @Test
    fun jineProstrediANezname() {
        // docs/37 kap. 6.4: CN druhého prostředí → JineProstredi s hodnotami z podepsaného Body; jiné CN → Overen
        // (cnZnamy=false) v obou prostředích; otisk = SHA-256 DER tokenu
        fun over(nazev: String, env: EetEnvironment): PodpisOdpovedi =
            OvereniOdpovediFs.over(text(OdpovediFsVektory.VEKTORY.single { it.nazev == nazev }), env, testKotvy)
        val jp = assertIs<PodpisOdpovedi.JineProstredi>(over("synt_produkce", EetEnvironment.PLAYGROUND))
        assertEquals(EetEnvironment.PRODUKCE, jp.prostrediCertifikatu)
        assertEquals(hodnotyZakladu, hodnoty(jp))
        val jpPg = assertIs<PodpisOdpovedi.JineProstredi>(over("synt_pg", EetEnvironment.PRODUKCE))
        assertEquals(EetEnvironment.PLAYGROUND, jpPg.prostrediCertifikatu)
        for (n in listOf("synt_cn_nezname", "synt_dve_cn", "synt_cn_velka_mala")) {
            for (env in prostredi) {
                val p = assertIs<PodpisOdpovedi.Overen>(over(n, env), "$n ($env)")
                assertTrue(!p.cnZnamy, n)
                assertEquals(hodnotyZakladu, hodnoty(p), n)
                val token = Regex("BinarySecurityToken [^>]*>([^<]+)<")
                    .find(text(OdpovediFsVektory.VEKTORY.single { it.nazev == n }))!!.groupValues[1]
                assertEquals(Sha256.digest(Base64.decode(token)).naHex(), p.otiskCertifikatu, n)
            }
        }
        // CN produkce jako PrintableString: prostředí podle hodnoty, ne typu řetězce
        val printable = "synt_cn_printable_produkce"
        val jpPrintable = assertIs<PodpisOdpovedi.JineProstredi>(over(printable, EetEnvironment.PLAYGROUND))
        assertEquals(EetEnvironment.PRODUKCE, jpPrintable.prostrediCertifikatu)
        assertTrue(assertIs<PodpisOdpovedi.Overen>(over(printable, EetEnvironment.PRODUKCE)).cnZnamy)
    }
}
