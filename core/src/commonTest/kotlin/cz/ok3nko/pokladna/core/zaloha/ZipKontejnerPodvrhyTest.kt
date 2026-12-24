package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.platforma
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Nedůvěryhodný vstup kontejneru (docs/53 kap. 4.2 body 1–8, 11.1 c–e): ručně sestavené podvrhy ([StavitelZip])
 * s pevnými kódy chyb, `prvniManifest` u zálohy budoucí verze a fuzz s pevným seedem.
 */
class ZipKontejnerPodvrhyTest {
    private val adresar = platforma.novyAdresar()
    private val k = kontejnerProTest(adresar)

    @AfterTest
    fun uklid() = platforma.smaz(adresar)

    private fun zip(uprav: (m: PolozkaStavitele, d: PolozkaStavitele, s: StavitelZip) -> Unit = { _, _, _ -> }) =
        polozkyZalohy().let { (m, d) ->
            val s = StavitelZip(listOf(m, d))
            uprav(m, d, s)
            s.sestav()
        }

    /** Podvrh odmítne [zkontroluj] i [rozbal] (bez zápisu) s kódem [kod]. */
    private fun odmitne(kod: String, popis: String, zip: ByteArray) {
        val e = assertFailsWith<ZalohaZipException>(popis) { k.zkontroluj(zip) }
        assertEquals(kod, e.duvod, popis)
        var zapsano = 0
        val e2 = assertFailsWith<ZalohaZipException>(popis) { k.rozbal(zip) { _, _, n -> zapsano += n } }
        assertEquals(kod, e2.duvod, popis)
    }

    private fun odmitne(kod: String, popis: String, uprav: (PolozkaStavitele, PolozkaStavitele, StavitelZip) -> Unit) =
        odmitne(kod, popis, zip(uprav))

    @Test
    fun vychoziPodvrhJePlatny() {
        val (m, d) = polozkyZalohy()
        val o = k.zkontroluj(StavitelZip(listOf(m, d)).sestav())
        assertContentEquals(m.data, o.manifest)
        assertEquals(shaTest(d.data), o.db.sha256)
        // i bez deskriptoru (tvar zápisu kontejneru)
        k.zkontroluj(StavitelZip(listOf(m.bezDeskriptoru(), d.bezDeskriptoru())).sestav())
    }

    @Test
    fun pocetPoradiANazvyPolozek() {
        val (m, d) = polozkyZalohy()
        val treti = PolozkaStavitele("dalsi.txt", ByteArray(5))
        odmitne("polozky", "1 položka", StavitelZip(listOf(m)).sestav())
        odmitne("polozky", "3 položky", StavitelZip(listOf(m, d, treti)).sestav())
        odmitne("polozky", "bez položek", StavitelZip(emptyList()).sestav())
        odmitne("nazev", "obrácené pořadí", StavitelZip(listOf(d, m)).sestav())
        odmitne("nazev", "adresář", StavitelZip(listOf(m, PolozkaStavitele("pokladna.db/", ByteArray(0)))).sestav())
        odmitne("nazev", "cesta", StavitelZip(listOf(m, PolozkaStavitele("../pokladna.db", d.data))).sestav())
        odmitne("nazev", "velikost písmen", StavitelZip(listOf(m, PolozkaStavitele("Pokladna.db", d.data))).sestav())
        odmitne("nazev", "NUL", StavitelZip(listOf(m, PolozkaStavitele("pokladna.db\u0000", d.data))).sestav())
        odmitne("nazev", "jiný název lokální × CD") { _, db, _ -> db.lokalniNazev = "pokladna.dc" }
        odmitne("nazev", "delší lokální název") { _, db, _ -> db.lokalniNazev = "pokladna.db2" }
        odmitne("polozky", "počet na disku ≠ celkem") { _, _, s -> s.naDisku = 1 }
        odmitne("polozky", "celkem ≠ na disku") { _, _, s -> s.celkem = 3 }
    }

