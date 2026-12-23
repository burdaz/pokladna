package cz.ok3nko.pokladna.zkouska

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Zkušební výtisk nesmí nést vlastní text účtenky (docs/51 kap. 9, `45` kap. 3.4). Pojistka je `cistVzhled = false`
 * v otevření zkušební DB; chování `core` s uloženým klíčem a `cistVzhled = false` (výsledek `ZADNY`) ověřují testy
 * `core` (`EvidenceUctenekDbTest`, `VzhledChybaCteniDbTest`), pravidlo `cistVzhledUctenky` `GrafyProvozuTest`. Tento
 * test hlídá poslední článek: že graf pravidlo skutečně předává do `OtevreniParametry` (kontroluje se zdroj, graf se
 * na hostiteli spustit nedá). Běží v adresáři `shared/`.
 */
class ZapojeniVzhleduZkouskyTest {
    private val zdroj = File("src/commonMain/kotlin/cz/ok3nko/pokladna/di/ModulyProstredi.kt").readText()

    @Test
    fun otevreniPredavaPravidloVzhleduPresFunkci() {
        val otevreni = zdroj.substringAfter("OtevreniParametry(").substringBefore("\n                ),")
        assertTrue(
            "cistVzhled = cistVzhledUctenky(overene)" in otevreni,
            "OtevreniParametry bez cistVzhled:\n$otevreni",
        )
        assertEquals(
            1,
            Regex("""cistVzhled\s*=""").findAll(zdroj).count(),
            "cistVzhled se nastavuje jen na jednom místě (bez pevné hodnoty true)",
        )
    }

    @Test
    fun pravidloVypinaVzhledJenVeZkousce() {
        val pravidlo = zdroj.lines().first { "fun cistVzhledUctenky(" in it }
        assertTrue(pravidlo.trim().endsWith("overene.provoz != Provoz.ZKUSEBNI"), pravidlo)
    }
}
