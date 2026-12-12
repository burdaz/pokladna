package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.UcelCisla
import kotlin.test.Test
import kotlin.test.assertEquals

/** Storno (`trzba_storno`, CHECK typu; docs/16 kap. 4.3, 4.6). */
class StornoSchemaTest {

    private val prevysuje = "storno prevysuje puvodni trzbu"

    @Test
    fun limitSouctu() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        t.storno(prodej, -60)
        t.storno(prodej, -40)
        t.odmitne(prevysuje, "trzba") { t.storno(prodej, -1) }
        assertEquals(-100L, t.d.dotazLong("SELECT sum(celk_trzba) FROM trzba WHERE puvodni_trzba_id = $prodej"))

        val druhy = t.trzba(celkem = 100)
        t.odmitne(prevysuje, "trzba") { t.storno(druhy, -101) }
        t.storno(druhy, -100)
    }

    @Test
    fun jenNaProdej() = sDb { t ->
        val prodej = t.trzba(celkem = 100)
        val s = t.storno(prodej, -10)
        t.odmitne("storno musi odkazovat na prodej", "trzba") { t.storno(s, -1) }
        t.odmitne("storno musi odkazovat na prodej", "trzba") { t.storno(9999, -1) }
        // storno bez odkazu, kladné storno, storno na číslo HOTOVE
        val r = t.trzbaRadek(t.cislo(UcelCisla.STORNO), celkem = -10) + ("typ" to "'STORNO'")
        t.selze(t.insert("trzba", r), "trzba")
        t.selze(t.insert("trzba", t.trzbaRadek(t.cislo(UcelCisla.STORNO)) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej")), "trzba")
        t.odmitneSql(
            "cislo dokladu neni pouzito nebo neodpovida typu",
            t.insert("trzba", t.trzbaRadek(t.cislo(), celkem = -1) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej")),
            "trzba",
        )
        t.vloz("trzba", t.trzbaRadek(t.cislo(UcelCisla.STORNO), celkem = -5) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej"))
        assertEquals(2L, t.pocet("trzba", "typ = 'STORNO'"))
    }
}
