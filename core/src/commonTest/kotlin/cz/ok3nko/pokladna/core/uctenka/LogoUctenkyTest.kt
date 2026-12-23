package cz.ok3nko.pokladna.core.uctenka

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Model loga: meze rozměrů, délka dat, výplňové bity, obranná kopie, rovnost a `toString` (docs/51 kap. 3). */
class LogoUctenkyTest {
    private fun data(sirka: Int, vyska: Int, bajt: Int = 0) = ByteArray(LogoUctenky.bajtuNaRadek(sirka) * vyska) {
        bajt.toByte()
    }

    @Test
    fun mezeRozmeru() {
        assertNotNull(LogoUctenky.z(8, 8, data(8, 8)))
        assertNotNull(LogoUctenky.z(384, 240, data(384, 240)))
        assertNull(LogoUctenky.z(7, 8, data(8, 8)))
        assertNull(LogoUctenky.z(8, 7, data(8, 8)))
        assertNull(LogoUctenky.z(385, 8, data(385, 8)))
        assertNull(LogoUctenky.z(8, 241, data(8, 241)))
        assertNull(LogoUctenky.z(0, 0, ByteArray(0)))
        assertNull(LogoUctenky.z(-8, 8, ByteArray(8)))
    }

    @Test
    fun delkaDatMusiSedet() {
        assertNull(LogoUctenky.z(9, 8, ByteArray(8)), "9 bodů = 2 bajty na řádek")
        assertNotNull(LogoUctenky.z(9, 8, ByteArray(16)))
        assertNull(LogoUctenky.z(8, 8, ByteArray(7)))
        assertNull(LogoUctenky.z(8, 8, ByteArray(9)))
    }

    @Test
    fun vyplnoveBityMusiBytNulove() {
        // šířka 10 = 2 bajty na řádek, v druhém bajtu platí jen dva horní bity
        val d = ByteArray(16)
        assertNotNull(LogoUctenky.z(10, 8, d))
        d[15] = 0xC0.toByte() // dva platné bity vpravo dole
        assertNotNull(LogoUctenky.z(10, 8, d))
        d[15] = 0xC1.toByte() // výplňový bit
        assertNull(LogoUctenky.z(10, 8, d))
        d[15] = 0x20
        assertNull(LogoUctenky.z(10, 8, d))
        // výplň uprostřed (jiný řádek) se kontroluje také
        val e = ByteArray(16)
        e[3] = 0x01
        assertNull(LogoUctenky.z(10, 8, e))
        // šířka dělitelná 8: výplň neexistuje, platí všechny bity
        assertNotNull(LogoUctenky.z(16, 8, ByteArray(16) { 0xFF.toByte() }))
    }

    @Test
    fun obrannaKopieNaVstupuIVystupu() {
        val vstup = data(8, 8, 0xAA)
        val logo = LogoUctenky.z(8, 8, vstup)!!
        vstup[0] = 0
        assertEquals(0xAA.toByte(), logo.data()[0], "změna vstupu logo nezměnila")
        val ven = logo.data()
        ven[1] = 0
        assertEquals(0xAA.toByte(), logo.data()[1], "změna vydané kopie logo nezměnila")
        assertContentEquals(data(8, 8, 0xAA), logo.data())
    }

    @Test
    fun rovnostPodleObsahu() {
        val a = LogoUctenky.z(8, 8, data(8, 8, 1))!!
        val b = LogoUctenky.z(8, 8, data(8, 8, 1))!!
        assertEquals(a, b)
        assertEquals(a.hashCode(), b.hashCode())
        assertNotEquals(a, LogoUctenky.z(8, 8, data(8, 8, 2)))
        assertNotEquals(a, LogoUctenky.z(8, 9, data(8, 9, 1)))
        assertNotEquals<Any?>(a, null)
        assertNotEquals<Any?>(a, "x")
    }

    @Test
    fun toStringJenRozmery() {
        val s = LogoUctenky.z(8, 16, data(8, 16, 0x5A))!!.toString()
        assertEquals("LogoUctenky(8x16)", s)
    }

    @Test
    fun cernyBodMsbVlevo() {
        val d = ByteArray(16)
        d[0] = 0x80.toByte() // (0,0)
        d[1] = 0x40 // (9,0): druhý bajt, druhý bit zleva
        d[2 + 2 + 1] = 0x80.toByte() // (8,2)
        val logo = LogoUctenky.z(10, 8, d)!!
        assertTrue(logo.cerny(0, 0))
        assertFalse(logo.cerny(1, 0))
        assertTrue(logo.cerny(9, 0))
        assertTrue(logo.cerny(8, 2))
        assertFalse(logo.cerny(-1, 0))
        assertFalse(logo.cerny(10, 0))
        assertFalse(logo.cerny(0, 8))
    }

    @Test
    fun vzhledSLogemMaStrukturniRovnostABezObsahuVToString() {
        val logo = LogoUctenky.z(8, 8, data(8, 8, 1))!!
        val stejne = LogoUctenky.z(8, 8, data(8, 8, 1))!!
        val a = VzhledUctenky(emptyList(), logo = logo)
        assertEquals(a, VzhledUctenky(emptyList(), logo = stejne))
        assertEquals(a.hashCode(), VzhledUctenky(emptyList(), logo = stejne).hashCode())
        assertNotEquals(a, VzhledUctenky.ZADNY)
        assertNotEquals(a, VzhledUctenky(emptyList(), logo = LogoUctenky.z(8, 8, data(8, 8, 2))))
        assertNull(VzhledUctenky.ZADNY.logo)
        assertEquals("VzhledUctenky(odstavcu=0, poskozeno=false, logo=true, poskozeneLogo=false)", a.toString())
        assertNotEquals(VzhledUctenky.ZADNY, VzhledUctenky(emptyList(), poskozeneLogo = true))
        assertEquals("Radek.Obrazek", Radek.Obrazek(logo).toString())
        assertEquals("RadekVystupu.Obrazek", RadekVystupu.Obrazek(logo).toString())
    }
}
