package cz.ok3nko.pokladna.prostredi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.RelaceDb
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Rozhodovací tabulka pojistky prostředí (docs/27 kap. 3) a povolené DB (R22). */
class PojistkaProstrediTest {

    private val neplatnaId = listOf(
        "",
        " ",
        "cz.ok3nko.pokladna.debug.test",
        "cz.ok3nko.pokladna.shared.test",
        "cz.ok3nko.pokladna.shared",
        "CZ.OK3NKO.POKLADNA",
        "cz.ok3nko.Pokladna.debug",
        " cz.ok3nko.pokladna",
        "cz.ok3nko.pokladna ",
        "cz.ok3nko.pokladna\n",
        "cz.ok3nko.pokladna\u0000",
        "cz.ok3nko.pokladn\u0430", // cyrilské „а“ (homoglyf)
        "cz.ok3nko.pokladna.debug.",
        "cz.ok3nko.pokladna.release",
        "cz.ok3nko",
        "org.fork.pokladna",
        "org.fork.pokladna.debug",
        "cz.ok3nko.pokladnax",
        "cz.ok3nko.pokladna.debugx",
        "cz.ok3nko.pokladna.DEBUG",
        "cz.ok3nko.pokladna.debug\n",
        "cz.ok3nko.pokladna\t",
        "cz.ok3nko.pokladna ", // pevná mezera
        "cz.ok3nko.pokladna\r\n",
        "xcz.ok3nko.pokladna",
        "cz.ok3nko.pokladna​", // zero-width space
    )

    private val vsechnaId: List<String?> = listOf(ID_PRODUKCE, ID_LADICI, null) + neplatnaId

    /** Očekávaný výsledek podle tabulky kap. 3 (pořadí: chyba → typ → ID null → cizí ID → nesoulad). */
    private fun ocekavany(ladici: Boolean?, id: String?, chyba: String?): Any = when {
        chyba != null -> DuvodBlokace.CHYBA_CTENI
        ladici == null -> DuvodBlokace.TYP_NEZJISTEN
        id == null -> DuvodBlokace.ID_NEZJISTENO
        id != ID_PRODUKCE && id != ID_LADICI -> DuvodBlokace.CIZI_ID
        ladici && id == ID_LADICI -> EetEnvironment.PLAYGROUND
        !ladici && id == ID_PRODUKCE -> EetEnvironment.PRODUKCE
        ladici -> DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID
        else -> DuvodBlokace.VYDANI_BINARKA_LADICI_ID
    }

    @Test
    fun kartezskySoucinOdpovidaTabulce() {
        var pocet = 0
        var povoleno = 0
        for (ladici in listOf(true, false, null)) {
            for (id in vsechnaId) {
                for (chyba in listOf(null, "X", "")) {
                    pocet++
                    val stav = OvereneProstredi.vyhodnot(VstupyPojistky(ladici, id, chyba))
                    val popis = "ladici=$ladici id=$id chyba=$chyba"
                    val typ = when (ladici) {
                        true -> "debug"
                        false -> "release"
                        null -> "?"
                    }
                    assertEquals(typ, stav.typBinarky, popis)
                    when (val o = ocekavany(ladici, id, chyba)) {
                        is EetEnvironment -> {
                            povoleno++
                            assertEquals(o, assertIs<StavStartu.Povoleno>(stav, popis).overene.prostredi, popis)
                        }

                        else -> assertEquals(o, assertIs<StavStartu.Zablokovano>(stav, popis).duvod, popis)
                    }
                }
            }
        }
        // invariant: Povoleno ⇔ ř. 1 nebo 2 (jen bez chyby čtení)
        assertEquals(2, povoleno)
        assertEquals(3 * vsechnaId.size * 3, pocet)
    }

    @Test
    fun radky1a2Povoleno() {
        val pg = assertIs<StavStartu.Povoleno>(OvereneProstredi.vyhodnot(VstupyPojistky(true, ID_LADICI)))
        assertEquals(EetEnvironment.PLAYGROUND, pg.overene.prostredi)
        assertTrue(pg.overene.jeLadici)
        assertTrue(SestaveniInfo(pg.overene).jeLadici)
        val prod = assertIs<StavStartu.Povoleno>(OvereneProstredi.vyhodnot(VstupyPojistky(false, ID_PRODUKCE)))
        assertEquals(EetEnvironment.PRODUKCE, prod.overene.prostredi)
        assertFalse(prod.overene.jeLadici)
        assertFalse(SestaveniInfo(prod.overene).jeLadici)
    }

    @Test
    fun nesouladTypuAId() {
        assertEquals(blokace(true, ID_PRODUKCE), DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID)
        assertEquals(blokace(false, ID_LADICI), DuvodBlokace.VYDANI_BINARKA_LADICI_ID)
        assertEquals("P5", DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID.kod)
        assertEquals("P6", DuvodBlokace.VYDANI_BINARKA_LADICI_ID.kod)
    }

    @Test
    fun chybaCteniMaPrednostIPriShode() {
        assertEquals(DuvodBlokace.CHYBA_CTENI, blokace(true, ID_LADICI, "SecurityException"))
        assertEquals(DuvodBlokace.CHYBA_CTENI, blokace(false, ID_PRODUKCE, "X"))
    }

