package cz.ok3nko.pokladna.core.platform

import android.security.keystore.KeyInfo
import cz.ok3nko.eet.api.EetEnvironment
import org.junit.Assume.assumeFalse
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.Callable
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Doplňky ke kontraktu (docs/32 kap. 11.1): vadný soubor nikdy nepřepsat, `.tmp`, souběh, oddělená prostředí,
 * více aliasů, ochrana aliasu certifikátu, `odlozVadnyStav`, žádná metoda nehází. **Podmínka merge PR 7a.**
 */
internal class AndroidTrezorDoplnekTest {
    private val prod = EetEnvironment.PRODUKCE
    private val pg = EetEnvironment.PLAYGROUND
    private val adresar = TrezorTestPomoc.novyAdresar()
    private val souborProd get() = File(adresar, "stav-produkce.v1")

    @BeforeTest
    fun priprava() {
        TrezorTestPomoc.smazZnacky()
        adresar.deleteRecursively()
        adresar.mkdirs()
    }

    @AfterTest
    fun uklid() {
        TrezorTestPomoc.smazZnacky()
        adresar.deleteRecursively()
    }

    private fun trezor() = TrezorTestPomoc.novyTrezor(adresar)

    /** Spustí [vlaken] vláken naráz (společný start) a sečte jejich výsledky (počty chyb). */
    private fun soubezne(vlaken: Int, prace: (Int) -> Int): Int {
        val pool = Executors.newFixedThreadPool(vlaken)
        val start = CountDownLatch(1)
        val vysledky = (0 until vlaken).map { i ->
            pool.submit(
                Callable {
                    start.await()
                    prace(i)
                },
            )
        }
        start.countDown()
        pool.shutdown()
        assertTrue(pool.awaitTermination(120, TimeUnit.SECONDS))
        return vysledky.sumOf { it.get() }
    }

