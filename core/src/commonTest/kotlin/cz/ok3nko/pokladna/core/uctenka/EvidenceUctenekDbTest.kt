package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Kontrakt portu [EvidenceUctenek] nad DB (docs/35 kap. 5, 10, P10) a testy jen pro DB: zápis v transakci,
 * `Soubeh`, `LimitVydani`, P12 (`uctenka.eic` jen 0/1), VS z auditu `QR_PO_RESTARTU`, kanál přes adaptér.
 */
class EvidenceUctenekDbTest : EvidenceUctenekKontrakt() {
    private val uklid = mutableListOf<() -> Unit>()

    @AfterTest
    fun zavri() {
        uklid.asReversed().forEach { it() }
        uklid.clear()
    }

    override suspend fun priprava(): PripravaUctenek = DbPripravaUctenek.otevri(EetEnvironment.PLAYGROUND, uklid)

    private fun db(prostredi: EetEnvironment = EetEnvironment.PLAYGROUND) = DbPripravaUctenek.otevri(prostredi, uklid)

    private suspend fun DbPripravaUctenek.vydej(t: cz.ok3nko.pokladna.core.model.TrzbaId, kanal: KanalUctenky, popis: String? = null) =
        evidence.zaznamenejVydani(t, kanal, CAS, popis)

    @Test
    fun prostrediSeBereZTrzbyVObouDb() = runTest {
        for (prostredi in EetEnvironment.entries) {
            val p = db(prostredi)
            val v = assertIs<VysledekUctenky.Ok<Vydani>>(p.vydej(p.trzba(prostredi = prostredi), KanalUctenky.PDF))
            assertEquals(prostredi, v.hodnota.doklad.prostredi)
        }
    }

    @Test
    fun zapisUlozKanalPopisAPoradiJenUPrvnihoVydani() = runTest {
        val p = db()
        val t = p.trzba(polozky = emptyList(), celkem = 5_000)
        p.vydej(t, KanalUctenky.TISK, "  Med  ")
        p.vydej(t, KanalUctenky.EMAIL, "Jiný popis")
        val radky = p.t.d.let { d ->
            d.executeQuery(
                null,
                "SELECT poradi, kanal, cas, coalesce(popis_sortimentu, '∅') FROM vydana_uctenka ORDER BY poradi",
                { c ->
                    val v = mutableListOf<String>()
                    while (c.next().value) v += "${c.getLong(0)}|${c.getString(1)}|${c.getLong(2)}|${c.getString(3)}"
                    app.cash.sqldelight.db.QueryResult.Value(v)
                },
                0,
            ).value
        }
        assertEquals(listOf("1|TISK|$CAS|Med", "2|EMAIL|$CAS|∅"), radky)
    }

    @Test
    fun neplatnyPopisNicNezapise() = runTest {
        val p = db()
        val t = p.trzba(polozky = emptyList(), celkem = 5_000)
        for (popis in listOf("", "   ", "a".repeat(101), "a\u0000b", "řádek\nřádek", "x‎y")) {
            assertEquals(VysledekUctenky.NeplatnyPopis, p.vydej(t, KanalUctenky.PDF, popis), "popis „${popis.length}“")
        }
        assertEquals(0L, p.t.pocet("vydana_uctenka"))
    }

    @Test
    fun soubehVraciSoubehANicNezapise() = runTest {
        val p = db()
        val t = p.trzba()
        assertTrue(p.pripravSoubeh(t))
        assertEquals(VysledekUctenky.Soubeh, p.vydej(t, KanalUctenky.PDF))
        assertEquals(0L, p.t.pocet("vydana_uctenka"), "transakce se vrátila včetně souběžného zápisu")
        // hák se spotřeboval: další vydání projde
        assertEquals(1, assertIs<VysledekUctenky.Ok<Vydani>>(p.vydej(t, KanalUctenky.PDF)).hodnota.poradi)
    }

    @Test
    fun limitNezapisePoradiNad9999() = runTest {
        val p = db()
        val t = p.trzba()
        assertTrue(p.pripravLimit(t))
        assertEquals(VysledekUctenky.LimitVydani, p.vydej(t, KanalUctenky.PDF))
        assertEquals(9_999L, p.t.pocet("vydana_uctenka"))
        // nouzové čtení nic nezapíše
        assertEquals(10_000, assertIs<VysledekUctenky.Ok<Vydani>>(p.evidence.nacti(t)).hodnota.poradi)
        assertEquals(9_999L, p.t.pocet("vydana_uctenka"))
    }

    @Test
    fun eicJenNulaNeboJedna() = runTest {
        val p = db()
        val t = p.trzba()
        p.t.db.konfiguraceQueries.ulozitNastaveni("uctenka.eic", "2")
        assertFalse(assertIs<VysledekUctenky.Ok<Vydani>>(p.vydej(t, KanalUctenky.DISPLEJ)).hodnota.zobrazitEic)
        p.t.db.konfiguraceQueries.ulozitNastaveni("uctenka.eic", "true")
        assertFalse(assertIs<VysledekUctenky.Ok<Vydani>>(p.vydej(t, KanalUctenky.DISPLEJ)).hodnota.zobrazitEic)
        p.t.db.konfiguraceQueries.ulozitNastaveni("uctenka.eic", "1")
        assertTrue(assertIs<VysledekUctenky.Ok<Vydani>>(p.vydej(t, KanalUctenky.DISPLEJ)).hodnota.zobrazitEic)
    }

    @Test
    fun vsPlatbyZAudituQrPoRestartu() = runTest {
        val p = db()
        val t = p.trzba(listOf(polozka("Káva", 1000, 5_000, 5_000)), celkem = 5_000, hotove = 0)
        val porad = assertNotNullPorad(p, t)
        // vazba vzniká v prodeji (trigger qr_po_restartu hlídá celý řetěz RESTART_RADY, ten kryje prodejní test)
        p.t.sql("DROP TRIGGER qr_po_restartu")
        p.t.sql("INSERT INTO udalost (cas, typ, detail) VALUES (0, 'QR_PO_RESTARTU', 'porad=$porad;puvodni=2710000124')")
        p.t.sql("INSERT INTO udalost (cas, typ, detail) VALUES (0, 'QR_PO_RESTARTU', 'odmitnuto;puvodni=2710000125')")
        assertEquals("2710000124", assertIs<VysledekUctenky.Ok<Vydani>>(p.vydej(t, KanalUctenky.PDF)).hodnota.doklad.vsPlatby)
        val jina = p.trzba(listOf(polozka("Káva", 1000, 5_000, 5_000)), celkem = 5_000)
        assertNull(assertIs<VysledekUctenky.Ok<Vydani>>(p.vydej(jina, KanalUctenky.PDF)).hodnota.doklad.vsPlatby)
    }

    @Test
    fun zavrenaDbVraciDbNedostupna() = runTest {
        val p = db()
        val t = p.trzba()
        p.brana.zavri()
        assertEquals(VysledekUctenky.DbNedostupna(ZdraviDb.ZAVRENA), p.vydej(t, KanalUctenky.PDF))
        assertEquals(VysledekUctenky.DbNedostupna(ZdraviDb.ZAVRENA), p.evidence.nacti(t))
    }

    private fun assertNotNullPorad(p: DbPripravaUctenek, t: cz.ok3nko.pokladna.core.model.TrzbaId): String =
        checkNotNull(p.t.poradTrzby(t.hodnota))

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
