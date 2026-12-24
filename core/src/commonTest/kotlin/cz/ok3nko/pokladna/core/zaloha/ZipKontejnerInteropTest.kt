package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.vAdresari
import kotlin.io.encoding.Base64
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Kompatibilita kontejneru oběma směry s balením platformy (docs/53 kap. 4.2, 11.1 a, b): na JVM a Androidu je balením
 * platformy `BaleniZip` (`java.util.zip`), na iOS kontejner sám (pak test ověří produkční zapojení `UlozisteIos`).
 * Commitnuté zálohy z `BaleniZip` (zlatá záloha v1, přenosový vektor) kontejner přečte na všech platformách.
 */
class ZipKontejnerInteropTest {
    private val db = SouborDb(EetEnvironment.PLAYGROUND).snimekZalohy
    private val manifest = "POKLADNA-ZALOHA 1\nid=interop\n".encodeToByteArray()

    /** (a) Commitnutá záloha z `BaleniZip` (s datovým deskriptorem) a její obsah podle manifestu. */
    private fun ctiCommitnutou(zip: ByteArray) = vAdresari { a ->
        val k = kontejnerProTest(a)
        val bit3 = FormatZip.u16(zip, 6) and FormatZip.BIT_DESKRIPTOR
        assertEquals(FormatZip.BIT_DESKRIPTOR, bit3, "vektor s deskriptorem")
        val o = k.zkontroluj(zip)
        val m = ManifestZalohy.parse(o.manifest)
        assertEquals(m.dbSha256, o.db.sha256)
        assertEquals(m.dbBajtu, o.db.bajtu)
        assertContentEquals(o.manifest, k.prvniManifest(zip))
        assertEquals(m.dbSha256, shaTest(k.rozbalDb(zip)))
        // a totéž balení platformy
        val p = platforma.uloziste(a).baleni.zkontroluj(zip)
        assertContentEquals(p.manifest, o.manifest)
        assertEquals(p.db.sha256, o.db.sha256)
    }

    @Test
    fun zlataZalohaZBaleniZip() = ctiCommitnutou(Base64.decode(ZlataZalohaV1.CASTI.joinToString("")))

    @Test
    fun prenosovyVektorZBaleniZip() = ctiCommitnutou(PrenosovyVektor.zip())

    private fun obsahDb() = ByteArray(250_000) { ((it / 7) % 253).toByte() }

    /** ZIP z balení platformy → kontejner; i čas mimo rozsah DOS (`java.util.zip` pak zapíše extra 0x5455). */
    @Test
    fun baleniPlatformyCteKontejner() = vAdresari { a ->
        platforma.zapis("$a/${db.nazev}", obsahDb())
        val p = platforma.uloziste(a).baleni
        val k = kontejnerProTest(a)
        // 2027, 1970 (hodiny po resetu), 2065 (za hranicí 32bitového času Unixu)
        for (cas in listOf(CAS_ZALOHY, 0L, 3_000_000_000L)) {
            val zip = p.zabal(manifest, db, cas)
            val ids = extraId(zip)
            // povolená ID odvozená z výstupu BaleniZip: běžný čas žádné, čas před 1980 jen rozšířený čas 0x5455
            val povolena = ids.all { it.first == FormatZip.EXTRA_CAS && it.second <= FormatZip.EXTRA_CAS_MAX }
            assertTrue(povolena, "$cas: $ids")
            if (cas == CAS_ZALOHY) assertEquals(emptyList(), ids)
            val o = k.zkontroluj(zip)
            assertContentEquals(manifest, o.manifest, "čas $cas")
            assertEquals(shaTest(obsahDb()), o.db.sha256, "čas $cas")
            assertContentEquals(manifest, k.prvniManifest(zip), "čas $cas")
        }
        // od roku 2100 (mimo rozsah, který java.util.zip vyjádří časem DOS) zapíše extra NTFS 0x000A: kontejner ho
        // odmítne (hodiny telefonu v roce 2128 nejsou provozní stav)
        val zBudoucnosti = p.zabal(manifest, db, 5_000_000_000L)
        if (extraId(zBudoucnosti).isNotEmpty()) {
            assertEquals("extra", assertFailsWith<ZalohaZipException> { k.zkontroluj(zBudoucnosti) }.duvod)
        }
    }

    /** ZIP z kontejneru → balení platformy: stejný manifest, otisk, rozbalená DB i první manifest. */
    @Test
    fun kontejnerCteBaleniPlatformy() = vAdresari { a ->
        platforma.zapis("$a/${db.nazev}", obsahDb())
        val p = platforma.uloziste(a).baleni
        val zip = kontejnerProTest(a).zabal(manifest, db, CAS_ZALOHY)
        val o = p.zkontroluj(zip)
        assertContentEquals(manifest, o.manifest)
        assertEquals(shaTest(obsahDb()), o.db.sha256)
        assertEquals(p.otiskSouboru(db).sha256, o.db.sha256)
        assertContentEquals(obsahDb(), p.rozbalDb(zip))
        assertContentEquals(manifest, p.prvniManifest(zip))
        var zapsano = 0L
        assertEquals(o.db.sha256, p.rozbal(zip) { _, _, n -> zapsano += n }.db.sha256)
        assertEquals(obsahDb().size.toLong(), zapsano)
    }

    /** ID a délky záznamů `extra` v lokálních hlavičkách a v adresáři (oba záznamy). */
    private fun extraId(zip: ByteArray): List<Pair<Int, Int>> {
        val ids = mutableListOf<Pair<Int, Int>>()
        fun tlv(od: Int, delka: Int) {
            var i = od
            while (i < od + delka) {
                ids += FormatZip.u16(zip, i) to FormatZip.u16(zip, i + 2)
                i += 4 + FormatZip.u16(zip, i + 2)
            }
        }
        val e = zip.size - FormatZip.EOCD_B
        var c = FormatZip.u32(zip, e + 16).toInt()
        repeat(2) {
            val n = FormatZip.u16(zip, c + 28)
            val x = FormatZip.u16(zip, c + 30)
            tlv(c + FormatZip.CD_B + n, x)
            val l = FormatZip.u32(zip, c + 42).toInt()
            tlv(l + FormatZip.LOKALNI_B + FormatZip.u16(zip, l + 26), FormatZip.u16(zip, l + 28))
            c += FormatZip.CD_B + n + x + FormatZip.u16(zip, c + 32)
        }
        return ids
    }
}
