package cz.ok3nko.pokladna.core.db

import java.io.File
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * docs/45 kap. 3.5, 4: úklid zkušební DB a značka nad skutečným adresářem. Vedle adresáře zkoušky leží ostrá
 * evidence (`pokladna`) a značka; ta musí zůstat beze změny.
 */
class ZkusebniSouboryJvmTest {
    private val koren: File = Files.createTempDirectory("zkouska-test").toFile()
    private val zkouska = File(koren, "zkouska")
    private val ostry = File(koren, "pokladna")
    private val znackaDir = File(koren, "zkouska-znacka")

    private val ulozisteZkousky = ulozisteDbVAdresari(zkouska)
    private val znacka = ZnackaZkousky(ulozisteDbVAdresari(znackaDir))

    @AfterTest
    fun uklid() {
        koren.deleteRecursively()
    }

    private fun soubor(adresar: File, nazev: String, obsah: String = "x"): File = File(adresar, nazev).also {
        it.parentFile.mkdirs()
        it.writeText(obsah)
    }

    private fun zkusebniData() {
        for (n in listOf(
            "pokladna-playground.db",
            "pokladna-playground.db-wal",
            "pokladna-playground.db-shm",
            "pokladna-playground.db-journal",
            "pokladna-playground.poskozena",
            "pokladna-playground.db.poskozena-1767222000",
            "pokladna-playground.db.pred-migraci-v1",
            "pokladna-playground.db.pred-migraci-v1-2.tmp",
            "pokladna-playground.db.pred-migraci-v1-2.tmp-journal", // VACUUM INTO
            "pokladna-playground.db.zaloha.tmp", // zbytek zálohy po pádu (docs/41 kap. 3.3)
            "pokladna-playground.db.zaloha.tmp-journal",
            "pokladna-playground.neshoda-schematu",
        )) {
            soubor(zkouska, n)
        }
    }

    private fun ostraEvidence() {
        soubor(ostry, "pokladna-produkce.db", "ostra")
        soubor(ostry, "pokladna-produkce.db-wal", "ostra")
        soubor(ostry, "pokladna-playground.db", "ostra-pg")
    }

    private fun ostraEvidenceBezeZmeny() {
        assertEquals("ostra", File(ostry, "pokladna-produkce.db").readText())
        assertEquals("ostra", File(ostry, "pokladna-produkce.db-wal").readText())
        assertEquals("ostra-pg", File(ostry, "pokladna-playground.db").readText())
        assertEquals(3, ostry.list()!!.size)
    }

    @Test
    fun uklidSmazeVsechnyZkusebniSouboryANechaOstrouEvidenciIZnacku() {
        zkusebniData()
        ostraEvidence()
        assertTrue(znacka.zapis())
        assertEquals(VysledekUklidu.Uklizeno, ulozisteZkousky.uklidZkusebniDb())
        assertEquals(emptyList(), zkouska.list()!!.toList())
        ostraEvidenceBezeZmeny()
        assertTrue(znacka.existuje(), "značka se úklidem nesmaže")
    }

    @Test
    fun neexistujiciAdresarJeUklizeno() {
        assertEquals(VysledekUklidu.Uklizeno, ulozisteZkousky.uklidZkusebniDb())
        assertFalse(zkouska.exists(), "úklid adresář nezakládá")
    }

    @Test
    fun ciziSouborNicNesmazeAVratiCiziObsah() {
        zkusebniData()
        ostraEvidence()
        soubor(zkouska, "poznamky.txt")
        assertEquals(VysledekUklidu.CiziObsah(1), ulozisteZkousky.uklidZkusebniDb())
        assertTrue(File(zkouska, "pokladna-playground.db").exists(), "nic se nesmazalo")
        assertTrue(File(zkouska, "poznamky.txt").exists())
        ostraEvidenceBezeZmeny()
    }

    @Test
    fun produkcniNazevVAdresariZkouskyJeCizi() {
        soubor(zkouska, "pokladna-playground.db")
        soubor(zkouska, "pokladna-produkce.db")
        assertEquals(VysledekUklidu.CiziObsah(1), ulozisteZkousky.uklidZkusebniDb())
        assertTrue(File(zkouska, "pokladna-produkce.db").exists())
        assertTrue(File(zkouska, "pokladna-playground.db").exists())
    }

