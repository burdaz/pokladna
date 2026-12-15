package cz.ok3nko.eet.certifikat

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * [MERGE] Konstanty `ZnameCa.VYCHOZI` přepočítané vlastním parserem a `Sha256` z veřejných DER (C6 A) a porovnané
 * s docs/02 kap. 2.1 (otisk a SKI opsané z tabulky; ne z OpenSSL `-fingerprint` s `-ext`).
 */
class ZnameCaTest {

    /** docs/02 kap. 2.1: (DER, prostředí, role, SKI z tabulky). */
    private val zdroje = listOf(
        Triple(VerejneCa.PROD_ROOT, "PROD_ROOT", "4F:C5:07:C8:11:E6:03:15:3F:B9:04:A7:35:D6:C2:F8:7F:DB:92:BA"),
        Triple(VerejneCa.PROD_SUB, "PROD_SUB", "4A:FE:CC:D2:3B:39:40:2C:91:75:63:DF:11:11:BC:96:E9:15:6B:64"),
        Triple(VerejneCa.PG_ROOT, "PG_ROOT", "27:62:6C:8F:48:9D:EF:37:F8:DE:84:13:87:E8:E5:28:0B:46:E5:41"),
        Triple(VerejneCa.PG_SUB, "PG_SUB", "9E:C2:3A:59:40:F8:DA:08:6D:AD:33:6B:45:1E:7B:62:48:49:51:77"),
    )

    private fun prostredi(nazev: String) =
        if (nazev.startsWith("PROD")) EetEnvironment.PRODUKCE else EetEnvironment.PLAYGROUND

    private fun role(nazev: String) = if (nazev.endsWith("ROOT")) ZnamaCa.Role.ROOT else ZnamaCa.Role.SUB

    @Test
    fun konstantyOdpovidajiVerejnymDer() {
        assertEquals(4, ZnameCa.VYCHOZI.ca.size)
        zdroje.forEach { (der, nazev, skiDocs) ->
            val u = assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje
            val k = ZnameCa.VYCHOZI.ca.single { it.prostredi == prostredi(nazev) && it.role == role(nazev) }
            assertEquals(Sha256.digest(der).naHex(), k.otiskSha256, nazev)
            assertEquals(u.otiskSha256, k.otiskSha256, nazev)
            assertEquals(VerejneCa.OTISKY_DOCS_02.getValue(nazev).lowercase(), k.otiskSha256, nazev)
            assertEquals(u.ski!!.naHex(), k.ski, nazev)
            assertEquals(skiDocs.replace(":", "").lowercase(), k.ski, nazev)
            assertEquals(Sha256.digest(u.subjekt.der).naHex(), k.subjektSha256, nazev)
            assertEquals(u.subjekt.cn, k.cn, nazev)
            assertEquals(k.role == ZnamaCa.Role.ROOT, u.jeSelfSigned, nazev)
            assertEquals(true, u.jeCa, nazev)
            assertEquals(k.prostredi == EetEnvironment.PLAYGROUND, k.cn.startsWith("playground "), nazev)
        }
    }

    @Test
    fun hledaniPodleOtiskuARole() {
        val z = ZnameCa.VYCHOZI
        val pgSub = z.ca.single { it.prostredi == EetEnvironment.PLAYGROUND && it.role == ZnamaCa.Role.SUB }
        assertEquals(pgSub, z.najdi(pgSub.otiskSha256, ZnamaCa.Role.SUB))
        assertEquals(null, z.najdi(pgSub.otiskSha256, ZnamaCa.Role.ROOT))
        assertTrue(z.jeZnameSki(pgSub.ski))
        assertFalse(z.jeZnameSki(pgSub.ski.uppercase()))
        assertFalse(z.toString().isEmpty())
    }
}
