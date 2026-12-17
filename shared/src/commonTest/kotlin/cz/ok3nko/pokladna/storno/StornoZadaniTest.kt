package cz.ok3nko.pokladna.storno

import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.RadekHistorie
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.radek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Čisté funkce zadání storna (docs/36 kap. 4.2 body 1–3): kontrola částky, haléře u HOTOVE a PREVOD, výchozí způsob a
 * částka u jednoduché i kombinované platby (znaménka storen z `core` jsou záporná), plně vráceno.
 */
class StornoZadaniTest {
    private val hotove = ZpusobVraceni.HOTOVE
    private val prevod = ZpusobVraceni.PREVOD

    /** Storno řádek tak, jak ho vrací `core`: `celkem`, `hotove` i `bezhotovostne` záporné. */
    private fun stornoRadek(id: Long, hotoveHal: Long, qrHal: Long): RadekHistorie =
        radek(id, celkem = hotoveHal + qrHal, typ = TypTrzby.STORNO)
            .copy(hotove = Halere(-hotoveHal), bezhotovostne = Halere(-qrHal))

    private fun prodej(
        hotoveHal: Long,
        qrHal: Long,
        zbytek: Long = hotoveHal + qrHal,
        storna: List<RadekHistorie> = emptyList(),
    ): DetailTrzby {
        val zpusob = when {
            hotoveHal > 0 && qrHal > 0 -> ZpusobPlatby.KOMBINOVANA
            qrHal > 0 -> ZpusobPlatby.BEZHOTOVOSTNE
            else -> ZpusobPlatby.HOTOVE
        }
        val r = radek(5, celkem = hotoveHal + qrHal)
            .copy(hotove = Halere(hotoveHal), bezhotovostne = Halere(qrHal), zpusob = zpusob)
        return detail(r, zbytek = Halere(zbytek)).copy(storna = storna)
    }

    // --- zkontroluj: 0, záporná, nad zbytek, haléře ---

    @Test
    fun nulaVKazdemZapisuJeNula() {
        for (vstup in listOf("0", "00", "0,00", "0.0", ",0", "0,")) {
            assertEquals(Zadani(null, ChybaZadani.NULA), zkontroluj(vstup, prevod, Halere(10_000)), vstup)
            assertEquals(Zadani(null, ChybaZadani.NULA), zkontroluj(vstup, hotove, Halere(10_000)), vstup)
        }
    }

    @Test
    fun zapornaCastkaNeniPlatnyZapis() {
        // záporné znaménko nemá v poli místo (pole navíc `-` odfiltruje, viz StornoViewModelDoplnekTest)
        assertEquals(Zadani(null, ChybaZadani.NEPLATNA), zkontroluj("-50", hotove, Halere(10_000)))
        assertEquals(Zadani(null, ChybaZadani.NEPLATNA), zkontroluj("-0,50", prevod, Halere(10_000)))
        assertNull(parsujKc("-1"))
    }

    @Test
    fun hraniceZbytku() {
        // přesně zbytek projde, o haléř víc ne
        assertEquals(Zadani(Halere(2_450), null), zkontroluj("24,50", prevod, Halere(2_450)))
        assertEquals(Zadani(null, ChybaZadani.PREVYSUJE), zkontroluj("24,51", prevod, Halere(2_450)))
        assertEquals(Zadani(Halere(10_000), null), zkontroluj("100", hotove, Halere(10_000)))
        assertEquals(Zadani(null, ChybaZadani.PREVYSUJE), zkontroluj("101", hotove, Halere(10_000)))
        // zbytek nula (plně vráceno): cokoli kladného převyšuje
        assertEquals(Zadani(null, ChybaZadani.PREVYSUJE), zkontroluj("1", hotove, Halere(0)))
    }

