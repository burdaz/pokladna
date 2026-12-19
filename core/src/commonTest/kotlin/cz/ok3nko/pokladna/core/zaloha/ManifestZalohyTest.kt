package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.platform.StavRady
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

/** Formát manifestu v1 a jeho přísný parser (docs/41 kap. 2.2, 2.3, 8.3). */
class ManifestZalohyTest {
    private val sha = "ab".repeat(32)
    private val id = "123e4567-e89b-42d3-a456-426614174000"

    private fun trojice(s: StavRady) = Triple(s.rok, s.z, s.posledni)

    private fun manifest(
        stav: TrezorStavZalohy = TrezorStavZalohy.OK,
        trezor: List<StavRady> = listOf(StavRady(2027, 1, 5), StavRady(2027, 2, 9)),
        prostredi: String = "PRODUKCE",
        rezim: String = "PLNY",
        odlozene: Int = 0,
    ) = ManifestZalohy(id, 1_798_730_530L, prostredi, rezim, 200, 1, 18_432_000L, sha, odlozene, stav, trezor)

    /** Golden vzorek: přesný tvar je součást formátu v1 (R5), změna musí projít vědomě. */
    @Test
    fun goldenVzorek() {
        val ocekavano = """
            POKLADNA-ZALOHA 1
            id=123e4567-e89b-42d3-a456-426614174000
            vytvoreno=1798730530
            prostredi=PRODUKCE
            rezim=PLNY
            aplikace=200
            schema=1
            db_bajtu=18432000
            db_sha256=abababababababababababababababababababababababababababababababab
            odlozene_db=0
            trezor_stav=ok
            trezor=2027;1;5
            trezor=2027;2;9

        """.trimIndent()
        assertEquals(ocekavano, manifest().zapis().decodeToString())
    }

    @Test
    fun zapisAParseSeShoduji() {
        for (stav in TrezorStavZalohy.entries) {
            val m = manifest(stav, if (stav == TrezorStavZalohy.OK) listOf(StavRady(2026, 3, 7)) else emptyList())
            val p = ManifestZalohy.parse(m.zapis())
            assertEquals(stav, p.trezorStav)
            assertEquals(m.trezor.map(::trojice), p.trezor.map(::trojice))
            assertContentEquals(m.zapis(), p.zapis())
        }
    }

    @Test
    fun nezjisteneOdlozeneDbSeZapisujeJakoMinusJedna() {
        val p = ManifestZalohy.parse(manifest(odlozene = -1).zapis())
        assertEquals(-1, p.odlozeneDb)
    }

    @Test
    fun trezorBezStavuJenPriOk() {
        assertFailsWith<ManifestNeplatnyException> { manifest(TrezorStavZalohy.CHYBI) }
        assertFailsWith<ManifestNeplatnyException> { manifest(TrezorStavZalohy.NEDOSTUPNY) }
        val text = manifest(TrezorStavZalohy.CHYBI, emptyList()).zapis().decodeToString()
        val sRadkem = text.replace("trezor_stav=chybi\n", "trezor_stav=chybi\ntrezor=2027;1;5\n")
        assertFailsWith<ManifestNeplatnyException> { ManifestZalohy.parse(sRadkem.encodeToByteArray()) }
    }

    @Test
    fun nejvysTriADvacetSedmRadkuTrezoru() {
        val rady = (2026..2028).flatMap { r -> (1..9).map { StavRady(r, it, 3) } }
        assertEquals(27, ManifestZalohy.parse(manifest(trezor = rady).zapis()).trezor.size)
        assertFailsWith<ManifestNeplatnyException> { manifest(trezor = rady + StavRady(2029, 1, 3)) }
    }

    @Test
    fun neznamaVerzeAKlic() {
        val text = manifest().zapis().decodeToString()
        fun odmitni(upraveny: String) {
            assertFailsWith<ManifestNeplatnyException> { ManifestZalohy.parse(upraveny.encodeToByteArray()) }
        }
        odmitni(text.replace("POKLADNA-ZALOHA 1", "POKLADNA-ZALOHA 2"))
        odmitni(text.replace("POKLADNA-ZALOHA 1", "JINE 1"))
        odmitni(text + "eic=CZ12345678\n")
        odmitni(text.replace("rezim=PLNY\n", "rezim=PLNY\nnecojineho=1\n"))
    }

