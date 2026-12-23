package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256
import cz.ok3nko.pokladna.core.platform.FormatTrezoru.Obsah
import cz.ok3nko.pokladna.core.platform.FormatTrezoru.Polozka
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Formát a pravidla trezoru v1 sdílená Androidem a iOS ([FormatTrezoru], docs/52 Q2 B): bajtová shoda se zlatými
 * vzorky původní implementace Androidu, odmítnutí vadných obsahů, vyklízení podle roku, strop 27, nikdy nesnížit.
 */
class FormatTrezoruTest {
    private val prod = EetEnvironment.PRODUKCE
    private val pg = EetEnvironment.PLAYGROUND

    private fun obsah(v: ZlateVzorkyTrezoru.Vzorek) =
        Obsah(v.polozky.map { Polozka(it.rok, it.z, it.posledni, it.poradi) }, v.casFs)

    private fun Obsah.ctverice() = polozky.map { listOf(it.rok.toLong(), it.z.toLong(), it.posledni, it.poradi) }

    private fun hex(b: ByteArray) = b.joinToString("") { (it.toInt() and 0xFF).toString(16).padStart(2, '0') }

    private fun sSouctem(telo: String): ByteArray {
        val b = telo.encodeToByteArray()
        return b + "sha256=${hex(Sha256.digest(b))}\n".encodeToByteArray()
    }

    @Test
    fun serializaceDaBajtyZlatychVzorku() {
        for (v in ZlateVzorkyTrezoru.VSE) {
            assertContentEquals(v.bajty, FormatTrezoru.serializuj(v.prostredi, obsah(v)), v.nazev)
        }
    }

    @Test
    fun rozkladZlatychVzorku() {
        for (v in ZlateVzorkyTrezoru.VSE) {
            val o = assertNotNull(FormatTrezoru.rozloz(v.bajty, v.prostredi), v.nazev)
            assertEquals(v.casFs, o.casFs, v.nazev)
            assertEquals(obsah(v).ctverice(), o.ctverice(), v.nazev)
            assertContentEquals(v.bajty, FormatTrezoru.serializuj(v.prostredi, o), "${v.nazev}: tam a zpět")
        }
        assertTrue(ZlateVzorkyTrezoru.VSE.all { it.bajty.size <= FormatTrezoru.MAX_BAJTU })
    }

    @Test
    fun vzorekJinehoProstrediJeVadny() {
        for (v in ZlateVzorkyTrezoru.VSE) {
            val jine = if (v.prostredi == prod) pg else prod
            assertNull(FormatTrezoru.rozloz(v.bajty, jine), v.nazev)
        }
    }

    @Test
    fun neplatnaTelaSeSpravnymSouctem() {
        for ((nazev, telo) in ZlateVzorkyTrezoru.NEPLATNE_TELA) {
            assertNull(FormatTrezoru.rozloz(sSouctem(telo), prod), nazev)
        }
    }

    @Test
    fun neplatneBajty() {
        val platny = ZlateVzorkyTrezoru.VSE[2].bajty
        val text = platny.decodeToString()
        val pripady = listOf(
            "prázdný" to ByteArray(0),
            "bez koncového \\n" to platny.copyOf(platny.size - 1),
            "\\r\\n" to text.replace("\n", "\r\n").encodeToByteArray(),
            "ne-ASCII" to sSouctem("POKLADNA-TREZOR 1\nprostredi=PRODUKCÉ\n"),
            "bajt 0x80" to (platny.copyOf(10) + byteArrayOf(0x80.toByte()) + platny.copyOfRange(11, platny.size)),
            "velká hex" to text.replace(Regex("sha256=([0-9a-f]+)")) { "sha256=" + it.groupValues[1].uppercase() }
                .encodeToByteArray(),
            "jiný součet" to text.replace("c=1800000000", "c=1800000001").encodeToByteArray(),
            "krátký součet" to text.replace(Regex("sha256=[0-9a-f]+")) { it.value.dropLast(1) }.encodeToByteArray(),
            "bez součtu" to "POKLADNA-TREZOR 1\nprostredi=PRODUKCE\nr=2027;1;5;1\n".encodeToByteArray(),
            "jen součet" to "sha256=${"0".repeat(64)}\n".encodeToByteArray(),
        )
        for ((nazev, b) in pripady) assertNull(FormatTrezoru.rozloz(b, prod), nazev)
    }

