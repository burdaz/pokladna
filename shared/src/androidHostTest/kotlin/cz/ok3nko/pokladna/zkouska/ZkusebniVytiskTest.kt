package cz.ok3nko.pokladna.zkouska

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
import cz.ok3nko.pokladna.core.uctenka.TextovaUctenka
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.FakeKreslic
import cz.ok3nko.pokladna.printing.FakePodminky
import cz.ok3nko.pokladna.printing.FakeTransport
import cz.ok3nko.pokladna.printing.FakeUloziste
import cz.ok3nko.pokladna.printing.FakeVydavatel
import cz.ok3nko.pokladna.printing.FakeZamek
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.PrvekVystupu
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.printing.RozmeryVystupu
import cz.ok3nko.pokladna.printing.StavTisku
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.jakoBle
import cz.ok3nko.pokladna.printing.testProfilBle
import cz.ok3nko.pokladna.printing.testTextyStranky
import cz.ok3nko.pokladna.printing.testZadani
import cz.ok3nko.pokladna.uctenka.nactiTextyUctenky
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Zkušební výtisk se skutečnými českými texty ze `strings_*.xml` a skutečným sestavením v `core` (docs/45 kap. 3.3).
 * Náhled i PDF vykreslují tytéž řádky. Testy běží v adresáři `shared/`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ZkusebniVytiskTest {
    private val retezce: Map<String, String> = listOf("strings_uctenka.xml", "strings_zkouska.xml")
        .map { File("src/commonMain/composeResources/values/$it").readText() }
        .flatMap { Regex("""<string name="(\w+)">(.*?)</string>""").findAll(it) }
        .associate { it.groupValues[1] to it.groupValues[2] }

    private suspend fun vytisk(zkusebni: Boolean, storno: Boolean = false): String =
        TextovaUctenka.vykresli(uctenka(zkusebni, storno), SIRKA)

    private suspend fun uctenka(zkusebni: Boolean, storno: Boolean = false, jeKopie: Boolean = false): Uctenka {
        val castka = Halere(if (storno) -4_000L else 4_000L)
        val v = Vydani(
            poradi = 1,
            jeKopie = jeKopie,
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
        )
        val texty = nactiTextyUctenky(zkusebni) { checkNotNull(retezce[it.key]) { "chybí ${it.key}" } }
        return SestaveniUctenky.sestav(v, texty)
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

    /** Upozornění nahoře i dole, i když se zalomí na víc řádků; mezi nimi obsah účtenky. */
    private fun overUpozorneni(radky: List<String>, upozorneni: String, popis: String) {
        val text = radky.joinToString(" ") { it.trim() }
        assertTrue(text.startsWith(upozorneni), "nahoře ($popis):\n$text")
        assertTrue(text.endsWith(upozorneni), "dole ($popis):\n$text")
        assertEquals(2, text.split(upozorneni).size - 1, "$popis:\n$text")
        assertTrue(text.length > 3 * upozorneni.length, popis)
    }

    /** Tisk textem bez diakritiky (docs/47 Q10). */
    @Test
    fun textovyTiskMaUpozorneniNahoreIDole() = runTest {
        for (storno in listOf(false, true)) {
            for (kopie in listOf(false, true)) {
                for (znaku in listOf(ProfilTiskarny.ZNAKU_58, ProfilTiskarny.ZNAKU_80)) {
                    val vse = TextovaUctenka.vykresliAscii(uctenka(zkusebni = true, storno, kopie), znaku)
                    val popis = "storno=$storno, kopie=$kopie, znaku=$znaku"
                    assertTrue(vse.all { it == '\n' || it in ' '..'~' }, popis)
                    val radky = vse.lines()
                    assertTrue(radky.all { it.length <= znaku }, popis)
                    overUpozorneni(radky.filter { r -> r.any { it != '=' && it != '-' } }, UPOZORNENI_ASCII, popis)
                    assertTrue("Trzba nebyla zaevidovana" in vse, vse)
                    assertEquals(kopie, "KOPIE" in vse, popis)
                    assertFalse("ceka na" in vse || "EIC" in vse || "TESTOVACI" in vse, vse)
                }
            }
        }
    }

    /** Bajty, které služba skutečně pošle tiskárně (textový režim; rastr kreslí platforma). */
    @Test
    fun odeslaneBajtyMajiUpozorneniNahoreIDole() = runTest {
        val vydana = uctenka(zkusebni = true)
        val profil = testProfilBle().copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY)
        val transport = FakeTransport(DruhPripojeni.BLE).jakoBle()
        val vydavatel = FakeVydavatel()
        vydavatel.vysledek = { VysledekUctenky.Ok(VydanaUctenka(vydana, 1, zaznamenano = true, jeKopie = false)) }
        val sluzba = TiskovaSluzba(
            transporty = listOf(transport),
            uloziste = FakeUloziste(profil),
            zamek = FakeZamek(),
            kreslic = FakeKreslic(),
            vydavatel = vydavatel,
            podminky = FakePodminky(),
            textyStranky = { testTextyStranky() },
            scope = this,
            cas = testTimeSource,
        )
        assertTrue(sluzba.tiskni(testZadani()))
        advanceUntilIdle()
        assertIs<StavTisku.Hotovo>(sluzba.stav.value)

        // bez úvodního ESC @ a závěrečného posunu papíru zbývá jen text
        val bajty = transport.spojeni.bloky.drop(1).dropLast(1).fold(ByteArray(0)) { a, b -> a + b }
        val radky = bajty.decodeToString().lines()
        overUpozorneni(radky.filter { r -> r.any { it != '=' && it != '-' } }, UPOZORNENI_ASCII, "odeslané bajty")
        assertTrue("Trzba nebyla zaevidovana" in radky.joinToString("\n"))
    }

    /** Rastr tiskárny: tytéž prvky, které kreslí platforma. */
    @Test
    fun rastroveRozvrzeniMaUpozorneniNahoreIDole() = runTest {
        for (storno in listOf(false, true)) {
            for (sirka in listOf(ProfilTiskarny.SIRKA_MIN, 384, 576, ProfilTiskarny.SIRKA_MAX)) {
                val r = RozmeryVystupu.rastr(sirka)
                val meridlo = { t: String, s: StylRadku -> t.length * r.pismo(s) * 0.55f }
                val radky = Rozvrzeni.rozvrhni(uctenka(zkusebni = true, storno), r.sirkaObsahu.toFloat()) { t, s ->
                    meridlo(t, s)
                }
                val strana = r.sestav(radky, meridlo)
                val texty = strana.prvky.filterIsInstance<PrvekVystupu.Text>()
                overUpozorneni(texty.map { it.text }, UPOZORNENI, "storno=$storno, sirka=$sirka")
                // pořadí v seznamu odpovídá poloze na papíře a vše je v kreslené ploše
                assertEquals(texty.map { it.y }.sorted(), texty.map { it.y })
                assertTrue(texty.last().y + r.pismo < strana.vyska)
                assertTrue(texty.all { it.x + meridlo(it.text, it.styl) <= sirka - r.okraj + 0.01f }, "$sirka")
            }
        }
    }

    private companion object {
        const val SIRKA = 80
        const val UPOZORNENI_ASCII = "ZKUSEBNI VYTISK - NENI UCTENKA ANI DOKLAD O PLATBE"
        const val UPOZORNENI = "ZKUŠEBNÍ VÝTISK – NENÍ ÚČTENKA ANI DOKLAD O PLATBĚ"
    }
}
