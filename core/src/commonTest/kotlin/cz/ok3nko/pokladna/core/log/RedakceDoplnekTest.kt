package cz.ok3nko.pokladna.core.log

import cz.ok3nko.eet.vzory.FsVzory
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Instant

/** Doplňkové případy redakce a exportu (hranice pravidel, escapování, SOAP prefix `S:`). */
class RedakceDoplnekTest {
    @Test
    fun faultSPrefixemSAbezPrefixu() {
        val v = FsVzory.CZ00000019
        val soubory = listOf(
            "<S:Envelope xmlns:S=\"http://schemas.xmlsoap.org/soap/envelope/\"><S:Body><S:Fault>" +
                "<faultcode>S:Client</faultcode><faultstring>dic ${v.eic} ${v.certificateBase64}</faultstring>" +
                "</S:Fault></S:Body></S:Envelope>",
            "<Envelope><Body><Fault><faultstring>${v.eic}</faultstring></Fault></Body></Envelope>",
        )
        for (o in soubory) {
            for (z in listOf(o, "SOAP Fault: $o", o.replace("><", ">\n<"))) {
                val r = Redakce.zprava(z)
                assertFalse(v.eic in r, r)
                assertFalse(v.certificateBase64.take(20) in r, r)
                assertTrue(Redakce.XML in r, r)
            }
        }
    }

    @Test
    fun hranicniHodnotyZustanouNeboSeRediguji() {
        // pod limitem base64 (63 znaků) zůstane, na limitu (64) se redigují
        val b63 = "Zq9x".repeat(15) + "Zq9"
        assertEquals("x $b63", Redakce.redaguj("x $b63"))
        assertEquals("x <base64 64>", Redakce.redaguj("x ${b63}2"))
        // kratší číselné řady a měna nejsou EIČ ani IBAN
        listOf("cena 100 CZK", "kod CZ1234567 ok", "porad_cis=2610000123 id=0123456789", "datum 2026-12-12").forEach {
            assertEquals(it, Redakce.redaguj(it), it)
        }
        // porad_cis a UUID vedle e-mailu zůstanou
        assertEquals(
            "<email> porad_cis=2610000123 uuid=03965780-6457-4842-bd80-5f919a8e11cd",
            Redakce.redaguj("a@b.cz porad_cis=2610000123 uuid=03965780-6457-4842-bd80-5f919a8e11cd"),
        )
    }

    @Test
    fun escapovaniVsechRidicichZnaku() {
        val ridici = buildList {
            addAll((0x00..0x1F).filter { it != 0x09 && it != 0x0A && it != 0x0D })
            addAll(0x7F..0x9F)
            addAll(listOf(0x061C, 0x200E, 0x200F, 0x2028, 0x2029))
            addAll(0x202A..0x202E)
            addAll(0x2066..0x2069)
        }
        for (k in ridici) {
            val r = Redakce.escapuj("a${k.toChar()}b")
            assertEquals("a\\u${k.toString(16).padStart(4, '0')}b", r, "U+${k.toString(16)}")
        }
        assertEquals("a\\nb\\rc", Redakce.escapuj("a\nb\rc"))
        // běžný text včetně diakritiky, TAB a emoji zůstává
        assertEquals("Příliš žluťoučký kůň\t😀", Redakce.escapuj("Příliš žluťoučký kůň\t😀"))
    }

    @Test
    fun zpravaJeVzdyJedenRadekBezRidicichZnaku() {
        val r = Redakce.zprava("a\u0085b c d\n e‮f⁦g\u0000h")
        assertFalse(
            r.any {
                it == '\n' || it == '\r' || it.code in 0x80..0x9F || it.code in 0x2028..0x202E ||
                    it == '⁦' || it == '\u0000'
            },
        )
    }

    @Test
    fun radekExportuEscapujeAOrezeVelkyRadek() {
        assertEquals("x\\u001b[31m a\\u202eb", Redakce.radekExportu("x\u001b[31m a‮b"))
        val dlouhy = "ab ".repeat(40_000) // 120 kB
        val r = Redakce.radekExportu(dlouhy)
        assertTrue(r.length < Redakce.LIMIT_VSTUPU + 64, "délka ${r.length}")
        assertTrue("oříznuto" in r)
    }

    @Test
    fun exportEscapujeRidiciZnakyAZachovaOstatniRadky() = vAdresari { adr ->
        val logy = Path(adr, "logs").also { SystemFileSystem.createDirectories(it) }
        zapis(
            Path(logy, "pokladna.log"),
            "před\n<v4:Trzba a=\"CZ00000019\">\nstejný řádek\u001b[31m\nbidi ‮ konec\n" +
                "uuid 03965780-6457-4842-bd80-5f919a8e11cd\n",
        )
        val h = HlavickaExportu("1", "OS", "model", "release", "UTC")
        val cil = ExportLogu.zapis(
            Path(adr, "export-logu"),
            h,
            null,
            0,
            ExportLogu.souboryLogu(NastaveniLogu(logy.toString(), ladiciBuild = false, pocetSouboru = 1)),
            Instant.fromEpochSeconds(1_797_066_930),
        )
        val telo = cti(cil).lines().dropWhile { !it.startsWith("=====") }
        assertEquals(
            listOf(
                "===== pokladna.log =====",
                "před",
                "<xml odstraněno>",
                "stejný řádek\\u001b[31m",
                "bidi \\u202e konec",
                "uuid 03965780-6457-4842-bd80-5f919a8e11cd",
                "",
            ),
            telo,
        )
    }

    @Test
    fun uklidNesahaNaCizichIVnorenychASoubornyNeadresar() = vAdresari { adr ->
        val ted = Instant.fromEpochSeconds(1_797_066_930)
        val exp = Path(adr, "export-logu").also { SystemFileSystem.createDirectories(it) }
        val novy = Path(exp, ExportLogu.nazevSouboru(ted)).also { zapis(it, "n") }
        val stary = Path(exp, ExportLogu.nazevSouboru(Instant.fromEpochSeconds(ted.epochSeconds - 100 * 3600)))
            .also { zapis(it, "s") }
        // špatná přípona / předpona / formát času = cizí soubory, i když jsou staré
        val cizi = listOf(
            "pokladna-log-20200101T000000Z.log",
            "log-20200101T000000Z.txt",
            "pokladna-log-vcera.txt",
            "pokladna.log",
        )
            .map { Path(exp, it).also { p -> zapis(p, "c") } }
        ExportLogu.uklid(exp, ted)
        assertTrue(SystemFileSystem.exists(novy))
        assertFalse(SystemFileSystem.exists(stary))
        cizi.forEach { assertTrue(SystemFileSystem.exists(it), it.toString()) }
    }
}