    @Test
    fun nepatrneOdlisnyNazevJeCizi() {
        for (n in listOf(
            "pokladna-playground.db.bak",
            "pokladna-playground.dbx",
            "xpokladna-playground.db",
            "pokladna-playground.db-wal2",
            "pokladna-playground.zkouska-probehla",
            "pokladna-playground.db.poskozena-",
        )) {
            soubor(zkouska, n)
            assertEquals(VysledekUklidu.CiziObsah(1), ulozisteZkousky.uklidZkusebniDb(), n)
            File(zkouska, n).delete()
        }
    }

    @Test
    fun podadresarSNazvemSouboruDbNeniSmazan() {
        zkusebniData()
        File(zkouska, "pokladna-playground.db").delete()
        File(zkouska, "pokladna-playground.db").mkdirs()
        soubor(zkouska, "pokladna-playground.db/vnitrni.txt")
        assertEquals(VysledekUklidu.CiziObsah(1), ulozisteZkousky.uklidZkusebniDb())
        assertTrue(File(zkouska, "pokladna-playground.db/vnitrni.txt").exists())
        assertTrue(File(zkouska, "pokladna-playground.poskozena").exists(), "nic dalšího se nesmazalo")
    }

    @Test
    fun odkazNaOstrouEvidenciNeniSledovanAniSmazan() {
        ostraEvidence()
        zkouska.mkdirs()
        val odkaz = File(zkouska, "pokladna-playground.db").toPath()
        runCatching { Files.createSymbolicLink(odkaz, File(ostry, "pokladna-playground.db").toPath()) }
            .onFailure { return } // souborový systém bez odkazů
        assertEquals(VysledekUklidu.CiziObsah(1), ulozisteZkousky.uklidZkusebniDb())
        ostraEvidenceBezeZmeny()
    }

    @Test
    fun znackaZapisCteniASmazani() {
        assertFalse(znacka.existuje())
        assertTrue(znacka.zapis())
        assertTrue(znacka.existuje())
        assertEquals(listOf("pokladna-playground.zkouska-probehla"), znackaDir.list()!!.toList())
        // opakovaný zápis existující značky je úspěch
        assertTrue(znacka.zapis())
        assertTrue(znacka.smaz())
        assertFalse(znacka.existuje())
        assertTrue(znacka.smaz(), "smazání neexistující značky je úspěch")
    }

    @Test
    fun znackaLezeMimoAdresarZkouskyIOstreEvidence() {
        zkusebniData()
        ostraEvidence()
        assertTrue(znacka.zapis())
        assertTrue(File(znackaDir, "pokladna-playground.zkouska-probehla").exists())
        assertFalse(File(zkouska, "pokladna-playground.zkouska-probehla").exists())
        assertFalse(File(ostry, "pokladna-playground.zkouska-probehla").exists())
        assertTrue(znacka.smaz())
        ostraEvidenceBezeZmeny()
        assertTrue(File(zkouska, "pokladna-playground.db").exists(), "smazání značky se zkušební DB nedotkne")
    }

    @Test
    fun znackaJakoOdkazSeBereJakoExistujeANelzeNaNiZapsat() {
        znackaDir.mkdirs()
        val cil = soubor(koren, "cil.txt")
        runCatching {
            Files.createSymbolicLink(File(znackaDir, "pokladna-playground.zkouska-probehla").toPath(), cil.toPath())
        }.onFailure { return }
        assertTrue(znacka.existuje(), "chyba čtení = existuje")
        assertFalse(znacka.zapis(), "nejde zapsat = zkouška se neotevře")
    }

    @Test
    fun znackaVeSouboruMistoAdresareNejdeZapsat() {
        val blok = soubor(koren, "zkouska-znacka-blok")
        val z = ZnackaZkousky(ulozisteDbVAdresari(blok))
        assertFalse(z.zapis())
    }
}
