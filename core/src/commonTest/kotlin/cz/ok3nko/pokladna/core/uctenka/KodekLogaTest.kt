package cz.ok3nko.pokladna.core.uctenka

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Kodek loga: round-trip, přesný tvar, odmítnutí vadných hodnot a fuzz (totalita, docs/51 kap. 4.2, 12). */
class KodekLogaTest {
    private fun logo(sirka: Int, vyska: Int, nahoda: Random = Random(sirka * 1000 + vyska)): LogoUctenky {
        val naRadek = LogoUctenky.bajtuNaRadek(sirka)
        val d = nahoda.nextBytes(naRadek * vyska)
        val maska = 0xFF shl (naRadek * 8 - sirka)
        for (y in 0 until vyska) {
            val posledni = y * naRadek + naRadek - 1
            d[posledni] = (d[posledni].toInt() and maska).toByte()
        }
        return LogoUctenky.z(sirka, vyska, d)!!
    }

    @Test
    fun roundTripVRoznychRozmerech() {
        for ((s, v) in listOf(8 to 8, 9 to 8, 15 to 9, 100 to 37, 383 to 239, 384 to 240, 8 to 240, 384 to 8)) {
            val l = logo(s, v)
            assertEquals(l, KodekVzhledu.dekodujLogo(KodekVzhledu.zakodujLogo(l)), "${s}x$v")
        }
    }

    @Test
    fun presnyTvar() {
        val l = LogoUctenky.z(8, 8, ByteArray(8) { 0x0F })!!
        assertEquals("L1;8;8;Dw8PDw8PDw8=", KodekVzhledu.zakodujLogo(l))
        assertEquals(l, KodekVzhledu.dekodujLogo("L1;8;8;Dw8PDw8PDw8="))
    }

    @Test
    fun nejvetsiLogoSeVejdeDoLimituDelky() {
        val s = KodekVzhledu.zakodujLogo(logo(384, 240))
        assertEquals(15_371, s.length)
        assertTrue(s.length <= KodekVzhledu.MAX_DELKA_LOGA)
        assertNotNull(KodekVzhledu.dekodujLogo(s))
    }

    @Test
    fun delkaNadLimitSeOdmitneDrivNezSeRozebira() {
        val platne = KodekVzhledu.zakodujLogo(logo(384, 240))
        assertNull(KodekVzhledu.dekodujLogo(platne + "A".repeat(KodekVzhledu.MAX_DELKA_LOGA - platne.length + 1)))
        assertNull(KodekVzhledu.dekodujLogo("L1;8;8;" + "A".repeat(1_000_000)))
        assertNull(KodekVzhledu.dekodujLogo(platne.repeat(10_000)))
    }

    @Test
    fun neznamaVerzeAVadnaHlavicka() {
        val b64 = "Dw8PDw8PDw8="
        assertNotNull(KodekVzhledu.dekodujLogo("L1;8;8;$b64"))
        val neplatne = listOf(
            "L2;8;8;$b64", "l1;8;8;$b64", "T1;8;8;$b64", "L1;8;8", "L1;8;8;", "L1;8;$b64", "L1;$b64", "L1", "", ";",
            "L1;8;8;$b64;", "L1;8;8;$b64;x", "L1;8;8;;$b64", " L1;8;8;$b64", "L1;8;8;$b64 ", "L1;8;8;$b64\n",
            "L1;;8;$b64", "L1;8;;$b64", "L1;;;$b64",
        )
        for (s in neplatne) assertNull(KodekVzhledu.dekodujLogo(s), s)
    }

    @Test
    fun rozmeryJenKanonickeAVMezich() {
        val b64 = "Dw8PDw8PDw8="
        val neplatne = listOf(
            "L1;+8;8;$b64", "L1;-8;8;$b64", "L1;08;8;$b64", "L1;008;8;$b64", "L1;8;08;$b64", "L1;0;8;$b64",
            "L1;8;0;$b64", "L1;7;8;$b64", "L1;8;7;$b64", "L1;385;8;$b64", "L1;8;241;$b64", "L1;1000;8;$b64",
            "L1;8;1000;$b64", "L1; 8;8;$b64", "L1;8 ;8;$b64", "L1;8e0;8;$b64", "L1;8.0;8;$b64", "L1;\u0668;8;$b64",
            "L1;\uFF18;8;$b64", "L1;2147483648;8;$b64", "L1;99999999999999999999;8;$b64",
        )
        for (s in neplatne) assertNull(KodekVzhledu.dekodujLogo(s), s)
    }