    private fun sha(b: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** Tělo + správný součet (aby byla vadná jen zkoumaná část). */
    private fun sSouctem(telo: String): ByteArray = sSouctem(telo.toByteArray(Charsets.UTF_8))

    private fun sSouctem(b: ByteArray): ByteArray = b + "sha256=${sha(b)}\n".toByteArray(Charsets.US_ASCII)

    private fun platne() = FormatTrezoru.serializuj(
        prod,
        FormatTrezoru.Obsah(listOf(FormatTrezoru.Polozka(2027, 1, 5, 1)), 1_800_000_000L),
    )

    private fun radek(rok: Int, z: Int, poradi: Int) = "r=$rok;$z;1;$poradi\n"

    private fun vadneSoubory(): Map<String, ByteArray> {
        val hlavicka = "POKLADNA-TREZOR 1\nprostredi=PRODUKCE\n"
        // poslední číslice součtu (před koncem řádku) změněna na jinou
        val spatnySoucet = platne().also {
            val i = it.size - 2
            it[i] = if (it[i] == 'a'.code.toByte()) 'b'.code.toByte() else 'a'.code.toByte()
        }
        val dvacetOsm = (0 until 28).joinToString("") { radek(2026 + it / 9, it % 9 + 1, it + 1) }
        val platnyText = String(platne(), Charsets.US_ASCII)
        val hex = platnyText.substringAfter("sha256=").trim()
        return mapOf(
            "součet" to spatnySoucet,
            "hlavička" to sSouctem("POKLADNA-TREZOR 2\nprostredi=PRODUKCE\n" + radek(2027, 1, 1)),
            "prostředí" to sSouctem("POKLADNA-TREZOR 1\nprostredi=PLAYGROUND\n" + radek(2027, 1, 1)),
            "28 položek" to sSouctem(hlavicka + dvacetOsm),
            "duplicita" to sSouctem(hlavicka + radek(2027, 1, 1) + radek(2027, 1, 2)),
            "rozsah" to sSouctem(hlavicka + "r=2027;10;1;1\n"),
            "16 KiB" to ByteArray(FormatTrezoru.MAX_BAJTU + 1) { 'x'.code.toByte() },
            "prázdný" to ByteArray(0),
            // další tvary, které musí skončit -1002 (docs/32 kap. 3.3)
            "16 KiB s platným začátkem" to (platne() + ByteArray(FormatTrezoru.MAX_BAJTU) { '\n'.code.toByte() }),
            "ne-ASCII" to sSouctem(hlavicka + "r=2027;1;1;1\nc=18000000é0\n"),
            "ne-ASCII v hlavičce" to sSouctem("POKLADNA-TREZOR 1\nprostredi=PRODUKCÉ\n"),
            "chybí sha256" to (hlavicka + radek(2027, 1, 1)).toByteArray(Charsets.US_ASCII),
            "jen hlavička a součet" to sSouctem("POKLADNA-TREZOR 1\n"),
            "dva řádky sha256" to sSouctem(hlavicka + "sha256=" + "0".repeat(64) + "\n"),
            "součet velkými písmeny" to platnyText.replace(hex, hex.uppercase()).toByteArray(Charsets.US_ASCII),
            "součet krátký" to platnyText.replace(hex, hex.drop(1)).toByteArray(Charsets.US_ASCII),
            "CRLF" to sSouctem("POKLADNA-TREZOR 1\r\nprostredi=PRODUKCE\r\n"),
            "bez koncového LF" to platne().copyOf(platne().size - 1),
            "prázdný řádek" to sSouctem(hlavicka + "\n"),
            "neznámý řádek" to sSouctem(hlavicka + "x=1\n"),
            "mezera" to sSouctem(hlavicka + "r=2027; 1;1;1\n"),
            "5 polí" to sSouctem(hlavicka + "r=2027;1;1;1;1\n"),
            "3 pole" to sSouctem(hlavicka + "r=2027;1;1\n"),
            "rok 2025" to sSouctem(hlavicka + "r=2025;1;1;1\n"),
            "rok 2100" to sSouctem(hlavicka + "r=2100;1;1;1\n"),
            "Z 0" to sSouctem(hlavicka + "r=2027;0;1;1\n"),
            "poslední 0" to sSouctem(hlavicka + "r=2027;1;0;1\n"),
            "poslední 10^7" to sSouctem(hlavicka + "r=2027;1;10000000;1\n"),
            "záporné" to sSouctem(hlavicka + "r=2027;1;-1;1\n"),
            "úvodní nula" to sSouctem(hlavicka + "r=2027;01;1;1\n"),
            "pořadí 0" to sSouctem(hlavicka + "r=2027;1;1;0\n"),
            "19 číslic" to sSouctem(hlavicka + "r=2027;1;1;1000000000000000000\n"),
            "čas FS 0" to sSouctem(hlavicka + "c=0\n"),
            "čas FS rok 2025 (SEČ)" to sSouctem(hlavicka + "c=1767221999\n"),
            "čas FS rok 2100 (SEČ)" to sSouctem(hlavicka + "c=4102441200\n"),
            "r za c" to sSouctem(hlavicka + "c=1800000000\n" + radek(2027, 1, 1)),
            "dvě c" to sSouctem(hlavicka + "c=1800000000\nc=1800000001\n"),
        )
    }

    @Test
    fun vadnySouborJeMinus1002ANikdyHoNeprepise() {
        for ((popis, bajty) in vadneSoubory()) {
            souborProd.writeBytes(bajty)
            val t = trezor()
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.stavyRady(prod), popis)
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.casFs(prod), popis)
            assertFalse(t.ulozStavRady(prod, StavRady(2027, 2, 1)), popis)
            assertFalse(t.ulozCasFs(prod, 1_800_000_100L), popis)
            assertContentEquals(bajty, souborProd.readBytes(), "soubor beze změny: $popis")
        }
    }

    /** Každý druh vadného souboru jde odložit (cesta opravy): přejmenuje se, obsah zůstane bajtově, nic se nesmaže. */
    @Test
    fun kazdyVadnySouborJdeOdlozit() {
        for ((i, e) in vadneSoubory().entries.withIndex()) {
            val (popis, bajty) = e
            val ted = 1_800_000_000L + i
            souborProd.writeBytes(bajty)
            val t = TrezorTestPomoc.novyTrezor(adresar) { ted }
            assertTrue(t.odlozVadnyStav(prod), popis)
            assertFalse(souborProd.exists(), popis)
            assertContentEquals(bajty, File(adresar, "stav-produkce.v1.vadny-$ted").readBytes(), popis)
            assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod), popis)
            assertFalse(t.odlozVadnyStav(prod), "chybějící soubor: $popis")
        }
        assertEquals(vadneSoubory().size, adresar.listFiles().orEmpty().size, "nic se nesmazalo ani nepřibylo")
    }

    /** `IOException` (cesta souboru je adresář) → -1001 u čtení, zápisy `false`, odložení `false`, nic se nezmění. */
    @Test
    fun adresarMistoSouboruJeMinus1001() {
        assertTrue(File(souborProd, "uvnitr").mkdirs())
        val t = trezor()
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_IO), t.stavyRady(prod))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_IO), t.casFs(prod))
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 1)))
        assertFalse(t.ulozCasFs(prod, 1_800_000_000L))
        assertFalse(t.odlozVadnyStav(prod), "nečitelný ≠ vadný")
        assertTrue(souborProd.isDirectory && File(souborProd, "uvnitr").isDirectory, "adresář zůstal")
        assertFalse(File(adresar, "stav-produkce.v1.tmp").exists())
        // druhé prostředí tím netrpí
        assertTrue(t.ulozStavRady(pg, StavRady(2027, 1, 1)))
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 1))), t.stavyRady(pg))
    }

    /** Nečitelný soubor (bez práva čtení) → -1001; zápisy ho nepřepíší (H-T2) ani neodloží. */
    @Test
    fun necitelnySouborJeMinus1001ANikdyHoNeprepise() {
        val bajty = platne()
        souborProd.writeBytes(bajty)
        assertTrue(souborProd.setReadable(false, false))
        try {
            assumeFalse("proces čte i bez práva čtení (root)", souborProd.canRead())
            val t = trezor()
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_IO), t.stavyRady(prod))
            assertEquals(Trezor.Nedostupny(KOD_TREZOR_IO), t.casFs(prod))
            assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 9)))
            assertFalse(t.ulozCasFs(prod, 1_800_000_100L))
            assertFalse(t.odlozVadnyStav(prod))
        } finally {
            souborProd.setReadable(true, true)
        }
        assertContentEquals(bajty, souborProd.readBytes(), "soubor beze změny")
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 5))), trezor().stavyRady(prod))
    }

    @Test
    fun platnySouborSeCte() {
        souborProd.writeBytes(platne())
        val t = trezor()
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 5))), t.stavyRady(prod))
        assertEquals(Trezor.Nalezeno(1_800_000_000L), t.casFs(prod))
    }

    @Test
    fun tmpPozustatekSeIgnorujeAPrepise() {
        File(adresar, "stav-produkce.v1.tmp").writeBytes(ByteArray(100) { 7 })
        val t = trezor()
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod))
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 5))), t.stavyRady(prod))
        assertFalse(File(adresar, "stav-produkce.v1.tmp").exists(), ".tmp se přejmenoval na výsledek")
    }

    @Test
    fun osmVlaken50Zapisu() {
        val t = trezor()
        val pool = Executors.newFixedThreadPool(8)
        val start = CountDownLatch(1)
        val chyby = java.util.concurrent.atomic.AtomicInteger()
        repeat(8) { i ->
            pool.execute {
                start.await()
                for (n in 1..50) if (!t.ulozStavRady(prod, StavRady(2027, i + 1, n.toLong()))) chyby.incrementAndGet()
            }
        }
        start.countDown()
        pool.shutdown()
        assertTrue(pool.awaitTermination(120, TimeUnit.SECONDS))
        assertEquals(0, chyby.get())
        val stavy = assertIs<Trezor.Nalezeno<List<StavRady>>>(t.stavyRady(prod)).hodnota
        assertEquals((1..8).map { StavRady(2027, it, 50) }.toSet(), stavy.toSet())
    }

    /** Souběh nad týmž `(rok, Z)` a časem FS: výsledek = maximum, soubor platný, bez pozůstatku `.tmp`. */
    @Test
    fun osmVlaken50ZapisuTehozKliceJeMaximum() {
        val t = trezor()
        val chyby = soubezne(8) { i ->
            (0 until 50).count { n ->
                val v = n * 8L + i + 1
                !t.ulozStavRady(prod, StavRady(2027, 1, v)) || !t.ulozCasFs(prod, 1_800_000_000L + v)
            }
        }
        assertEquals(0, chyby)
        val t2 = trezor()
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 400))), t2.stavyRady(prod))
        assertEquals(Trezor.Nalezeno(1_800_000_400L), t2.casFs(prod))
        assertFalse(File(adresar, "stav-produkce.v1.tmp").exists())
    }

    /**
     * [BZ-7] Zámek na **kanonickou** cestu: dvě instance s různě zapsanou cestou k témuž adresáři (`…/x/../x`) se
     * nepřepisují (read-modify-write bez společného zámku by ztrácel položky).
     */
    @Test
    fun zamekNaKanonickouCestuMeziInstancemi() {
        val jinak = File(adresar, "../" + adresar.name)
        assertNotEquals(adresar.path, jinak.path)
        assertEquals(adresar.canonicalPath, jinak.canonicalPath)
        val instance = listOf(trezor(), TrezorTestPomoc.novyTrezor(jinak))
        val chyby = soubezne(8) { i ->
            val t = instance[i % 2]
            (1..50).count { n -> !t.ulozStavRady(prod, StavRady(2027, i + 1, n.toLong())) }
        }
        assertEquals(0, chyby)
        val stavy = assertIs<Trezor.Nalezeno<List<StavRady>>>(trezor().stavyRady(prod)).hodnota
        assertEquals((1..8).map { StavRady(2027, it, 50) }.toSet(), stavy.toSet(), "žádný zápis se neztratil")
    }

    /**
     * Pořadí prvního zápisu (`poradi`) přežije novou instanci: `stavyRady` vrací pořadí prvního zápisu a vyklízení
     * podle roku po znovunačtení odebere dříve založenou položku (shodně s `FakeTrezor` a KDoc).
     */
    @Test
    fun poradiPrezijeNovouInstanci() {
        val t = trezor()
        val vse = (9 downTo 1).map { StavRady(2026, it, 1) } +
            (2027..2028).flatMap { r -> (1..9).map { StavRady(r, it, 1) } }
        vse.forEach { assertTrue(t.ulozStavRady(prod, it)) }
        assertTrue(t.ulozStavRady(prod, StavRady(2026, 9, 5))) // zvýšení pořadí nemění
        val t2 = trezor()
        assertEquals(
            listOf(StavRady(2026, 9, 5)) + vse.drop(1),
            assertIs<Trezor.Nalezeno<List<StavRady>>>(t2.stavyRady(prod)).hodnota,
        )
        assertTrue(t2.ulozStavRady(prod, StavRady(2029, 1, 1)))
        val po = assertIs<Trezor.Nalezeno<List<StavRady>>>(trezor().stavyRady(prod)).hodnota
        assertEquals(vse.drop(1) + StavRady(2029, 1, 1), po, "odpadla (2026, 9), nová na konci")
        // další nová položka je opět poslední (pořadí za maximem) a vyklidí se (2026, 8)
        assertTrue(trezor().ulozStavRady(prod, StavRady(2029, 2, 1)))
        val po2 = assertIs<Trezor.Nalezeno<List<StavRady>>>(trezor().stavyRady(prod)).hodnota
        assertEquals(listOf(StavRady(2029, 1, 1), StavRady(2029, 2, 1)), po2.takeLast(2))
        assertTrue(po2.none { it.rok == 2026 && it.z == 8 })
    }

    @Test
    fun novaInstanceCteTotez() {
        val t = trezor()
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 3, 9)))
        assertTrue(t.ulozCasFs(prod, 1_800_000_000L))
        val t2 = trezor()
        assertEquals(t.stavyRady(prod), t2.stavyRady(prod))
        assertEquals(Trezor.Nalezeno(1_800_000_000L), t2.casFs(prod))
    }

    @Test
    fun prostrediJsouOddelena() {
        val t = trezor()
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        assertTrue(t.ulozStavRady(pg, StavRady(2027, 1, 7)))
        assertTrue(t.ulozCasFs(pg, 1_800_000_000L))
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 5))), t.stavyRady(prod))
        assertEquals(Trezor.Chybi, t.casFs(prod))
        assertEquals(Trezor.Nalezeno(listOf(StavRady(2027, 1, 7))), t.stavyRady(pg))
        assertTrue(File(adresar, "stav-playground.v1").isFile)
    }

    @Test
    fun dvaAliasyVyhraNejnovejsi() {
        val t = trezor()
        val starsi = "11111111-1111-1111-1111-111111111111"
        val novejsi = "22222222-2222-2222-2222-222222222222"
        TrezorTestPomoc.zalozAes("eet-instalace-produkce-$starsi")
        Thread.sleep(1_100) // rozlišení data vzniku
        TrezorTestPomoc.zalozAes("eet-instalace-produkce-$novejsi")
        assertEquals(Trezor.Nalezeno(novejsi), t.znackaInstalace(prod))
        assertEquals(Trezor.Chybi, t.znackaInstalace(pg))
    }

    @Test
    fun ulozZnackuSmazeJenStareZnackyTehozProstredi() {
        val t = trezor()
        val ks = TrezorTestPomoc.keyStore()
        val staraProd = "eet-instalace-produkce-11111111-1111-1111-1111-111111111111"
        val pgZnacka = "eet-instalace-playground-33333333-3333-3333-3333-333333333333"
        TrezorTestPomoc.zalozAes(staraProd)
        TrezorTestPomoc.zalozAes(pgZnacka)
        val nova = "22222222-2222-2222-2222-222222222222"
        assertTrue(t.ulozZnackuInstalace(prod, nova))
        assertFalse(ks.containsAlias(staraProd))
        assertTrue(ks.containsAlias("eet-instalace-produkce-$nova"))
        assertTrue(ks.containsAlias(pgZnacka), "jiné prostředí zůstává")
        assertEquals(Trezor.Nalezeno(nova), t.znackaInstalace(prod))
    }

    /** [BZ-6]: alias klíče certifikátu (`eet-pg-…`, `eet-prod-…`) nesmí `ulozZnackuInstalace` nikdy smazat. */
    @Test
    fun aliasCertifikatuPrezijeUlozZnacku() {
        val t = trezor()
        val ks = TrezorTestPomoc.keyStore()
        val aliasy = listOf("eet-pg-0123456789abcdef", "eet-prod-fedcba9876543210")
        try {
            aliasy.forEach { TrezorTestPomoc.zalozAes(it) }
            assertTrue(t.ulozZnackuInstalace(pg, "11111111-1111-1111-1111-111111111111"))
            assertTrue(t.ulozZnackuInstalace(prod, "22222222-2222-2222-2222-222222222222"))
            assertTrue(t.ulozZnackuInstalace(pg, "33333333-3333-3333-3333-333333333333"))
            aliasy.forEach { assertTrue(ks.containsAlias(it), "alias certifikátu přežil") }
            // existujeAlias: tvar AliasKlice, bez načtení klíče
            assertEquals(Trezor.Nalezeno(true), t.existujeAlias(aliasy[0], "x"))
            assertEquals(Trezor.Nalezeno(true), t.existujeAlias(aliasy[1], "x"))
            assertEquals(Trezor.Nalezeno(false), t.existujeAlias("eet-pg-ffffffffffffffff", "x"))
            assertEquals(Trezor.Nalezeno(false), t.existujeAlias("eet-instalace-produkce-x", "x"))
            // úklid testů (`novy()` kontraktu) maže jen značky instalace, aliasy certifikátu nechá
            TrezorTestPomoc.smazZnacky()
            val ks2 = TrezorTestPomoc.keyStore()
            aliasy.forEach { assertTrue(ks2.containsAlias(it), "úklid testu nesmazal $it") }
            assertTrue(ks2.aliases().toList().none { it.startsWith("eet-instalace-") })
        } finally {
            aliasy.forEach(TrezorTestPomoc::smazAlias)
        }
    }

    /**
     * Aliasy s prefixem značky, ale mimo regex (`…-zzz`, UUID velkými písmeny, jiné prostředí v textu) se
     * neberou za značku a `ulozZnackuInstalace` je nesmaže (deleteEntry jen podle regexu, BZ-6).
     */
    @Test
    fun aliasyMimoRegexSeIgnorujiANemazou() {
        val t = trezor()
        val ks = TrezorTestPomoc.keyStore()
        val cizi = listOf(
            "eet-instalace-produkce-zzz",
            "eet-instalace-produkce-ABCDEFAB-1111-1111-1111-111111111111",
            "eet-instalace-produkce-11111111-1111-1111-1111-111111111111-x",
            "eet-instalace-produkcex-11111111-1111-1111-1111-111111111111",
        )
        cizi.forEach { TrezorTestPomoc.zalozAes(it) }
        assertEquals(Trezor.Chybi, t.znackaInstalace(prod), "aliasy mimo regex nejsou značka")
        assertTrue(t.ulozZnackuInstalace(prod, "22222222-2222-2222-2222-222222222222"))
        cizi.forEach { assertTrue(ks.containsAlias(it), "nesmazáno: $it") }
        assertEquals(Trezor.Nalezeno("22222222-2222-2222-2222-222222222222"), t.znackaInstalace(prod))
    }

    @Test
    fun odlozVadnyStavPrejmenujeANesmaze() {
        val t = trezor()
        val vadny = ByteArray(40) { 3 }
        souborProd.writeBytes(vadny)
        assertTrue(t.odlozVadnyStav(prod))
        assertFalse(souborProd.exists())
        val odlozeny = File(adresar, "stav-produkce.v1.vadny-1800000000")
        assertContentEquals(vadny, odlozeny.readBytes())
        // trezor je po odložení prázdný a znovu zapisovatelný
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod))
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 1)))
        // druhé odložení téhož času: cíl existuje → přípona -1, původní odložený soubor zůstává
        souborProd.writeBytes(ByteArray(41) { 4 })
        assertTrue(t.odlozVadnyStav(prod))
        assertContentEquals(vadny, odlozeny.readBytes())
        assertEquals(41, File(adresar, "stav-produkce.v1.vadny-1800000000-1").length().toInt())
        souborProd.writeBytes(ByteArray(42) { 5 })
        assertTrue(t.odlozVadnyStav(prod))
        assertEquals(42, File(adresar, "stav-produkce.v1.vadny-1800000000-2").length().toInt())
    }

    /** Odložení je oddělené podle prostředí: vadný PG soubor PRODUKCE neodloží a naopak; nic se nesmaže. */
    @Test
    fun odlozVadnyStavProstrediOddelena() {
        val t = trezor()
        val souborPg = File(adresar, "stav-playground.v1")
        val vadnyPg = ByteArray(33) { 9 }
        souborPg.writeBytes(vadnyPg)
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        val platnyProd = souborProd.readBytes()
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), t.stavyRady(pg))
        assertFalse(t.odlozVadnyStav(prod), "PRODUKCE je platná")
        assertContentEquals(vadnyPg, souborPg.readBytes())
        assertTrue(t.odlozVadnyStav(pg))
        assertFalse(souborPg.exists())
        assertContentEquals(vadnyPg, File(adresar, "stav-playground.v1.vadny-1800000000").readBytes())
        assertContentEquals(platnyProd, souborProd.readBytes(), "PRODUKCE beze změny")
        assertEquals(
            setOf("stav-produkce.v1", "stav-playground.v1.vadny-1800000000"),
            adresar.list().orEmpty().toSet(),
        )
    }

    @Test
    fun odlozVadnyStavPlatnyNeboChybejiciSouborFalse() {
        val t = trezor()
        assertFalse(t.odlozVadnyStav(prod), "soubor chybí")
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        val pred = souborProd.readBytes()
        assertFalse(t.odlozVadnyStav(prod), "platný soubor")
        assertContentEquals(pred, souborProd.readBytes())
        assertFalse(t.odlozVadnyStav(pg))
    }

    @Test
    fun zadnaMetodaNehaziIKdyzAdresarNeniAdresar() {
        // „adresář“ je běžný soubor: čtení i zápisy musí skončit kódem, ne výjimkou
        val soubor = File(TrezorTestPomoc.context.noBackupFilesDir, "trezor-test-soubor-" + System.nanoTime())
        soubor.writeBytes(byteArrayOf(1))
        try {
            val t = TrezorTestPomoc.novyTrezor(File(soubor, "trezor"))
            for (p in EetEnvironment.entries) {
                assertFalse(t.ulozStavRady(p, StavRady(2027, 1, 1)))
                assertFalse(t.ulozCasFs(p, 1_800_000_000L))
                assertFalse(t.odlozVadnyStav(p))
                t.stavyRady(p)
                t.casFs(p)
                t.znackaInstalace(p)
                assertFalse(t.ulozZnackuInstalace(p, ""))
                assertFalse(t.ulozZnackuInstalace(p, "ABCDEFGH-1111-1111-1111-111111111111"), "UUID jen malými písmeny")
            }
            t.existujeAlias("", "")
            t.existujeAlias("eet-pg-" + "x".repeat(10_000), "")
            assertTrue(t.podporujeStavRady)
            assertTrue(t.produkcni)
            assertFalse(t.muzeVratitStarsiStav, "trezor Androidu je mimo zálohu (docs/54 R-Z1)")
            assertEquals(setOf(KOD_KEYSTORE_PRECHODNY), t.prechodneKody)
        } finally {
            soubor.delete()
        }
    }

    /**
     * **Nález (DROBNOST, padá):** meze 2026–2099 času FS se ověřují přes `PragueTime.rok`, který rok vrací jako `Int`
     * z `Long` (`civilFromDays` … `y.toInt()`). Čas s rokem ≈ 2^32 + 2049 (18 číslic, projde i `cislo`) přeteče na
     * 2049 – `ulozCasFs` ho zapíše a čtení souboru ho přijme jako platný. Smlouva: mimo 2026–2099 `false`, neplatná
     * položka → `Nedostupny(-1002)`.
     */
    @Test
    fun casFsSPretecenymRokemSeNezapiseANeprecte() {
        val t = trezor()
        assertFalse(t.ulozCasFs(prod, CAS_PRETECENY_ROK), "rok ≈ 4,29 mld. není v 2026–2099")
        assertEquals(Trezor.Chybi, t.casFs(prod))
        souborProd.writeBytes(sSouctem("POKLADNA-TREZOR 1\nprostredi=PRODUKCE\nc=$CAS_PRETECENY_ROK\n"))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_VADNY), trezor().casFs(prod))
    }

    /** Smlouva „žádná metoda nehází“ platí i pro `Error` z podkladové vrstvy (vstřik přes KeyStore a hodiny). */
    @Test
    fun zadnaMetodaNehaziIProError() {
        val t = AndroidZarizeniTrezor(
            adresar,
            cz.ok3nko.eet.crypto.KlicoveUloziste(),
            { throw StackOverflowError() },
            { throw OutOfMemoryError() },
        )
        for (p in EetEnvironment.entries) {
            assertEquals(Trezor.Nedostupny(KOD_KEYSTORE), t.znackaInstalace(p))
            assertFalse(t.ulozZnackuInstalace(p, "11111111-1111-1111-1111-111111111111"))
        }
        // primární cesta jde přes skutečné KlicoveUloziste (alias neexistuje); vstřikovaný keyStore jen v záložní větvi
        assertEquals(Trezor.Nalezeno(false), t.existujeAlias("eet-pg-0123456789abcdef", "x"))
        // `ted()` hází `Error` až při odložení: vadný soubor zůstane beze změny
        val vadny = ByteArray(40) { 3 }
        souborProd.writeBytes(vadny)
        assertFalse(t.odlozVadnyStav(prod))
        assertContentEquals(vadny, souborProd.readBytes())
    }

    /** Soubor stavu jako symlink (i na platný soubor) se nenásleduje: `Nedostupny(KOD_TREZOR_IO)`, nic se nezapíše. */
    @Test
    fun souborStavuJakoSymlinkJeIo() {
        val cil = File(adresar, "cil.bin")
        cil.writeBytes(platne())
        android.system.Os.symlink(cil.absolutePath, souborProd.absolutePath)
        val t = trezor()
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_IO), t.stavyRady(prod))
        assertEquals(Trezor.Nedostupny(KOD_TREZOR_IO), t.casFs(prod))
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 2, 1)))
        assertFalse(t.odlozVadnyStav(prod))
        assertContentEquals(platne(), cil.readBytes())
    }

    /** `existujeAlias`: záložní větev (po `Nedostupny` z úložiště klíčů) vyžaduje i `isKeyEntry`. */
    @Test
    fun aliasBezKlicePrazdnyNeniAlias() {
        val t = trezor()
        assertEquals(Trezor.Nalezeno(false), t.existujeAlias("eet-pg-aaaaaaaaaaaaaaaa", "x"))
    }

    /** Informativně: úroveň ochrany klíče značky (bez StrongBoxu se čeká TEE nebo software). */
    @Test
    fun informativniUrovenOchrany() {
        val t = trezor()
        val uuid = "44444444-4444-4444-4444-444444444444"
        assertTrue(t.ulozZnackuInstalace(prod, uuid))
        val klic = TrezorTestPomoc.keyStore().getKey("eet-instalace-produkce-$uuid", null) as SecretKey
        val info = SecretKeyFactory.getInstance(klic.algorithm, "AndroidKeyStore").getKeySpec(klic, KeyInfo::class.java)
            as KeyInfo
        println("AndroidTrezor: KeyInfo.securityLevel = ${info.securityLevel} (0 software, 1 TEE, 2 StrongBox)")
        assertNotEquals(2, info.securityLevel, "StrongBox se nepoužívá")
    }

    private companion object {
        /** `PragueTime.rok` = 2049 po přetečení `Int` (skutečný rok 2^32 + 2049). */
        const val CAS_PRETECENY_ROK = 135_536_079_325_982_400L
    }
}