    @Test
    fun rozlozeniBezMezerAPrekryvu() {
        odmitne("rozlozeni", "předřazená data") { _, _, s -> s.predrazeno = ByteArray(10) }
        odmitne("rozlozeni", "mezera mezi položkami") { _, _, s -> s.mezera = ByteArray(1) }
        odmitne("rozlozeni", "mezera před adresářem") { _, _, s -> s.predCd = ByteArray(4) }
        odmitne("rozlozeni", "data za EOCD") { _, _, s -> s.zaKoncem = ByteArray(3) }
        odmitne("rozlozeni", "komentář EOCD") { _, _, s -> s.komentarEocd = "x".encodeToByteArray() }
        odmitne("rozlozeni", "komentář položky") { _, db, _ -> db.komentar = "x".encodeToByteArray() }
        odmitne("rozlozeni", "disk EOCD") { _, _, s -> s.diskEocd = 1 }
        odmitne("rozlozeni", "disk adresáře") { _, _, s -> s.diskCd = 1 }
        odmitne("rozlozeni", "disk položky") { _, db, _ -> db.disk = 1 }
        odmitne("rozlozeni", "cd_offset + cd_size ≠ EOCD") { _, _, s -> s.cdVelikost = 1 }
        odmitne("rozlozeni", "offset adresáře") { _, _, s -> s.cdOffset = 0 }
        odmitne("rozlozeni", "lokální 1 mimo 0") { m, _, _ -> m.offset = 4 }
        odmitne("rozlozeni", "lokální 2 jinde") { _, db, _ -> db.offset = 0 }
        odmitne("rozlozeni", "metoda lokální ≠ CD") { _, db, _ -> db.lokalniMetoda = 0 }
        odmitne("rozlozeni", "příznaky lokální ≠ CD") { _, db, _ -> db.lokalniPriznaky = FormatZip.BIT_UTF8 }
        // adresář tvrdí jiné pořadí než lokální hlavičky (rozdílný výklad JVM × iOS)
        val (m, d) = polozkyZalohy()
        odmitne("nazev", "adresář v jiném pořadí", StavitelZip(listOf(m, d), cd = listOf(d, m)).sestav())
    }

    @Test
    fun zip64() {
        odmitne("zip64", "počty 0xFFFF") { _, _, s ->
            s.naDisku = FormatZip.U16_MAX
            s.celkem = FormatZip.U16_MAX
        }
        odmitne("zip64", "offset adresáře 0xFFFFFFFF") { _, _, s -> s.cdOffset = FormatZip.U32_MAX }
        odmitne("zip64", "velikost adresáře 0xFFFFFFFF") { _, _, s -> s.cdVelikost = FormatZip.U32_MAX }
        odmitne("zip64", "csize 0xFFFFFFFF") { _, db, _ -> db.csize = FormatZip.U32_MAX }
        odmitne("zip64", "usize 0xFFFFFFFF") { _, db, _ -> db.usize = FormatZip.U32_MAX }
        odmitne("zip64", "offset položky 0xFFFFFFFF") { _, db, _ -> db.offset = FormatZip.U32_MAX }
        odmitne("zip64", "extra 0x0001 v adresáři") { _, db, _ -> db.extraCd = extra(1, ByteArray(16)) }
        odmitne("zip64", "extra 0x0001 lokální") { m, _, _ -> m.extraLokalni = extra(1, ByteArray(16)) }
    }

    @Test
    fun extraJenRozsirenyCas() {
        odmitne("extra", "neznámé ID") { _, db, _ -> db.extraCd = extra(0x7875, ByteArray(11)) }
        odmitne("extra", "přetékající délka") { _, db, _ -> db.extraCd = extra(FormatZip.EXTRA_CAS, ByteArray(5), 9) }
        odmitne("extra", "useknutý TLV") { _, db, _ -> db.extraCd = ByteArray(3) }
        odmitne("extra", "čas s délkou 0") { _, db, _ -> db.extraCd = extra(FormatZip.EXTRA_CAS, ByteArray(0)) }
        odmitne("extra", "čas nad 13 B") { m, _, _ -> m.extraLokalni = extra(FormatZip.EXTRA_CAS, ByteArray(14)) }
        // rozšířený čas (java.util.zip u času mimo DOS) projde v adresáři i lokálně
        k.zkontroluj(
            zip { m, db, _ ->
                m.extraLokalni = extra(FormatZip.EXTRA_CAS, ByteArray(5) { 1 })
                db.extraCd = extra(FormatZip.EXTRA_CAS, ByteArray(5) { 1 })
            },
        )
    }