    @Test
    fun pridaZvysiANikdyNesnizi() {
        val a = assertNotNull(Obsah.PRAZDNY.sPolozkou(StavRady(2027, 1, 5)))
        assertEquals(listOf(listOf(2027L, 1L, 5L, 1L)), a.ctverice())
        val b = assertNotNull(a.sPolozkou(StavRady(2027, 1, 9)))
        assertEquals(listOf(listOf(2027L, 1L, 9L, 1L)), b.ctverice(), "zvýšení zachová pořadí")
        assertNull(b.sPolozkou(StavRady(2027, 1, 9)), "stejná hodnota = beze změny")
        assertNull(b.sPolozkou(StavRady(2027, 1, 3)), "nikdy nesnížit")
        val c = assertNotNull(b.sPolozkou(StavRady(2027, 2, 1)))
        assertEquals(listOf(2L), c.polozky.filter { it.z == 2 }.map { it.poradi })
        assertEquals(listOf(StavRady(2027, 1, 9), StavRady(2027, 2, 1)), c.stavy())
    }

    @Test
    fun casFsMonotonniMaximum() {
        val a = assertNotNull(Obsah.PRAZDNY.sCasem(1_800_000_000))
        assertNull(a.sCasem(1_800_000_000))
        assertNull(a.sCasem(1_799_999_999))
        assertEquals(1_800_000_001L, a.sCasem(1_800_000_001)?.casFs)
        assertTrue(FormatTrezoru.casPlatny(1_767_222_000))
        assertFalse(FormatTrezoru.casPlatny(1_767_221_999))
        assertTrue(FormatTrezoru.casPlatny(4_102_441_199))
        assertFalse(FormatTrezoru.casPlatny(4_102_441_200))
    }

    /** Strop 27 a vyklízení podle roku (docs/25 kap. 2.2): minulé (nejstarší), budoucí (nejvzdálenější), rok − 1. */
    @Test
    fun stropAVyklizeniPodleRoku() {
        var o = Obsah.PRAZDNY
        for (r in listOf(2026, 2030, 2028)) for (z in 1..9) o = assertNotNull(o.sPolozkou(StavRady(r, z, 1)))
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, o.polozky.size)
        // rok položky 2029: (1) minulý rok < 2028 → nejdřív 2026 (nejstarší první, v roce dříve založená)
        val p1 = assertNotNull(o.sPolozkou(StavRady(2029, 1, 1)))
        assertEquals(listOf(8, 9, 9, 1), listOf(2026, 2028, 2030, 2029).map { r -> p1.polozky.count { it.rok == r } })
        assertTrue(p1.polozky.none { it.rok == 2026 && it.z == 1 })
        // bez minulých: (2) budoucí > rok položky, nejvzdálenější první
        var b = Obsah.PRAZDNY
        for (r in listOf(2028, 2099, 2030)) for (z in 1..9) b = assertNotNull(b.sPolozkou(StavRady(r, z, 1)))
        val p2 = assertNotNull(b.sPolozkou(StavRady(2029, 1, 1)))
        assertEquals(8, p2.polozky.count { it.rok == 2099 })
        assertEquals(9, p2.polozky.count { it.rok == 2028 }, "rok − 1 zůstává, dokud jsou budoucí")
        // zvýšení existující položky v plném stavu nic nevyklízí
        var d = Obsah.PRAZDNY
        for (r in listOf(2027, 2028, 2026)) for (z in 1..9) d = assertNotNull(d.sPolozkou(StavRady(r, z, 1)))
        val p4 = assertNotNull(d.sPolozkou(StavRady(2027, 1, 7)), "zvýšení existující nic nevyklízí")
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, p4.polozky.size)
    }

    @Test
    fun serializaceOdmitaPresStropVRozkladu() {
        val polozky = (1..28).map { i -> Polozka(2026 + (i - 1) / 9, (i - 1) % 9 + 1, 1, i.toLong()) }
        val b = FormatTrezoru.serializuj(prod, Obsah(polozky, null))
        assertNull(FormatTrezoru.rozloz(b, prod), "28 položek se nepřečte")
    }
}
