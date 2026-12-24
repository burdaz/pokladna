package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.SouborDb
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files
import java.util.Random
import java.util.zip.ZipFile
import java.util.zip.ZipInputStream
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * ZIP z kontejneru čtený přímo `java.util.zip` (docs/53 kap. 11.1 b): `ZipInputStream` (lokální hlavičky postupně,
 * jako `BaleniZip`), `ZipFile` (centrální adresář) i `BaleniZip` sám; stejné položky, obsah a otisk.
 */
class ZipKontejnerJvmTest {
    private val adresar: File = Files.createTempDirectory("zip-kontejner-").toFile()
    private val db = SouborDb(EetEnvironment.PLAYGROUND).snimekZalohy
    private val manifest = "POKLADNA-ZALOHA 1\nid=jvm\n".encodeToByteArray()

    @AfterTest
    fun uklid() {
        adresar.deleteRecursively()
    }

    private fun obsah(n: Int) = ByteArray(n).also { Random(3).nextBytes(it) }.also { it.fill(9, 0, n / 2) }

    @Test
    fun javaUtilZipCteKontejner() {
        for (velikost in listOf(0, 1, 70_000, 400_000)) {
            val data = obsah(velikost)
            File(adresar, db.nazev).writeBytes(data)
            val zip = kontejnerProTest(adresar.path).zabal(manifest, db, CAS_ZALOHY)
            ZipInputStream(ByteArrayInputStream(zip)).use { z ->
                val m = z.nextEntry!!
                assertEquals(LimityZalohy.NAZEV_MANIFESTU, m.name)
                assertContentEquals(manifest, z.readBytes())
                val d = z.nextEntry!!
                assertEquals(LimityZalohy.NAZEV_DB, d.name)
                assertContentEquals(data, z.readBytes(), "$velikost B")
                assertNull(z.nextEntry)
            }
            val soubor = File(adresar, "z.zip").apply { writeBytes(zip) }
            ZipFile(soubor).use { z ->
                val nazvy = z.entries().toList().map { it.name }
                assertEquals(listOf(LimityZalohy.NAZEV_MANIFESTU, LimityZalohy.NAZEV_DB), nazvy)
                val e = z.getEntry(LimityZalohy.NAZEV_DB)
                assertEquals(data.size.toLong(), e.size)
                assertEquals(KompreseJavaZip.crcJava(data), e.crc)
                assertContentEquals(data, z.getInputStream(e).readBytes())
            }
            val b = BaleniZip(adresar)
            val o = b.zkontroluj(zip)
            assertContentEquals(manifest, o.manifest)
            assertEquals(b.otiskSouboru(db).sha256, o.db.sha256)
            assertContentEquals(manifest, b.prvniManifest(zip))
        }
    }

    /** Tabulková CRC-32 testovacího adaptéru = `java.util.zip.CRC32` (i po částech). */
    @Test
    fun crcAdapteruOdpovidaJava() {
        val r = Random(11)
        repeat(50) {
            val b = ByteArray(r.nextInt(5000)).also { r.nextBytes(it) }
            val pul = b.size / 2
            val poCastech = KompreseJavaZip.crc32(KompreseJavaZip.crc32(0, b, 0, pul), b, pul, b.size - pul)
            assertEquals(KompreseJavaZip.crcJava(b), poCastech)
        }
    }
}
