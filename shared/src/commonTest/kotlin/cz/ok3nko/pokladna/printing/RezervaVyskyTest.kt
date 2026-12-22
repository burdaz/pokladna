package cz.ok3nko.pokladna.printing

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.uctenka.DokladUctenky
import cz.ok3nko.pokladna.core.uctenka.PolozkaUctenky
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.SestaveniUctenky
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Délka se hlídá na náhledu s rezervou 200 řádků (docs/47 D1): vydaná účtenka smí mít navíc „KOPIE“ a místo „čeká na
 * potvrzení“ už POK, a přesto se vejít.
 */
class RezervaVyskyTest {
    private val texty = testTextyUctenky().copy(
        kopie = "KOPIE",
        eetPok = "EET POK",
        eetCeka = "EET: čeká na potvrzení",
    )

    private fun vyska(sirkaBodu: Int, sirkaZnaku: Float, jeKopie: Boolean, pok: String?): Int {
        val v = Vydani(
            poradi = 1,
            jeKopie = jeKopie,
            doklad = DokladUctenky(
                trzbaId = TrzbaId(1),
                typ = TypTrzby.PRODEJ,
                prostredi = EetEnvironment.PRODUKCE,
                poradCis = "2710000001",
                datTrzby = 1_800_000_000L,
                celkem = Halere(12_500),
                hotove = Halere(12_500),
                qr = Halere(0),
                eicPopl = "CZ1234567890",
                idJednotky = 1,
                idPokl = "MOBIL-ABCD",
                stavEet = if (pok == null) StavEet.CEKA else StavEet.POTVRZENA,
                pok = pok,
                puvodniPoradCis = null,
                vsPlatby = null,
            ),
            polozky = List(3) { PolozkaUctenky("Párek v rohlíku", 2_000, Halere(4_500), Halere(9_000)) },
            prodejce = ProdejceUctenky("Stánek Novák", "12345678", "Hlavní 1, Praha", "U nádraží", "Děkujeme"),
            popisSortimentu = null,
            zobrazitEic = true,
        )
        val r = RozmeryVystupu.rastr(sirkaBodu)
        val meridlo = { t: String, s: StylRadku -> t.length * sirkaZnaku * r.pismo(s) }
        val uctenka = SestaveniUctenky.sestav(v, texty)
        val radky = Rozvrzeni.rozvrhni(uctenka, r.sirkaObsahu.toFloat()) { t, s -> meridlo(t, s) }
        return r.sestav(radky, meridlo).vyska
    }

    @Test
    fun kopieAPokSeVejdouDoRezervy() {
        for (sirka in ProfilTiskarny.SIRKA_MIN..ProfilTiskarny.SIRKA_MAX step 8) {
            // šířka znaku v násobku velikosti písma: úzké, běžné a velmi široké písmo
            for (znak in listOf(0.4f, 0.55f, 0.8f)) {
                val nahled = vyska(sirka, znak, jeKopie = false, pok = null)
                for (pok in listOf(null, POK)) {
                    val narust = vyska(sirka, znak, jeKopie = true, pok = pok) - nahled
                    assertTrue(narust > 0, "KOPIE výšku nezvýšila: $sirka $znak")
                    assertTrue(narust <= REZERVA, "šířka $sirka, znak $znak, pok ${pok != null}: $narust")
                }
            }
        }
    }

    private companion object {
        /** Shodná s rezervou služby; tu hlídá `TiskovaSluzbaKritickeTest.hranicePrilisDlouhe` (39 800 z 40 000). */
        const val REZERVA = 200
        const val POK = "ab12-cd34-ef56-7890-ab12-cd34-ef56-7890"
    }
}
