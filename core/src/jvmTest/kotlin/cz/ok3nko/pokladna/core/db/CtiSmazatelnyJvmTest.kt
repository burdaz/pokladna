package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import java.io.File
import java.nio.file.Files
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** `ctiSmazatelny` nezablokuje na FIFO ani nečte adresář: neregulární soubor = `ChybaSouboruException.neniSoubor`. */
class CtiSmazatelnyJvmTest {
    private val nazev = SouborDb(EetEnvironment.PRODUKCE).neshodaSchematu

    private fun vAdr(blok: (File, UpravySouboruFile) -> Unit) {
        val adresar = Files.createTempDirectory("cti-smaz-").toFile()
        try {
            blok(adresar, UpravySouboruFile(adresar) { })
        } finally {
            adresar.deleteRecursively()
        }
    }

    @Test
    fun regularniSouborSeNacte() = vAdr { adresar, u ->
        assertNull(u.ctiSmazatelny(nazev))
        File(adresar, nazev.nazev).writeText("v1;cas=1;rozdilu=1")
        assertContentEquals("v1;cas=1;rozdilu=1".encodeToByteArray(), u.ctiSmazatelny(nazev))
    }

    @Test
    fun adresarJeNeniSoubor() = vAdr { adresar, u ->
        assertTrue(File(adresar, nazev.nazev).mkdir())
        val e = assertFailsWith<ChybaSouboruException> { u.ctiSmazatelny(nazev) }
        assertEquals(ChybaSouboruException.KOD_NENI_SOUBOR, e.kod)
    }

    @Test
    fun fifoNeblokuje() = vAdr { adresar, u ->
        val fifo = File(adresar, nazev.nazev)
        val p = ProcessBuilder("mkfifo", fifo.absolutePath).start()
        // bez mkfifo (např. Windows) není co testovat
        if (!p.waitFor(10, TimeUnit.SECONDS) || p.exitValue() != 0) return@vAdr
        var vysledek: Throwable? = null
        val vlakno = Thread {
            vysledek = runCatching { u.ctiSmazatelny(nazev) }.exceptionOrNull()
        }
        vlakno.isDaemon = true
        vlakno.start()
        vlakno.join(10_000)
        assertTrue(!vlakno.isAlive, "čtení FIFO zablokovalo")
        val e = vysledek as? ChybaSouboruException ?: error("očekávána ChybaSouboruException: $vysledek")
        assertEquals(ChybaSouboruException.KOD_NENI_SOUBOR, e.kod)
    }
}
