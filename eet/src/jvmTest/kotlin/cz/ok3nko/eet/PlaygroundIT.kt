package cz.ok3nko.eet

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.crypto.P12Loader
import cz.ok3nko.eet.model.TrzbaData
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.transport.SurovaOdpoved
import cz.ok3nko.eet.transport.posliSoap
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetResponseParser
import cz.ok3nko.eet.xml.EetXml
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
            println("PŘESKOČENO: nastavte EET_PLAYGROUND=1"); return null
        }
        val pw = File(dir, "password_pokladni_cert_playground.txt")
        val p12 = File(dir, "CA_EET-Playground-CZ00000019.p12")
        check(pw.exists() && p12.exists()) { "Chybí testovací p12 v $dir" }
        return P12Loader.load(p12.readBytes(), pw.readText().trim()).signer
    }

    private fun client(): EetClient? =
        signer()?.let { EetClient(EetEnvironment.PLAYGROUND, it, timeoutMillis = 10_000) }

    private fun data(now: Long) = TrzbaData(
        eicPopl = "CZ00000019",
        idJednotky = 181,
        idPokl = "TEST1",
        poradCis = "T$now",
        datTrzby = now,
        celkTrzbaHalere = 12_300,
    )

    @Test
    fun ostryModNaPlaygrounduVratiFiktivniPok() = runBlocking<Unit> {
        val c = client() ?: return@runBlocking
        val now = epochSecondsNow()
        val dataElement = EetXml.dataElement(EetXml.dataAttributes(data(now)))

        val prvni = c.odeslat(TrzbaHlavicka.prvni(now), dataElement)
        println("1. pokus: $prvni")
        val r = assertIs<EetResult.Prijato>(prvni.result)
        assertTrue(r.test)
        assertTrue(r.pok.endsWith("-ff", ignoreCase = true), "POK z playgroundu končí -ff: ${r.pok}")
        assertEquals(prvni.uuidZpravy, r.uuidZpravy)
        assertTrue(abs(r.datPrij - now) < 300, "dat_prij ${r.datPrij} vs. $now")
        assertEquals(200, r.httpStatus)
        assertNotNull(r.transactionId)

        // opakované zaslání téže tržby: nové UUID, prvni_zaslani=false, stejná Data
        val druhy = c.odeslat(TrzbaHlavicka.opakovani(epochSecondsNow()), dataElement)
        println("2. pokus: $druhy")
        val r2 = assertIs<EetResult.Prijato>(druhy.result)
        assertNotEquals(prvni.uuidZpravy, druhy.uuidZpravy)
        assertEquals(druhy.uuidZpravy, r2.uuidZpravy)
        assertEquals(200, r2.httpStatus)
    }

    @Test
    fun overovaciModVratiChybu0() = runBlocking<Unit> {
        val c = client() ?: return@runBlocking
        val now = epochSecondsNow()
        val p = c.odeslat(TrzbaHlavicka.prvni(now, overeni = true), data(now))
        println("ověřovací mód: $p")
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
            EetXml.hlavickaAttributes(TrzbaHlavicka.prvni(now)),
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

        val r = assertIs<EetResult.Prijato>(EetResponseParser.parse(telo.status, telo.text, telo.transactionId))
        assertTrue(r.test)
        assertTrue(r.pok.endsWith("-ff", ignoreCase = true), "POK z playgroundu končí -ff: ${r.pok}")
        assertEquals(zprava.uuidZpravy, r.uuidZpravy)
        assertTrue(abs(r.datPrij - now) < 300, "dat_prij ${r.datPrij} vs. $now")
    }
}
