package cz.ok3nko.pokladna.core.export

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * NÁLEZ (tester, 16. 12. 2026; nízká závažnost): `Csv.castka` a `ExportGenerator.mnozstvi` počítají absolutní
 * hodnotu jako `-x`, což pro `Long.MIN_VALUE` přeteče. Výsledek `--92233720368547758,-8` porušuje tvar
 * `-?[0-9]+,[0-9]{2}` (docs/35 kap. 7.2). Sloupce tržby a rezervace omezují CHECKy, ale `polozka.cena_jednotkova`,
 * `cena_celkem` a `mnozstvi_tisicin` schéma neomezuje (např. obnova z upravené zálohy). Hodnota končí uvnitř
 * neutralizovaného textu `polozky`, vzorec tedy nevznikne – jde o porušení kontraktu formátovače.
 */
class CsvKrajniHodnotyTest {
    @Test
    fun castkaMaTvarIProKrajniHodnotyLong() {
        val tvar = Regex("-?[0-9]+,[0-9]{2}")
        for (h in listOf(Long.MAX_VALUE, Long.MIN_VALUE + 1, Long.MIN_VALUE)) {
            assertTrue(tvar.matches(Csv.castka(h)), "castka($h) = ${Csv.castka(h)}")
        }
        assertEquals("-92233720368547758,08", Csv.castka(Long.MIN_VALUE))
    }

    @Test
    fun mnozstviMaTvarIProKrajniHodnotyLong() {
        val tvar = Regex("-?[0-9]+(,[0-9]{1,3})?")
        for (m in listOf(Long.MAX_VALUE, Long.MIN_VALUE + 1, Long.MIN_VALUE)) {
            assertTrue(tvar.matches(ExportGenerator.mnozstvi(m)), "mnozstvi($m) = ${ExportGenerator.mnozstvi(m)}")
        }
        assertEquals("-9223372036854775,808", ExportGenerator.mnozstvi(Long.MIN_VALUE))
    }
}
