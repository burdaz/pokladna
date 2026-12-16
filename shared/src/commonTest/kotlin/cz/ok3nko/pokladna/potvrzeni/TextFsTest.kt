package cz.ok3nko.pokladna.potvrzeni

import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.warn_fs_ahead
import cz.ok3nko.pokladna.resources.warn_fs_date
import cz.ok3nko.pokladna.resources.warn_fs_eic_cert
import cz.ok3nko.pokladna.resources.warn_fs_eic_delegating
import cz.ok3nko.pokladna.resources.warn_fs_eic_same
import cz.ok3nko.pokladna.resources.warn_fs_unit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TextFsTest {
    @Test
    fun odstraniRidiciABidiZnaky() {
        // U+202E (RLO, Cf), U+200B (ZWSP, Cf), U+0007 (BEL, Cc)
        assertEquals("Datum tržby", ocistiTextFs("Datum‮ tržby​\u0007"))
    }

    @Test
    fun znameKodyVarovaniMajiVlastniHlasku() {
        // docs/01 kap. 5.1: 1, 2, 4, 5, 6, 7 = vlastní česká věta (surový text FS se nezobrazí)
        assertEquals(Res.string.warn_fs_eic_cert, textVarovaniFsRes(1))
        assertEquals(Res.string.warn_fs_eic_delegating, textVarovaniFsRes(2))
        assertEquals(Res.string.warn_fs_ahead, textVarovaniFsRes(4))
        assertEquals(Res.string.warn_fs_date, textVarovaniFsRes(5))
        assertEquals(Res.string.warn_fs_unit, textVarovaniFsRes(6))
        assertEquals(Res.string.warn_fs_eic_same, textVarovaniFsRes(7))
    }

    @Test
    fun neznameKodyVarovaniJdouNaObecnouHlaskuSTextemFs() {
        // 3 se ve v4 nepoužívá, 8–999 rezervované; 0 a záporné nejsou varování FS
        listOf(0, 3, 8, 999, -1).forEach { assertNull(textVarovaniFsRes(it), "kód $it") }
    }

    @Test
    fun konceRadkuNahradiMezerouAZkrati() {
        assertEquals("a b c", ocistiTextFs("a\r\nb\n\nc"))
        assertEquals(200, ocistiTextFs("x".repeat(500)).length)
    }
}
