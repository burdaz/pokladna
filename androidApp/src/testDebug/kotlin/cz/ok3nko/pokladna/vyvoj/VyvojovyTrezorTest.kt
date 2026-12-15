package cz.ok3nko.pokladna.vyvoj

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private const val CAS_VYSSI = 1_800_000_000L
private const val CAS_NIZSI = 1_790_000_000L
private const val CAS_MIMO_ROZSAH = 5L

class VyvojovyTrezorTest {

    @Test
    fun produkceVyhodiVyjimku() {
        assertFailsWith<IllegalArgumentException> { VyvojovyTrezor(EetEnvironment.PRODUKCE) }
    }

    @Test
    fun playgroundFunguje() {
        val t = VyvojovyTrezor(EetEnvironment.PLAYGROUND)
        val p = EetEnvironment.PLAYGROUND
        assertFalse(t.podporujeStavRady)
        assertEquals(Trezor.Chybi, t.znackaInstalace(p))
        assertTrue(t.ulozZnackuInstalace(p, "abc"))
        assertEquals(Trezor.Nalezeno("abc"), t.znackaInstalace(p))
        assertEquals(Trezor.Chybi, t.casFs(p))
        assertTrue(t.ulozCasFs(p, CAS_VYSSI))
        assertTrue(t.ulozCasFs(p, CAS_NIZSI))
        assertEquals(Trezor.Nalezeno(CAS_VYSSI), t.casFs(p))
        assertFalse(t.ulozCasFs(p, CAS_MIMO_ROZSAH))
    }
}
