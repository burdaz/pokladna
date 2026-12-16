package cz.ok3nko.eet.xml

import cz.ok3nko.eet.crypto.Sha256
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Mutace skutečných podepsaných odpovědí PG (a, b, c; docs/37 kap. 3, 10.1): změna jednoho bajtu v `soapenv:Body`
 * nebo `SignedInfo` (znaky i bílé znaky) se projeví v kanonických bajtech (digest / podpis by nesouhlasil), nebo
 * dokument neprojde parserem / profilem. Výjimkou jsou jen rozdíly, které exc-c14n podle XML 1.0 smaže: bílý znak
 * za bílý znak uvnitř značky (mezi atributy, v hodnotě atributu – §3.3.3) a LF → CR v textu (§2.11). Změna
 * v nepodepsané části (`Header` mimo `SignedInfo` a mimo počáteční značky jeho předků) kanonické `Body`
 * ani `SignedInfo` nezmění.
 */
class ExcC14nMutaceTest {

    private class Vektor(
        val nazev: String,
        val text: String,
        val body: ByteArray,
        val signedInfo: ByteArray,
        val digest: String,
    )

    private class Pocty {
        var jine = 0
        var odmitnuto = 0
        var invariantni = 0
    }

    private val vektory: List<Vektor> = C14nVektory.ODPOVEDI.filter { it.body != null }.map {
        val text = Base64.decode(it.b64).decodeToString()
        val koren = MiniXml.parse(text, verny = true)
        Vektor(
            nazev = it.nazev,
            text = text,
            body = assertNotNull(it.body).encodeToByteArray(),
            signedInfo = assertNotNull(it.signedInfo).encodeToByteArray(),
            digest = koren.descendants("DigestValue").single().text,
        )
    }

    /** Kanonické bajty cíle (`Body` nebo `SignedInfo`) v dokumentu; null = parser, struktura nebo profil odmítne. */
    private fun kanonicke(text: String, cil: String): ByteArray? {
        val koren = try {
            MiniXml.parse(text, verny = true)
        } catch (_: XmlParseException) {
            return null
        }
        val kandidati = if (cil == BODY) {
            koren.children.filter { it.localName == BODY && it.namespaceUri == EetXml.NS_SOAP }
        } else {
            koren.descendants(SIGNED_INFO).filter { it.namespaceUri == EetXml.NS_DS }
        }
        return kandidati.singleOrNull()?.let { ExcC14n.kanonizuj(it) }
    }

    private fun bily(c: Char) = c == ' ' || c == '\t' || c == '\n' || c == '\r'

    /** Pozice [p] leží uvnitř značky `<…>` (vč. hodnot atributů; vektory nemají `<`/`>` v hodnotách). */
    private fun vZnacce(text: String, p: Int): Boolean {
        val lt = text.lastIndexOf('<', p)
        return lt >= 0 && text.lastIndexOf('>', p - 1) < lt
    }

    /** Rozdíl, který exc-c14n smaže: bílý → bílý ve značce, LF → CR v textu (ne před dalším LF). */
    private fun smazeC14n(text: String, p: Int, n: Char?): Boolean {
        val c = text[p]
        if (n == null || !bily(c) || !bily(n)) return false
        return vZnacce(text, p) || (c == '\n' && n == '\r' && text.getOrNull(p + 1) != '\n')
    }

    private fun rozsah(text: String, od: String, doKonce: String): IntRange {
        val a = text.indexOf(od)
        val b = text.indexOf(doKonce, a) + doKonce.length
        assertTrue(a >= 0 && b > a, "$od … $doKonce")
        return a until b
    }

    /** Náhrady znaku: následující kód, bílé znaky, písmeno; null = smazání. */
    private fun nahrady(c: Char): List<Char?> = listOf(c + 1, ' ', '\t', '\n', '\r', 'x', null).filter { it != c }

    private fun mutace(text: String, p: Int, n: Char?): String =
        if (n == null) text.removeRange(p, p + 1) else text.substring(0, p) + n + text.substring(p + 1)

    private fun popis(v: Vektor, misto: String, p: Int, n: Char?) =
        "${v.nazev} $misto pozice $p '${v.text[p]}' → ${n?.let { "'$it'" } ?: "smazat"}"

