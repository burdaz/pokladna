package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.KlicoveUloziste
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * [IosZarizeniTrezor] nad skutečným Keychainem simulátoru (most [KeychainTrezoruSystem] + adaptér `PolozkyKeychainu`),
 * doplňky ke kontraktu (docs/52 kap. 2.2–2.6): bajty zlatých vzorků i pro PLAYGROUND a plný strop (Q2 B), oddělení
 * služeb PG/PRODUKCE (zápis, odložení, stav zkopírovaný do jiného prostředí), trvalost mezi instancemi (restart
 * procesu), 1000 obsazených jmen odložení → `false` bez ztráty dat a záporný čas odložení bez pádu.
 */
internal class IosTrezorKeychainOkrajeTest {
    private val prod = EetEnvironment.PRODUKCE
    private val pg = EetEnvironment.PLAYGROUND
    private val klice = KlicoveUloziste()
    private val uuid = "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0"

    private fun trezor(ted: Long = TED) = IosZarizeniTrezor(KeychainTrezoruSystem, klice::existuje, ted = { ted })

    @BeforeTest
    @AfterTest
    fun uklid() = TrezorKeychainTestPomoc.uklid()

    private fun vzorek(nazev: String) = ZlateVzorkyTrezoru.VSE.first { it.nazev == nazev }

    @Test
    fun zlateVzorkyPresSkutecnyKeychain() {
        val t = trezor()
        assertTrue(t.ulozCasFs(pg, 1_767_222_000L))
        assertContentEquals(vzorek("jen čas, dolní mez").bajty, TrezorKeychainTestPomoc.data(pg, "stav"), "PG")
        val v = vzorek("strop 27 položek, horní mez času")
        for (p in v.polozky) assertTrue(t.ulozStavRady(prod, StavRady(p.rok, p.z, p.posledni)), "${p.rok}/${p.z}")
        assertTrue(t.ulozCasFs(prod, 4_102_441_199L))
        assertContentEquals(v.bajty, TrezorKeychainTestPomoc.data(prod, "stav"), "PRODUKCE, 27 položek")
        // nové instance (restart procesu) čtou totéž
        val znovu = trezor()
        assertEquals(Trezor.Nalezeno(4_102_441_199L), znovu.casFs(prod))
        val stavy = (znovu.stavyRady(prod) as Trezor.Nalezeno).hodnota
        assertEquals(v.polozky.map { StavRady(it.rok, it.z, it.posledni) }, stavy)
        assertEquals(Trezor.Nalezeno(1_767_222_000L), znovu.casFs(pg))
    }

