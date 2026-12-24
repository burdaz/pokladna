package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.vAdresari
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Doplněk testů kontejneru (docs/53 kap. 4.2, 11.1): podvrh struktury se odmítne **před** zápisem DB, chyba zápisu
 * projde beze změny, hranice bloků 64 KiB, limit ZIPu při zápisu, čas DOS přes přechod SEČ/SELČ, uzavřený SHA-256
 * a balení podporované na každé platformě (testy obnovy s `podporovano`-přeskočením tak nejsou vakuózní).
 */
class ZipKontejnerDoplnekTest {
    private val adresar = platforma.novyAdresar()
    private val k = kontejnerProTest(adresar)
    private val db = SouborDb(EetEnvironment.PLAYGROUND).snimekZalohy

    @AfterTest
    fun uklid() = platforma.smaz(adresar)

    @Test
    fun baleniPodporovanoNaKazdePlatforme() {
        assertTrue(platforma.uloziste(adresar).baleni.podporovano, "${platforma.nazev}: balení zálohy chybí")
    }

    /** Struktura (rozložení, názvy, metoda, příznaky, extra, ZIP64) i manifest se ověří dřív, než se zapíše bajt DB. */
    @Test
    fun podvrhStrukturyNicNezapise() {
        val pripady = mapOf<String, (PolozkaStavitele, PolozkaStavitele, StavitelZip) -> Unit>(
            "rozlozeni" to { _, _, s -> s.predCd = ByteArray(4) },
            "nazev" to { _, d, _ -> d.lokalniNazev = "pokladna.dc" },
            "metoda" to { _, d, _ ->
                d.metoda = 0
                d.lokalniMetoda = 0
            },
            "priznaky" to { _, d, _ -> d.priznaky = d.priznaky or 0x0001 },
            "extra" to { _, d, _ -> d.extraCd = extra(0x7875, ByteArray(11)) },
            "zip64" to { _, d, _ -> d.usize = FormatZip.U32_MAX },
            "polozky" to { _, _, s -> s.celkem = 3 },
            // manifest se rozbalí a ověří před DB: chyba manifestu = DB se nezačne zapisovat
            "poskozeny" to { m, _, _ -> m.crc = m.crc xor 1 },
        )
        for ((kod, uprav) in pripady) {
            val (m, d) = polozkyZalohy()
            val s = StavitelZip(listOf(m, d))
            uprav(m, d, s)
            var zapsano = 0
            val e = assertFailsWith<ZalohaZipException>(kod) { k.rozbal(s.sestav()) { _, _, n -> zapsano += n } }
            assertEquals(kod, e.duvod)
            assertEquals(0, zapsano, "$kod: nic se nezapsalo")
        }
    }

    /** Chyba cíle zápisu (plný disk) projde ven beze změny, ne jako „poškozený ZIP“. */
    @Test
    fun chybaZapisuProjdeBezZmeny() {
        val (m, d) = polozkyZalohy()
        val zip = StavitelZip(listOf(m, d)).sestav()
        val chyba = IllegalStateException("disk plný")
        val e = assertFailsWith<IllegalStateException> { k.rozbal(zip) { _, _, _ -> throw chyba } }
        assertSame(chyba, e)
    }

    /** Velikosti DB kolem bloku 64 KiB (vstup i výstup dekomprese), nekomprimovatelná i komprimovatelná data. */
    @Test
    fun hraniceBloku() = vAdresari { a ->
        val kk = kontejnerProTest(a)
        val r = Random(53)
        for (n in listOf(1, 65_535, 65_536, 65_537, 131_072, 131_073)) {
            for (nahodna in listOf(true, false)) {
                val obsah = if (nahodna) r.nextBytes(n) else ByteArray(n) { (it % 7).toByte() }
                platforma.zapis("$a/${db.nazev}", obsah)
                val zip = kk.zabal("m".encodeToByteArray(), db, CAS_ZALOHY)
                val o = kk.zkontroluj(zip)
                assertEquals(n.toLong(), o.db.bajtu, "$n/$nahodna")
                assertEquals(shaTest(obsah), o.db.sha256, "$n/$nahodna")
                assertContentEquals(obsah, kk.rozbalDb(zip), "$n/$nahodna")
            }
        }
    }

