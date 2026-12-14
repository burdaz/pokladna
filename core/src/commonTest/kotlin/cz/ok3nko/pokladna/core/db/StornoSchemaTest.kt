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
        t.selze(
            t.insert(
                "trzba",
                t.trzbaRadek(t.cislo(UcelCisla.STORNO)) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej"),
            ),
            "trzba",
        )
        t.odmitneSql(
            "cislo dokladu neni pouzito nebo neodpovida typu",
            t.insert(
                "trzba",
                t.trzbaRadek(t.cislo(), celkem = -1) + ("typ" to "'STORNO'") + ("puvodni_trzba_id" to "$prodej"),
            ),
            "trzba",
        )
        t.vloz(
            "trzba",
            t.trzbaRadek(t.cislo(UcelCisla.STORNO), celkem = -5) + ("typ" to "'STORNO'") +
                ("puvodni_trzba_id" to "$prodej"),
        )
        assertEquals(2L, t.pocet("trzba", "typ = 'STORNO'"))
    }

    /** Částky v haléřích (tester): znaménka po složkách, hranice abs(celk_trzba) < 10^10, 1 haléř. */
    @Test
    fun castkyAZnamenka() = sDb { t ->
        val chk = "CHECK constraint failed"
        val prodej = t.trzba(celkem = 9_999_999_999, hotove = 9_999_999_998, qr = 1)
        val storno = { celk: Long, hot: Long, qr: Long ->
            t.trzbaRadek(t.cislo(UcelCisla.STORNO), celkem = celk) + mapOf(
                "typ" to "'STORNO'",
                "puvodni_trzba_id" to "$prodej",
                "castka_hotove" to "$hot",
                "castka_qr" to "$qr",
            )
        }
        // smíšená znaménka při správném součtu
        t.odmitneSql(chk, t.insert("trzba", storno(-10, -20, 10)), "trzba")
        t.odmitneSql(chk, t.insert("trzba", storno(-10, 10, -20)), "trzba")
        // nulové storno, kladné storno
        t.odmitneSql(chk, t.insert("trzba", storno(0, 0, 0)), "trzba")
        // abs(celk_trzba) = 10^10 (převýší i původní tržbu → stačí kterékoli odmítnutí)
        t.odmitneNekterou(
            listOf(chk, "storno prevysuje puvodni trzbu"),
            t.insert("trzba", storno(-10_000_000_000, -10_000_000_000, 0)),
            "trzba",
        )
        // prodej: záporná složka, nulový prodej
        t.odmitneSql(
            chk,
            t.insert(
                "trzba",
                t.trzbaRadek(celkem = 100) + ("castka_hotove" to "101") + ("castka_qr" to "-1"),
            ),
            "trzba",
        )
        // pozitivní: 1 haléř, rozpad na hotově + QR, maximum
        t.vloz("trzba", storno(-1, 0, -1))
        t.vloz("trzba", storno(-3, -2, -1))
        t.vloz("trzba", storno(-9_999_999_995, -9_999_999_995, 0))
        assertEquals(0L, t.d.dotazLong("SELECT sum(celk_trzba) FROM trzba"))
        t.odmitne("storno prevysuje puvodni trzbu", "trzba") { t.storno(prodej, -1) }
        t.vloz("trzba", t.trzbaRadek(celkem = 1))
    }
}
