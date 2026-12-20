package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.uctenka.DokladUctenky
import cz.ok3nko.pokladna.core.uctenka.PolozkaUctenky
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.core.uctenka.SestaveniUctenky
import cz.ok3nko.pokladna.core.uctenka.TextovaUctenka
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.uctenka.nactiTextyUctenky
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Zkušební výtisk se skutečnými českými texty ze `strings_*.xml` a skutečným sestavením v `core` (docs/45 kap. 3.3).
 * Náhled i PDF vykreslují tytéž řádky. Testy běží v adresáři `shared/`.
 */
class ZkusebniVytiskTest {
    private val retezce: Map<String, String> = listOf("strings_uctenka.xml", "strings_zkouska.xml")
        .map { File("src/commonMain/composeResources/values/$it").readText() }
        .flatMap { Regex("""<string name="(\w+)">(.*?)</string>""").findAll(it) }
        .associate { it.groupValues[1] to it.groupValues[2] }

    private suspend fun vytisk(zkusebni: Boolean, storno: Boolean = false): String {
        val castka = Halere(if (storno) -4_000L else 4_000L)
        val v = Vydani(
            poradi = 1,
            jeKopie = false,
            doklad = DokladUctenky(
                trzbaId = TrzbaId(1),
                typ = if (storno) TypTrzby.STORNO else TypTrzby.PRODEJ,
                prostredi = EetEnvironment.PLAYGROUND,
                poradCis = "2600000002",
                datTrzby = 1_797_000_000L,
                celkem = castka,
                hotove = castka,
                qr = Halere(0),
                eicPopl = UKAZKA_EIC,
                idJednotky = UKAZKA_ID_JEDNOTKY,
                idPokl = UKAZKA_ID_POKL,
                stavEet = StavEet.CEKA,
                pok = null,
                puvodniPoradCis = "2600000001".takeIf { storno },
                vsPlatby = null,
            ),
            polozky = if (storno) emptyList() else listOf(PolozkaUctenky("Káva", 1_000, castka, castka)),
            prodejce = ProdejceUctenky(UKAZKA_PRODEJCE, null, UKAZKA_ADRESA, null, null),
            popisSortimentu = null,
            zobrazitEic = false,
        )
        val texty = nactiTextyUctenky(zkusebni) { checkNotNull(retezce[it.key]) { "chybí ${it.key}" } }
        return TextovaUctenka.vykresli(SestaveniUctenky.sestav(v, texty), SIRKA)
    }

    @Test
    fun zkusebniVytiskNevypadaJakoUctenka() = runTest {
        val radky = vytisk(zkusebni = true).lines().map { it.trim() }.filter { r -> r.any { it != '=' && it != '-' } }
        assertEquals(UPOZORNENI, radky.first())
        assertEquals(UPOZORNENI, radky.last())
        assertTrue("Tržba nebyla zaevidována" in radky)
        assertTrue(radky.any { it.startsWith("Zkouška č. 2600000002") })
        assertTrue(radky.any { "UKÁZKA – zkušební stánek" in it })
        val vse = radky.joinToString("\n")
        val zakazane = listOf(
            "čeká na potvrzení",
            "Doklad č.",
            "EIČ",
            UKAZKA_EIC,
            "IČO",
            "POK ",
            "TESTOVACÍ PROSTŘEDÍ",
            "Zaplaceno",
        )
        zakazane.forEach {
            assertFalse(it in vse, "$it ve zkušebním výtisku:\n$vse")
        }
    }

    @Test
    fun zkusebniStornoOdkazujeNaZkousku() = runTest {
        val vse = vytisk(zkusebni = true, storno = true)
        assertTrue("STORNO zkoušky č. 2600000001" in vse, vse)
        assertTrue("Vrácení ke zkoušce č. 2600000001" in vse, vse)
        assertFalse("dokladu" in vse || "Vráceno" in vse, vse)
    }

    /** Vývoj (playground v ladicím sestavení) má původní texty. */
    @Test
    fun vyvojBezeZmeny() = runTest {
        val vse = vytisk(zkusebni = false)
        assertTrue("NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ" in vse && "EET: čeká na potvrzení" in vse, vse)
        assertFalse("ZKUŠEBNÍ" in vse || "Zkouška" in vse, vse)
    }

    private companion object {
        const val SIRKA = 80
        const val UPOZORNENI = "ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ"
    }
}