    @Test
    fun halereUHotoveOdmitnuteUPrevoduPovolene() {
        for (vstup in listOf("24,50", "24,5", "24.01", "0,50", "0,01")) {
            assertEquals(Zadani(null, ChybaZadani.HALERE_HOTOVE), zkontroluj(vstup, hotove, Halere(10_000)), vstup)
            assertEquals(parsujKc(vstup), zkontroluj(vstup, prevod, Halere(10_000)).castka, vstup)
            assertNull(zkontroluj(vstup, prevod, Halere(10_000)).chyba, vstup)
        }
        // celé Kč zapsané s „,00“ jsou u hotově v pořádku
        assertEquals(Zadani(Halere(2_400), null), zkontroluj("24,00", hotove, Halere(10_000)))
        assertEquals(Zadani(Halere(2_400), null), zkontroluj("24,", hotove, Halere(10_000)))
    }

    @Test
    fun halereUHotoveMajiPrednostPredPrekrocenimZbytku() {
        // obsluha má nejdřív vědět, že hotově jen celé Kč (převod pak řeší i zbytek)
        assertEquals(Zadani(null, ChybaZadani.HALERE_HOTOVE), zkontroluj("200,50", hotove, Halere(10_000)))
        assertEquals(Zadani(null, ChybaZadani.PREVYSUJE), zkontroluj("200,50", prevod, Halere(10_000)))
    }

    @Test
    fun prazdneAMezeryBezVytky() {
        assertEquals(Zadani(null, null), zkontroluj("", hotove, Halere(10_000)))
        assertEquals(Zadani(null, null), zkontroluj("   ", hotove, Halere(10_000)))
        assertEquals(Zadani(null, ChybaZadani.NEPLATNA), zkontroluj(",", hotove, Halere(10_000)))
    }

    @Test
    fun parsujKcHranice() {
        assertEquals(Halere(999_999_999), parsujKc("9999999,99"))
        assertNull(parsujKc("12345678"))
        assertNull(parsujKc("1,999"))
        assertEquals(Halere(500), parsujKc(" 5 "))
        assertNull(parsujKc("1 000"))
    }

    // --- výchozí způsob a částka ---

    @Test
    fun hotovostniProdejSHalerovymZbytkemJdeJenPrevodem() {
        // po částečných stornech zbývá 0,50 Kč: hotově jen celé Kč → výchozí převod s haléři
        val d = prodej(hotoveHal = 10_000, qrHal = 0, zbytek = 50)
        assertEquals(prevod, vychoziZpusob(d))
        assertEquals(Halere(50), vychoziCastka(d, prevod))
        assertEquals(Halere(0), vychoziCastka(d, hotove))
        assertEquals("", formatVstup(vychoziCastka(d, hotove)))
    }

    @Test
    fun hotovostniProdejSHaleriVychoziHotoveZaokrouhleneDolu() {
        val d = prodej(hotoveHal = 10_050, qrHal = 0)
        assertEquals(hotove, vychoziZpusob(d))
        assertEquals(Halere(10_000), vychoziCastka(d, hotove))
        assertEquals(Halere(10_050), vychoziCastka(d, prevod))
    }

    @Test
    fun qrProdejVychoziPrevodCelyZbytek() {
        val d = prodej(hotoveHal = 0, qrHal = 2_450)
        assertEquals(prevod, vychoziZpusob(d))
        assertEquals(Halere(2_450), vychoziCastka(d, prevod))
        assertEquals(Halere(2_400), vychoziCastka(d, hotove))
        assertNull(kombinovana(d))
    }

    @Test
    fun kombinovanaRozpadNaCastiBezStoren() {
        val d = prodej(hotoveHal = 10_000, qrHal = 2_450)
        assertEquals(KombinovaneStorno(Halere(10_000), Halere(2_450)), kombinovana(d))
        assertEquals(hotove, vychoziZpusob(d))
        assertEquals(Halere(10_000), vychoziCastka(d, hotove))
        assertEquals(Halere(2_450), vychoziCastka(d, prevod))
    }

    @Test
    fun kombinovanaPoVraceniHotovostniCastiZaporneZnamenkoJdePrevodem() {
        val storno = stornoRadek(9, hotoveHal = 10_000, qrHal = 0)
        val d = prodej(hotoveHal = 10_000, qrHal = 2_450, zbytek = 2_450, storna = listOf(storno))
        assertEquals(KombinovaneStorno(Halere(0), Halere(2_450)), kombinovana(d))
        assertEquals(prevod, vychoziZpusob(d))
        assertEquals(Halere(2_450), vychoziCastka(d, prevod))
        assertEquals(Halere(0), vychoziCastka(d, hotove))
    }