    private fun mutujPodepsane(v: Vektor, cil: String, ocekavane: ByteArray, r: IntRange, pocty: Pocty) {
        assertContentEquals(ocekavane, kanonicke(v.text, cil), "${v.nazev}: $cil bez mutace")
        for (p in r) {
            for (n in nahrady(v.text[p])) {
                val kontext = popis(v, cil, p, n)
                val vysledek = kanonicke(mutace(v.text, p, n), cil)
                when {
                    smazeC14n(v.text, p, n) -> {
                        assertContentEquals(ocekavane, vysledek, "rozdíl, který c14n smaže: $kontext")
                        pocty.invariantni++
                    }

                    vysledek == null -> pocty.odmitnuto++

                    else -> {
                        assertFalse(ocekavane.contentEquals(vysledek), "mutace bez změny c14n: $kontext")
                        if (cil == BODY) assertNotEquals(v.digest, Base64.encode(Sha256.digest(vysledek)), kontext)
                        pocty.jine++
                    }
                }
            }
        }
    }

    @Test
    fun zmenaJednohoBajtuVPodepsaneCastiZmeniKanonickeBajty() {
        assertEquals(3, vektory.size)
        val pocty = Pocty()
        for (v in vektory) {
            mutujPodepsane(v, BODY, v.body, rozsah(v.text, "<soapenv:Body", "</soapenv:Body>"), pocty)
            mutujPodepsane(v, SIGNED_INFO, v.signedInfo, rozsah(v.text, "<SignedInfo>", "</SignedInfo>"), pocty)
        }
        // test není prázdný: mutace se projeví změnou bajtů i odmítnutím a bílé znaky ve značkách se testují
        assertTrue(pocty.jine > 1_000, "jiné bajty: ${pocty.jine}")
        assertTrue(pocty.odmitnuto > 1_000, "odmítnuto: ${pocty.odmitnuto}")
        assertTrue(pocty.invariantni > 20, "invariantní: ${pocty.invariantni}")
    }

    @Test
    fun zmenaVNepodepsaneCastiNezmeniKanonickeBodyANiSignedInfo() {
        var prijato = 0
        for (v in vektory) {
            val vynechat = listOf(
                rozsah(v.text, "<soapenv:Header>", ">"),
                rozsah(v.text, "</soapenv:Header", ">"),
                rozsah(v.text, "<wsse:Security", ">"),
                rozsah(v.text, "<Signature ", ">"),
                rozsah(v.text, "<SignedInfo>", "</SignedInfo>"),
            )
            val header = rozsah(v.text, "<soapenv:Header>", "</soapenv:Header>")
            // každá 3. pozice (iOS simulátor: celý dokument se parsuje znovu), náhrady se střídají
            for (p in header.filter { p -> p % 3 == 0 && vynechat.none { p in it } }) {
                val n = nahrady(v.text[p])[p / 3 % 6]
                val mutovany = mutace(v.text, p, n)
                val body = kanonicke(mutovany, BODY) ?: continue // parser odmítl – nic k porovnání
                val kontext = popis(v, "Header", p, n)
                assertContentEquals(v.body, body, "Body: $kontext")
                assertContentEquals(v.signedInfo, kanonicke(mutovany, SIGNED_INFO), "SignedInfo: $kontext")
                prijato++
            }
        }
        // většina mutací je v Base64 tokenu a SignatureValue (text) – parser je přijme
        assertTrue(prijato > 2_000, "přijatých mutací: $prijato")
    }

    @Test
    fun deklaraceNsNaObalceVBodyJenKdyzJePouzita() {
        // deklarace na Envelope (mimo Body) jsou v rozsahu Body: změna URI použitého prefixu změní c14n,
        // změna nepoužitých deklarací (ds, soapenc) ne – exc-c14n je nevykreslí
        for (v in vektory) {
            val eet = v.text.replace("eet/schema/v4\"", "eet/schema/v5\"")
            val wsu = v.text.replace("wssecurity-utility-1.0.xsd\"", "wssecurity-utility-1.1.xsd\"")
            val nepouzite = v.text.replace("xmlns:soapenc=\"http://schemas.xmlsoap.org/soap/encoding/\"", "")
                .replace("xmlns:ds=\"http://www.w3.org/2000/09/xmldsig#\"", "xmlns:ds=\"urn:y\"")
            for (x in listOf(eet, wsu, nepouzite)) assertNotEquals(v.text, x)
            assertFalse(v.body.contentEquals(assertNotNull(kanonicke(eet, BODY))), "${v.nazev}: eet")
            assertFalse(v.body.contentEquals(assertNotNull(kanonicke(wsu, BODY))), "${v.nazev}: wsu")
            assertContentEquals(v.body, kanonicke(nepouzite, BODY), "${v.nazev}: nepoužité")
            assertContentEquals(v.signedInfo, kanonicke(nepouzite, SIGNED_INFO), "${v.nazev}: nepoužité")
        }
    }

    private companion object {
        const val BODY = "Body"
        const val SIGNED_INFO = "SignedInfo"
    }
}