    @Test
    fun delkaDatMusiOdpovidatRozmerum() {
        val b64 = "Dw8PDw8PDw8=" // 8 bajtů
        assertNull(KodekVzhledu.dekodujLogo("L1;8;9;$b64"))
        assertNull(KodekVzhledu.dekodujLogo("L1;9;8;$b64"))
        assertNull(KodekVzhledu.dekodujLogo("L1;16;8;$b64"))
        assertNull(KodekVzhledu.dekodujLogo("L1;8;8;Dw8PDw8PDw8PDw8="))
        assertNull(KodekVzhledu.dekodujLogo("L1;8;8;Dw8PDw8="))
    }

    @Test
    fun nekanonickyBase64SeOdmitne() {
        val neplatne = listOf(
            "Dw8PDw8PDw8", // bez paddingu
            "Dw8PDw8PDw8==", // přebytečný padding
            "Dw8PDw8PDw9=", // nenulové nepoužité bity posledního znaku (jiný řetězec, stejná data)
            "Dw8P Dw8PDw8=", "Dw8P\nDw8PDw8=", "Dw8P-w8PDw8=", "Dw8P_w8PDw8=", "Dw8P*w8PDw8=", "Dw8PDw8PDw8\u00A0",
            "=Dw8PDw8PDw8", "D=w8PDw8PDw8",
        )
        for (b in neplatne) assertNull(KodekVzhledu.dekodujLogo("L1;8;8;$b"), b)
    }

    @Test
    fun nenuloveVyplnoveBityOdmitnute() {
        // šířka 9 = 2 bajty na řádek, platí jen nejvyšší bit druhého bajtu; 0x01 je výplň
        val cisty = ByteArray(16).also { it[1] = 0x80.toByte() }
        val l = LogoUctenky.z(9, 8, cisty)!!
        assertEquals(l, KodekVzhledu.dekodujLogo(KodekVzhledu.zakodujLogo(l)))
        val spinavy = ByteArray(16).also { it[1] = 0x81.toByte() }
        val b64 = kotlin.io.encoding.Base64.Default.encode(spinavy)
        assertNull(KodekVzhledu.dekodujLogo("L1;9;8;$b64"))
    }

    @Test
    fun fuzzNahodneRetezceANikdyNeVyjimka() {
        val nahoda = Random(20261223)
        val abeceda = "L1;0123456789=+/ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz-_ \n\u00E9\uD83D\uDE00"
        repeat(20_000) {
            val s = buildString { repeat(nahoda.nextInt(0, 60)) { append(abeceda[nahoda.nextInt(abeceda.length)]) } }
            KodekVzhledu.dekodujLogo(s) // jen nesmí vyhodit
        }
        // hlavička platná, tělo náhodné
        repeat(5_000) {
            val telo = buildString { repeat(nahoda.nextInt(0, 30)) { append(abeceda[nahoda.nextInt(abeceda.length)]) } }
            KodekVzhledu.dekodujLogo("L1;8;8;$telo")
        }
    }

    @Test
    fun fuzzMutacePlatnehoLogaJsouPlatneJenKdyzJsouKanonicke() {
        val nahoda = Random(42)
        val platne = KodekVzhledu.zakodujLogo(logo(16, 8))
        val abeceda = "L1;0123456789=+/Aa -\u00E9"
        repeat(20_000) {
            val m = StringBuilder(platne)
            repeat(nahoda.nextInt(1, 4)) {
                val i = nahoda.nextInt(m.length + 1)
                when (nahoda.nextInt(3)) {
                    0 -> m.insert(i, abeceda[nahoda.nextInt(abeceda.length)])
                    1 -> if (i < m.length) m.deleteAt(i)
                    else -> if (i < m.length) m.setCharAt(i, abeceda[nahoda.nextInt(abeceda.length)])
                }
            }
            val s = m.toString()
            val l = KodekVzhledu.dekodujLogo(s)
            // co projde, musí být přesně kanonický zápis nějakého platného loga
            if (l != null) assertEquals(s, KodekVzhledu.zakodujLogo(l))
        }
    }
}