    @Test
    fun metodaAPriznaky() {
        for (metoda in listOf(0, 12, 14, 9, 99)) {
            odmitne("metoda", "metoda $metoda") { _, db, _ ->
                db.metoda = metoda
                db.lokalniMetoda = metoda
            }
        }
        odmitne("metoda", "bit 3 u metody 0") { m, _, _ ->
            m.metoda = 0
            m.lokalniMetoda = 0
        }
        val priznaky = mapOf("šifrování" to 0x0001, "silné šifrování" to 0x0040, "maskovaná hlavička" to 0x2000)
        for ((popis, bit) in priznaky + mapOf("úroveň 1" to 0x0002, "úroveň 2" to 0x0004, "bit 4" to 0x0010)) {
            odmitne("priznaky", popis) { _, db, _ -> db.priznaky = db.priznaky or bit }
        }
    }

    @Test
    fun deskriptorAHodnotyHlavicek() {
        odmitne("rozlozeni", "deskriptor bez signatury (12 B)") { _, db, _ ->
            db.deskriptor = Bajty().u32(db.crc).u32(db.csizeCd).u32(db.usize).hotovo()
        }
        odmitne("rozlozeni", "deskriptor ≠ CD") { _, db, _ ->
            db.deskriptor =
                Bajty().u32(FormatZip.SIG_DESKRIPTOR).u32(db.crc xor 1).u32(db.csizeCd).u32(db.usize).hotovo()
        }
        odmitne("rozlozeni", "s bitem 3 nenulové hodnoty v lokální") { _, db, _ ->
            db.lokalni = Triple(db.crc, db.csizeCd, db.usize)
        }
        odmitne("rozlozeni", "bez bitu 3 lokální CRC ≠ CD") { _, db, _ ->
            db.bezDeskriptoru()
            db.lokalni = Triple(db.crc xor 1, db.csizeCd, db.usize)
        }
        odmitne("rozlozeni", "bez bitu 3 lokální usize ≠ CD") { m, _, _ ->
            m.bezDeskriptoru()
            m.lokalni = Triple(m.crc, m.csizeCd, m.usize + 1)
        }
        odmitne("poskozeny", "špatné CRC všude") { _, db, _ -> db.crc = db.crc xor 0x10 }
        odmitne("poskozeny", "usize menší") { _, db, _ -> db.usize -= 1 }
        odmitne("poskozeny", "usize větší") { _, db, _ -> db.usize += 1 }
        odmitne("poskozeny", "u32 nad 2^31 (usize)") { _, db, _ -> db.usize = 0x80000001L }
        odmitne("rozlozeni", "u32 nad 2^31 (csize)") { _, db, _ -> db.csize = 0x80000001L }
        odmitne("rozlozeni", "u32 nad 2^31 (offset)") { _, db, _ -> db.offset = 0x80000000L }
        odmitne("rozlozeni", "u32 nad 2^31 (offset adresáře)") { _, _, s -> s.cdOffset = 0x80000000L }
    }

