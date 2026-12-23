package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.nastaveni.VysledekProdejce
import cz.ok3nko.pokladna.core.predvolby.NovaPredvolba
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.NahledVydani
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.TEXTY
import cz.ok3nko.pokladna.core.uctenka.VelikostTextu
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.core.uctenka.VysledekVzhledu
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/** `PokladnaCore` vystaví předvolby a účtenky a po zavření vrací `DbNedostupna` (docs/35 kap. 4, 5). */
class SluzbyCoreTest {
    /** Vzhled, který dostane účtenka po uložení textu na konci; [cistVzhled] `false` = zkouška. */
    private suspend fun vzhledNaUctence(adresar: String, cistVzhled: Boolean): VzhledUctenky {
        val c = Otevirac(adresar, cistVzhled = cistVzhled).prodejni()
        try {
            val trzba = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().id
            val ulozProdejce = c.db.konfiguraceQueries::ulozitProdejce
            ulozProdejce("Včelařství Novák", "12345678", "Medová 1", null, null, null, null, null, 1)
            val ulozeno = c.vzhledUctenky.ulozTexty(listOf(OdstavecTextu("Dobrou chuť", VelikostTextu.L)))
            assertEquals(VysledekVzhledu.Ok(Unit), ulozeno)
            return assertIs<VysledekUctenky.Ok<Vydani>>(c.evidenceUctenek.nacti(trzba)).hodnota.vzhled
        } finally {
            c.zavri()
        }
    }

    @Test
    fun vlastniTextSeObjeviNaUctence() = sCore { adresar ->
        val v = vzhledNaUctence(adresar, cistVzhled = true)
        assertEquals(listOf(OdstavecTextu("Dobrou chuť", VelikostTextu.L)), v.konec)
    }

    @Test
    fun zkouskaCistVzhledFalseMaUctenkuBezVlastnihoTextu() = sCore { adresar ->
        assertEquals(VzhledUctenky.ZADNY, vzhledNaUctence(adresar, cistVzhled = false))
    }

    private fun paticka(c: PokladnaCore): String? = c.db.konfiguraceQueries.udajeProdejce().executeAsOne().text_paticka

    /**
     * Formulář prodejce načtený před `ulozTexty` a uložený po něm nesmí vrátit starou patičku (docs/51 kap. 8.4,
     * oponent D2): s `ponechatPaticku` zůstane `text_paticka` z okamžiku zápisu, tedy NULL.
     */
    @Test
    fun formularProdejceNeprepiseNullovouPaticku() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        try {
            val stara = UdajeProdejce("Novák", "12345679", "Medová 1", null, "Stará patička", null, null, null)
            assertIs<VysledekProdejce.Ulozeno>(c.nastaveni.ulozProdejce(stara))
            // formulář se načte (starou patičku vidí, ale už ji neukazuje)
            val nacteno = assertIs<ProdejVysledek.Ok<UdajeProdejce?>>(c.nastaveni.prodejce()).hodnota
            assertEquals("Stará patička", nacteno?.textPaticka)
            // mezitím editor uloží text na konci → text_paticka = NULL
            assertEquals(VysledekVzhledu.Ok(Unit), c.vzhledUctenky.ulozTexty(listOf(OdstavecTextu("Nový"))))
            assertEquals(null, paticka(c))
            // formulář se uloží s hodnotou načtenou před ulozTexty
            val v = c.nastaveni.ulozProdejce(nacteno!!.copy(jmeno = "Včelařství Nový"), ponechatPaticku = true)
            assertEquals(null, assertIs<VysledekProdejce.Ulozeno>(v).udaje.textPaticka)
            assertEquals(null, paticka(c))
            assertEquals("Včelařství Nový", c.db.konfiguraceQueries.udajeProdejce().executeAsOne().jmeno)
        } finally {
            c.zavri()
        }
    }

    @Test
    fun ponechatPatickuZachovaHodnotuZDbAVychoziUlozeniJiPrepise() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        try {
            val u = UdajeProdejce("Včelařství Novák", "12345679", "Medová 1", null, "Stará", null, null, null)
            assertIs<VysledekProdejce.Ulozeno>(c.nastaveni.ulozProdejce(u))
            // formulář bez patičky: v DB zůstane
            assertIs<VysledekProdejce.Ulozeno>(c.nastaveni.ulozProdejce(u.copy(textPaticka = null), true))
            assertEquals("Stará", paticka(c))
            // bez příznaku je to úplná náhrada řádku jako dřív
            assertIs<VysledekProdejce.Ulozeno>(c.nastaveni.ulozProdejce(u.copy(textPaticka = null)))
            assertEquals(null, paticka(c))
        } finally {
            c.zavri()
        }
    }

    @Test
    fun sluzbyPoOtevreniFungujiAPoZavreniVraciDbNedostupna() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val novaPredvolba = NovaPredvolba("Káva", Halere(4_500))
        assertIs<PredvolbyVysledek.Ok<*>>(c.predvolby.pridej(novaPredvolba))
        assertEquals(1, assertIs<PredvolbyVysledek.Ok<List<*>>>(c.predvolby.vsechny()).hodnota.size)
        val trzba = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().id
        // prodejce není nastaven: služba účtenek došla až k evidenci nad DB
        assertEquals(VysledekUctenky.ProdejceNenastaven, c.uctenky.pripravit(trzba, TEXTY))
        assertEquals(VysledekUctenky.TrzbaNeexistuje, c.uctenky.pripravit(TrzbaId(999), TEXTY))
        // s prodejcem se účtenka vydá a zaeviduje: originál, pak kopie
        val ulozProdejce = c.db.konfiguraceQueries::ulozitProdejce
        ulozProdejce("Včelařství Novák", "12345678", "Medová 1", null, null, null, null, null, 1)
        val vydej = c.uctenky.vydej(trzba, KanalUctenky.PDF, null, TEXTY)
        val original = assertIs<VysledekUctenky.Ok<VydanaUctenka>>(vydej).hodnota
        assertEquals(1, original.poradi)
        assertTrue(original.zaznamenano)
        val nahled = assertIs<VysledekUctenky.Ok<NahledVydani>>(c.uctenky.pripravit(trzba, TEXTY)).hodnota
        assertTrue(nahled.jeKopie, "po vydání je další vydání kopie")
        val druhe = c.uctenky.vydej(trzba, KanalUctenky.TISK, null, TEXTY)
        assertEquals(2, assertIs<VysledekUctenky.Ok<VydanaUctenka>>(druhe).hodnota.poradi)
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM vydana_uctenka"))
        c.zavri()
        assertEquals(PredvolbyVysledek.DbNedostupna(ZdraviDb.ZAVRENA), c.predvolby.vsechny())
        assertEquals(PredvolbyVysledek.DbNedostupna(ZdraviDb.ZAVRENA), c.predvolby.pridej(novaPredvolba))
        assertEquals(VysledekUctenky.DbNedostupna(ZdraviDb.ZAVRENA), c.evidenceUctenek.nacti(trzba))
        assertIs<VysledekUctenky.DbNedostupna>(c.uctenky.vydej(trzba, KanalUctenky.PDF, null, TEXTY))
    }
}
