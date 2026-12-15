package cz.ok3nko.pokladna.core.konfigurace

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs

/** Parsování a kontrola bankovního účtu (docs/34 kap. 3.1; vektory ČNB). */
class IbanTest {
    private val nbsp = Char(0x00A0)
    private val uzkyNbsp = Char(0x202F)

    private fun ok(vstup: String) = assertIs<VysledekUctu.Ok>(Iban.parsuj(vstup), vstup)

    private fun chyba(vstup: String) = assertIs<VysledekUctu.Chyba>(Iban.parsuj(vstup), vstup).chyba

    @Test
    fun vektoryCnbObemaSmery() {
        val a = ok("19-2000145399/0800")
        assertEquals("CZ6508000000192000145399", a.iban.hodnota)
        assertEquals(ZdrojUctu.CESKE_CISLO, a.zdroj)
        assertEquals("19-2000145399/0800", a.iban.ceskeCislo())
        val b = ok("178124-4159/0710")
        assertEquals("CZ6907101781240000004159", b.iban.hodnota)
        assertEquals("178124-4159/0710", b.iban.ceskeCislo())
        val c = ok("CZ6508000000192000145399")
        assertEquals(ZdrojUctu.IBAN, c.zdroj)
        assertEquals("19-2000145399/0800", c.iban.ceskeCislo())
        assertEquals("CZ65 0800 0000 1920 0014 5399", c.iban.formatovany())
        assertEquals(a.iban, c.iban)
        assertEquals(a.iban.hashCode(), c.iban.hashCode())
        assertEquals(emptySet(), c.varovani)
        assertEquals("178124-4159/0710", ok("CZ6907101781240000004159").iban.ceskeCislo())
    }

    @Test
    fun cisloBezPredcisli() {
        val u = ok("2000145399/0800")
        assertEquals("CZ7908000000002000145399", u.iban.hodnota)
        assertEquals("2000145399/0800", u.iban.ceskeCislo())
        assertEquals(u.iban, ok(u.iban.ceskeCislo()).iban)
    }

    @Test
    fun mezeryNbspAVelikostPismen() {
        val ocekavano = "CZ6508000000192000145399"
        assertEquals(ocekavano, ok("CZ65 0800 0000 1920 0014 5399").iban.hodnota)
        assertEquals(ocekavano, ok("  cz65${nbsp}0800${uzkyNbsp}0000 1920\t0014 5399\n").iban.hodnota)
        assertEquals(ocekavano, ok(" 19 - 2000145399 / 0800 ").iban.hodnota)
    }

    @Test
    fun chybyFormatu() {
        assertEquals(ChybaUctu.PRAZDNY, chyba(""))
        assertEquals(ChybaUctu.PRAZDNY, chyba(" $nbsp $uzkyNbsp"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("abc"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("19-2000145399"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("19-2000145399/08000"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("19-2000145399/08A0"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("1-2-3/0800"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("1234567-2000145399/0800"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("19-20001453990/0800"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("19-20001453A9/0800"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("-2000145399/0800"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("/0800"))
        assertEquals(ChybaUctu.NEZNAMY_FORMAT, chyba("CZ65080000001920001453X9"))
    }

    @Test
    fun chybyIban() {
        assertEquals(ChybaUctu.NENI_CZ, chyba("DE89370400440532013000"))
        assertEquals(ChybaUctu.NENI_CZ, chyba("SK3112000000198742637541"))
        assertEquals(ChybaUctu.IBAN_DELKA, chyba("CZ650800000019200014539"))
        assertEquals(ChybaUctu.IBAN_DELKA, chyba("CZ65080000001920001453990"))
        assertEquals(ChybaUctu.IBAN_KONTROLNI_SOUCET, chyba("CZ6608000000192000145399"))
        assertEquals(ChybaUctu.IBAN_KONTROLNI_SOUCET, chyba("CZ6508000000192000145398"))
    }

    @Test
    fun chybyCeskehoCisla() {
        assertEquals(ChybaUctu.PREDCISLI_KONTROLNI_SOUCET, chyba("20-2000145399/0800"))
        assertEquals(ChybaUctu.CISLO_KONTROLNI_SOUCET, chyba("19-2000145390/0800"))
        assertEquals(ChybaUctu.CISLO_MALO_CISLIC, chyba("5/0800"))
        assertEquals(ChybaUctu.CISLO_MALO_CISLIC, chyba("0000000000/0800"))
        assertEquals(ChybaUctu.CISLO_MALO_CISLIC, chyba("19-1000000000/0800"))
    }

    /** Zadaný IBAN prochází stejnou kontrolou počtu nenulových číslic čísla účtu jako převod z českého čísla. */
    @Test
    fun ibanSMalemCislemUctuJeChyba() {
        fun ibanPro(bban: String): String {
            var zbytek = 0
            for (c in bban + "123500") zbytek = (zbytek * 10 + (c - '0')) % 97
            return "CZ" + (98 - zbytek).toString().padStart(2, '0') + bban
        }
        assertEquals(ChybaUctu.CISLO_MALO_CISLIC, chyba(ibanPro("0800" + "000019" + "0000000001")))
        assertEquals(ChybaUctu.CISLO_MALO_CISLIC, chyba(ibanPro("0800" + "000000" + "0000000000")))
        // dvě nenulové číslice stačí (mod 11 jen varování)
        assertIs<VysledekUctu.Ok>(Iban.parsuj(ibanPro("0800" + "000000" + "0000000011")))
    }

    /** IBAN s platným mod 97, ale českým číslem bez platného mod 11: použitelný, jen varování. */
    @Test
    fun vnitriMod11JenVarovani() {
        val u = ok("CZ1708000000192000145390")
        assertEquals(setOf(VarovaniUctu.VNITRNI_MOD11), u.varovani)
        assertEquals("19-2000145390/0800", u.iban.ceskeCislo())
    }

    @Test
    fun toStringBezCislaUctu() {
        val u = ok("19-2000145399/0800")
        assertEquals("Iban(CZ…)", u.iban.toString())
        assertFalse(u.toString().contains("2000145399"))
        assertFalse(u.toString().contains("6508"))
    }
}
