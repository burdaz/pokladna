package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals

/** U6 (docs/34): QR část nad 9 999 999,99 Kč se odmítne před spotřebováním čísla. */
class QrLimitCastkyTest {
    @Test
    fun qrCastNadLimitNespotrebujeCislo() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val nad = ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaQrMimoRozsah)
        assertEquals(nad, c.prodej.rezervujQr(listOf(pol(cena = 1_000_000_000)), h(1_000_000_000)))
        // kombinace: celkem − hotově = 1 000 000 000
        assertEquals(
            nad,
            c.prodej.rezervujQr(listOf(pol(cena = 1_500_000_000)), h(1_500_000_000), h(500_000_000)),
        )
        // nic se nespotřebovalo: první číslo řady je stále 1
        val r = c.prodej.rezervujQr(listOf(pol(cena = 1_500_000_000)), h(1_500_000_000), h(500_000_001)).ok()
        assertEquals(999_999_999L, r.castkaQr.hodnota)
        assertEquals("2700000001", r.poradCis)
    }
}