    /** ZIP nad [LimityZalohy.MAX_ZIP] (nekomprimovatelná DB pod [LimityZalohy.MAX_DB]) = limit, ne jiná chyba. */
    @Test
    fun zabalNadLimitZipu() {
        val r = Random(2027)
        val blok = r.nextBytes(64 * 1024)
        val nahodna = object : CteniDbSouboru {
            override fun <T> proudove(n: NazevSouboru, blok2: (ctiBlok: (ByteArray) -> Int) -> T): T {
                var vydano = 0L
                return blok2 { buf ->
                    if (vydano >= LimityZalohy.MAX_ZIP + 1024L * 1024) {
                        -1
                    } else {
                        // jiné bajty v každém bloku: DEFLATE nenajde opakování
                        r.nextBytes(blok)
                        val n2 = minOf(buf.size, blok.size)
                        blok.copyInto(buf, 0, 0, n2)
                        vydano += n2
                        n2
                    }
                }
            }
        }
        val kk = BaleniZipKontejner(kompreseProTest(), ::shaProTest, nahodna)
        assertFailsWith<ZalohaPrilisVelkaException> { kk.zabal("m".encodeToByteArray(), db, CAS_ZALOHY) }
    }

    /** (g) Čas DOS v UTC i přes přechody SEČ ↔ SELČ v pásmu `Europe/Prague` a na konci roku. */
    @Test
    fun casDosPresPrechodLetnihoCasu() {
        val predchozi = nastavPasmoProcesu("Europe/Prague")
        try {
            // 2027-03-28T01:00:00Z (v ČR 02:00 SEČ → 03:00 SELČ) a 2027-10-31T01:00:00Z (03:00 SELČ → 02:00 SEČ)
            assertEquals(dos(2027, 3, 28, 1, 0, 0), FormatZip.dosCas(1_806_195_600))
            assertEquals(dos(2027, 10, 31, 1, 0, 0), FormatZip.dosCas(1_824_944_400))
            // 2026-12-31T23:59:59Z: v ČR už 1. 1. 2027, DOS zůstane v UTC
            assertEquals(dos(2026, 12, 31, 23, 59, 58), FormatZip.dosCas(1_798_761_599))
            val z = vAdresariZip(1_806_195_600)
            assertEquals(dos(2027, 3, 28, 1, 0, 0) and 0xFFFFL, FormatZip.u16(z, 10).toLong())
            assertEquals(dos(2027, 3, 28, 1, 0, 0) ushr 16, FormatZip.u16(z, 12).toLong())
        } finally {
            nastavPasmoProcesu(predchozi)
        }
    }

    private fun vAdresariZip(cas: Long): ByteArray {
        platforma.zapis("$adresar/${db.nazev}", ByteArray(10))
        return k.zabal("m".encodeToByteArray(), db, cas)
    }

    private fun dos(rok: Int, mesic: Int, den: Int, hod: Int, min: Int, sek: Int): Long =
        ((((rok - 1980) shl 9) or (mesic shl 5) or den).toLong() shl 16) or
            ((hod shl 11) or (min shl 5) or (sek / 2)).toLong()

    /** Po [ProudovySha256.hex] je proud uzavřený: další `update` je chyba programu, `hex` vrací totéž. */
    @Test
    fun shaPoHexJeUzavreny() {
        shaProTest().use { s ->
            s.update(ByteArray(3), 0, 3)
            val h = s.hex()
            assertFailsWith<IllegalStateException> { s.update(ByteArray(1), 0, 1) }
            assertEquals(h, s.hex())
            assertEquals(shaTest(ByteArray(3)), h)
        }
    }
}
