package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere
import kotlin.test.Test
import kotlin.test.assertEquals

/** Zadání rozpadu (docs/50 kap. 3). */
class RozpadTest {
    private val celkem = Halere(25_000)

    @Test
    fun prazdnyANulovyVstup() {
        assertEquals(Rozpad.Prazdny, overRozpad("", celkem))
        assertEquals(Rozpad.Prazdny, overRozpad("0", celkem))
    }

    @Test
    fun hotoveMusiBytMensiNezCelek() {
        assertEquals(Rozpad.HotoveNeniMensi, overRozpad("250", celkem))
        assertEquals(Rozpad.HotoveNeniMensi, overRozpad("251", celkem))
        assertEquals(Rozpad.Platny(Halere(24_900), Halere(100)), overRozpad("249", celkem))
        assertEquals(Rozpad.Platny(Halere(10_000), Halere(15_000)), overRozpad("100", celkem))
    }

    @Test
    fun haleryNeseQr() {
        assertEquals(Rozpad.Platny(Halere(10_000), Halere(15_050)), overRozpad("100", Halere(25_050)))
        assertEquals(Rozpad.Platny(Halere(25_000), Halere(50)), overRozpad("250", Halere(25_050)))
    }

    @Test
    fun limitQrSeHlidaNaQrCasti() {
        assertEquals(Rozpad.QrNadLimit, overRozpad("1", Halere(1_000_000_100)))
        assertEquals(Rozpad.Platny(Halere(100), Halere(999_999_999)), overRozpad("1", Halere(1_000_000_099)))
    }
}
