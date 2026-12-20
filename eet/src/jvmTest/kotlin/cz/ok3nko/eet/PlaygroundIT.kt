package cz.ok3nko.eet

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.KtorEetOdesilac
import cz.ok3nko.eet.odesilani.LIMIT_ZPRAVY_B
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.eet.transport.SurovaOdpoved
import cz.ok3nko.eet.transport.posliSoap
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.eet.xml.EetXml
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Skutečné odeslání na playground FS. Jen ručně a z české sítě
 * (playground nepřijímá spojení z cloudových CI):
 *
 *     EET_PLAYGROUND=1 ./gradlew :eet:jvmTest --tests '*PlaygroundIT*'
 */
class PlaygroundIT {

    private val dir = File("../docs/zdroje/oficialni/rozbalene/CAEET_Playground_2026_v1")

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

    private fun odesilac(): Pair<KtorEetOdesilac, EetSigner>? =
        signer()?.let { KtorEetOdesilac(EetEnvironment.PLAYGROUND) to it }

    private fun data(now: Long) = TrzbaData(
        eicPopl = "CZ00000019",
        idJednotky = 181,
        idPokl = "TEST1",
        poradCis = "T$now",
        datTrzby = now,
        celkTrzbaHalere = 12_300,
    )

    private fun KtorEetOdesilac.pripravOk(s: EetSigner, h: TrzbaHlavicka, dataElement: String): PripravenaZprava =
        assertIs<Priprava.Ok>(priprav(s, h, dataElement), "příprava").zprava

    /** Úsek `<v4:Data …>` z odeslaných bajtů obálky. */
    private fun PripravenaZprava.dataVObalce(): String {
        val xml = bytes.decodeToString()
        return xml.substring(xml.indexOf("</v4:Hlavicka>") + "</v4:Hlavicka>".length, xml.indexOf("</v4:Trzba>"))
    }

    /**
     * Podmínka merge PR 1b (docs/37 kap. 12): potvrzení playgroundu má ověřený podpis (`Overen`, CN prostředí
     * známé) a podepsané hodnoty se shodují s `Prijato` (tak je porovná `core`, docs/37 kap. 8.2).
     */
    private fun overenoShodne(r: EetResult.Prijato) {
        println("podpis: ${r.podpis}")
        val p = assertIs<PodpisOdpovedi.Overen>(r.podpis, "podpis odpovědi PG: ${r.podpis}")
        assertTrue(p.cnZnamy)
        assertEquals(r.pok, p.pok)
        assertEquals(r.uuidZpravy, p.uuidZpravy)
        assertEquals(r.datPrij, p.datPrij)
        assertEquals(r.test, p.test)
    }

    @Test
    fun ostryModNaPlaygrounduVratiFiktivniPok() = runBlocking<Unit> {
        val (o, s) = odesilac() ?: return@runBlocking
        val now = epochSecondsNow()
        val dataElement = EetXml.dataElement(EetXml.dataAttributes(data(now)))

        val z1 = o.pripravOk(s, TrzbaHlavicka.prvni(now, overeni = null), dataElement)
        val prvni = o.odesli(z1, 10_000)
        println("1. pokus: $z1 → $prvni")
        val r = assertIs<EetResult.Prijato>(prvni.result)
        overenoShodne(r)
        assertTrue(r.test)
        assertTrue(r.pok.endsWith("-ff", ignoreCase = true), "POK z playgroundu končí -ff: ${r.pok}")
        assertEquals(z1.uuidZpravy, r.uuidZpravy)
        assertTrue(abs(r.datPrij - now) < 300, "dat_prij ${r.datPrij} vs. $now")
        assertEquals(200, r.httpStatus)
        assertNotNull(r.transactionId)
        assertTrue(prvni.requestBytes <= LIMIT_ZPRAVY_B, "${prvni.requestBytes} B")

        // opakované zaslání téže tržby: nové UUID, prvni_zaslani=false, bajtově stejná Data
        val z2 = o.pripravOk(s, TrzbaHlavicka.opakovani(epochSecondsNow(), overeni = null), dataElement)
        val druhy = o.odesli(z2, 10_000)
        println("2. pokus: $z2 → $druhy")
        val r2 = assertIs<EetResult.Prijato>(druhy.result)
        overenoShodne(r2)
        assertNotEquals(z1.uuidZpravy, z2.uuidZpravy)
        assertEquals(z2.uuidZpravy, r2.uuidZpravy)
        assertEquals(200, r2.httpStatus)
        assertEquals(dataElement, z1.dataVObalce())
        assertEquals(z1.dataVObalce(), z2.dataVObalce())
        assertTrue(druhy.requestBytes <= LIMIT_ZPRAVY_B, "${druhy.requestBytes} B")
    }

