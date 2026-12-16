@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/** `NovaTrzba.celkem` a `typ` odpovídají zapsané tržbě i `posledniTrzba()` (hotově, QR, storno). */
class NovaTrzbaCelkemTypTest {
    @Test
    fun hotoveQrAStornoNesouCelkemATyp() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()

        val hotove = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(h(4_500), hotove.celkem)
        assertEquals(TypTrzby.PRODEJ, hotove.typ)
        souhlasi(c, hotove.id.hodnota, hotove.celkem.hodnota, "PRODEJ")
        assertEquals(hotove.celkem, assertNotNull(c.prodej.posledniTrzba().ok()).celkem)

        val r = c.prodej.rezervujQr(listOf(pol(cena = 10_000)), h(10_000), h(2_000)).ok()
        val qr = c.prodej.zaplacenoQr(r.poradCis, h(10_000), h(2_000)).ok()
        assertEquals(h(10_000), qr.celkem)
        assertEquals(TypTrzby.PRODEJ, qr.typ)
        souhlasi(c, qr.id.hodnota, 10_000, "PRODEJ")
        val posledniQr = assertNotNull(c.prodej.posledniTrzba().ok())
        assertEquals(qr.id, posledniQr.id)
        assertEquals(qr.celkem, posledniQr.celkem)
        assertEquals(qr.typ, posledniQr.typ)

        val storno = c.prodej.storno(qr.id, h(10_000), ZpusobVraceni.HOTOVE).ok()
        assertEquals(h(-10_000), storno.celkem)
        assertEquals(TypTrzby.STORNO, storno.typ)
        souhlasi(c, storno.id.hodnota, -10_000, "STORNO")
        val posledniStorno = assertNotNull(c.prodej.posledniTrzba().ok())
        assertEquals(storno.id, posledniStorno.id)
        assertEquals(storno.celkem, posledniStorno.celkem)
        assertEquals(storno.typ, posledniStorno.typ)

        val prevodem = c.prodej.storno(hotove.id, h(1_500), ZpusobVraceni.PREVOD).ok()
        assertEquals(h(-1_500), prevodem.celkem)
        assertEquals(TypTrzby.STORNO, prevodem.typ)
        souhlasi(c, prevodem.id.hodnota, -1_500, "STORNO")
        assertEquals(prevodem.celkem, assertNotNull(c.prodej.posledniTrzba().ok()).celkem)
    }

    private fun souhlasi(c: cz.ok3nko.pokladna.core.PokladnaCore, id: Long, celkem: Long, typ: String) {
        assertEquals(
            listOf("$celkem|$typ"),
            c.driver.radky("SELECT celk_trzba, typ FROM trzba WHERE id = $id", 2),
        )
    }
}
