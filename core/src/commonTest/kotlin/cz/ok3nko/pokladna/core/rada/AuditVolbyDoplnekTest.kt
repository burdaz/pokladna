package cz.ok3nko.pokladna.core.rada

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.db.sDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Audit volby – doplněk testera (docs/25 kap. 8, 6.2, 0.9; bezpecak): `AuditVolby.zapis` odmítne ne-ASCII a delší
 * než 200 znaků (výjimka → rollback); škodlivé `posledniCislo` (`;`, `=`, Unicode číslice, konec řádku, dlouhé) se
 * nedostane do `RucniVylouceni`, a tedy ani do auditu; čtení zpět z auditu (`Obsluha.zAuditu`) ignoruje vše, co
 * neprojde regexem `RRZNNNNNNN`.
 */
class AuditVolbyDoplnekTest {

    /** Hranice 200 znaků a ASCII ` `–`~`; odmítnutý detail se nezapíše. */
    @Test
    fun zapisLimity() = sDb(EetEnvironment.PRODUKCE) { t ->
        val pred = t.pocet("udalost")
        AuditVolby.zapis(t.db, TypUdalosti.ZMENA_POKLADNY, "a".repeat(200), t.cas)
        assertEquals(pred + 1, t.pocet("udalost"))
        for (d in listOf("a".repeat(201), "zmena;z=1->2;ř", "a\nb", "a\tb", "a\u007Fb", "z=1–2")) {
            assertFailsWith<IllegalStateException>(d.take(20)) {
                AuditVolby.zapis(t.db, TypUdalosti.ZMENA_POKLADNY, d, t.cas)
            }
        }
        assertEquals(pred + 1, t.pocet("udalost"))
    }

    /** Škodlivé `posledniCislo` → `IllegalArgumentException` už při vzniku; `platneCislo` = `false`. */
    @Test
    fun skodlivePosledniCislo() {
        val skodlive = listOf(
            "2710000001;z=1->2",
            "2710000001=",
            ";posledni=2710000001",
            "2710000001\n",
            "\n2710000001",
            "2710000001\u0000",
            "２７１００００００１", // plnošířkové číslice
            "27١٠٠٠٠٠٠١", // arabsko-indické číslice
            "2710000001".repeat(30),
            "",
            "+271000001",
            "-271000001",
            "2710000001 ",
            "27100000¹1", // horní index 1
        )
        for (s in skodlive) {
            assertFalse(RucniVylouceni.platneCislo(s), s)
            assertFailsWith<IllegalArgumentException>(s.take(20)) { RucniVylouceni(posledniCislo = s) }
        }
    }

    /**
     * Oponent 15, bezpecak: čtení zpět z auditu bere jen ověřená čísla a Z 1–9; vložené `;klic=` se čte jako další
     * pole jen ve formátu, který by core samo zapsalo. Výsledný detail `spolecne` je ASCII bez `;` uvnitř hodnot.
     */
    @Test
    fun zAudituJenOverene() {
        val o = Obsluha.zAuditu(
            listOf(
                "zmena;z=1->2;posledni=2710000001\n,2720000001",
                "rucne=1;rucne=2;rucne=10,0,-1,1.5,x, 3",
                "posledni=" + "2730000001,".repeat(50) + "x",
                "situace=x;posledni=２７１００００００１",
                "posledni=2740000001=;rucne=4=5",
                "posledni==2750000001",
            ).map { 1_800_000_000L to it },
        )
        assertEquals(setOf(1, 2), o.z.keys)
        assertEquals(setOf("2720000001", "2730000001"), o.cisla)
        val d = AuditVolby.spolecne(AuditVolby.Udaje(o, neuplna = false, rokOdl = null, konec = null))
        assertEquals(";rucne=1,2;posledni=2720000001,2730000001", d)
        assertTrue(d.all { it in ' '..'~' })
    }
}
