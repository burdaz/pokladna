package cz.ok3nko.pokladna.core.uctenka

import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kritické testy kodeku loga (docs/51 kap. 4.2, 12): uložená hodnota je nedůvěryhodná (záloha, ruční úprava DB).
 * Fuzz s pevnými seedy: nikdy výjimka, co projde, je kanonické (round-trip na stejný řetězec); hranice délky
 * 15 400, rozměry 8 / 384 / 240 a těsně mimo se **správnou** délkou dat (odmítnutí kvůli rozměru, ne délce),
 * nenulové výplňové bity v každé poloze.
 */
@OptIn(ExperimentalEncodingApi::class)
class KodekLogaKritickyTest {
    /** Libovolná (i neplatná) data se správnou délkou pro [sirka] × [vyska]; [cista] vynuluje výplň. */
    private fun data(sirka: Int, vyska: Int, nahoda: Random, cista: Boolean = true): ByteArray {
        val naRadek = LogoUctenky.bajtuNaRadek(sirka)
        val d = nahoda.nextBytes(naRadek * vyska)
        if (cista) {
            val maska = 0xFF shl (naRadek * 8 - sirka)
            for (y in 0 until vyska) {
                val i = y * naRadek + naRadek - 1
                d[i] = (d[i].toInt() and maska).toByte()
            }
        }
        return d
    }

    private fun hodnota(sirka: Int, vyska: Int, d: ByteArray) = "L1;$sirka;$vyska;${Base64.Default.encode(d)}"

    @Test
    fun fuzzNahodnaPlatnaLogaRoundTripKanonicky() {
        val nahoda = Random(510_001)
        repeat(3_000) {
            val s = nahoda.nextInt(LogoUctenky.MIN, LogoUctenky.MAX_SIRKA + 1)
            val v = nahoda.nextInt(LogoUctenky.MIN, LogoUctenky.MAX_VYSKA + 1)
            val logo = assertNotNull(LogoUctenky.z(s, v, data(s, v, nahoda)), "${s}x$v")
            val zakodovano = KodekVzhledu.zakodujLogo(logo)
            assertTrue(zakodovano.length <= KodekVzhledu.MAX_DELKA_LOGA, "${s}x$v: ${zakodovano.length}")
            val zpet = assertNotNull(KodekVzhledu.dekodujLogo(zakodovano), "${s}x$v")
            assertEquals(logo, zpet)
            assertEquals(zakodovano, KodekVzhledu.zakodujLogo(zpet), "kanonický zápis ${s}x$v")
        }
    }

    @Test
    fun fuzzNahodnaDataSeSpravnouDelkouPlatnaJenSCistouVyplni() {
        val nahoda = Random(510_002)
        repeat(3_000) {
            val s = nahoda.nextInt(LogoUctenky.MIN, LogoUctenky.MAX_SIRKA + 1)
            val v = nahoda.nextInt(LogoUctenky.MIN, 40)
            val d = data(s, v, nahoda, cista = false)
            val l = KodekVzhledu.dekodujLogo(hodnota(s, v, d))
            val vyplnCista = LogoUctenky.z(s, v, d) != null
            assertEquals(vyplnCista, l != null, "${s}x$v")
            if (l != null) assertTrue(l.data().contentEquals(d))
        }
    }

    @Test
    fun fuzzMutaceBajtuVBase64NikdyNevyjimkaAVysledekKanonicky() {
        val nahoda = Random(510_003)
        val abeceda = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/=-_.;: \t\r\n\u0000\u00FF\uFFFD"
        val zaklady = listOf(8 to 8, 9 to 8, 17 to 13, 384 to 240, 383 to 8, 100 to 100).map { (s, v) ->
            KodekVzhledu.zakodujLogo(LogoUctenky.z(s, v, data(s, v, nahoda))!!)
        }
        repeat(20_000) {
            val m = StringBuilder(zaklady[nahoda.nextInt(zaklady.size)])
            repeat(nahoda.nextInt(1, 6)) {
                val i = nahoda.nextInt(m.length + 1)
                when (nahoda.nextInt(4)) {
                    0 -> m.insert(i, abeceda[nahoda.nextInt(abeceda.length)])
                    1 -> if (i < m.length) m.deleteAt(i)
                    2 -> if (i < m.length) m[i] = abeceda[nahoda.nextInt(abeceda.length)]
                    else -> m.deleteRange(nahoda.nextInt(m.length + 1), m.length) // useknutí
                }
            }
            val s = m.toString()
            val l = KodekVzhledu.dekodujLogo(s) // nesmí vyhodit
            if (l != null) assertEquals(s, KodekVzhledu.zakodujLogo(l), "co projde, je kanonické")
        }
    }

