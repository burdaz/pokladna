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

    /**
     * Očekávaný výsledek podle tabulek docs/27 kap. 3 a docs/45 kap. 3.1 (pořadí: chyba → typ → ID null → cizí ID →
     * nesoulad typu a ID → druh procesu). Povolený provoz nese hodnotu [Provoz].
     */
    @Suppress("CyclomaticComplexMethod") // tabulka rozhodnutí 1:1
    private fun ocekavany(
        ladici: Boolean?,
        id: String?,
        chyba: String?,
        druh: DruhProcesu,
        instalace: InstalaceIos,
        vGrafu: Boolean,
    ): Any = when {
        chyba != null -> DuvodBlokace.CHYBA_CTENI

        ladici == null -> DuvodBlokace.TYP_NEZJISTEN

        id == null -> DuvodBlokace.ID_NEZJISTENO

        id != ID_PRODUKCE && id != ID_LADICI -> DuvodBlokace.CIZI_ID

        ladici && id == ID_PRODUKCE -> DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID

        !ladici && id == ID_LADICI -> DuvodBlokace.VYDANI_BINARKA_LADICI_ID

        druh == DruhProcesu.JINY -> DuvodBlokace.JINY_PROCES

        ladici && druh == DruhProcesu.ZKOUSKA ->
            if (vGrafu) Provoz.ZKUSEBNI else DuvodBlokace.ZKOUSKA_V_LADICI_BINARCE

        ladici -> Provoz.VYVOJ

        instalace == InstalaceIos.SIMULATOR -> DuvodBlokace.PRODUKCE_NA_SIMULATORU

        instalace == InstalaceIos.MAC -> DuvodBlokace.PRODUKCE_NA_MACU

        instalace == InstalaceIos.VYVOJOVA -> DuvodBlokace.VYVOJOVA_INSTALACE

        instalace == InstalaceIos.NEZJISTENO -> DuvodBlokace.INSTALACE_NEZJISTENA

        druh == DruhProcesu.HLAVNI -> Provoz.OSTRY

        else -> Provoz.ZKUSEBNI
    }

    /** Kartézský součin (typ × ID × chyba × druh procesu × instalace) pro obě platformy. */
    private fun vsechnyVstupy(vGrafu: Boolean): List<VstupyPojistky> = listOf(true, false, null).flatMap { ladici ->
        vsechnaId.flatMap { id ->
            listOf(null, "X", "").flatMap { chyba ->
                DruhProcesu.entries.flatMap { druh ->
                    InstalaceIos.entries.map { VstupyPojistky(ladici, id, chyba, druh, it, vGrafu) }
                }
            }
        }
    }

    /** Ověří všechny vstupy proti tabulce a vrátí počty povolených provozů. */
    private fun overTabulku(vGrafu: Boolean): Map<Provoz, Int> {
        val povoleno = mutableListOf<Provoz>()
        val vstupy = vsechnyVstupy(vGrafu)
        assertEquals(3 * vsechnaId.size * 3 * 3 * 6, vstupy.size)
        for (v in vstupy) {
            val stav = OvereneProstredi.vyhodnot(v)
            val popis = "ladici=${v.ladiciBinarka} id=${v.idAplikace} chyba=${v.chybaCteni} druh=${v.druhProcesu} " +
                "instalace=${v.instalace} vGrafu=$vGrafu"
            val typ = when (v.ladiciBinarka) {
                true -> "debug"
                false -> "release"
                null -> "?"
            }
            assertEquals(typ, stav.typBinarky, popis)
            val o = ocekavany(v.ladiciBinarka, v.idAplikace, v.chybaCteni, v.druhProcesu, v.instalace, vGrafu)
            if (o is Provoz) {
                povoleno += o
                val p = assertIs<StavStartu.Povoleno>(stav, popis).overene
                assertEquals(o, p.provoz, popis)
                // PRODUKCE jen v ostrém provozu; zkouška i vývoj mají playground
                val prostredi = if (o == Provoz.OSTRY) EetEnvironment.PRODUKCE else EetEnvironment.PLAYGROUND
                assertEquals(prostredi, p.prostredi, popis)
            } else {
                assertEquals(o, assertIs<StavStartu.Zablokovano>(stav, popis).duvod, popis)
            }
        }
        return povoleno.groupingBy { it }.eachCount()
    }

    /**
     * Invariant (jen bez chyby čtení): vývoj pro všech 6 instalací; vydaná aplikace (ostrý provoz i zkouška) jen
     * s OBCHOD a NEPOUZIVA_SE. Zkouška v grafu (iOS) přidá jen ladicí zkoušku pro všech 6 instalací (docs/56 kap. 3.5).
     */
    @Test
    fun kartezskySoucinOdpovidaTabulce() {
        assertEquals(mapOf(Provoz.VYVOJ to 6, Provoz.OSTRY to 2, Provoz.ZKUSEBNI to 2), overTabulku(vGrafu = false))
        assertEquals(
            mapOf(Provoz.VYVOJ to 6, Provoz.OSTRY to 2, Provoz.ZKUSEBNI to 2 + 6),
            overTabulku(vGrafu = true),
        )
    }

    /** docs/56 kap. 3.5: `zkouskaVGrafu` rozhoduje jen o zkoušce v ladicí binárce, nikde jinde. */
    @Test
    fun zkouskaVGrafuMeniJenZkouskuVLadiciBinarce() {
        val zmenene = vsechnyVstupy(vGrafu = false).zip(vsechnyVstupy(vGrafu = true)).filter { (proces, graf) ->
            OvereneProstredi.vyhodnot(proces).toString() != OvereneProstredi.vyhodnot(graf).toString()
        }
        assertEquals(InstalaceIos.entries.size, zmenene.size)
        for ((proces, graf) in zmenene) {
            assertEquals(DruhProcesu.ZKOUSKA, graf.druhProcesu)
            assertEquals(true to ID_LADICI, graf.ladiciBinarka to graf.idAplikace)
            assertEquals(DuvodBlokace.ZKOUSKA_V_LADICI_BINARCE, blokace(proces))
            assertEquals(Provoz.ZKUSEBNI, assertIs<StavStartu.Povoleno>(OvereneProstredi.vyhodnot(graf)).overene.provoz)
        }
    }

    /** docs/54 kap. 4.3: instalace rozhoduje jen u vydané binárky; P1–P8 mají před P9–P12 přednost. */
    @Test
    fun instalaceBlokujeJenVydanouBinarkuAAzPoOstatnichDuvodech() {
        val blokujici = mapOf(
            InstalaceIos.SIMULATOR to DuvodBlokace.PRODUKCE_NA_SIMULATORU,
            InstalaceIos.MAC to DuvodBlokace.PRODUKCE_NA_MACU,
            InstalaceIos.VYVOJOVA to DuvodBlokace.VYVOJOVA_INSTALACE,
            InstalaceIos.NEZJISTENO to DuvodBlokace.INSTALACE_NEZJISTENA,
        )
        for ((instalace, duvod) in blokujici) {
            fun vstupy(ladici: Boolean?, id: String?, chyba: String? = null, druh: DruhProcesu = DruhProcesu.HLAVNI) =
                VstupyPojistky(ladici, id, chyba, druh, instalace, zkouskaVGrafu = false)
            assertEquals(duvod, blokace(vstupy(false, ID_PRODUKCE)))
            assertEquals(duvod, blokace(vstupy(false, ID_PRODUKCE, druh = DruhProcesu.ZKOUSKA)))
            assertEquals(DuvodBlokace.CHYBA_CTENI, blokace(vstupy(false, ID_PRODUKCE, "X")))
            assertEquals(DuvodBlokace.TYP_NEZJISTEN, blokace(vstupy(null, ID_PRODUKCE)))
            assertEquals(DuvodBlokace.ID_NEZJISTENO, blokace(vstupy(false, null)))
            assertEquals(DuvodBlokace.CIZI_ID, blokace(vstupy(false, "org.fork.pokladna")))
            assertEquals(DuvodBlokace.LADICI_BINARKA_PRODUKCNI_ID, blokace(vstupy(true, ID_PRODUKCE)))
            assertEquals(DuvodBlokace.VYDANI_BINARKA_LADICI_ID, blokace(vstupy(false, ID_LADICI)))
            assertEquals(
                DuvodBlokace.ZKOUSKA_V_LADICI_BINARCE,
                blokace(vstupy(true, ID_LADICI, druh = DruhProcesu.ZKOUSKA)),
            )
            assertEquals(DuvodBlokace.JINY_PROCES, blokace(vstupy(false, ID_PRODUKCE, druh = DruhProcesu.JINY)))
            val vyvoj = assertIs<StavStartu.Povoleno>(OvereneProstredi.vyhodnot(vstupy(true, ID_LADICI)))
            assertEquals(EetEnvironment.PLAYGROUND, vyvoj.overene.prostredi)
        }
    }

    @Test
    fun radkyTabulkyPovoleno() {
        val pg = assertIs<StavStartu.Povoleno>(OvereneProstredi.vyhodnot(VstupyPojistky(true, ID_LADICI)))
        assertEquals(EetEnvironment.PLAYGROUND, pg.overene.prostredi)
        assertEquals(Provoz.VYVOJ, pg.overene.provoz)
        assertTrue(pg.overene.jeLadici)
        assertTrue(pg.overene.jeTest)
        assertFalse(pg.overene.jeZkusebni)
        assertTrue(SestaveniInfo(pg.overene).jeLadici)
        val prod = assertIs<StavStartu.Povoleno>(OvereneProstredi.vyhodnot(VstupyPojistky(false, ID_PRODUKCE)))
        assertEquals(EetEnvironment.PRODUKCE, prod.overene.prostredi)
        assertEquals(Provoz.OSTRY, prod.overene.provoz)
        assertFalse(prod.overene.jeLadici)
        assertFalse(prod.overene.jeTest)
        assertFalse(prod.overene.jeZkusebni)
        assertFalse(SestaveniInfo(prod.overene).jeLadici)
        assertFalse(SestaveniInfo(prod.overene).jeTest)
    }

    /** docs/45 kap. 3.1: zkouška (release, `:zkouska`) = playground bez ladicího chování; nikdy v hlavním procesu. */
    @Test
    fun zkouskaJePlaygroundBezLadiciHoChovani() {
        val z = assertIs<StavStartu.Povoleno>(
            OvereneProstredi.vyhodnot(VstupyPojistky(false, ID_PRODUKCE, druhProcesu = DruhProcesu.ZKOUSKA)),
        ).overene
        assertEquals(Provoz.ZKUSEBNI, z.provoz)
        assertEquals(EetEnvironment.PLAYGROUND, z.prostredi)
        assertFalse(z.jeLadici, "zkouška nezapíná ladicí logy ani diagnostiku")
        assertTrue(z.jeZkusebni)
        assertTrue(z.jeTest)
        val info = SestaveniInfo(z)
        assertFalse(info.jeLadici)
        assertTrue(info.jeZkusebni)
        assertTrue(info.jeTest)
        // hlavní proces nikdy ZKUSEBNI
        for (ladici in listOf(true, false)) {
            val id = if (ladici) ID_LADICI else ID_PRODUKCE
            val p = assertIs<StavStartu.Povoleno>(OvereneProstredi.vyhodnot(VstupyPojistky(ladici, id)))
            assertTrue(p.overene.provoz != Provoz.ZKUSEBNI)
        }
    }

    @Test
    fun zkouskaVLadiciBinarceAJinyProcesJsouBlokace() {
        val ladiciZkouska = VstupyPojistky(true, ID_LADICI, druhProcesu = DruhProcesu.ZKOUSKA)
        assertEquals(DuvodBlokace.ZKOUSKA_V_LADICI_BINARCE, blokace(ladiciZkouska))
        assertEquals("P7", DuvodBlokace.ZKOUSKA_V_LADICI_BINARCE.kod)
        for ((ladici, id) in listOf(true to ID_LADICI, false to ID_PRODUKCE)) {
            assertEquals(DuvodBlokace.JINY_PROCES, blokace(VstupyPojistky(ladici, id, druhProcesu = DruhProcesu.JINY)))
        }
        assertEquals("P8", DuvodBlokace.JINY_PROCES.kod)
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
            listOf("P1", "P2", "P3", "P4", "P5", "P6", "P7", "P8", "P9", "P10", "P11", "P12"),
            DuvodBlokace.entries.map { it.kod },
        )
    }

    @Test
    fun povoleneDbVLadicimSestaveni() {
        val jenPg = setOf(PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY))
        assertEquals(jenPg, overeneProTest(ladici = true).povoleneDb())
    }

    @Test
    fun povoleneDbVOstremProvozuJenProdukce() {
        // vývojářský režim je zrušený: žádné PG/JEN_OVERENI v release
        val jenProdukce = setOf(PovolenaDb(EetEnvironment.PRODUKCE, RezimDb.PLNY))
        assertEquals(jenProdukce, overeneProTest(ladici = false).povoleneDb())
    }

    @Test
    fun povoleneDbVeZkouskeJenPlaygroundPlny() {
        val z = assertIs<StavStartu.Povoleno>(
            OvereneProstredi.vyhodnot(VstupyPojistky(false, ID_PRODUKCE, druhProcesu = DruhProcesu.ZKOUSKA)),
        ).overene
        assertEquals(setOf(PovolenaDb(EetEnvironment.PLAYGROUND, RezimDb.PLNY)), z.povoleneDb())
        // R22: žádná PRODUKCE ve zkoušce
        assertFalse(z.povoleneDb().any { it.prostredi == EetEnvironment.PRODUKCE })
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
            "pojistka: ZABLOKOVANO kod=P5 binarka=debug id=cz.ok3nko.pokladna instalace=NEPOUZIVA_SE",
            radekBlokace(stav, VstupyPojistky(true, ID_PRODUKCE)),
        )
        val vyvojova = StavStartu.Zablokovano(DuvodBlokace.VYVOJOVA_INSTALACE, "release")
        assertEquals(
            "pojistka: ZABLOKOVANO kod=P11 binarka=release id=cz.ok3nko.pokladna instalace=VYVOJOVA",
            radekBlokace(
                vyvojova,
                VstupyPojistky(false, ID_PRODUKCE, null, DruhProcesu.HLAVNI, InstalaceIos.VYVOJOVA, true),
            ),
        )
        val chyba = StavStartu.Zablokovano(DuvodBlokace.CHYBA_CTENI, "?")
        assertEquals(
            "pojistka: ZABLOKOVANO kod=P1 binarka=? id=[nezjisteno] chyba=SecurityException instalace=NEPOUZIVA_SE",
            radekBlokace(chyba, VstupyPojistky(null, null, "SecurityException")),
        )
        assertEquals(
            "pojistka: ZABLOKOVANO kod=P1 binarka=? id=[neplatne, delka 3] chyba=[neplatne, delka 5] " +
                "instalace=NEPOUZIVA_SE",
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
        blokace(VstupyPojistky(ladici, id, chyba))

    private fun blokace(v: VstupyPojistky): DuvodBlokace =
        assertIs<StavStartu.Zablokovano>(OvereneProstredi.vyhodnot(v)).duvod
}