    /**
     * Tři instance nad skutečným Keychainem souběžně (zámek procesu): společná řada i vlastní řada každé instance
     * končí maximem, žádné zvýšení ani položka se neztratí.
     */
    @Test
    fun viceInstanciSoubezneBezZtraty() {
        val instance = List(3) { trezor() }
        runBlocking(Dispatchers.Default) {
            instance.mapIndexed { i, t ->
                async {
                    (1L..8L).shuffled(Random(i)).forEach { h ->
                        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, h * 3 + i)))
                        assertTrue(t.ulozStavRady(prod, StavRady(2027, 2 + i, h * 3 + i)))
                    }
                }
            }.awaitAll()
        }
        val ocekavane = setOf(StavRady(2027, 1, 8L * 3 + 2)) +
            instance.indices.map { StavRady(2027, 2 + it, 8L * 3 + it) }
        assertEquals(ocekavane, (trezor().stavyRady(prod) as Trezor.Nalezeno).hodnota.toSet())
    }

    /** Zápisy v PG se do služby PRODUKCE nedostanou a naopak; značka i stav každého prostředí zvlášť. */
    @Test
    fun sluzbyProstrediOddelene() {
        val t = trezor()
        assertTrue(t.ulozZnackuInstalace(pg, uuid))
        assertTrue(t.ulozStavRady(pg, StavRady(2027, 1, 5)))
        assertNull(TrezorKeychainTestPomoc.data(prod, "znacka"))
        assertNull(TrezorKeychainTestPomoc.data(prod, "stav"))
        assertEquals(Trezor.Chybi, t.znackaInstalace(prod))
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod))
        val druha = "11111111-2222-3333-4444-555555555555"
        assertTrue(t.ulozZnackuInstalace(prod, druha))
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 9)))
        assertEquals(Trezor.Nalezeno(uuid), t.znackaInstalace(pg))
        assertEquals(Trezor.Nalezeno(druha), t.znackaInstalace(prod))
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 5))), t.stavyRady(pg))
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 9))), t.stavyRady(prod))
        assertTrue(text(pg).contains("prostredi=PLAYGROUND\n"))
        assertTrue(text(prod).contains("prostredi=PRODUKCE\n"))
    }

    /** Stav PRODUKCE zkopírovaný do služby PG (např. chybou obnovy) je v PG vadný; odložení se týká jen PG. */
    @Test
    fun stavJinehoProstrediJeVadnyAOdlozeniJenVeSvemProstredi() {
        val t = trezor()
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 7)))
        val prodBajty = checkNotNull(TrezorKeychainTestPomoc.data(prod, "stav"))
        assertEquals(0, KeychainTrezoruSystem.zapis(pg, KeychainTrezoru.Ucet.STAV, prodBajty))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.stavyRady(pg))
        assertFalse(t.ulozStavRady(pg, StavRady(2027, 1, 1)), "vadný PG se nepřepíše")
        assertFalse(t.odlozVadnyStav(prod), "PRODUKCE je platná")
        assertTrue(t.odlozVadnyStav(pg))
        assertContentEquals(prodBajty, TrezorKeychainTestPomoc.data(pg, "stav.vadny-$TED"), "obsah zachován")
        assertNull(TrezorKeychainTestPomoc.data(prod, "stav.vadny-$TED"), "PRODUKCE bez odložené položky")
        assertContentEquals(prodBajty, TrezorKeychainTestPomoc.data(prod, "stav"), "PRODUKCE nedotčena")
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 7))), t.stavyRady(prod))
    }

    /** `stav.vadny-<s>` a `-1` … `-1000` obsazené → `false`, vadný `stav` zůstane, nic nového nevznikne. */
    @Test
    fun tisicObsazenychJmenOdlozeniSelze() {
        val t = trezor()
        val vadny = "POKLADNA-TREZOR 1\nvadny\n".encodeToByteArray()
        assertEquals(0, KeychainTrezoruSystem.zapis(prod, KeychainTrezoru.Ucet.STAV, vadny))
        val zaklad = "stav.vadny-$TED"
        assertEquals(0, TrezorKeychainTestPomoc.pridej(prod, zaklad, byteArrayOf(0)))
        for (i in 1..MAX_KOLIZI) {
            assertEquals(0, TrezorKeychainTestPomoc.pridej(prod, "$zaklad-$i", byteArrayOf(1)), "$i")
        }
        assertFalse(t.odlozVadnyStav(prod))
        assertContentEquals(vadny, TrezorKeychainTestPomoc.data(prod, "stav"), "vadný stav zůstává")
        assertContentEquals(byteArrayOf(0), TrezorKeychainTestPomoc.data(prod, zaklad), "odložené nepřepsány")
        assertNull(TrezorKeychainTestPomoc.data(prod, "$zaklad-${MAX_KOLIZI + 1}"))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.stavyRady(prod))
        // jiná sekunda má volné jméno
        assertTrue(trezor(ted = TED + 1).odlozVadnyStav(prod))
        assertContentEquals(vadny, TrezorKeychainTestPomoc.data(prod, "stav.vadny-${TED + 1}"))
    }

    /** Volné jméno až na příponě `-1000` (poslední pokus) se ještě použije. */
    @Test
    fun posledniPriponaSePouzije() {
        val t = trezor()
        val vadny = "x".encodeToByteArray()
        assertEquals(0, KeychainTrezoruSystem.zapis(pg, KeychainTrezoru.Ucet.STAV, vadny))
        val zaklad = "stav.vadny-$TED"
        assertEquals(0, TrezorKeychainTestPomoc.pridej(pg, zaklad, byteArrayOf(0)))
        for (i in 1 until MAX_KOLIZI) assertEquals(0, TrezorKeychainTestPomoc.pridej(pg, "$zaklad-$i", byteArrayOf(1)))
        assertTrue(t.odlozVadnyStav(pg))
        assertContentEquals(vadny, TrezorKeychainTestPomoc.data(pg, "$zaklad-$MAX_KOLIZI"))
        assertNull(TrezorKeychainTestPomoc.data(pg, "stav"))
    }

    /** Záporný čas (hodiny před 1970) – adaptér odmítne jméno účtu, trezor vrátí `false` a nic se nezmění. */
    @Test
    fun zapornyCasOdlozeniBezPadu() {
        val vadny = "x".encodeToByteArray()
        assertEquals(0, KeychainTrezoruSystem.zapis(prod, KeychainTrezoru.Ucet.STAV, vadny))
        assertFalse(trezor(ted = -5).odlozVadnyStav(prod))
        assertContentEquals(vadny, TrezorKeychainTestPomoc.data(prod, "stav"))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), trezor().stavyRady(prod))
    }

    private fun text(p: EetEnvironment) = checkNotNull(TrezorKeychainTestPomoc.data(p, "stav")).decodeToString()

    private companion object {
        const val TED = 1_800_000_456L
        const val MAX_KOLIZI = 1000
    }
}
