package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.sDb
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.prodej.AuditProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.uuid.Uuid

/** docs/28 kap. 13.4 [DOH-8]: hlídání času PR 6 – (a) čas FS, (b) zdroj=POTVRZENI, zápis času FS do trezoru. */
class HlidaniCasuTest {
    private val ted = 1_800_000_000L
    private var zapsano = mutableListOf<Long>()
    private val h = HlidaniCasuZaklad({ d, _ -> zapsano += d }, null)

    private fun p(
        rozdil: Long,
        prostredi: EetEnvironment = PRODUKCE,
        prvni: Boolean = true,
        overeno: Boolean? = true,
    ) = PrijetiFs(prostredi, 1, 1, ted, ted + rozdil, ted, ted, 0, ted, 100, emptySet(), prvni, overeno)

    private val bezPotvrzeni = KontextCasu(null, false)

    private val hPg = HlidaniCasuZaklad({ _, _ -> }, null, PLAYGROUND)

    /** PR 8 (docs/29 kap. 1.4): `casFs` jen z platného měření s |o| + n ≤ 300 s (trvání 100 ms → n = 1 050 ms). */
    @Test
    fun casFsMez300JenProdukceAOvereny() {
        assertTrue(h.vyhodnot(p(298), bezPotvrzeni).ulozitCasFs)
        assertTrue(h.vyhodnot(p(-298), bezPotvrzeni).ulozitCasFs)
        assertFalse(h.vyhodnot(p(300), bezPotvrzeni).ulozitCasFs)
        assertFalse(h.vyhodnot(p(-300), bezPotvrzeni).ulozitCasFs)
        assertFalse(hPg.vyhodnot(p(0, PLAYGROUND), bezPotvrzeni).ulozitCasFs)
        assertFalse(h.vyhodnot(p(0, prvni = false), bezPotvrzeni).ulozitCasFs)
        assertFalse(h.vyhodnot(p(0, overeno = null), bezPotvrzeni).ulozitCasFs)
        assertFalse(h.vyhodnot(p(0, overeno = false), bezPotvrzeni).ulozitCasFs)
        assertEquals(0L, h.vyhodnot(p(0), bezPotvrzeni).odchylkaPokusuS)
        assertNull(h.vyhodnot(p(0, prvni = false), bezPotvrzeni).odchylkaPokusuS)
    }

    @Test
    fun zdrojPotvrzeni600Sekund() {
        val k = KontextCasu(PotvrzeniCasu(5, ted - 100), uzVyhodnoceno = false)

        // jen události `zdroj=POTVRZENI` (audit pásma `zdroj=FS` je samostatná věc, `HlidaniCasuT5Test`)
        fun ZaverCasu.potv() = udalosti.filter { it.detail.startsWith("zdroj=POTVRZENI") }
        // |o| + n ≤ 600 s: bez události (n = 1 050 ms)
        assertTrue(h.vyhodnot(p(598), k).potv().isEmpty())
        val u = h.vyhodnot(p(601), k).potv().single()
        assertEquals(TypUdalosti.ODCHYLKA_CASU, u.typ)
        // znaménko jednotně: > 0 = hodiny napřed (dat_prij před časem zařízení → záporné)
        assertEquals("zdroj=POTVRZENI;odchylka=-601", u.detail)
        assertEquals("zdroj=POTVRZENI;odchylka=601", h.vyhodnot(p(-601), k).potv().single().detail)
        // jen první zaslání, jen jednou, jen po potvrzení (i v PG)
        assertTrue(h.vyhodnot(p(700, prvni = false), k).potv().isEmpty())
        assertTrue(h.vyhodnot(p(700), KontextCasu(k.potvrzeni, uzVyhodnoceno = true)).potv().isEmpty())
        assertTrue(h.vyhodnot(p(700), bezPotvrzeni).potv().isEmpty())
        assertEquals(1, hPg.vyhodnot(p(700, PLAYGROUND, overeno = null), k).potv().size)
        // PRODUKCE bez ověřeného podpisu měření zahodí → kontrolu po potvrzení nespotřebuje ani nevyvolá
        assertTrue(h.vyhodnot(p(700, overeno = null), k).potv().isEmpty())
    }

    @Test
    fun poZapisuZapiseCasFsJenPriUlozeni() = runTest {
        h.poZapisu(p(0), ZaverCasu(emptyList(), ulozitCasFs = true, odchylkaPokusuS = null))
        h.poZapisu(p(10), ZaverCasu.PRAZDNY)
        assertEquals(listOf(ted), zapsano)
        // výjimka ze zápisu se nepropaguje
        HlidaniCasuZaklad({ _, _ -> error("trezor") }, null).poZapisu(p(0), ZaverCasu(emptyList(), true, null))
    }

    private fun TestDb.potvrzeni(duvod: String, konec: String = "") = db.udalostQueries.zapsat(
        cas,
        TypUdalosti.NEVEROHODNY_CAS,
        AuditProdeje.PREFIX_POTVRZENO + "duvod=$duvod;ted=$cas;idT=0;idC=0$konec",
    )

