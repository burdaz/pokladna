package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cesta
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.parametry
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.userVersionZHlavicky
import cz.ok3nko.pokladna.core.db.volba
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.konfigurace.FakeSpravaKlicu
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.PG_A
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.zaloha.dataTrzeb
import cz.ok3nko.pokladna.core.zaloha.obnovOk
import cz.ok3nko.pokladna.core.zaloha.vlozCertifikat
import cz.ok3nko.pokladna.core.zaloha.vytvorNeboNull
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Záloha a obnova kolem ročního mazání (docs/48 kap. 4, 15) a čtení odložené DB vydané v1. */
class ZalohaPoMazaniTest {
    private val naplneni: (TestDb) -> Unit = { t ->
        vlozCertifikat(t)
        t.dvaRoky()
    }

    /** Obnova [zip] na novém telefonu s aktivní frontou; certifikát se importuje znovu. */
    private suspend fun obnov(zip: ByteArray, cas: Long): Pair<FrontaTest, PokladnaCore> {
        val f = FrontaTest(platforma.novyAdresar())
        f.hodiny.cas = cas
        obnovOk(f.adresar, cas, zip)
        f.o.fronta = NastaveniFronty()
        val c = f.o.ok()
        val sprava = c.spravaCertifikatu(FakeSpravaKlicu())
        val r = sprava.importuj(PG_A)
        val v = if (r is ImportVysledek.VyzadujePotvrzeni) sprava.importuj(PG_A, r.varovani) else r
        assertIs<ImportVysledek.Aktivovan>(v, "$v")
        return f to c
    }

    private suspend fun uklid(f: FrontaTest, c: PokladnaCore) {
        c.zavri()
        platforma.smaz(f.adresar)
    }

    /** Smazat → záloha bez varování → obnova → prodej → odeslání všeho čekajícího. */
    @Test
    fun zalohaPoMazaniSeObnoviAProdava() = sCore { a ->
        val (o, c) = pokladnaSDaty(a, napln = naplneni)
        c.smazRok(2026)
        o.hodiny.posun(60)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val z = c.vytvorNeboNull() ?: return@sCore
        assertNull(z.varovani, "záloha po mazání je obnovitelná")
        val data = c.dataTrzeb()
        val cisla = "SELECT rowid, porad_cis FROM cislo_dokladu ORDER BY rowid"
        val rowid = c.driver.radky(cisla, 2)
        c.zavri()

        val (f, c2) = obnov(z.bajty, o.hodiny.cas + 60)
        assertEquals(data, c2.dataTrzeb())
        assertEquals(rowid, c2.driver.radky(cisla, 2), "rowid čísel s mezerou po smazaném roce")
        assertEquals(listOf(2026), c2.mazani.smazane().ok().map { it.rok })
        f.hodiny.posun(60)
        assertEquals("2700000005", c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        f.odesilac.skript(prijatoPg())
        repeat(3) {
            f.hodiny.posun(3_600)
            realne { c2.fronta.zpracuj(Spoustec.RUCNE) }
        }
        assertEquals(0L, c2.driver.dotazLong("SELECT count(*) FROM trzba WHERE stav_eet <> 'POTVRZENA'"))
        c2.overIntegritu()
        uklid(f, c2)
    }

    /** Záloha starší než mazání vrátí i smazaný rok (docs/48 kap. 4); po novém exportu ho jde smazat znovu. */
    @Test
    fun zalohaStarsiNezMazani() = sCore { a ->
        val (o, c) = pokladnaSDaty(a, napln = naplneni)
        val z = c.vytvorNeboNull() ?: return@sCore
        val data = c.dataTrzeb()
        o.hodiny.posun(60)
        c.smazRok(2026)
        assertTrue(c.dataTrzeb().size < data.size)
        c.zavri()

        val (f, c2) = obnov(z.bajty, o.hodiny.cas + 60)
        assertEquals(data, c2.dataTrzeb())
        assertEquals(emptyList(), c2.mazani.smazane().ok())
        val p = c2.mazani.prehled(2026).ok()
        assertTrue(p.poObnove, "UI upozorní, že evidence je z obnovy")
        // čekající storno roku 2027 se přerušilo umělým pokusem, nejvyšší pokus je dál z roku 2027
        assertEquals(setOf(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU), p.prekazky)
        f.hodiny.posun(60)
        c2.smazRok(2026)
        c2.overIntegritu()
        uklid(f, c2)
    }

    /** Odložená DB vydané v1 se s kódem v2 přečte (použitá Z) a soubor se nezmění ani nezmigruje. */
    @Test
    fun odlozenaV1SePrecte() = sCore { a ->
        val zdroj = cesta(a, "zdroj")
        platforma.mkdir(zdroj)
        zalozV1(zdroj, parametry(PROD)) { t ->
            t.pokladna(4)
            t.trzba(porad = t.cislo(z = 4))
        }
        val bajty = platforma.cti(cesta(zdroj, SouborDb(PROD).nazev))
        assertEquals(1L, userVersionZHlavicky(bajty))
        val nazev = cesta(a, SouborDb(PROD).odlozeny(1_700_000_001, 1).nazev)
        platforma.zapis(nazev, bajty)

        val (_, c) = pokladnaSDaty(a, prostredi = PROD) { }
        val v = c.volba()
        assertTrue(4 !in v.volnaZ, "Z odložené v1 je použité: ${v.volnaZ}")
        assertContentEquals(bajty, platforma.cti(nazev))
    }
}
