package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.SouborDb
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.Files
import java.security.MessageDigest
import java.util.Random
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Balení zálohy přes `java.util.zip` (docs/41 kap. 2.3): přesné dvě položky, limity, poškození. */
class BaleniZipJvmTest {
    private val adresar: File = Files.createTempDirectory("zaloha-baleni-").toFile()
    private val baleni = BaleniZip(adresar)
    private val db = SouborDb(EetEnvironment.PLAYGROUND).snimekZalohy
    private val manifest = "POKLADNA-ZALOHA 1\n".encodeToByteArray()

    @AfterTest
    fun uklid() {
        adresar.deleteRecursively()
    }

    private fun soubor(bajty: ByteArray) = File(adresar, db.nazev).writeBytes(bajty)

    private fun sha(b: ByteArray) =
        MessageDigest.getInstance("SHA-256").digest(b).joinToString("") { "%02x".format(it) }

    private fun zip(vararg polozky: Pair<String, ByteArray>): ByteArray {
        val v = ByteArrayOutputStream()
        ZipOutputStream(v).use { z ->
            for ((n, b) in polozky) {
                z.putNextEntry(ZipEntry(n))
                z.write(b)
                z.closeEntry()
            }
        }
        return v.toByteArray()
    }

    @Test
    fun zabaleniAKontrola() {
        val obsah = ByteArray(300_000) { (it % 251).toByte() }
        soubor(obsah)
        val z = baleni.zabal(manifest, db, 1_800_000_000L)
        val k = baleni.zkontroluj(z)
        assertContentEquals(manifest, k.manifest)
        assertEquals(obsah.size.toLong(), k.db.bajtu)
        assertEquals(sha(obsah), k.db.sha256)
        assertEquals(k.db.sha256, baleni.otiskSouboru(db).sha256)
        assertEquals(sha(z), baleni.otisk(z))
        assertContentEquals(obsah, baleni.rozbalDb(z))
    }

    @Test
    fun prazdnaDbJeValidniPolozka() {
        soubor(ByteArray(0))
        val k = baleni.zkontroluj(baleni.zabal(manifest, db, 0))
        assertEquals(0L, k.db.bajtu)
    }

    @Test
    fun presneDvePolozkyVPoradi() {
        val b = ByteArray(10)
        assertFailsWith<ZalohaZipException> { baleni.zkontroluj(zip("manifest.txt" to manifest)) }
        assertFailsWith<ZalohaZipException> { baleni.zkontroluj(zip("pokladna.db" to b, "manifest.txt" to manifest)) }
        assertFailsWith<ZalohaZipException> {
            baleni.zkontroluj(zip("manifest.txt" to manifest, "pokladna.db" to b, "dalsi.txt" to b))
        }
        assertFailsWith<ZalohaZipException> {
            baleni.zkontroluj(zip("manifest.txt" to manifest, "../pokladna.db" to b))
        }
        assertFailsWith<ZalohaZipException> {
            baleni.zkontroluj(zip("manifest.txt" to manifest, "adresar/pokladna.db" to b))
        }
        assertFailsWith<ZalohaZipException> { baleni.zkontroluj(zip()) }
        assertFailsWith<ZalohaZipException> { baleni.zkontroluj(ByteArray(50) { 7 }) }
        baleni.zkontroluj(zip("manifest.txt" to manifest, "pokladna.db" to b)) // kontrola: platný ZIP projde
    }

    @Test
    fun manifestNadOsmKiBJePrilisVelky() {
        val velky = ByteArray(LimityZalohy.MAX_MANIFEST + 1) { 'a'.code.toByte() }
        val zipVelky = zip("manifest.txt" to velky, "pokladna.db" to ByteArray(1))
        assertFailsWith<ZalohaPrilisVelkaException> { baleni.zkontroluj(zipVelky) }
        soubor(ByteArray(10))
        assertFailsWith<ZalohaPrilisVelkaException> { baleni.zabal(velky, db, 0) }
        // přesně osm KiB projde
        val hranice = ByteArray(LimityZalohy.MAX_MANIFEST) { 'a'.code.toByte() }
        baleni.zkontroluj(zip("manifest.txt" to hranice, "pokladna.db" to ByteArray(1)))
    }

    @Test
    fun zipNadSedesatCtyriMiBJePrilisVelky() {
        // nekomprimovatelná data: ZIP přesáhne limit 64 MiB
        val nahodne = ByteArray(LimityZalohy.MAX_ZIP + 1024 * 1024).also { Random(1).nextBytes(it) }
        soubor(nahodne)
        assertFailsWith<ZalohaPrilisVelkaException> { baleni.zabal(manifest, db, 0) }
        assertFailsWith<ZalohaPrilisVelkaException> { baleni.zkontroluj(ByteArray(LimityZalohy.MAX_ZIP + 1)) }
    }

    @Test
    fun poskozeniZipuZachytiCrc() {
        soubor(ByteArray(5000) { (it % 7).toByte() })
        val z = baleni.zabal(manifest, db, 0)
        // změna bajtu v datech položky (uprostřed ZIPu) musí selhat na CRC nebo dekompresi
        val zmeneny = z.copyOf().also { it[it.size / 2] = (it[it.size / 2].toInt() xor 0x55).toByte() }
        assertFailsWith<ZalohaZipException> { baleni.zkontroluj(zmeneny) }
    }

    @Test
    fun rozbalenaDbSeNerovnaSnimkuPoZmeneObsahuAleOtiskSeZmeni() {
        soubor(ByteArray(100) { 1 })
        val a = baleni.otiskSouboru(db).sha256
        soubor(ByteArray(100) { 2 })
        assertEquals(false, a == baleni.otiskSouboru(db).sha256)
    }
}
