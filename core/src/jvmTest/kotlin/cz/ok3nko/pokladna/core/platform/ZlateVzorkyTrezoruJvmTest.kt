package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Zlaté vzorky ([ZlateVzorkyTrezoru]) odpovídají původní implementaci Androidu ([ReferenceTrezoruV1], docs/52 Q2 B):
 * serializace dá přesně bajty vzorku, rozklad vrátí tytéž položky a čas, neplatná těla odmítne.
 */
class ZlateVzorkyTrezoruJvmTest {
    @Test
    fun serializacePuvodniImplementaceDaBajtyVzorku() {
        for (v in ZlateVzorkyTrezoru.VSE) {
            val o = ReferenceTrezoruV1.Obsah(
                v.polozky.map { ReferenceTrezoruV1.Polozka(it.rok, it.z, it.posledni, it.poradi) },
                v.casFs,
            )
            assertContentEquals(v.bajty, ReferenceTrezoruV1.serializuj(v.prostredi, o), v.nazev)
        }
    }

    @Test
    fun rozkladPuvodniImplementaceVratiObsahVzorku() {
        for (v in ZlateVzorkyTrezoru.VSE) {
            val o = assertNotNull(ReferenceTrezoruV1.rozloz(v.bajty, v.prostredi), v.nazev)
            assertEquals(v.casFs, o.casFs, v.nazev)
            assertEquals(
                v.polozky.map { listOf(it.rok.toLong(), it.z.toLong(), it.posledni, it.poradi) },
                o.polozky.map { listOf(it.rok.toLong(), it.z.toLong(), it.posledni, it.poradi) },
                v.nazev,
            )
        }
    }

    @Test
    fun puvodniImplementaceOdmitneNeplatnaTela() {
        val prod = EetEnvironment.PRODUKCE
        for ((nazev, telo) in ZlateVzorkyTrezoru.NEPLATNE_TELA) {
            assertNull(ReferenceTrezoruV1.rozloz(ReferenceTrezoruV1.sSouctem(telo), prod), nazev)
        }
    }
}
