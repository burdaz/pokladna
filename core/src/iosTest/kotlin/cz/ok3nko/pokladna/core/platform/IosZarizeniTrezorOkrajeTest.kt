package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.StavAliasu
import cz.ok3nko.pokladna.core.platform.KeychainTrezoru.Cteni
import cz.ok3nko.pokladna.core.platform.KeychainTrezoru.Odlozeni
import cz.ok3nko.pokladna.core.platform.KeychainTrezoru.Ucet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import platform.Foundation.NSLock
import platform.posix.usleep
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Doplňky k [IosZarizeniTrezorTest] (docs/52 kap. 2.3): souběžný read-modify-write pod zámkem procesu (žádná
 * ztracená aktualizace, nikdy nesnížit ani při souběhu), odložení jen v prostředí volání a s časem `ted()`,
 * oddělení účtů `znacka`/`stav`, bajty stavu = sdílený formát prostředí, kód chyby atributů adaptéru a meze času.
 */
class IosZarizeniTrezorOkrajeTest {
    private val prod = EetEnvironment.PRODUKCE
    private val pg = EetEnvironment.PLAYGROUND
    private val uuid = "0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0"

    /** Fake s vlastním zámkem (paměťová bezpečnost) a volitelným zpožděním, které rozšíří okno souběhu. */
    private class FakeKeychain(private val zpozdeniUs: UInt = 0u) : KeychainTrezoru {
        private val z = NSLock()
        val data = mutableMapOf<Pair<EetEnvironment, Ucet>, ByteArray>()
        val zapisy = mutableListOf<Pair<EetEnvironment, Ucet>>()
        val odlozeni = mutableListOf<Pair<EetEnvironment, Long>>()
        var kodZapisu = 0

        private inline fun <T> drz(blok: () -> T): T {
            z.lock()
            try {
                return blok()
            } finally {
                z.unlock()
            }
        }

        override fun cti(p: EetEnvironment, ucet: Ucet, maxBajtu: Int): Cteni {
            val b = drz { data[p to ucet] }
            if (zpozdeniUs > 0u) usleep(zpozdeniUs)
            return if (b == null) Cteni.Chybi else Cteni.Data(if (b.size > maxBajtu) b.copyOf(maxBajtu + 1) else b)
        }

        override fun zapis(p: EetEnvironment, ucet: Ucet, data: ByteArray): Int {
            if (zpozdeniUs > 0u) usleep(zpozdeniUs)
            return drz {
                zapisy += p to ucet
                if (kodZapisu == 0) this.data[p to ucet] = data.copyOf()
                kodZapisu
            }
        }

        override fun odlozStav(p: EetEnvironment, epochS: Long): Odlozeni = drz {
            odlozeni += p to epochS
            if (data.remove(p to Ucet.STAV) != null) Odlozeni.Ok else Odlozeni.Chyba(-25300)
        }
    }

    private fun trezor(k: KeychainTrezoru, ted: Long = TED) =
        IosZarizeniTrezor(k, existujeKlic = { _, _, _ -> StavAliasu.Ne }, ted = { ted })

    /** 27 různých `(rok, Z)` z 9 vláken současně: nic se neztratí (bez zámku by se zápisy přepisovaly). */
    @Test
    fun soubeznyZapisRuznychPolozekBezZtraty() {
        val k = FakeKeychain(zpozdeniUs = 300u)
        val t = trezor(k)
        val polozky = (2027..2029).flatMap { r -> (1..9).map { z -> StavRady(r, z, (r * 10 + z).toLong()) } }
        val vysledky = runBlocking(Dispatchers.Default) {
            polozky.chunked(3).map { cast -> async { cast.map { t.ulozStavRady(prod, it) } } }.awaitAll().flatten()
        }
        assertTrue(vysledky.all { it }, "$vysledky")
        val ulozene = (t.stavyRady(prod) as Trezor.Nalezeno).hodnota
        assertEquals(polozky.toSet(), ulozene.toSet(), "žádná ztracená aktualizace")
        assertEquals(polozky.size, ulozene.size)
    }