    @Test
    fun useknutyAPoskozenyProud() {
        odmitne("poskozeny", "useknutý proud DEFLATE (bez posledního bajtu)") { _, db, _ ->
            db.komprimovana = db.komprimovana.copyOf(db.komprimovana.size - 1)
        }
        odmitne("poskozeny", "useknutý proud DEFLATE (polovina)") { _, db, _ ->
            db.komprimovana = db.komprimovana.copyOf(db.komprimovana.size / 2)
        }
        odmitne("poskozeny", "useknutý proud manifestu") { m, _, _ -> m.komprimovana = m.komprimovana.copyOf(2) }
        odmitne("rozlozeni", "zbytek za koncem proudu") { _, db, _ -> db.komprimovana += byteArrayOf(0) }
        odmitne("rozlozeni", "dva proudy za sebou") { m, _, _ -> m.komprimovana += deflateTest(ByteArray(3)) }
        odmitne("poskozeny", "neplatný blok") { _, db, _ -> db.komprimovana = byteArrayOf(0x07) + db.komprimovana }
        val cely = zip()
        for (delka in listOf(0, 1, 21, 22, 30, 100, cely.size / 2, cely.size - 23, cely.size - 1)) {
            assertFailsWith<ZalohaZipException>("useknuto na $delka B") { k.zkontroluj(cely.copyOf(delka)) }
        }
        // změna bajtu kdekoli v datech DB: CRC, dekomprese, nebo rozložení
        for (pozice in listOf(200, cely.size / 3, cely.size / 2)) {
            val z = cely.copyOf().also { it[pozice] = (it[pozice].toInt() xor 0x55).toByte() }
            assertFailsWith<ZalohaZipException>("změna na $pozice") { k.zkontroluj(z) }
        }
    }

    /** Limity ze skutečně rozbalených bajtů, ne z hlaviček. */
    @Test
    fun bombaALimity() {
        val bomba = bombaDb(LimityZalohy.MAX_DB + 1)
        assertFailsWith<ZalohaPrilisVelkaException> { k.zkontroluj(bomba) }
        var zapsano = 0L
        assertFailsWith<ZalohaPrilisVelkaException> { k.rozbal(bomba) { _, _, n -> zapsano += n } }
        assertTrue(zapsano <= LimityZalohy.MAX_DB, "zapsáno nejvýš MAX_DB")
        // hlavička lže (usize malá): skončí na „víc než adresář“, ne až na limitu
        val lzive = bombaDb(10L * 1024 * 1024, usize = 1000)
        assertEquals("poskozeny", assertFailsWith<ZalohaZipException> { k.zkontroluj(lzive) }.duvod)
        // manifest MAX_MANIFEST + 1 skutečných bajtů (hlavička tvrdí méně)
        val velkyManifest = zip { m, _, _ ->
            m.komprimovana = deflateTest(ByteArray(LimityZalohy.MAX_MANIFEST + 1) { 'a'.code.toByte() })
            m.usize = 10
        }
        assertFailsWith<ZalohaPrilisVelkaException> { k.zkontroluj(velkyManifest) }
        val presne = PolozkaStavitele(LimityZalohy.NAZEV_MANIFESTU, pismena(LimityZalohy.MAX_MANIFEST, 'a'))
        k.zkontroluj(StavitelZip(listOf(presne, polozkyZalohy().second)).sestav())
        // rozbalDb nad limitem
        val (m, d) = polozkyZalohy(db = ByteArray(1001) { 1 })
        val z = StavitelZip(listOf(m, d)).sestav()
        assertFailsWith<ZalohaPrilisVelkaException> { k.rozbalDb(z, maxDb = 1000) }
        assertEquals(1001, k.rozbalDb(z, maxDb = 1001).size)
    }

    /** ZIP s DB [usize] nulových bajtů komprimovanou proudově (bez alokace celé DB); [usize] v adresáři. */
    private fun bombaDb(bajtu: Long, usize: Long = bajtu): ByteArray {
        val komprese = kompreseProTest()
        val ven = VystupZip(Int.MAX_VALUE)
        val nuly = ByteArray(1024 * 1024)
        var crc = 0L
        komprese.deflator(9).use { p ->
            val buf = ByteArray(64 * 1024)
            var zbyva = bajtu
            while (zbyva > 0) {
                val n = minOf(zbyva, nuly.size.toLong()).toInt()
                crc = komprese.crc32(crc, nuly, 0, n)
                var i = 0
                while (i < n) {
                    val kr = p.zpracuj(nuly, i, n - i, buf, dokoncit = false)
                    ven.bajty(buf, 0, kr.vyrobeno)
                    i += kr.spotrebovano
                }
                zbyva -= n
            }
            do {
                val kr = p.zpracuj(ByteArray(0), 0, 0, buf, dokoncit = true)
                ven.bajty(buf, 0, kr.vyrobeno)
            } while (!kr.konec)
        }
        val (m, d) = polozkyZalohy(db = ByteArray(0))
        d.komprimovana = ven.hotovo()
        d.crc = crc
        d.usize = usize
        return StavitelZip(listOf(m, d)).sestav()
    }

