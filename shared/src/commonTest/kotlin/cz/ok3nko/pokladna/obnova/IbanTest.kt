package cz.ok3nko.pokladna.obnova

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IbanTest {
    @Test
    fun ibanSePisePoCtyrechZnacich() {
        assertEquals("CZ65 0800 0000 1920 0014 5399", ibanPoCtyrech("CZ6508000000192000145399"))
        // vstup s mezerami a malými písmeny se normalizuje
        assertEquals("CZ65 0800 0000 1920 0014 5399", ibanPoCtyrech("cz65 0800 0000 1920 0014 5399"))
        assertEquals("CZ65 08", ibanPoCtyrech("CZ6508"))
    }

    @Test
    fun varovaniOZmeneUctuJenProDvaRoznePrazdneIban() {
        assertTrue(jeZmenaUctu("CZ6508000000192000145399", "CZ0708000000001019002014"))
        assertFalse(jeZmenaUctu("CZ6508000000192000145399", "cz65 0800 0000 1920 0014 5399"))
        // prázdný IBAN v telefonu nebo v záloze změnu účtu nehlásí
        assertFalse(jeZmenaUctu("", "CZ6508000000192000145399"))
        assertFalse(jeZmenaUctu("CZ6508000000192000145399", " "))
    }

    @Test
    fun stejnyUcetSePoznaPoNormalizaci() {
        assertTrue(stejnyUcet("CZ6508000000192000145399", "cz65 0800 0000 1920 0014 5399"))
        assertFalse(stejnyUcet("CZ6508000000192000145399", "CZ6508000000192000145398"))
    }

    @Test
    fun ztrataUctuJenKdyzTelefonUcetMaAZalohaNe() {
        assertTrue(jeZtrataUctu("CZ6508000000192000145399", null))
        assertTrue(jeZtrataUctu("CZ6508000000192000145399", " "))
        assertFalse(jeZtrataUctu(null, null))
        assertFalse(jeZtrataUctu("CZ6508000000192000145399", "CZ6508000000192000145399"))
    }
}
