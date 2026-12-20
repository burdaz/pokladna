package cz.ok3nko.pokladna.core.konfigurace

import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.nastaveni.VysledekProdejce
import cz.ok3nko.pokladna.core.predvolby.NovaPredvolba
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull

/**
 * Ukázková data zkušebního režimu (docs/45 kap. 3.5) přes veřejné rozhraní `core`: hodnoty z `shared`
 * (`zkouska/UkazkovaData.kt`) musí projít kontrolami `core` v PLAYGROUNDU. Hodnoty jsou tu opsané záměrně: `core`
 * `shared` nezná, a rozdíl by test na straně `shared` (obsah dat) odhalil.
 */
class UkazkovaDataZkouskyTest {

    @Test
    fun ukazkovaDataProchazejiKontrolamiCore() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        assertEquals(ProdejVysledek.Ok(null), c.konfigurace.pokladna())

        val prodejce = UdajeProdejce(
            jmeno = "UKÁZKA – zkušební stánek",
            ico = null,
            adresa = "Ukázková 1, Praha",
            provozovna = null,
            textPaticka = null,
            vychoziPopis = null,
            iban = "19-2000145399/0800",
            qrZprava = null,
        )
        assertIs<VysledekProdejce.Ulozeno>(c.nastaveni.ulozProdejce(prodejce))

        listOf("Káva" to 4_000L, "Koláč" to 3_500L, "Limonáda" to 3_000L).forEach { (nazev, cena) ->
            assertIs<PredvolbyVysledek.Ok<*>>(c.predvolby.pridej(NovaPredvolba(nazev, Halere(cena))))
        }

        val udaje = UdajePokladny("CZ00000019", 11, "UKAZKA", 3_000)
        val onboarding = OdpovediOnboardingu(drivePouzivano = false, rucne = RucniVylouceni())
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c.konfigurace.zalozPokladnu(null, udaje, 0, onboarding, VarovaniUdaju.entries.toSet()),
        )

        val pokladna = assertIs<ProdejVysledek.Ok<*>>(c.konfigurace.pokladna())
        assertNotNull(pokladna.hodnota)
        assertEquals(3, (assertIs<PredvolbyVysledek.Ok<*>>(c.predvolby.vsechny()).hodnota as List<*>).size)
        // prodej nad ukázkovou pokladnou funguje (zkouška prodává hotově i QR)
        assertIs<ProdejVysledek.Ok<*>>(c.prodej.prodejHotove(emptyList(), Halere(4_500)))
    }
}