    /** (d) Záloha budoucí verze: 3 položky a jiný adresář, i poškozený adresář; manifest se přečte z offsetu 0. */
    @Test
    fun prvniManifestZalohyBudouciVerze() {
        val budouci = "POKLADNA-ZALOHA 2\n".encodeToByteArray()
        val (m, d) = polozkyZalohy(manifest = budouci)
        val tri = StavitelZip(listOf(m, d, PolozkaStavitele("fotky.zip", ByteArray(500)))).sestav()
        assertContentEquals(budouci, k.prvniManifest(tri))
        assertEquals("polozky", assertFailsWith<ZalohaZipException> { k.zkontroluj(tri) }.duvod)
        // adresář jen s DB, ZIP64 v EOCD, zničený konec souboru
        val (m2, d2) = polozkyZalohy(manifest = budouci)
        assertContentEquals(budouci, k.prvniManifest(StavitelZip(listOf(m2, d2), cd = listOf(d2)).sestav()))
        val zip64 = StavitelZip(listOf(m, d)).apply { naDisku = FormatZip.U16_MAX }.sestav()
        assertContentEquals(budouci, k.prvniManifest(zip64))
        val zniceny = StavitelZip(listOf(m, d)).sestav().let { it.copyOf(it.size - 30) }
        assertContentEquals(budouci, k.prvniManifest(zniceny))
        // bez deskriptoru a s extra rozšířeného času
        val bez = PolozkaStavitele(LimityZalohy.NAZEV_MANIFESTU, budouci).bezDeskriptoru()
        bez.extraLokalni = extra(FormatZip.EXTRA_CAS, ByteArray(5))
        assertContentEquals(budouci, k.prvniManifest(StavitelZip(listOf(bez)).sestav()))
    }

    @Test
    fun prvniManifestNull() {
        val (m, d) = polozkyZalohy()
        assertNull(k.prvniManifest(StavitelZip(listOf(d, m)).sestav()), "první není manifest")
        assertNull(k.prvniManifest(ByteArray(0)))
        assertNull(k.prvniManifest(ByteArray(100) { 7 }))
        assertNull(k.prvniManifest(zip { mm, _, _ -> mm.lokalniMetoda = 0 }), "metoda 0")
        assertNull(k.prvniManifest(zip { mm, _, _ -> mm.lokalniPriznaky = 0x0809 }), "šifrování")
        assertNull(k.prvniManifest(zip { mm, _, _ -> mm.komprimovana = mm.komprimovana.copyOf(3) }), "useknutý proud")
        val bez = PolozkaStavitele(LimityZalohy.NAZEV_MANIFESTU, m.data).bezDeskriptoru()
        bez.crc = bez.crc xor 1
        assertNull(k.prvniManifest(StavitelZip(listOf(bez, d.bezDeskriptoru())).sestav()), "CRC bez deskriptoru")
        val useknuty = StavitelZip(listOf(m)).sestav().copyOf(LimityZalohy.NAZEV_MANIFESTU.length + 31)
        assertNull(k.prvniManifest(useknuty))
        // manifest delší než limit: prvních MAX_MANIFEST + 1 bajtů (verzi pozná parser)
        val dlouhy = PolozkaStavitele(LimityZalohy.NAZEV_MANIFESTU, pismena(LimityZalohy.MAX_MANIFEST * 3, 'b'))
        val prvni = assertNotNull(k.prvniManifest(StavitelZip(listOf(dlouhy)).sestav()))
        assertEquals(LimityZalohy.MAX_MANIFEST + 1, prvni.size)
    }

