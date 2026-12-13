package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** iOS zpevněné spojení (docs/24 kap. 5.3; bz 2, 3): zpětné čtení `DEFENSIVE`/`TRUSTED_SCHEMA` a limitů. */
class IosZpevneneCteniTest {
    @Test
    fun konfiguraceALimity() = vAdresari { adresar ->
        val zdroj = cesta(adresar, "zdroj")
        platforma.mkdir(zdroj)
        pripravDb(zdroj, PROD) { it.provoz() }
        val t = SouborDb(PROD).odlozeny(1, 1)
        platforma.zapis(cesta(adresar, t.nazev), platforma.cti(cesta(zdroj, SouborDb(PROD).nazev)))
        // přes úložiště: adresář kanonicky (NOFOLLOW odmítá odkaz v cestě dočasného adresáře)
        platforma.uloziste(adresar).otevriNeduveryhodnou(t, false, 2_000).use { s ->
            val c = assertIs<CteciSpojeniIosNeduveryhodne>(s)
            assertEquals(1 to 0, c.konfigurace())
            assertEquals(MAX_DELKA_HODNOTY to MAX_DELKA_SQL, c.limity())
        }
    }
}
