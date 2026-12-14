package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.platform.BezpecnyTrezor
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.core.zarizeni.StavZnacky
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Doplněk k opravám po review PR 2c (66e53ca; tester): obal trezoru a `Error`, rok volby, registr po zápisu značky. */
class OpravyReviewDoplnekTest {

    /** Trezor, jehož každá metoda vyhodí [chyba]. */
    private fun hazejici(chyba: () -> Throwable) = object : ZarizeniTrezor {
        override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> = throw chyba()
        override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean = throw chyba()
        override val podporujeStavRady: Boolean get() = throw chyba()
        override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> = throw chyba()
        override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean = throw chyba()
        override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> = throw chyba()
        override val prechodneKody: Set<Int> get() = throw chyba()
        override fun casFs(prostredi: EetEnvironment): Trezor<Long> = throw chyba()
        override fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean = throw chyba()
    }

    /** `Error` z trezoru (pahýl `TODO()` v PR 7, nativní vrstva) → `Nedostupny`/`false`/`null`, ne pád (66e53ca). */
    @Test
    fun obalZachytiError() {
        for (chyba in listOf<() -> Throwable>({ NotImplementedError("TODO /tajne") }, { AssertionError("/tajne") })) {
            val b = BezpecnyTrezor(hazejici(chyba), null)
            val p = EetEnvironment.PRODUKCE
            assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), b.znackaInstalace(p))
            assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), b.stavyRady(p))
            assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), b.existujeAlias("eet-prod-0000000000000001", "i"))
            assertEquals(KOD_VYJIMKA_TREZORU, b.ulozZnackuInstalace(p, "u").kod)
            assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), b.casFs(p))
            assertEquals(KOD_VYJIMKA_TREZORU, b.ulozStavRady(p, StavRady(2027, 1, 1)).kod)
            assertEquals(KOD_VYJIMKA_TREZORU, b.ulozCasFs(p, 1_800_000_000).kod)
            assertNull(b.podporujeStavRady)
            assertEquals(emptySet(), b.prechodneKody)
        }
    }

    /** Zrušení korutiny obal nespolkne (ani u vlastností). */
    @Test
    fun obalPropustiZruseni() {
        val b = BezpecnyTrezor(hazejici { CancellationException("zrušeno") }, null)
        val p = EetEnvironment.PRODUKCE
        assertFailsWith<CancellationException> { b.znackaInstalace(p) }
        assertFailsWith<CancellationException> { b.stavyRady(p) }
        assertFailsWith<CancellationException> { b.existujeAlias("a", "i") }
        assertFailsWith<CancellationException> { b.ulozZnackuInstalace(p, "u") }
        assertFailsWith<CancellationException> { b.casFs(p) }
        assertFailsWith<CancellationException> { b.ulozStavRady(p, StavRady(2027, 1, 1)) }
        assertFailsWith<CancellationException> { b.ulozCasFs(p, 1_800_000_000) }
        assertFailsWith<CancellationException> { b.podporujeStavRady }
        assertFailsWith<CancellationException> { b.prechodneKody }
    }

    /** op 1: rok detekce věrohodný, hodiny při volbě mimo 2026–2099 → `rok = null`: vše tvrdě + `HodinyNeverohodne`. */
    @Test
    fun volbaSNeverohodnymiHodinamiPoDetekci() = sCore { adresar ->
        pripravProdukci(adresar) { t ->
            t.provoz(z = 1)
            t.rada(STARSI, 2)
        }
        val o = Otevirac(adresar)
        o.trezor.znacka = Trezor.Nalezeno("cizi")
        val c = o.prod()
        val r = c.rozhodnutiZarizeni.value!!
        assertEquals(DuvodRozhodnuti.JINA_INSTALACE, r.duvod)
        assertEquals(ROK, r.rok)
        o.hodiny.cas = 4_200_000_000L
        val v = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertTrue(Neuplnost.HodinyNeverohodne in v.neuplnost)
        assertTrue(v.vyloucena.all { it.tvrda }, "${v.vyloucena}")
        assertEquals(setOf(1, 2), v.vyloucena.map { it.z }.toSet())
        // posun hodin v rámci téhož roku → úplná volba, předchozí rok měkce
        o.hodiny.cas = 1_800_000_000L + 86_400L * 100
        val v2 = assertIs<VolbaZVysledek.Volba>(c.nactiVolbuZ(r))
        assertTrue(v2.uplne, "${v2.neuplnost}")
        assertFalse(v2.vyloucena.single { it.z == 2 }.tvrda)
    }

    /**
     * op 2: přednost má zápis čekající značky; po jeho úspěchu (běh dál neúplný kvůli stavům řady) další vrácení
     * z registru zopakuje celou detekci a dostupné stavy už se přečtou (neúplnost se nezasekne).
     */
    @Test
    fun poZapisuZnackyRegistrZopakujeDetekci() = sCore { adresar ->
        pripravProdukci(adresar) { it.provoz(trzeb = 2) }
        val o = Otevirac(adresar)
        o.trezor.aliasy[ALIAS_PROD] = Trezor.Nalezeno(true)
        o.trezor.zapisUspeje = false
        o.trezor.stavyVysledek = Trezor.Nedostupny(-7)
        val c = o.prod()
        assertEquals(StavZnacky.CEKA_NEBLOKUJE, c.krok7.znacka)
        assertFalse(c.krok7.uplny)
        o.trezor.zapisUspeje = true
        assertSame(c, o.prod()) // 1. vrácení: jen zápis značky
        assertEquals(StavZnacky.ZAPSANA, c.krok7.znacka)
        assertFalse(c.krok7.uplny)
        val cteniStavu = o.trezor.cteniStavu
        // stavy zase dostupné a s restartem → 2. vrácení zopakuje detekci (ř. 6) a restart zjistí
        o.trezor.stavyVysledek = null
        o.trezor.stavy[PROD] = mutableListOf(StavRady(ROK, 1, 50))
        assertSame(c, o.prod())
        assertTrue(o.trezor.cteniStavu > cteniStavu)
        assertTrue(c.krok7.uplny)
        assertEquals(DuvodRozhodnuti.RESTART_RADY, c.rozhodnutiZarizeni.value?.duvod)
        assertEquals(1, c.udalosti().count { it == "TREZOR_ZNACKA_OBNOVENA|duvod=ALIAS" }, "značka se znovu neobnovuje")
    }
}
