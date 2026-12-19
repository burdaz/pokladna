package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.prostredi.Provoz
import kotlinx.io.buffered
import kotlinx.io.files.FileSystem
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/** docs/45 kap. 3.5, 4: úklid zkoušky se nedotkne ostré evidence ani značky; skutečný adresář. */
class UklidZnackaTest {
    private val fs: FileSystem = SystemFileSystem
    private val koren = Path(SystemTemporaryDirectory, "zkouska-test-" + Uuid.random())
    private val zkouska = Path(koren, "zkouska")
    private val ostry = Path(koren, "pokladna")
    private val znacka = Path(koren, "zkouska-znacka")

    @AfterTest
    fun uklidDocasneSoubory() {
        runCatching { smazVse(koren) }
    }

    private fun smazVse(p: Path) {
        if (!fs.exists(p)) return
        if (fs.metadataOrNull(p)?.isDirectory == true) fs.list(p).forEach { smazVse(it) }
        fs.delete(p, mustExist = false)
    }

    private fun zapis(p: Path, text: String = "x") {
        p.parent?.let { fs.createDirectories(it) }
        fs.sink(p).buffered().use { it.writeString(text) }
    }

    private fun pripravData() {
        zapis(Path(zkouska, "1.db"))
        zapis(Path(zkouska, "1.db-wal"))
        zapis(Path(zkouska, "vnoreny", "x.bin"))
        zapis(Path(ostry, "1.db"), "ostra")
        zapis(Path(ostry, "1.db-wal"), "ostra")
        zapis(znacka, "1")
    }

    private fun uklid(
        provoz: Provoz = Provoz.ZKUSEBNI,
        nova: Boolean? = true,
        dbOtevrena: Boolean = false,
        zk: Path = zkouska,
        os: Path = ostry,
        zn: Path = znacka,
    ) = UklidZkousky(fs).uklid(provoz, nova, dbOtevrena, zk, os, zn)

    private fun ostraEvidenceCela() {
        assertTrue(fs.exists(Path(ostry, "1.db")))
        assertTrue(fs.exists(Path(ostry, "1.db-wal")))
        assertTrue(fs.exists(znacka), "značka se nesmí smazat")
    }

    @Test
    fun uklidSmazeJenAdresarZkouskyANechaOstrouEvidenciIZnacku() {
        pripravData()
        assertTrue(uklid())
        assertFalse(fs.exists(zkouska))
        ostraEvidenceCela()
    }

    @Test
    fun bezUdajeNovaNeMaze() {
        pripravData()
        assertFalse(uklid(nova = null))
        assertFalse(uklid(nova = false))
        assertTrue(fs.exists(Path(zkouska, "1.db")))
        ostraEvidenceCela()
    }

    @Test
    fun sOtevrenouDbNeMaze() {
        pripravData()
        assertFalse(uklid(dbOtevrena = true))
        assertTrue(fs.exists(Path(zkouska, "vnoreny", "x.bin")))
        ostraEvidenceCela()
    }

    @Test
    fun mimoZkusebniProcesNeMaze() {
        pripravData()
        for (provoz in listOf(Provoz.OSTRY, Provoz.VYVOJ)) assertFalse(uklid(provoz = provoz))
        assertTrue(fs.exists(Path(zkouska, "1.db")))
        ostraEvidenceCela()
    }

    /** Chybná konfigurace cest (zkouška = ostrá evidence, uvnitř ní, nebo ji obsahuje) nikdy nemaže. */
    @Test
    fun prekryvajiciSeAdresareNemaze() {
        pripravData()
        assertFalse(uklid(zk = ostry))
        assertFalse(uklid(zk = koren))
        assertFalse(uklid(zk = Path(ostry, "podadresar")))
        assertFalse(uklid(os = zkouska))
        assertFalse(uklid(os = Path(zkouska, "pod")))
        // značka uvnitř adresáře zkoušky by se smazala s ním
        assertFalse(uklid(zn = Path(zkouska, "znacka")))
        ostraEvidenceCela()
        assertTrue(fs.exists(Path(zkouska, "1.db")))
    }

    @Test
    fun adresarSeStejnouPredponouNeniPodadresar() {
        zapis(Path(koren, "pokladna-zaloha", "a.db"))
        zapis(Path(zkouska, "1.db"))
        zapis(znacka)
        // „pokladna-zaloha“ jako ostrý adresář není ani nadřazený, ani podřízený „zkouska“
        assertTrue(uklid(os = Path(koren, "pokladna-zaloha")))
        assertTrue(fs.exists(Path(koren, "pokladna-zaloha", "a.db")))
    }

    @Test
    fun neexistujiciAdresarJeUspech() {
        zapis(znacka)
        assertTrue(uklid())
        assertTrue(fs.exists(znacka))
    }

    @Test
    fun znackaZapisSmazaniACteni() {
        val z = ZnackaZkousky(znacka, fs)
        assertFalse(z.existuje())
        assertTrue(z.zapis())
        assertTrue(z.existuje())
        assertTrue(fs.exists(znacka))
        assertTrue(z.smaz())
        assertFalse(z.existuje())
        // idempotentní
        assertTrue(z.smaz())
    }

    @Test
    fun znackaLezeMimoAdresarZkouskyIOstreEvidence() {
        val z = ZnackaZkousky(znacka, fs)
        assertTrue(z.zapis())
        assertEquals(koren, znacka.parent)
        assertFalse(fs.exists(zkouska))
        assertFalse(fs.exists(ostry))
    }

    /** Chyba čtení = existuje (obrazovka se ukáže); nezapsatelná značka = zkouška se neotevře. */
    @Test
    fun chybaCteniZnackyJeExistuje() {
        val z = ZnackaZkousky(znacka, fs, cteni = { throw kotlinx.io.IOException("čtení") })
        assertTrue(z.existuje(), "chyba čtení = existuje")
        // bez chyby a bez značky neexistuje
        assertFalse(ZnackaZkousky(znacka, fs).existuje())
    }

    @Test
    fun nezapsatelnaZnackaVraciFalse() {
        zapis(Path(koren, "blok"), "soubor misto adresare")
        val z = ZnackaZkousky(Path(koren, "blok", "znacka"), fs)
        assertFalse(z.zapis(), "nejde zapsat = zkouška se neotevře")
        assertFalse(fs.exists(Path(koren, "blok", "znacka")))
    }
}