    @Test
    fun hraniceDelky15400() {
        val nahoda = Random(510_004)
        val nejvetsi = KodekVzhledu.zakodujLogo(LogoUctenky.z(384, 240, data(384, 240, nahoda))!!)
        assertEquals(15_371, nejvetsi.length)
        assertNotNull(KodekVzhledu.dekodujLogo(nejvetsi))
        // přesně na limitu a těsně za ním: obsah neplatný, hlavně bez výjimky a bez rozebírání obřích dat
        for (delka in listOf(15_399, 15_400, 15_401, 15_404, 20_000)) {
            val s = (nejvetsi + "A".repeat(delka)).take(delka)
            assertEquals(delka, s.length)
            assertNull(KodekVzhledu.dekodujLogo(s), "$delka")
        }
        // nejdelší možná hlavička s platným tvarem rozměrů (3 číslice) a base64 na limit
        val hlavicka = "L1;999;999;"
        val telo = "A".repeat((KodekVzhledu.MAX_DELKA_LOGA - hlavicka.length) / 4 * 4)
        assertTrue(hlavicka.length + telo.length <= KodekVzhledu.MAX_DELKA_LOGA)
        assertNull(KodekVzhledu.dekodujLogo(hlavicka + telo))
        assertNull(KodekVzhledu.dekodujLogo("L1;384;240;" + "A".repeat(KodekVzhledu.MAX_DELKA_LOGA)))
    }

    @Test
    fun rozmeryNaHraniciPlatne() {
        val nahoda = Random(510_005)
        for ((s, v) in listOf(8 to 8, 384 to 8, 8 to 240, 384 to 240, 9 to 9, 383 to 239, 16 to 240, 377 to 233)) {
            val d = data(s, v, nahoda)
            val l = assertNotNull(KodekVzhledu.dekodujLogo(hodnota(s, v, d)), "${s}x$v")
            assertEquals(s, l.sirka)
            assertEquals(v, l.vyska)
            assertTrue(l.data().contentEquals(d))
        }
    }

    @Test
    fun rozmeryTesneMimoSeSpravnouDelkouDatOdmitnute() {
        val nahoda = Random(510_006)
        // data mají přesně délku pro dané rozměry: odmítnutí musí přijít z mezí rozměrů, ne z nesouladu délky
        val mimo = listOf(
            7 to 8, 8 to 7, 7 to 7, 1 to 8, 8 to 1, 1 to 1, 385 to 8, 8 to 241, 385 to 240, 384 to 241, 999 to 8,
            385 to 1, 400 to 30, 8 to 999,
        )
        for ((s, v) in mimo) {
            val d = data(s, v, nahoda)
            val h = hodnota(s, v, d)
            if (h.length <= KodekVzhledu.MAX_DELKA_LOGA) {
                assertNull(KodekVzhledu.dekodujLogo(h), "${s}x$v")
            }
            assertNull(LogoUctenky.z(s, v, d), "${s}x$v")
        }
    }

    @Test
    fun nenulovyVyplnovyBitVKazdePolozeAKazdemRadkuOdmitnut() {
        // šířky s výplní 1–7 bitů; nenulový bit ve výplni libovolného řádku (první, prostřední, poslední)
        for (sirka in listOf(9, 10, 11, 12, 13, 14, 15, 377, 383)) {
            val naRadek = LogoUctenky.bajtuNaRadek(sirka)
            val vyplnBitu = naRadek * 8 - sirka
            val vyska = 10
            val cista = ByteArray(naRadek * vyska) { -1 }.also { d ->
                val maska = 0xFF shl vyplnBitu
                for (y in 0 until vyska) d[y * naRadek + naRadek - 1] = (maska and 0xFF).toByte()
            }
            assertNotNull(KodekVzhledu.dekodujLogo(hodnota(sirka, vyska, cista)), "čistá $sirka")
            for (y in listOf(0, 5, vyska - 1)) {
                for (bit in 0 until vyplnBitu) {
                    val d = cista.copyOf()
                    val i = y * naRadek + naRadek - 1
                    d[i] = (d[i].toInt() or (1 shl bit)).toByte()
                    assertNull(KodekVzhledu.dekodujLogo(hodnota(sirka, vyska, d)), "šířka $sirka, řádek $y, bit $bit")
                }
            }
        }
        // šířka dělitelná 8 výplň nemá: plné bajty jsou platné
        for (sirka in listOf(8, 16, 384)) {
            val d = ByteArray(LogoUctenky.bajtuNaRadek(sirka) * 8) { -1 }
            assertNotNull(KodekVzhledu.dekodujLogo(hodnota(sirka, 8, d)), "$sirka")
        }
    }

    @Test
    fun dekodovanaDataJsouKopieANeMenitelnaZvenci() {
        val d = ByteArray(8) { 0x0F }
        val l = KodekVzhledu.dekodujLogo(hodnota(8, 8, d))!!
        val venku = l.data()
        venku[0] = -1
        assertEquals(0x0F, l.data()[0].toInt())
        assertEquals(KodekVzhledu.zakodujLogo(l), hodnota(8, 8, d))
    }
}
