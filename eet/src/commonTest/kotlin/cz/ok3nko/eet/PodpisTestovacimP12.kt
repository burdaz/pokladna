package cz.ok3nko.eet

import cz.ok3nko.eet.crypto.LoadedCertificate
import cz.ok3nko.eet.vzory.EetDiagnostika
import cz.ok3nko.eet.vzory.FsVzor
import cz.ok3nko.eet.vzory.FsVzory
import cz.ok3nko.eet.xml.EetMessageBuilder
import cz.ok3nko.eet.xml.EetXml
import cz.ok3nko.eet.xml.MessageIds
import kotlin.io.encoding.Base64
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.test.fail

/**
 * Sdílená kontrola podpisu testovacími `.p12` z CAEET_Playground_2026_v1 (S2/S3 v docs/09).
 * Platformní testy (JVM, iOS) jen načtou soubory a předají je sem.
 *
 * `.p12` ani hesla nejsou v gitu (docs/zdroje/ je v .gitignore).
 */
internal object PodpisTestovacimP12 {

    /**
     * Proměnná prostředí s absolutní cestou k adresáři s testovacími `.p12`. Nastavuje ji Gradle
     * (eet/build.gradle.kts), jen když adresář existuje; jinak test s `.p12` vůbec nespustí.
     */
    const val P12_DIR_ENV = "EET_P12_DIR"

    const val PASSWORD_FILE = "password_pokladni_cert_playground.txt"

    /** Hodnota [P12_DIR_ENV]; chybí-li, test selže (spouštět přes Gradle). */
    fun adresar(hodnota: String?): String =
        hodnota?.takeIf { it.isNotEmpty() }
            ?: fail("Není nastavena $P12_DIR_ENV – spouštět přes Gradle (bez docs/zdroje ho Gradle vynechá)")

    /** Název souboru odpovídá EIČ v CN certifikátu. */
    fun p12FileName(eic: String): String = "CA_EET-Playground-$eic.p12"

    /**
     * Pro každý vzor FS načte odpovídající `.p12` a ověří:
     *  - EIČ z CN certifikátu = EIČ v názvu souboru,
     *  - certifikát (DER) = `BinarySecurityToken` vzoru,
     *  - podpis kanonického SignedInfo = `SignatureValue` vzoru bajtově (RSA PKCS#1 v1.5 je deterministický),
     *  - sestavená zpráva má DigestValue, SignatureValue i BinarySecurityToken vzoru,
     *  - veřejný golden test diagnostiky ([EetDiagnostika]) hlásí shodu.
     */
    fun overVsechnyVzory(nacti: (FsVzor) -> LoadedCertificate) {
        FsVzory.ALL.forEach { v -> overVzor(v, nacti(v)) }
    }

    private fun overVzor(v: FsVzor, loaded: LoadedCertificate) {
        assertEquals(v.eic, loaded.eic, "EIČ z CN certifikátu (${loaded.subject})")
        assertEquals(
            v.certificateBase64,
            Base64.encode(loaded.signer.certificateDer),
            "${v.eic}: certifikát ≠ BinarySecurityToken vzoru",
        )

        val signedInfo = EetXml.signedInfo(v.bodyId, v.digestValue).encodeToByteArray()
        assertEquals(
            v.signatureValue,
            Base64.encode(loaded.signer.sign(signedInfo)),
            "${v.eic}: podpis SignedInfo ≠ SignatureValue vzoru",
        )

        val ids = MessageIds(v.bodyId, "X509-T", "SIG-T", "KI-T", "STR-T")
        val msg = EetMessageBuilder(loaded.signer).build(v.hlavicka, EetXml.dataElement(v.data), ids)
        assertEquals(v.digestValue, msg.digestBase64, "${v.eic}: DigestValue")
        assertTrue(
            msg.xml.contains("<ds:SignatureValue>${v.signatureValue}</ds:SignatureValue>"),
            "${v.eic}: SignatureValue ve zprávě",
        )
        assertTrue(
            msg.xml.contains("\">${v.certificateBase64}</wsse:BinarySecurityToken>"),
            "${v.eic}: BinarySecurityToken ve zprávě",
        )

        val golden = assertNotNull(EetDiagnostika.goldenTest(loaded.signer, v.eic), "${v.eic}: vzor nenalezen")
        assertTrue(golden.digestOk && golden.podpisOk && golden.shoda, "${v.eic}: golden test diagnostiky $golden")
    }
}
