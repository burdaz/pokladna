package cz.ok3nko.eet.certifikat

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * CHYBA (nález testera PR 4a): `JmenoX500.zobrazeni()` zkracuje na 256 znaků přes `substring(0, 255) + "…"`
 * po UTF-16 jednotkách. Leží-li na indexu 254 horní polovina surogátního páru (znak mimo BMP, např. emoji),
 * výsledek končí osamoceným surogátem – neplatný UTF-16, který `zobrazeni()` jinak escapuje (`SURROGATE`).
 * Do DB a UI (docs/31 kap. 2.4) tak jde řetězec, který nejde převést do UTF-8 (iOS `NSString.UTF8String`
 * vrací NULL, JVM/Android ho nahradí `?`).
 */
class ZobrazeniZkraceniTest {

    private fun zobrazeni(vararg hodnoty: String): String {
        val rdn = hodnoty.map { Der.rdn(Der.atv(Der.OID_O, Der.utf8(it))) }.toTypedArray()
        val der = CertDer(subjekt = Der.jmeno(*rdn)).der()
        return assertIs<VysledekDer.Ok>(DerCteni.certifikat(der, MAX_DER_CA_B)).udaje.subjekt.zobrazeni()
    }

    private fun osamoceneSurogaty(s: String): List<Int> = s.indices.filter { i ->
        val c = s[i]
        when {
            c.isHighSurrogate() -> i + 1 >= s.length || !s[i + 1].isLowSurrogate()
            c.isLowSurrogate() -> i == 0 || !s[i - 1].isHighSurrogate()
            else -> false
        }
    }

    @Test
    fun zkraceniNerozdeliSurogatniPar() {
        val emoji = "😀" // U+1F600, 4 B UTF-8, 2 znaky UTF-16
        // posun o 0 a 1 znak v první zobrazené RDN (= poslední v DER): v jednom z případů padne horní
        // surogát přesně na index 254
        listOf("", "a").forEach { posun ->
            val hodnota = emoji.repeat(63) // 252 B ≤ 256 B
            val z = zobrazeni(hodnota, hodnota, posun + hodnota)
            assertTrue(z.length <= JmenoX500.MAX_ZOBRAZENI, "délka ${z.length}")
            assertTrue(z.endsWith("…"))
            assertEquals(emptyList(), osamoceneSurogaty(z), "posun '$posun': osamocený surogát v zobrazení")
        }
    }
}