    @Test
    fun kombinovanaCastecneStornoQrCastiAOpacnaZnamenka() {
        // znaménko storna z core je záporné; kladné (obranně) dává stejný výsledek
        val zaporne = stornoRadek(9, hotoveHal = 0, qrHal = 1_000)
        val kladne = zaporne.copy(hotove = Halere(0), bezhotovostne = Halere(1_000))
        for (s in listOf(zaporne, kladne)) {
            val d = prodej(hotoveHal = 10_000, qrHal = 2_450, zbytek = 11_450, storna = listOf(s))
            assertEquals(KombinovaneStorno(Halere(10_000), Halere(1_450)), kombinovana(d))
            assertEquals(hotove, vychoziZpusob(d))
        }
    }

    @Test
    fun kombinovanaVicStorenNezCastNeniZaporna() {
        // vráceno hotově víc, než byla hotová část (např. jedno storno přes obě části): zbývající část se ořízne na 0
        val s = stornoRadek(9, hotoveHal = 12_000, qrHal = 0)
        val d = prodej(hotoveHal = 10_000, qrHal = 2_450, zbytek = 450, storna = listOf(s))
        assertEquals(KombinovaneStorno(Halere(0), Halere(2_450)), kombinovana(d))
        // částka je i u části omezená zbytkem z core
        assertEquals(Halere(450), vychoziCastka(d, prevod))
        assertEquals(prevod, vychoziZpusob(d))
    }

    @Test
    fun kombinovanaHotovaCastPodKorunuJdePrevodem() {
        // hotová část vrácená až na 0,50 Kč: hotově nejde, výchozí převod
        val s = stornoRadek(9, hotoveHal = 9_950, qrHal = 0)
        val d = prodej(hotoveHal = 10_000, qrHal = 2_450, zbytek = 2_500, storna = listOf(s))
        assertEquals(KombinovaneStorno(Halere(50), Halere(2_450)), kombinovana(d))
        assertEquals(prevod, vychoziZpusob(d))
    }

    @Test
    fun kombinovanaPlneVracena() {
        val s1 = stornoRadek(9, hotoveHal = 10_000, qrHal = 0)
        val s2 = stornoRadek(10, hotoveHal = 0, qrHal = 2_450)
        val d = prodej(hotoveHal = 10_000, qrHal = 2_450, zbytek = 0, storna = listOf(s1, s2))
        assertEquals(KombinovaneStorno(Halere(0), Halere(0)), kombinovana(d))
        assertEquals(Stornovatelnost.PLNE_VRACENO, stornovatelnost(d))
        assertEquals(Halere(0), vychoziCastka(d, hotove))
        assertEquals(Halere(0), vychoziCastka(d, prevod))
    }

    // --- stornovatelnost ---

    @Test
    fun stornovatelnostHranice() {
        assertEquals(Stornovatelnost.MOZNE, stornovatelnost(null))
        assertEquals(Stornovatelnost.MOZNE, stornovatelnost(prodej(10_000, 0, zbytek = 1)))
        assertEquals(Stornovatelnost.PLNE_VRACENO, stornovatelnost(prodej(10_000, 0, zbytek = 0)))
        assertEquals(Stornovatelnost.PLNE_VRACENO, stornovatelnost(prodej(10_000, 0, zbytek = -1)))
        // zbytek neznámý (null) = nelze vracet
        assertEquals(Stornovatelnost.PLNE_VRACENO, stornovatelnost(prodej(10_000, 0).copy(zbytekKStornu = null)))
        // storno se nestornuje ani se zbytkem
        val storno = detail(radek(9, typ = TypTrzby.STORNO), zbytek = Halere(10_000))
        assertEquals(Stornovatelnost.NENI_PRODEJ, stornovatelnost(storno))
    }
}
