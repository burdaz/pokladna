package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DuvodNeovereni
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** docs/49 kap. 13: výzva k aktualizaci, když aplikace v PRODUKCI opakovaně neumí ověřit podpis FS. */
@OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)
class VyzvaAktualizaceTest {
    /** Ověřeno jen u odpovědi s [PodpisOdpovedi.Overen] (hodnoty fake odpovědi se neporovnávají). */
    private val nastaveni = NastaveniFronty(
        zdrojOvereni = ZdrojOvereniPodpisu { (it.result as? EetResult.Prijato)?.podpis is PodpisOdpovedi.Overen },
    )

    private fun FrontaTest.s(podpis: PodpisOdpovedi): (PripravenaZprava) -> EetResult = { z ->
        (odesilac.prijato(z).result as EetResult.Prijato).copy(podpis = podpis)
    }

    private fun FrontaTest.neoveren(duvod: DuvodNeovereni, detail: String? = null) =
        s(PodpisOdpovedi.Neoveren(duvod, detail))

    private fun FrontaTest.overen(): (PripravenaZprava) -> EetResult = s(OdpovedPgVektor.prijato(PLAYGROUND).podpis)

    private suspend fun PokladnaCore.posli() = realne { fronta.zpracuj(Spoustec.RUCNE) }

    private suspend fun PokladnaCore.vyzva(): Boolean {
        frontaImpl.prepocitejStav()
        return fronta.stav.value.vyzvaAktualizace
    }

    /** Jedna tržba: 1. neověřené potvrzení nic, 2. výzva; výpadek ji neruší, ověřené potvrzení ano. */
    @Test
    fun podruheVyzvaPoOvereniZmizi() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = nastaveni)
        val vydavatel = f.neoveren(DuvodNeovereni.VYDAVATEL, "vydavatel Nová CA, AKI 00")
        f.odesilac.skript(vydavatel, vydavatel, nedoruceno, f.overen())
        assertFalse(c.vyzva())
        c.posli()
        assertFalse(c.vyzva(), "jednou nestačí")
        c.posli()
        assertTrue(c.vyzva())
        // jen informace: tržba dál čeká, žádná blokace
        assertEquals(listOf("CEKA"), c.stavyTrzeb())
        assertTrue(c.fronta.stav.value.blokace.isEmpty())
        c.posli()
        assertTrue(c.vyzva(), "výpadek spojení výzvu neruší")
        c.posli()
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        assertFalse(c.vyzva())
        // notifikace: úvodní zrušení, zobrazení, zrušení – každá změna jednou
        assertEquals(listOf(false, true, false), f.eet.planovac.vyzvy.load())
    }

    /**
     * Po restartu (i po instalaci nové verze) pruh platí dál z DB, notifikace se zadá až s novým neověřeným pokusem;
     * po ověření další otevření zruší notifikaci předchozího procesu.
     */
    @Test
    fun restartDrziVyzvuNotifikaceAzPoNovemPokusu() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = nastaveni)
        f.odesilac.skript(f.neoveren(DuvodNeovereni.VYDAVATEL))
        repeat(2) { c.posli() }
        assertTrue(c.vyzva())
        c.zavri()
        f.eet.planovac.vyzvy.store(emptyList())

        val c2 = f.o.prod()
        assertTrue(c2.vyzva())
        assertTrue(f.eet.planovac.vyzvy.load().isEmpty(), "staré pokusy notifikaci nedají")
        c2.posli()
        assertTrue(c2.vyzva())
        assertEquals(listOf(true), f.eet.planovac.vyzvy.load())
        f.odesilac.skript(f.overen())
        c2.posli()
        assertFalse(c2.vyzva())
        c2.zavri()
        f.eet.planovac.vyzvy.store(emptyList())

        val c3 = f.o.prod()
        assertFalse(c3.vyzva())
        assertEquals(listOf(false), f.eet.planovac.vyzvy.load())
    }

    @Test
    fun ruzneDuvodyCertifikatuSePocitajiSpolecne() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = nastaveni)
        f.odesilac.skript(f.neoveren(DuvodNeovereni.SUBJEKT, "O"), f.neoveren(DuvodNeovereni.CERTIFIKAT))
        repeat(2) { c.posli() }
        assertTrue(c.vyzva())
    }

    /** Jiný důvod (vadný podpis, struktura) aktualizace neřeší, ani když přijde mezi dvěma neznámými vydavateli. */
    @Test
    fun jinyDuvodVyzvuNedava() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = nastaveni)
        f.odesilac.skript(
            f.neoveren(DuvodNeovereni.VYDAVATEL),
            f.neoveren(DuvodNeovereni.PODPIS, "VYDAVATEL"),
            f.neoveren(DuvodNeovereni.VYDAVATEL),
        )
        repeat(3) {
            c.posli()
            assertFalse(c.vyzva())
        }
    }

    /** Playground neověřenou odpověď přijme (docs/37 Q1 A) a výzvu ani notifikaci nedá. */
    @Test
    fun playgroundNikdy() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3, nastaveni = nastaveni)
        f.odesilac.skript(f.neoveren(DuvodNeovereni.VYDAVATEL))
        c.posli()
        assertEquals(List(3) { "POTVRZENA" }, c.stavyTrzeb())
        assertFalse(c.vyzva())
        assertTrue(f.eet.planovac.vyzvy.load().isEmpty())
    }

    /** Každý důvod z `eet` přes skutečný text klasifikace: aktualizace řeší právě důvody z certifikátu FS. */
    @Test
    fun textKlasifikace() {
        val resi = DuvodNeovereni.entries.filter { VyzvaAktualizace.resiAktualizace("podpis: $it detail") }
        assertEquals(listOf("CERTIFIKAT", "VYDAVATEL", "PLATNOST", "SUBJEKT"), resi.map { it.name })
        assertTrue(VyzvaAktualizace.resiAktualizace("podpis: VYDAVATEL"))
        val ne = listOf(null, "", "podpis: ", "VYDAVATEL", "podpis: VYDAVATELX", "podpis: NESOUHLAS", "pok=x VYDAVATEL")
        for (t in ne) {
            assertFalse(VyzvaAktualizace.resiAktualizace(t), "$t")
        }
    }
}