    private fun pismena(n: Int, c: Char) = ByteArray(n) { c.code.toByte() }

    @Test
    fun prvniManifestPresneNaLimitu() {
        val presne = PolozkaStavitele(LimityZalohy.NAZEV_MANIFESTU, pismena(LimityZalohy.MAX_MANIFEST + 1, 'c'))
        val prvni = assertNotNull(k.prvniManifest(StavitelZip(listOf(presne)).sestav()))
        assertContentEquals(presne.data, prvni, "celý manifest o MAX + 1 B s ověřeným CRC")
    }

    /**
     * (e) Fuzz s pevným seedem: mutace platného ZIPu (přepis, vložení, smazání, useknutí, přepis polí u16/u32)
     * a náhodné bajty. Kontejner smí jen uspět, nebo hodit [ZalohaZipException] / [ZalohaPrilisVelkaException];
     * sada má časový limit (na pomalém simulátoru proběhne méně iterací, ne méně druhů mutací).
     */
    @Test
    fun fuzzSPevnymSeedem() {
        val (m, d) = polozkyZalohy(db = ByteArray(5000) { ((it * 7) % 13).toByte() })
        val vzory = listOf(
            StavitelZip(listOf(m, d)).sestav(),
            StavitelZip(listOf(m.bezDeskriptoru(), d.bezDeskriptoru())).sestav(),
        )
        val r = Random(20261224)
        val zacatek = TimeSource.Monotonic.markNow()
        var iteraci = 0
        while (iteraci < ITERACI && zacatek.elapsedNow() < LIMIT) {
            val z = mutace(vzory[iteraci % 2], r, iteraci)
            zkus(z, iteraci)
            iteraci++
        }
        assertTrue(iteraci >= MIN_ITERACI, "fuzz proběhl jen $iteraci×")
    }

    private fun mutace(vzor: ByteArray, r: Random, i: Int): ByteArray {
        val z = vzor.copyOf()
        return when (i % 6) {
            0 -> z.also { repeat(1 + r.nextInt(4)) { _ -> z[r.nextInt(z.size)] = r.nextInt(256).toByte() } }

            1 -> z.copyOf(r.nextInt(z.size))

            2 -> r.nextInt(z.size).let { p -> z.copyOf(p) + r.nextBytes(1 + r.nextInt(8)) + z.copyOfRange(p, z.size) }

            3 -> r.nextInt(z.size).let { p -> z.copyOf(p) + z.copyOfRange(minOf(z.size, p + 1 + r.nextInt(8)), z.size) }

            4 -> z.also {
                // pole hlavičky: hraniční hodnoty u16/u32
                val p = r.nextInt(z.size - 4)
                val v = listOf(0, 1, 0x7F, 0x80, 0xFF).random(r).toByte()
                for (j in 0 until (if (r.nextBoolean()) 2 else 4)) z[p + j] = v
            }

            else -> r.nextBytes(r.nextInt(300))
        }
    }

    private fun zkus(z: ByteArray, i: Int) {
        for (operace in 0 until 3) {
            try {
                when (operace) {
                    0 -> k.zkontroluj(z)
                    1 -> k.rozbal(z) { _, _, _ -> }
                    else -> k.prvniManifest(z)
                }
            } catch (@Suppress("SwallowedException") e: ZalohaZipException) {
                // očekávané odmítnutí
            } catch (@Suppress("SwallowedException") e: ZalohaPrilisVelkaException) {
                // očekávané odmítnutí
            } catch (@Suppress("TooGenericExceptionCaught") e: Throwable) {
                fail("iterace $i, operace $operace: ${e::class.simpleName}: ${e.message}")
            }
        }
    }

    private companion object {
        const val ITERACI = 3000
        const val MIN_ITERACI = 300
        val LIMIT = 20.seconds
    }
}
