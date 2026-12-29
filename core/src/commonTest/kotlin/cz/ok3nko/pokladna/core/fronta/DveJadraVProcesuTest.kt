@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.NAZEV_ADRESARE_ZKOUSKY
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.drziZkusebniInstanci
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.overInvariantRady
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.sha
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.ParametryEet
import cz.ok3nko.pokladna.core.zaloha.ObsahDb
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * docs/56 kap. 3, 9.1: ostré a zkušební jádro v jednom procesu nad dvěma adresáři. Zkouška nesmí ostrou evidenci
 * změnit, nic neodešle a její konec ostré jádro ani jeho odesílání neovlivní.
 */
class DveJadraVProcesuTest {
    /** Ladicí verze: obě DB mají i stejný název souboru, odděluje je jen adresář. */
    @Test
    fun zkouskaVedlePlaygroundu() = overOddeleni(EetEnvironment.PLAYGROUND)

    @Test
    fun zkouskaVedleProdukce() = overOddeleni(EetEnvironment.PRODUKCE)

    private suspend fun PokladnaCore.prodej() = realne { prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }

    /** Tabulky DB jako počet řádků a SHA-256 obsahu (všechny sloupce včetně `rowid`). */
    private fun FrontaTest.otisk(): Map<String, Pair<Int, String>> =
        ObsahDb.precti(o.uloziste(), SouborDb(prostredi).db).tabulky
            .mapValues { (_, radky) -> radky.size to sha(radky.joinToString("\n").encodeToByteArray()) }

    /** Prodej ostrého jádra dojde až k POK a fronta dopíše všechno, co k němu patří. */
    private suspend fun prodejAOdesli(f: FrontaTest, c: PokladnaCore, celkem: Int) {
        c.prodej()
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        cekejNa { c.stavyTrzeb() == List(celkem) { "POTVRZENA" } }
        cekejNa { c.fronta.stav.value.let { it.aktivni != AktivitaFronty.Bezi && it.cekajici == 0 } }
        assertEquals(celkem, f.odesilac.pocet)
    }

    private fun overOddeleni(prostredi: EetEnvironment) = sCore { a ->
        platforma.mkdir("$a/pokladna")
        platforma.mkdir("$a/$NAZEV_ADRESARE_ZKOUSKY")
        val ostra = FrontaTest("$a/pokladna", prostredi)
        val zkouska = FrontaTest("$a/$NAZEV_ADRESARE_ZKOUSKY")
        zkouska.o.eet = ParametryEet.bezOdesilani(zkouska.eet.planovac, 7)

        // podpis odpovědi PRODUKCE fake odesílač nevyrobí, ověření se proto podvrhne
        val jadro = ostra.otevri(trzeb = 0, nastaveni = NastaveniFronty(zdrojOvereni = { true }))
        prodejAOdesli(ostra, jadro, celkem = 1)
        val pred = ostra.otisk()
        assertEquals(1, pred.getValue("trzba").first)
        val podpisu = ostra.eet.klice.podpisu.load()

        // zkouška s uměle vloženým certifikátem: prodeje i storno zůstanou v její DB a nic neodejde
        val zkusebni = zkouska.otevri(trzeb = 0)
        val prodana = zkusebni.prodej()
        zkusebni.prodej()
        realne { zkusebni.prodej.storno(prodana.id, h(4_500), ZpusobVraceni.HOTOVE).ok() }
        assertEquals(
            VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO),
            realne { zkusebni.fronta.zpracuj(Spoustec.RUCNE) },
        )
        assertEquals(List(3) { "CEKA" }, zkusebni.stavyTrzeb())
        assertEquals(0L, zkusebni.pocet("SELECT count(*) FROM pokus_odeslani"))
        assertEquals(0, zkouska.odesilac.pocet)
        assertEquals(1, ostra.odesilac.pocet, "ostrý odesílač zkouška nepoužila")
        assertEquals(podpisu, ostra.eet.klice.podpisu.load())
        assertEquals(pred, ostra.otisk())

        // konec zkoušky
        zkusebni.zavri()
        assertFalse(zkouska.o.uloziste().drziZkusebniInstanci())
        assertEquals(ZdraviDb.OK, jadro.zdravi.value)
        assertEquals(pred, ostra.otisk())
        prodejAOdesli(ostra, jadro, celkem = 2)
        overInvariantRady(jadro.driver)
        assertEquals(2L, jadro.pocet("SELECT count(*) FROM pokus_odeslani WHERE stav = 'PRIJATO'"))
    }
}