    /**
     * docs/29 kap. 1.3, 13 (PR 8): vrací FS u opakovaného zaslání téže tržby původní `dat_prij`, nebo nový?
     * Tatáž Data 2× s novým UUID a odstupem ≥ 10 s; oba `dat_prij` se jen vypíšou (bez assertu na rovnost) –
     * výsledek doplní `26` D4 a `16` kap. 15 dotaz 4. Měření odchylky hodin v `core` se z opakování nedělá,
     * takže návrh na výsledku nezávisí.
     */
    @Test
    fun datPrijUOpakovanehoZasilaniTehozObsahu() = runBlocking<Unit> {
        val (o, s) = odesilac() ?: return@runBlocking
        val now = epochSecondsNow()
        val dataElement = EetXml.dataElement(EetXml.dataAttributes(data(now)))

        val z1 = o.pripravOk(s, TrzbaHlavicka.prvni(now, overeni = null), dataElement)
        val r1 = assertIs<EetResult.Prijato>(o.odesli(z1, 10_000).result)
        delay(12_000) // odstup ≥ 10 s, aby rozdíl `dat_prij` šel poznat
        val z2 = o.pripravOk(s, TrzbaHlavicka.opakovani(epochSecondsNow(), overeni = null), dataElement)
        val r2 = assertIs<EetResult.Prijato>(o.odesli(z2, 10_000).result)
        overenoShodne(r1)
        overenoShodne(r2)

        println("dat_prij 1. zaslání: ${r1.datPrij}, opakování: ${r2.datPrij}, rozdíl ${r2.datPrij - r1.datPrij} s")
        println(
            if (r1.datPrij == r2.datPrij) {
                "PŘI OPAKOVÁNÍ VRÁCEN PŮVODNÍ dat_prij (duplicita, měření z opakování by dalo falešné napřed)"
            } else {
                "PŘI OPAKOVÁNÍ VRÁCEN NOVÝ dat_prij"
            },
        )
        assertTrue(abs(r1.datPrij - now) < 300, "dat_prij 1. zaslání ${r1.datPrij} vs. $now")
        assertTrue(abs(r2.datPrij - epochSecondsNow()) < 300, "dat_prij opakování ${r2.datPrij}")
    }

    @Test
    fun overovaciModVratiChybu0() = runBlocking<Unit> {
        val (o, s) = odesilac() ?: return@runBlocking
        val now = epochSecondsNow()
        val dataElement = EetXml.dataElement(EetXml.dataAttributes(data(now)))
        val z = o.pripravOk(s, TrzbaHlavicka.prvni(now, overeni = true), dataElement)
        val p = o.odesli(z, 10_000)
        println("ověřovací mód: $z → $p")
        val r = assertIs<EetResult.OverenoOk>(p.result)
        assertTrue(r.test)
        assertEquals(200, r.httpStatus)
    }

