package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.vydani.EvidenceUctenekDb
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Logo účtenky v DB (docs/51 kap. 4.2, 4.3, 9): uložení a odebrání v jedné transakci, `JEN_OVERENI`, neplatná hodnota
 * = bez loga a `poskozeno`, čtení ve vydání, zkouška (`cistVzhled = false`) logo nečte.
 */
class VzhledUctenkyLogoDbTest {
    private val uklid = mutableListOf<() -> Unit>()

    @AfterTest
    fun zavri() {
        uklid.asReversed().forEach { it() }
        uklid.clear()
    }

    private fun db() = DbPripravaUctenek.otevri(EetEnvironment.PLAYGROUND, uklid)

    private fun sluzba(p: DbPripravaUctenek, rezim: RezimDb = RezimDb.PLNY) =
        VzhledUctenkyDb(p.zapis, p.t.db, p.brana, rezim, { CAS })

    private fun evidence(p: DbPripravaUctenek, cistVzhled: Boolean = true) =
        EvidenceUctenekDb(p.zapis, p.t.db, p.brana, cistVzhled = cistVzhled)

    private fun klic(p: DbPripravaUctenek) =
        p.t.d.radky("SELECT hodnota FROM nastaveni WHERE klic = '${VzhledUctenkyDb.KLIC_LOGO}'", 1)

    private fun ulozSurove(p: DbPripravaUctenek, hodnota: String) =
        p.t.db.konfiguraceQueries.ulozitNastaveni(VzhledUctenkyDb.KLIC_LOGO, hodnota)

    private suspend fun VzhledUctenkyService.nactiOk() = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(nacti()).hodnota

    private suspend fun EvidenceUctenek.vydej(t: TrzbaId) =
        assertIs<VysledekUctenky.Ok<Vydani>>(zaznamenejVydani(t, KanalUctenky.PDF, CAS, null)).hodnota

    private val logo = LogoUctenky.z(16, 8, ByteArray(16) { (it * 7).toByte() })!!
    private val konec = OdstavecTextu("Děkujeme", VelikostTextu.L, true)

    @Test
    fun ulozLogoZapisKlicAnactiHoZpet() = runTest {
        val p = db()
        val s = sluzba(p)
        assertNull(s.nactiOk().logo)
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozLogo(logo))
        assertEquals(listOf(KodekVzhledu.zakodujLogo(logo)), klic(p))
        assertEquals(logo, s.nactiOk().logo)
        assertFalse(s.nactiOk().poskozeno)
    }

    @Test
    fun nullLogoSmazeKlicAPrepisPrepiseNaNovyObsah() = runTest {
        val p = db()
        val s = sluzba(p)
        s.ulozLogo(logo)
        val druhe = LogoUctenky.z(8, 8, ByteArray(8) { 0x3C })!!
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozLogo(druhe))
        assertEquals(druhe, s.nactiOk().logo)
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozLogo(null))
        assertEquals(emptyList(), klic(p))
        assertNull(s.nactiOk().logo)
        // odebrání neexistujícího loga je v pořádku
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozLogo(null))
    }

    @Test
    fun logoATextySeNeovlivnujiVzajemne() = runTest {
        val p = db()
        val s = sluzba(p)
        s.ulozLogo(logo)
        s.ulozTexty(listOf(konec))
        assertEquals(VzhledUctenky(listOf(konec), logo = logo), s.nactiOk())
        s.ulozTexty(emptyList())
        assertEquals(logo, s.nactiOk().logo)
        s.ulozLogo(null)
        s.ulozTexty(listOf(konec))
        assertEquals(VzhledUctenky(listOf(konec)), s.nactiOk())
    }

    @Test
    fun jenOvereniNicNezapise() = runTest {
        val p = db()
        val s = sluzba(p, RezimDb.JEN_OVERENI)
        assertEquals(VysledekVzhledu.JenOvereni, s.ulozLogo(logo))
        assertEquals(emptyList(), klic(p))
        // odebrání existujícího loga také nic nezmění
        ulozSurove(p, KodekVzhledu.zakodujLogo(logo))
        assertEquals(VysledekVzhledu.JenOvereni, s.ulozLogo(null))
        assertEquals(listOf(KodekVzhledu.zakodujLogo(logo)), klic(p))
    }

    @Test
    fun neplatnaHodnotaJeBezLogaAPoskozenoBezVlivuNaKonec() = runTest {
        val p = db()
        val s = sluzba(p)
        s.ulozTexty(listOf(konec))
        val neplatne = listOf(
            "L2;8;8;Dw8PDw8PDw8=",
            "",
            "L1;8;8;",
            "nesmysl",
            "L1;8;8;Dw8PDw8PDw8",
            "L1;08;8;Dw8PDw8PDw8=",
        )
        for (h in neplatne) {
            ulozSurove(p, h)
            val v = s.nactiOk()
            assertNull(v.logo, h)
            assertTrue(v.poskozeneLogo, h)
            assertFalse(v.poskozeno, "poškozené logo neoznačí text jako poškozený: $h")
            assertEquals(listOf(konec), v.konec, "platný konec zůstane: $h")
        }
    }

    @Test
    fun poskozenyTextNeoznaciLogoAOdebraniLogaPoskozeniOdstrani() = runTest {
        val p = db()
        val s = sluzba(p)
        s.ulozLogo(logo)
        p.t.db.konfiguraceQueries.ulozitNastaveni(VzhledUctenkyDb.KLIC_KONEC, "T9;x")
        s.nactiOk().let {
            assertTrue(it.poskozeno)
            assertFalse(it.poskozeneLogo)
            assertEquals(logo, it.logo)
        }
        ulozSurove(p, "nesmysl")
        assertTrue(s.nactiOk().poskozeneLogo)
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozLogo(null))
        s.nactiOk().let {
            assertFalse(it.poskozeneLogo)
            assertNull(it.logo)
        }
    }

    @Test
    fun selhaniZapisuLogaSeNahlasiAKlicSeNezmeni() = runTest {
        val p = db()
        val s = sluzba(p)
        s.ulozLogo(logo)
        p.t.sql("CREATE TRIGGER test_blok_nastaveni BEFORE UPDATE ON nastaveni BEGIN SELECT RAISE(ABORT, 'test'); END")
        assertIs<VysledekVzhledu.Chyba>(s.ulozLogo(LogoUctenky.z(8, 8, ByteArray(8) { 1 })))
        assertEquals(listOf(KodekVzhledu.zakodujLogo(logo)), klic(p))
    }

    @Test
    fun vydaniCteLogoVeStejnemUsekuAZkouskaHoNecte() = runTest {
        val p = db()
        val t = p.trzba()
        sluzba(p).ulozLogo(logo)
        assertEquals(logo, evidence(p).vydej(t).vzhled.logo)
        assertEquals(VzhledUctenky.ZADNY, evidence(p, cistVzhled = false).vydej(t).vzhled, "zkouška: bez loga")
        p.t.sql("ALTER TABLE nastaveni RENAME TO nastaveni_test")
        assertEquals(VzhledUctenky.ZADNY, evidence(p, cistVzhled = false).vydej(t).vzhled, "zkouška klíč nečte")
    }

    @Test
    fun poskozeneLogoNezabraniVydani() = runTest {
        val p = db()
        val t = p.trzba()
        ulozSurove(p, "L1;8;8;Dw8PDw8PDw9=")
        val v = evidence(p).vydej(t).vzhled
        assertNull(v.logo)
        assertTrue(v.poskozeneLogo)
        assertFalse(v.poskozeno)
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
