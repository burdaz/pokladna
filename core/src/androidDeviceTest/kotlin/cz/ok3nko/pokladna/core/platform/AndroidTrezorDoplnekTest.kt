package cz.ok3nko.pokladna.core.platform

import android.security.keystore.KeyInfo
import cz.ok3nko.eet.api.EetEnvironment
import java.io.File
import java.security.MessageDigest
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

    private fun sha(b: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    /** Tělo + správný součet (aby byla vadná jen zkoumaná část). */
    private fun sSouctem(telo: String): ByteArray {
        val b = telo.toByteArray(Charsets.US_ASCII)
        return b + "sha256=${sha(b)}\n".toByteArray(Charsets.US_ASCII)
    }

    private fun platne() = SouborTrezoru.serializuj(
        prod,
        SouborTrezoru.Obsah(listOf(SouborTrezoru.Polozka(2027, 1, 5, 1)), 1_800_000_000L),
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
        return mapOf(
            "součet" to spatnySoucet,
            "hlavička" to sSouctem("POKLADNA-TREZOR 2\nprostredi=PRODUKCE\n" + radek(2027, 1, 1)),
            "prostředí" to sSouctem("POKLADNA-TREZOR 1\nprostredi=PLAYGROUND\n" + radek(2027, 1, 1)),
            "28 položek" to sSouctem(hlavicka + dvacetOsm),
            "duplicita" to sSouctem(hlavicka + radek(2027, 1, 1) + radek(2027, 1, 2)),
            "rozsah" to sSouctem(hlavicka + "r=2027;10;1;1\n"),
            "16 KiB" to ByteArray(SouborTrezoru.MAX_BAJTU + 1) { 'x'.code.toByte() },
            "prázdný" to ByteArray(0),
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
        } finally {
            aliasy.forEach(TrezorTestPomoc::smazAlias)
        }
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
            assertEquals(setOf(KOD_KEYSTORE_PRECHODNY), t.prechodneKody)
        } finally {
            soubor.delete()
        }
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
}
