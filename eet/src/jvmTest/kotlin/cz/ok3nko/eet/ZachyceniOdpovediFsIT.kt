package cz.ok3nko.eet

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.transport.dekodujUtf8
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.eet.xml.EetXml
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.security.MessageDigest
import java.time.Duration
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * docs/37 kap. 3, krok 0: zachycení skutečných odpovědí playgroundu pro nezávislou analýzu podpisu FS
 * (`tools/eet-verify/verify_fs_responses.py`). Žádný produkční kód; jen ručně a z české sítě:
 *
 *     EET_PLAYGROUND=1 tools/claude/gradle.sh :eet:jvmTest --tests '*ZachyceniOdpovediFsIT*' --rerun
 *
 * Tělo odpovědi se ukládá **bajtově beze změny** (java.net.http, HTTP/1.1, bez `Accept-Encoding`,
 * bez dekomprese a dekódování; CRLF i případný BOM zůstanou) do `eet/build/eet-verify/odpovedi/` (mimo git).
 * Vedle každého `<případ>.xml` je `<případ>.meta.txt` se stavem, hlavičkami a údaji požadavku.
 *
 * Případy: (a) ostrý mód, první zaslání; (b) ostrý mód s varováním 1 a 6; (c) opakované zaslání dat (a);
 * (d) ověřovací mód; (e1) poškozený podpis (kód 4), (e2) porušené XSD (kód 3), (e3) chybná struktura EIČ
 * (kód 6), (e4) useknuté XML, (e5) neplatné UTF-8 (e4/e5 pokus o SOAP Fault).
 */
class ZachyceniOdpovediFsIT {

    private val dir = File("../docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1")
    private val vystup = File("build/eet-verify/odpovedi")

    private fun signer(): EetSigner? {
        if (System.getenv("EET_PLAYGROUND") != "1") {
            println("PŘESKOČENO: nastavte EET_PLAYGROUND=1")
            return null
        }
        val pw = File(dir, "password_pokladni_cert_playground.txt")
        val p12 = File(dir, "CA_EET-Playground-CZ00000019.p12")
        check(pw.exists() && p12.exists()) { "Chybí testovací p12 v $dir" }
        return P12Loader.load(p12.readBytes(), pw.readText().trim()).signer
    }

    private fun data(now: Long, eic: String = "CZ00000019", idJednotky: Int = 181) = TrzbaData(
        eicPopl = eic,
        idJednotky = idJednotky,
        idPokl = "TEST1",
        poradCis = "K0$now",
        datTrzby = now,
        celkTrzbaHalere = 12_300,
    )

    private class Zachyceno(val status: Int, val telo: ByteArray, val vysledek: EetResult)

    private val http: HttpClient = HttpClient.newBuilder()
        .version(HttpClient.Version.HTTP_1_1)
        .followRedirects(HttpClient.Redirect.NEVER)
        .connectTimeout(Duration.ofSeconds(10))
        .build()

    private fun posli(nazev: String, popis: String, zprava: ByteArray, hlavicka: TrzbaHlavicka?): Zachyceno {
        val req = HttpRequest.newBuilder(URI(EetEnvironment.PLAYGROUND.endpoint))
            .timeout(Duration.ofSeconds(20))
            .header("Content-Type", "text/xml; charset=utf-8")
            .header("SOAPAction", EetXml.SOAP_ACTION)
            .POST(HttpRequest.BodyPublishers.ofByteArray(zprava))
            .build()
        val t0 = System.nanoTime()
        val r = http.send(req, HttpResponse.BodyHandlers.ofByteArray())
        val ms = (System.nanoTime() - t0) / 1_000_000
        val telo = r.body()
        vystup.mkdirs()
        File(vystup, "$nazev.xml").writeBytes(telo)
        val tx = r.headers().firstValue("X-Global-Transaction-Id").orElse(null)
        val vysledek = EetResponseParser.parse(r.statusCode(), dekodujUtf8(telo), tx, EetEnvironment.PLAYGROUND)
        val meta = buildString {
            appendLine("pripad: $nazev")
            appendLine("popis: $popis")
            hlavicka?.let {
                appendLine("pozadavek.uuid_zpravy: ${it.uuidZpravy}")
                appendLine("pozadavek.dat_odesl: ${it.datOdesl}")
                appendLine("pozadavek.prvni_zaslani: ${it.prvniZaslani}")
                appendLine("pozadavek.overeni: ${it.overeni}")
            }
            appendLine("pozadavek.bajtu: ${zprava.size}")
            appendLine("odeslano_epoch_s: ${epochSecondsNow()}")
            appendLine("doba_ms: $ms")
            appendLine("http.status: ${r.statusCode()}")
            appendLine("http.verze: ${r.version()}")
            appendLine("telo.bajtu: ${telo.size}")
            appendLine("telo.sha256: ${sha256Hex(telo)}")
            appendLine("parser: $vysledek")
            r.headers().map().toSortedMap(String.CASE_INSENSITIVE_ORDER).forEach { (k, v) ->
                v.forEach { appendLine("hlavicka.$k: $it") }
            }
        }
        File(vystup, "$nazev.meta.txt").writeText(meta)
        println("$nazev: HTTP ${r.statusCode()} ${telo.size} B $ms ms → $vysledek")
        return Zachyceno(r.statusCode(), telo, vysledek)
    }