    @Test
    fun chybejiciADuplicitniKlic() {
        val text = manifest().zapis().decodeToString()
        for (klic in listOf("id", "vytvoreno", "prostredi", "rezim", "aplikace", "schema", "db_bajtu", "db_sha256")) {
            val bez = text.lines().filterNot { it.startsWith("$klic=") }.joinToString("\n")
            assertFailsWith<ManifestNeplatnyException>("chybí $klic") { ManifestZalohy.parse(bez.encodeToByteArray()) }
        }
        assertFailsWith<ManifestNeplatnyException> {
            ManifestZalohy.parse(text.replace("schema=1\n", "schema=1\nschema=1\n").encodeToByteArray())
        }
    }

    @Test
    fun neplatneHodnoty() {
        val text = manifest().zapis().decodeToString()
        val zaporne = listOf(
            "id=123e4567-e89b-42d3-a456-426614174000" to "id=ZZZ",
            "vytvoreno=1798730530" to "vytvoreno=-5",
            "prostredi=PRODUKCE" to "prostredi=JINE",
            "rezim=PLNY" to "rezim=JINY",
            "aplikace=200" to "aplikace=99999999999",
            "schema=1" to "schema=0",
            "db_bajtu=18432000" to "db_bajtu=${LimityZalohy.MAX_DB + 1}",
            "db_sha256=$sha" to "db_sha256=${sha.uppercase()}",
            "odlozene_db=0" to "odlozene_db=-2",
            "trezor_stav=ok" to "trezor_stav=snad",
            "trezor=2027;1;5" to "trezor=2027;0;5",
            "trezor=2027;1;5" to "trezor=2027;1;0",
            "trezor=2027;2;9" to "trezor=2027;1;9",
        )
        for ((puvodni, nahrada) in zaporne) {
            assertFailsWith<ManifestNeplatnyException>(nahrada) {
                ManifestZalohy.parse(text.replace(puvodni, nahrada).encodeToByteArray())
            }
        }
        // režim JEN_OVERENI jen v PLAYGROUNDu
        assertFailsWith<ManifestNeplatnyException> { manifest(rezim = "JEN_OVERENI") }
        manifest(prostredi = "PLAYGROUND", rezim = "JEN_OVERENI", stav = TrezorStavZalohy.CHYBI, trezor = emptyList())
    }

    @Test
    fun jenAsciiALf() {
        val text = manifest().zapis().decodeToString()
        fun odmitni(b: ByteArray) {
            assertFailsWith<ManifestNeplatnyException> { ManifestZalohy.parse(b) }
        }
        odmitni(text.replace("\n", "\r\n").encodeToByteArray())
        odmitni(text.replace("PRODUKCE", "PRODUKCÉ").encodeToByteArray())
        odmitni(text.dropLast(1).encodeToByteArray())
        odmitni((text + "\u0000").encodeToByteArray())
    }

    @Test
    fun limitOsmKiB() {
        val text = manifest().zapis().decodeToString()
        assertFailsWith<ManifestNeplatnyException> {
            ManifestZalohy.parse((text + "x".repeat(LimityZalohy.MAX_MANIFEST) + "\n").encodeToByteArray())
        }
    }

    @Test
    fun manifestNeobsahujeOsobniUdaje() {
        val text = manifest().zapis().decodeToString().lowercase()
        for (zakazane in listOf("eic", "iban", "jmeno", "instalace", "cz1", "adresa")) {
            assertEquals(false, zakazane in text, zakazane)
        }
    }

    @Test
    fun nazevSouboru() {
        // 2027-01-09T03:25:28Z = 2027-01-09T04:25:28+01:00 (pražský čas)
        val cas = 1_799_465_128L
        assertEquals("pokladna_PROD_zaloha_20270109_0425_v1.zip", ZalohaDb.nazevSouboru(EetEnvironment.PRODUKCE, cas))
        assertEquals("pokladna_TEST_zaloha_20270109_0425_v1.zip", ZalohaDb.nazevSouboru(EetEnvironment.PLAYGROUND, cas))
    }

    @Test
    fun zaznamPoslednizalohy() {
        val ok = "1;1798730530;${"c".repeat(64)};42;zkontrolovano"
        val p = ZalohaDb.parsujPosledni(ok)!!
        assertEquals(42L, p.trzbaMax)
        assertEquals(PotvrzeniZalohy.ZKONTROLOVANO, p.potvrzeni)
        val sdileno = ZalohaDb.parsujPosledni(ok.replace("zkontrolovano", "sdileno"))!!
        assertEquals(PotvrzeniZalohy.SDILENO, sdileno.potvrzeni)
        val otisk = "c".repeat(64)
        val spatne = listOf("", "2;1;$otisk;1;sdileno", "1;1;abc;1;sdileno", "1;-1;$otisk;1;sdileno", "$ok;x")
        for (s in spatne) assertEquals(null, ZalohaDb.parsujPosledni(s), s)
    }
}
