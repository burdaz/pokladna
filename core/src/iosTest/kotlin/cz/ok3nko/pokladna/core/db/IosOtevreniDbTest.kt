package cz.ok3nko.pokladna.core.db

import kotlin.test.Test
import kotlin.test.assertEquals

/** Testy jen pro iOS (14). */
class IosOtevreniDbTest {

    /**
     * 14 (informativně): pragmy čtené mimo transakci (čtecí spojení SQLiteru, `query_only`)
     * jsou stejné – SQLiter je z `Extended` nastavuje na každém spojení.
     */
    @Test
    fun pragmyNaCtecimSpojeni() = vAdresari { adresar ->
        otevriDb(platforma.tovarna(adresar), parametry()).pouzij { d ->
            val hodnoty = PragmyDb.OCEKAVANE.mapValues { (pragma, _) -> d.dotazString("PRAGMA $pragma") }
            println("14 iOS čtecí spojení: $hodnoty")
            assertEquals(emptyList(), PragmyDb.porovnej(PragmyDb.OCEKAVANE, hodnoty))
        }
    }
}