    @Test
    fun kodyDuvoduJsouJedinecneAStabilni() {
        assertEquals(
            listOf("P1", "P2", "P3", "P4", "P5", "P6"),
            DuvodBlokace.entries.map { it.kod },
        )
    }

    @Test
    fun povoleneDbVLadicimSestaveni() {
        val overene = overeneProTest(ladici = true)
        val jenPg = setOf(PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY))
        assertEquals(jenPg, overene.povoleneDb(vyvojarskyRezim = false))
        // vývojářský režim se v debug ignoruje: nikdy PRODUKCE ani JEN_OVERENI
        assertEquals(jenPg, overene.povoleneDb(vyvojarskyRezim = true))
    }

    @Test
    fun povoleneDbVRelease() {
        val overene = overeneProTest(ladici = false)
        assertEquals(setOf(PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY)), overene.povoleneDb(false))
        val sRezimem = overene.povoleneDb(vyvojarskyRezim = true)
        assertEquals(
            setOf(
                PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY),
                PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI),
            ),
            sRezimem,
        )
        // R22: playground v release nikdy PLNY
        assertFalse(PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY) in sRezimem)
    }

    @Test
    fun sanitizaceIdVLogu() {
        assertEquals(ID_PRODUKCE, sanitizuj(ID_PRODUKCE))
        assertEquals("[nezjisteno]", sanitizuj(null))
        assertEquals("[neplatne, delka 0]", sanitizuj(""))
        assertEquals("[neplatne, delka 19]", sanitizuj("cz.ok3nko.pokladna\u0000"))
        assertEquals("[neplatne, delka 18]", sanitizuj("cz.ok3nko.pokladn\u0430"))
        assertEquals("[neplatne, delka 4]", sanitizuj("a/b "))
        assertEquals("[neplatne, delka 101]", sanitizuj("a".repeat(101)))
        assertEquals("a".repeat(100), sanitizuj("a".repeat(100)))
    }

    @Test
    fun sanitizaceBraniInjekciNovychRadkuANeAscii() {
        val nebezpecne = listOf(
            "cz.ok3nko.pokladna\npojistka: POVOLENO kod=OK",
            "a\r\nb",
            "řetězec",
            "‮cz.ok3nko.pokladna", // bidi override
            "a".repeat(10_000),
            "😀",
        )
        for (n in nebezpecne) {
            assertEquals("[neplatne, delka ${n.length}]", sanitizuj(n))
            val stav = StavStartu.Zablokovano(DuvodBlokace.CIZI_ID, "debug")
            val radek = radekBlokace(stav, VstupyPojistky(true, n, n))
            assertEquals(1, radek.lines().size, "řádek musí zůstat jeden")
            assertTrue(radek.all { it.code in 0x20..0x7E }, "jen tisknutelné ASCII: $radek")
            assertTrue(radek.length < 200, radek)
        }
    }

    @Test
    fun radekBlokace() {
        val stav = StavStartu.Zablokovano(DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID, "debug")
        assertEquals(
            "pojistka: ZABLOKOVANO kod=P5 binarka=debug id=cz.ok3nko.pokladna",
            radekBlokace(stav, VstupyPojistky(true, ID_PRODUKCE)),
        )
        val chyba = StavStartu.Zablokovano(DuvodBlokace.CHYBA_CTENI, "?")
        assertEquals(
            "pojistka: ZABLOKOVANO kod=P1 binarka=? id=[nezjisteno] chyba=SecurityException",
            radekBlokace(chyba, VstupyPojistky(null, null, "SecurityException")),
        )
        assertEquals(
            "pojistka: ZABLOKOVANO kod=P1 binarka=? id=[neplatne, delka 3] chyba=[neplatne, delka 5]",
            radekBlokace(chyba, VstupyPojistky(null, "a b", "x:/y\n")),
        )
    }

    @Test
    fun zablokovanoGrafNemaPlatformniSluzbyAniRelaci() {
        for (duvod in DuvodBlokace.entries) {
            val app = koinApplication { modules(modulyGrafu(StavStartu.Zablokovano(duvod, "?"))) }
            try {
                assertNull(app.koin.getOrNull<ZarizeniTrezor>(), "trezor v Zablokovano: $duvod")
                assertNull(app.koin.getOrNull<Hodiny>(), "hodiny v Zablokovano: $duvod")
                assertNull(app.koin.getOrNull<PlanovacOdesilani>(), "plánovač v Zablokovano: $duvod")
                assertNull(app.koin.getOrNull<RelacePokladny>(), "relace v Zablokovano: $duvod")
                assertNull(app.koin.getOrNull<RelaceDb>(), "RelaceDb v Zablokovano: $duvod")
            } finally {
                app.close()
            }
        }
    }

    private fun blokace(ladici: Boolean?, id: String?, chyba: String? = null): DuvodBlokace =
        assertIs<StavStartu.Zablokovano>(OvereneProstredi.vyhodnot(VstupyPojistky(ladici, id, chyba))).duvod
}