    /** Souběžné zvyšování téže řady z více vláken v náhodném pořadí: výsledek je maximum (nikdy nesnížit). */
    @Test
    fun soubeznyZapisTeleRadyKonciMaximem() {
        val k = FakeKeychain(zpozdeniUs = 200u)
        val t = trezor(k)
        val hodnoty = (1L..60L).shuffled(kotlin.random.Random(52))
        runBlocking(Dispatchers.Default) {
            hodnoty.chunked(6).map { cast ->
                async { cast.forEach { assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, it))) } }
            }.awaitAll()
        }
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 60))), t.stavyRady(prod))
    }

    /**
     * Čtyři instance nad týmž Keychainem (zámek procesu, ne instance): souběžné zvyšování 3 společných řad a jedné
     * vlastní řady každé instance – výsledek je maximum pro každé `(rok, Z)` a žádná položka se neztratí (zámek
     * instance by zvýšení i položky ztrácel).
     */
    @Test
    fun viceInstanciNadTymzKeychainemBezZtraty() {
        val k = FakeKeychain(zpozdeniUs = 200u)
        val instance = List(4) { trezor(k) }
        val spolecne = listOf(2027 to 1, 2027 to 2, 2028 to 1)
        runBlocking(Dispatchers.Default) {
            instance.mapIndexed { i, t ->
                async {
                    (1L..12L).shuffled(kotlin.random.Random(i)).forEach { h ->
                        (spolecne + (2028 to 5 + i)).forEach { (r, z) ->
                            assertTrue(t.ulozStavRady(prod, StavRady(r, z, h * 4 + i)))
                        }
                    }
                }
            }.awaitAll()
        }
        val maximum = 12L * 4 + 3
        val ocekavane = spolecne.map { (r, z) -> StavRady(r, z, maximum) }.toSet() +
            instance.indices.map { StavRady(2028, 5 + it, 12L * 4 + it) }
        for (t in instance + trezor(k)) {
            assertEquals(ocekavane, (t.stavyRady(prod) as Trezor.Nalezeno).hodnota.toSet())
        }
    }

    /** Souběžné zápisy času FS a řady nad jedním účtem `stav`: obojí přežije. */
    @Test
    fun soubeznyCasARadaNadJednimUctem() {
        val k = FakeKeychain(zpozdeniUs = 200u)
        val t = trezor(k)
        runBlocking(Dispatchers.Default) {
            listOf(
                async { (1L..20L).forEach { assertTrue(t.ulozCasFs(prod, 1_800_000_000L + it)) } },
                async { (1L..20L).forEach { assertTrue(t.ulozStavRady(prod, StavRady(2027, 2, it))) } },
            ).awaitAll()
        }
        assertEquals(Trezor.Nalezeno(1_800_000_020L), t.casFs(prod))
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 2, 20))), t.stavyRady(prod))
    }

    /** Vadný stav v PRODUKCI: odložení v PG nic nedělá; v PRODUKCI jen PRODUKCE s časem `ted()`. */
    @Test
    fun odlozeniJenVeSvemProstrediSCasemTed() {
        val k = FakeKeychain()
        val t = trezor(k, ted = 1_888_888_888L)
        val vadny = "vadny".encodeToByteArray()
        k.data[prod to Ucet.STAV] = vadny
        assertTrue(t.ulozStavRady(pg, StavRady(2027, 1, 3)))
        val pgPred = k.data.getValue(pg to Ucet.STAV).copyOf()
        assertFalse(t.odlozVadnyStav(pg), "PG je platný")
        assertTrue(k.odlozeni.isEmpty())
        assertContentEquals(vadny, k.data[prod to Ucet.STAV])
        assertTrue(t.odlozVadnyStav(prod))
        assertEquals(listOf(prod to 1_888_888_888L), k.odlozeni)
        assertContentEquals(pgPred, k.data[pg to Ucet.STAV], "PG nedotčeno")
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 3))), t.stavyRady(pg))
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod))
    }

    /** Značka jde jen do účtu `znacka`, řada a čas jen do `stav`; bajty stavu jsou formát v1 svého prostředí. */
    @Test
    fun uctyAProstrediZapisu() {
        val k = FakeKeychain()
        val t = trezor(k)
        assertTrue(t.ulozZnackuInstalace(pg, uuid))
        assertEquals(listOf(pg to Ucet.ZNACKA), k.zapisy)
        assertContentEquals(uuid.encodeToByteArray(), k.data[pg to Ucet.ZNACKA], "36 ASCII bez konce řádku")
        assertTrue(t.ulozStavRady(pg, StavRady(2027, 1, 5)))
        assertTrue(t.ulozCasFs(pg, 1_800_000_000))
        assertEquals(listOf(pg to Ucet.ZNACKA, pg to Ucet.STAV, pg to Ucet.STAV), k.zapisy)
        val ocekavane = FormatTrezoru.serializuj(
            pg,
            FormatTrezoru.Obsah(listOf(FormatTrezoru.Polozka(2027, 1, 5, 1)), 1_800_000_000L),
        )
        assertContentEquals(ocekavane, k.data[pg to Ucet.STAV])
        assertTrue(checkNotNull(k.data[pg to Ucet.STAV]).decodeToString().contains("prostredi=PLAYGROUND\n"))
        assertTrue(k.data.keys.none { it.first == prod }, "PRODUKCE nedotčena")
        // stav PG zkopírovaný do PRODUKCE (míchání prostředí) je vadný a nepřepíše se
        k.data[prod to Ucet.STAV] = ocekavane
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.stavyRady(prod))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.casFs(prod))
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 9)))
        assertContentEquals(ocekavane, k.data[prod to Ucet.STAV])
    }

    /** Adaptér vrátí `CHYBA_ATRIBUTU` (−1, atributy nesedí ani po opravě) → zápis není potvrzený. */
    @Test
    fun chybaAtributuJeNeuspech() {
        val k = FakeKeychain().apply { kodZapisu = CHYBA_ATRIBUTU }
        val t = trezor(k)
        assertFalse(t.ulozZnackuInstalace(prod, uuid))
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 1)))
        assertFalse(t.ulozCasFs(prod, 1_800_000_000))
        assertEquals(3, k.zapisy.size)
    }

    /** Čas FS mimo 2026–2099 se nezapíše; nižší nebo stejný = beze změny (`true` bez zápisu). */
    @Test
    fun casFsMezeAMonotonie() {
        val k = FakeKeychain()
        val t = trezor(k)
        for (c in listOf(Long.MIN_VALUE, -1L, 0L, 1_767_221_999L, 4_102_441_200L, Long.MAX_VALUE)) {
            assertFalse(t.ulozCasFs(prod, c), "$c")
        }
        assertTrue(k.zapisy.isEmpty())
        assertEquals(Trezor.Chybi, t.casFs(prod))
        assertTrue(t.ulozCasFs(prod, 1_767_222_000L))
        assertTrue(t.ulozCasFs(prod, 1_767_222_000L))
        assertTrue(t.ulozCasFs(prod, 1_767_221_999L + 1))
        assertEquals(1, k.zapisy.size, "stejný čas se nezapisuje")
        assertEquals(Trezor.Nalezeno(1_767_222_000L), t.casFs(prod))
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod), "čas nevytvoří položku řady")
    }

    /** Stav přesně na mezi 16 KiB (vadný obsah) a nad ní: vadný bez výjimky, nic se nepřepíše ani neodloží omylem. */
    @Test
    fun stavNaMeziVelikosti() {
        val k = FakeKeychain()
        val t = trezor(k)
        for (n in listOf(FormatTrezoru.MAX_BAJTU, FormatTrezoru.MAX_BAJTU + 1, 4 * FormatTrezoru.MAX_BAJTU)) {
            val b = ByteArray(n) { '\n'.code.toByte() }
            k.data[prod to Ucet.STAV] = b
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.stavyRady(prod), "$n")
            assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 1)), "$n")
            assertContentEquals(b, k.data[prod to Ucet.STAV], "$n")
        }
        assertTrue(k.zapisy.isEmpty())
        assertTrue(t.odlozVadnyStav(prod))
        assertNull(k.data[prod to Ucet.STAV])
    }

    private companion object {
        const val TED = 1_800_000_000L

        /** `PolozkyKeychainu.CHYBA_ATRIBUTU` (eet). */
        const val CHYBA_ATRIBUTU = -1
    }
}