    /**
     * Transport 3c (docs/19 kap. 7, ruční S-test): jedna ostrá zpráva přes `posliSoap(PLAYGROUND, …)`
     * se skutečným `defaultHttpClient()`; server odpověděl přes HTTP/1.1 a tělo projde parserem 3a.
     */
    @Test
    fun transportPosliSoapNaPlayground() = runBlocking<Unit> {
        val s = signer() ?: return@runBlocking
        val now = epochSecondsNow()
        val zprava = EetMessageBuilder(s).build(
            EetXml.hlavickaAttributes(TrzbaHlavicka.prvni(now, overeni = null)),
            EetXml.dataElement(EetXml.dataAttributes(data(now))),
        )
        val odpoved = defaultHttpClient().use { k ->
            withTimeout(15.seconds) { k.posliSoap(EetEnvironment.PLAYGROUND, zprava.bytes) }
        }
        println("transport: $odpoved, verze=${odpoved.verze}, transactionId=${odpoved.transactionId}")
        val telo = assertIs<SurovaOdpoved.Telo>(odpoved)
        assertEquals(200, telo.status)
        assertEquals("HTTP/1.1", telo.verze)
        assertNotNull(telo.transactionId)

        val r = assertIs<EetResult.Prijato>(
            EetResponseParser.parse(telo.status, telo.text, telo.transactionId, EetEnvironment.PLAYGROUND),
        )
        overenoShodne(r)
        assertTrue(r.test)
        assertTrue(r.pok.endsWith("-ff", ignoreCase = true), "POK z playgroundu končí -ff: ${r.pok}")
        assertEquals(zprava.uuidZpravy, r.uuidZpravy)
        assertTrue(abs(r.datPrij - now) < 300, "dat_prij ${r.datPrij} vs. $now")
    }

    /**
     * Krok 0 návrhu docs/46: co FS odpoví na EIČ, které Nastavení pustí (`CZ` + 8–10 číslic), ale nepatří k certifikátu,
     * nemá správný kontrolní součet nebo neexistuje, a na cizí jednotku a pokladnu. Odpovědi se jen vypíšou; výsledek je
     * zapsaný v docs/46. Poslední dva případy mají tvar, který aplikace nepustí (kontrola, že FS vůbec odmítá).
     */
    @Test
    fun odpovediNaEicKterePustiNastaveni() = runBlocking<Unit> {
        val (o, s) = odesilac() ?: return@runBlocking
        val now = epochSecondsNow()
        val zaklad = data(now)
        val pripady = listOf(
            "EIČ certifikátu" to zaklad,
            "EIČ jiného testovacího certifikátu" to zaklad.copy(eicPopl = "CZ683555118"),
            "8 číslic, špatný součet" to zaklad.copy(eicPopl = "CZ12345678"),
            "8 číslic, správný součet, cizí" to zaklad.copy(eicPopl = "CZ25596641"),
            "8 číslic, samé devítky" to zaklad.copy(eicPopl = "CZ99999999"),
            "9 číslic, nesmysl" to zaklad.copy(eicPopl = "CZ999999999"),
            "10 číslic, nedělitelné 11" to zaklad.copy(eicPopl = "CZ1234567890"),
            "10 číslic, samé nuly" to zaklad.copy(eicPopl = "CZ0000000000"),
            "jiná jednotka" to zaklad.copy(idJednotky = 999_999),
            "jiná pokladna" to zaklad.copy(idPokl = "JINA-9999"),
        )
        for ((i, p) in pripady.withIndex()) {
            val d = p.second.copy(poradCis = "K0-$now-$i")
            vypisOdpoved(o, s, p.first, EetXml.dataElement(EetXml.dataAttributes(d)))
        }
        val radne = EetXml.dataElement(EetXml.dataAttributes(zaklad.copy(poradCis = "K0-$now-x")))
        for (vadne in listOf("CZ123", "XX00000019")) {
            vypisOdpoved(o, s, "nepustí Nastavení: $vadne", radne.replace("CZ00000019", vadne))
        }
    }

    private suspend fun vypisOdpoved(o: KtorEetOdesilac, s: EetSigner, popis: String, data: String) {
        val p = o.priprav(s, TrzbaHlavicka.prvni(epochSecondsNow(), overeni = null), data)
        val r = (p as? Priprava.Ok)?.let { o.odesli(it.zprava, 10_000).result }
        val text = when (r) {
            null -> "příprava odmítla: ${p::class.simpleName}"
            is EetResult.Prijato -> "PŘIJATO, varování ${r.varovani}"
            else -> r.toString()
        }
        println("KROK0 | $popis | $text")
        delay(ROZESTUP_MS)
    }

    private companion object {
        /** Slušný odstup mezi zprávami na playground. */
        const val ROZESTUP_MS = 500L
    }
}
