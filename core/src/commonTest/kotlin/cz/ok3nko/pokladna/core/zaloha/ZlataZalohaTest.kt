package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.sCore
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Zlatá záloha formátu v1 (docs/43 kap. 6.2): skutečný výstup `Zaloha.vytvor()` z fixtury všech tabulek (smyšlená
 * data) uložený v repu jako Base64 ([ZlataZalohaV1]). Zaručuje, že zálohy vydané dnešní verzí půjdou obnovit i za rok.
 * Při změně validátoru, který ji odmítne, se **nemění záloha**, ale validátor (nebo se vědomě zavede nová verze formátu).
 */
@OptIn(ExperimentalEncodingApi::class)
class ZlataZalohaTest {
    private fun zip(): ByteArray = Base64.decode(ZlataZalohaV1.CASTI.joinToString(""))

    @Test
    fun zlataZalohaMaOcekavanouVelikost() {
        assertEquals(ZlataZalohaV1.BAJTU, zip().size)
    }

    @Test
    fun zlataZalohaFormatuV1JdeObnovit() = sCore { _ ->
        val zip = zip()
        // balení zatím jen JVM a Android; na iOS se vstup obnovy přeskočí
        val (v, novy) = nactiDoNovehoTelefonu(zip)
        try {
            if (v is ObnovaVysledek.Nepodporovano) return@sCore
            val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v).hodnota
            assertEquals(CAS_ZALOHY, n.vytvoreno)
            assertEquals(1L, n.schema)
            assertEquals(4L, n.pocetTrzeb)
            assertEquals(2L, n.ceka)
            assertEquals(1L, n.odmitnuto)
            assertEquals("CZ6508000000192000145399", n.prodejce!!.iban)
        } finally {
            platforma.smaz(novy)
        }
    }
}