    @Test
    fun kontextAllowlistDuvodu() = sDb { t ->
        assertNull(h.kontext(t.db).potvrzeni)
        t.potvrzeni(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM.name)
        val prvni = t.maxId("udalost")
        assertEquals(prvni, h.kontext(t.db).potvrzeni?.id)
        // potvrzení mimo allowlist (PR 8 ODCHYLKA_OD_FS, automatické ;zdroj=FS) se nebere a předchozí nezneplatní
        t.potvrzeni("ODCHYLKA_OD_FS")
        t.potvrzeni(DuvodNeverohodnehoCasu.OVERIT_DATUM.name, ";zdroj=FS")
        t.potvrzeni(DuvodNeverohodnehoCasu.PRED_CASEM_FS.name)
        assertEquals(prvni, h.kontext(t.db).potvrzeni?.id)
        t.potvrzeni(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM.name)
        assertEquals(t.maxId("udalost"), h.kontext(t.db).potvrzeni?.id)
        assertFalse(h.kontext(t.db).uzVyhodnoceno)
        // vyhodnoceno: ODCHYLKA_CASU(zdroj=POTVRZENI) po potvrzení
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.ODCHYLKA_CASU, "zdroj=POTVRZENI;odchylka=900")
        assertTrue(h.kontext(t.db).uzVyhodnoceno)
        assertTrue(HlidaniCasuZaklad.odchylkaPoPotvrzeni(t.db))
    }

    @Test
    fun kontextVyhodnocenoPrvnimPrijatym() = sDb { t ->
        t.potvrzeni(DuvodNeverohodnehoCasu.OVERIT_DATUM.name)
        val tr = t.trzba()
        val p = t.pokus(tr)
        assertFalse(h.kontext(t.db).uzVyhodnoceno)
        // zahozené měření (odchylka_casu_s NULL) kontrolu po potvrzení nespotřebuje (docs/29 kap. 10.1 bod 9)
        t.ukonci(p, StavPokusu.PRIJATO, pok = t.pokProstredi(Uuid.random().toString()), datPrij = t.cas)
        assertFalse(h.kontext(t.db).uzVyhodnoceno)
        val p2 = t.pokus(t.trzba())
        t.ukonci(
            p2,
            StavPokusu.PRIJATO,
            pok = t.pokProstredi(Uuid.random().toString()),
            datPrij = t.cas,
            odchylkaCasuS = 0,
        )
        assertTrue(h.kontext(t.db).uzVyhodnoceno)
    }

    @Test
    fun odchylkaPoPotvrzeniZmiziPoShodnemPrijeti() = sDb { t ->
        t.db.udalostQueries.zapsat(t.cas, TypUdalosti.ODCHYLKA_CASU, "zdroj=POTVRZENI;odchylka=900")
        assertTrue(HlidaniCasuZaklad.odchylkaPoPotvrzeni(t.db))
        val p = t.pokus(t.trzba())
        // dat_prij − ukonceno > 300 → neshodné
        t.ukonci(
            p,
            StavPokusu.PRIJATO,
            pok = t.pokProstredi(Uuid.random().toString()),
            datPrij = t.cas + 400,
            odchylkaCasuS = -400,
        )
        assertTrue(HlidaniCasuZaklad.odchylkaPoPotvrzeni(t.db))
        val p2 = t.pokus(t.trzba())
        t.ukonci(
            p2,
            StavPokusu.PRIJATO,
            pok = t.pokProstredi(Uuid.random().toString()),
            datPrij = t.cas + 10,
            odchylkaCasuS = -10,
        )
        assertFalse(HlidaniCasuZaklad.odchylkaPoPotvrzeni(t.db))
    }

    @Test
    fun stavRadyPoPrijetiJenProdukceAMaxNesnizi() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(PRODUKCE) // čas FS v trezoru = hodiny − 60
        c.stavRady.nactiJednou()
        val nactene = o.hodiny.cas - 60
        assertEquals(nactene, c.stavRady.casFs)
        // nižší než načtený → beze změny; mimo 300 s + rezervu → nic
        c.stavRady.poPrijeti(nactene - 10, true)
        assertEquals(nactene, c.stavRady.casFs)
        c.stavRady.poPrijeti(o.hodiny.cas + 306, true)
        assertEquals(nactene, c.stavRady.casFs)
        c.stavRady.poPrijeti(o.hodiny.cas + 100, null) // bz 3: bez ověřeného podpisu nic
        assertEquals(nactene, c.stavRady.casFs)
        c.stavRady.poPrijeti(o.hodiny.cas + 100, true)
        assertEquals(o.hodiny.cas + 100, c.stavRady.casFs)
        cekejNa { o.trezor.casyFs[PRODUKCE] == o.hodiny.cas + 100 }
        c.stavRady.dokonci()
    }

    @Test
    fun stavRadyPoPrijetiVPlaygrounduNic() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(PLAYGROUND)
        c.stavRady.poPrijeti(o.hodiny.cas, true)
        assertNull(c.stavRady.casFs)
        assertTrue(o.trezor.casyFs.isEmpty())
    }
}
