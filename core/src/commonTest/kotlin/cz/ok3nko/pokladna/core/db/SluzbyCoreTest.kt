package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.predvolby.NovaPredvolba
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.TEXTY
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/** `PokladnaCore` vystaví předvolby a účtenky a po zavření vrací `DbNedostupna` (docs/35 kap. 4, 5). */
class SluzbyCoreTest {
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
        c.zavri()
        assertEquals(PredvolbyVysledek.DbNedostupna(ZdraviDb.ZAVRENA), c.predvolby.vsechny())
        assertEquals(PredvolbyVysledek.DbNedostupna(ZdraviDb.ZAVRENA), c.predvolby.pridej(novaPredvolba))
        assertEquals(VysledekUctenky.DbNedostupna(ZdraviDb.ZAVRENA), c.evidenceUctenek.nacti(trzba))
        assertIs<VysledekUctenky.DbNedostupna>(c.uctenky.vydej(trzba, KanalUctenky.PDF, null, TEXTY))
    }
}
