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

    /** Pozice prvního neúplného escape (`\` na konci, `\u` bez 4 hex číslic), jinak −1. */
    private fun neuplnyEscape(s: String): Int {
        var i = 0
        var vada = -1
        while (i < s.length && vada < 0) {
            if (s[i] != '\\') {
                i++
            } else if (i + 1 >= s.length) {
                vada = i
            } else if (s[i + 1] == 'u') {
                val hex = s.substring(i + 2, minOf(s.length, i + 6))
                if (hex.length < 4 || hex.any { it !in "0123456789ABCDEF" }) vada = i
                i += 6
            } else {
                i += 2
            }
        }
        return vada
    }

    @Test
    fun zkraceniNerozdeliEscape() {
        // RFC 4514 escape (2 znaky) i \uXXXX (6 znaků): každý posun 0–5 posune řez na jinou pozici v escape
        listOf(",".repeat(200), "\u0007".repeat(200), "‮".repeat(80)).forEach { obsah ->
            (0..5).forEach { posun ->
                val z = zobrazeni(obsah, "a".repeat(posun) + obsah)
                assertTrue(z.length <= JmenoX500.MAX_ZOBRAZENI, "délka ${z.length}")
                assertTrue(z.endsWith("…"), z)
                assertEquals(-1, neuplnyEscape(z.removeSuffix("…")), "posun $posun: $z")
            }
        }
    }

    @Test
    fun zkraceniPoCelychEscapech() {
        // 42 × \u0007 (252 znaků) + "O=" (2) = 254 ≤ 255: další escape by přesáhl → hned „…“
        val z = zobrazeni("\u0007".repeat(100))
        assertEquals("O=" + "\\u0007".repeat(42) + "…", z)
        // přesně 256 znaků se nezkracuje
        val presne = zobrazeni("x".repeat(254))
        assertEquals(JmenoX500.MAX_ZOBRAZENI, presne.length)
        assertTrue(!presne.endsWith("…"))
    }
}
