@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.odmitniTrzbu
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** docs/38 kap. 3, 4 (REQ 19, R29): hromadné znovuzařazení odmítnutých tržeb. */
class ZnovuZaraditVseTest {
    @Test
    fun neniCoBezAuditu() = sCore { a ->
        val c = FrontaTest(a).otevri(trzeb = 2) // obě CEKA, žádná odmítnutá
        assertEquals(HromadnyZasah(0, ZasahVysledek.NeniCo), realne { c.fronta.znovuZaraditVse() })
        assertEquals(emptyList(), c.udalostiTypu("ZASAH_ODMITNUTA"))
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
    }

    /** Audit `vse;do=<max id odmítnuté>;pokus=<maxId>`, počet, data beze změny, nové UUID a `prvni_zaslani = 0`. */
    @Test
    fun auditPocetDataBezeZmeny() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 4)
        c.zapis.zapis {
            c.driver.odmitniTrzbu(1)
            c.driver.odmitniTrzbu(3)
        } // tržba 2 a 4 zůstávají CEKA
        assertEquals(listOf("ODMITNUTA", "CEKA", "ODMITNUTA", "CEKA"), c.stavyTrzeb())
        val data = c.driver.radky("SELECT data_xml FROM trzba ORDER BY id", 1)
        val maxPokus = c.pocet("SELECT max(id) FROM pokus_odeslani")
        f.odesilac.skript(prijatoPg())

        assertEquals(HromadnyZasah(2, ZasahVysledek.Ok), realne { c.fronta.znovuZaraditVse() })
        assertEquals(listOf("vse;do=3;pokus=$maxPokus"), c.udalostiTypu("ZASAH_ODMITNUTA"))
        cekejNa { c.stavyTrzeb().all { it == "POTVRZENA" } }
        assertEquals(data, c.driver.radky("SELECT data_xml FROM trzba ORDER BY id", 1))
        // znovu odeslané tržby 1 a 3: nová zpráva, ne první zaslání
        val opakovane = c.driver.radky(
            "SELECT trzba_id, prvni_zaslani, stav FROM pokus_odeslani WHERE id > $maxPokus AND trzba_id IN (1, 3) " +
                "ORDER BY id",
            3,
        )
        assertEquals(listOf("1|0|PRIJATO", "3|0|PRIJATO"), opakovane)
        val uuid = c.driver.radky("SELECT uuid_zpravy FROM pokus_odeslani", 1)
        assertEquals(uuid.size, uuid.toSet().size)
        // druhé volání: nic odmítnutého, žádný další audit
        assertEquals(HromadnyZasah(0, ZasahVysledek.NeniCo), realne { c.fronta.znovuZaraditVse() })
        assertEquals(1, c.udalostiTypu("ZASAH_ODMITNUTA").size)
    }

    /**
     * docs/36 kap. 4.3: FS opakovaně vrací kód 2 → po dvou odmítnutích po sobě `SYSTEMOVA` ve `stav.blokace`;
     * `uvolnitBlokaci` ji uvolní. Data beze změny, opakovaný pokus `prvni_zaslani = 0`.
     */
    @Test
    fun opakovanyKodDvaZalozeniSystemoveAUvolneni() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val data = c.driver.radky("SELECT data_xml FROM trzba", 1)
        f.odesilac.skript(odmitnuto(2))
        assertEquals(VysledekDavky.KonecPoOdmitnuti, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("ODMITNUTA"), c.stavyTrzeb())
        realne { c.frontaImpl.prepocitejStav() }
        assertEquals(emptySet(), c.fronta.stav.value.blokace) // jedno odmítnutí blokaci nezakládá

        assertEquals(HromadnyZasah(1, ZasahVysledek.Ok), realne { c.fronta.znovuZaraditVse() })
        cekejNa { c.pokusy().size == 2 && c.pokusy()[1].startsWith("ODMITNUTO") }
        assertEquals(listOf("ODMITNUTO||2|1", "ODMITNUTO||2|0"), c.pokusy())
        assertEquals(listOf("ODMITNUTA"), c.stavyTrzeb())
        realne { c.frontaImpl.prepocitejStav() }
        assertEquals(setOf(Blokace.SYSTEMOVA), c.fronta.stav.value.blokace)
        assertEquals(data, c.driver.radky("SELECT data_xml FROM trzba", 1))
        val audit = c.udalostiTypu("ZASAH_ODMITNUTA").single()
        assertTrue(audit.startsWith("vse;do=1;pokus="), audit)

        assertEquals(ZasahVysledek.Ok, realne { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) })
        realne { c.frontaImpl.prepocitejStav() }
        assertEquals(emptySet(), c.fronta.stav.value.blokace)
        assertEquals(ZasahVysledek.NeniCo, realne { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) })
    }

    /** Aktivní blokace (kód 4 → `CERTIFIKAT_ODMITNUT`): zásah tržbu zařadí, ale dávka nic neodešle, blokace trvá. */
    @Test
    fun aktivniBlokaceNicNeodesle() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        c.zapis.zapis { c.driver.odmitniTrzbu(1) }
        f.odesilac.skript(odmitnuto(4))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(listOf("ODMITNUTA", "CEKA"), c.stavyTrzeb()) // kód 4: tržba čeká
        realne { c.frontaImpl.prepocitejStav() }
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), c.fronta.stav.value.blokace)
        val pokusu = c.pocet("SELECT count(*) FROM pokus_odeslani")
        val odeslano = f.odesilac.pocet
        val data = c.driver.radky("SELECT data_xml FROM trzba ORDER BY id", 1)

        assertEquals(HromadnyZasah(1, ZasahVysledek.Ok), realne { c.fronta.znovuZaraditVse() })
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
        assertEquals(
            VysledekDavky.Blokovano(Blokace.CERTIFIKAT_ODMITNUT),
            realne { c.fronta.zpracuj(Spoustec.RUCNE) },
        )
        realne { c.frontaImpl.prepocitejStav() }
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), c.fronta.stav.value.blokace)
        assertEquals(pokusu, c.pocet("SELECT count(*) FROM pokus_odeslani")) // nový pokus nevznikl
        assertEquals(odeslano, f.odesilac.pocet)
        assertEquals(data, c.driver.radky("SELECT data_xml FROM trzba ORDER BY id", 1))
        assertEquals(1, c.udalostiTypu("ZASAH_ODMITNUTA").size)
    }

    @Test
    fun zavrenoPoZavreni() = sCore { a ->
        val c = FrontaTest(a).otevri(trzeb = 1)
        c.zavri()
        assertEquals(HromadnyZasah(0, ZasahVysledek.Zavreno), realne { c.fronta.znovuZaraditVse() })
    }
}