    private fun sha256Hex(b: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private fun EetSigner.zprava(h: TrzbaHlavicka, dataElement: String) =
        EetMessageBuilder(this).build(EetXml.hlavickaAttributes(h), dataElement)

    @Test
    fun zachytOdpovediPlaygroundu() {
        val s = signer() ?: return
        val now = epochSecondsNow()
        val dataA = EetXml.dataElement(EetXml.dataAttributes(data(now)))

        // (a) ostrý mód, první zaslání, bez varování
        val hA = TrzbaHlavicka.prvni(epochSecondsNow(), overeni = null)
        val a = posli("a_prijato", "ostry mod, prvni_zaslani=true, bez varovani", s.zprava(hA, dataA).bytes, hA)

        // (b) ostrý mód s varováním: EIČ ≠ certifikát (1), id_jednotky jednociferné (6)
        val dataB = EetXml.dataElement(EetXml.dataAttributes(data(now + 1, eic = "CZ1212121218", idJednotky = 5)))
        val hB = TrzbaHlavicka.prvni(epochSecondsNow(), overeni = null)
        posli("b_varovani", "ostry mod, eic_popl != CN (var. 1), id_jednotky=5 (var. 6)", s.zprava(hB, dataB).bytes, hB)

        // (c) opakované zaslání dat (a) s novým UUID a odstupem, aby šel poznat nový dat_prij
        Thread.sleep(6_000)
        val hC = TrzbaHlavicka.opakovani(epochSecondsNow(), overeni = null)
        val c = posli("c_opakovani", "opakovani dat (a), prvni_zaslani=false", s.zprava(hC, dataA).bytes, hC)

        // (d) ověřovací mód → chyba 0
        val dataD = EetXml.dataElement(EetXml.dataAttributes(data(now + 2)))
        val hD = TrzbaHlavicka.prvni(epochSecondsNow(), overeni = true)
        val d = posli("d_overeni", "overovaci mod (overeni=true)", s.zprava(hD, dataD).bytes, hD)

        // (e1) podpis neodpovídá: po podpisu změněné porad_cis → kód 4
        val dataE1 = EetXml.dataElement(EetXml.dataAttributes(data(now + 3)))
        val hE1 = TrzbaHlavicka.prvni(epochSecondsNow(), overeni = null)
        val e1 = s.zprava(hE1, dataE1).xml.replace("porad_cis=\"K0${now + 3}\"", "porad_cis=\"K0${now + 3}X\"")
        posli("e1_podpis", "porad_cis zmenen po podpisu (ocekavan kod 4)", e1.encodeToByteArray(), hE1)

        // (e2) XSD: celk_trzba není číslo → kód 3
        val dataE2 = EetXml.dataElement(EetXml.dataAttributes(data(now + 4)) + ("celk_trzba" to "abc"))
        val hE2 = TrzbaHlavicka.prvni(epochSecondsNow(), overeni = null)
        posli("e2_xsd", "celk_trzba=abc (ocekavan kod 3)", s.zprava(hE2, dataE2).bytes, hE2)

        // (e3) EIČ odpovídá vzoru XSD, ale ne kontrolní číslici DIČ → kód 6
        val dataE3 = EetXml.dataElement(EetXml.dataAttributes(data(now + 5, eic = "CZ00000018")))
        val hE3 = TrzbaHlavicka.prvni(epochSecondsNow(), overeni = null)
        posli("e3_eic", "eic_popl=CZ00000018, spatna kontrolni cislice (kod 6?)", s.zprava(hE3, dataE3).bytes, hE3)

        // (e4) useknuté XML → SOAP Fault nebo kód 2/3
        val dataE4 = EetXml.dataElement(EetXml.dataAttributes(data(now + 6)))
        val hE4 = TrzbaHlavicka.prvni(epochSecondsNow(), overeni = null)
        val e4 = s.zprava(hE4, dataE4).bytes.let { it.copyOf(it.size - 40) }
        posli("e4_useknute", "obalka bez poslednich 40 B (pokus o SOAP Fault)", e4, hE4)

        // (e5) neplatné UTF-8 v id_pokl → kód 2 nebo SOAP Fault
        val dataE5 = EetXml.dataElement(EetXml.dataAttributes(data(now + 7)))
        val hE5 = TrzbaHlavicka.prvni(epochSecondsNow(), overeni = null)
        val e5 = s.zprava(hE5, dataE5).bytes
        val i = e5.indexOfSequence("id_pokl=\"TEST1\"".encodeToByteArray()) + "id_pokl=\"T".length
        e5[i] = 0xFF.toByte()
        posli("e5_utf8", "neplatny bajt 0xFF v id_pokl (ocekavan kod 2 nebo Fault)", e5, hE5)

        val ra = assertIs<EetResult.Prijato>(a.vysledek, "(a)")
        val rc = assertIs<EetResult.Prijato>(c.vysledek, "(c)")
        println("dat_prij (a) ${ra.datPrij}, (c) ${rc.datPrij}, rozdíl ${rc.datPrij - ra.datPrij} s")
        assertIs<EetResult.OverenoOk>(d.vysledek, "(d)")
        assertTrue(File(vystup, "a_prijato.xml").length() > 0)
    }

    private fun ByteArray.indexOfSequence(seq: ByteArray): Int {
        for (i in 0..size - seq.size) {
            if ((seq.indices).all { this[i + it] == seq[it] }) return i
        }
        error("sekvence nenalezena")
    }
}
