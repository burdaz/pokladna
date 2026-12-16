package cz.ok3nko.pokladna.core.export

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import kotlinx.coroutines.test.TestScope
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** Export uzávěrek (docs/35 kap. 7.1, formát) a roční připomenutí exportu (kap. 9). */
class ExportUzaverkyPripominkyTest {
    private suspend fun TestScope.jadro(adresar: String, priprava: TestDb.() -> Unit = {}): PokladnaCore {
        pripravDb(adresar) { t ->
            t.pokladna()
            t.priprava()
        }
        return Otevirac(adresar).ok()
    }

    private suspend fun PokladnaCore.uzavri(pocatek: Long? = null, konec: Long? = null): Uzaverka {
        val n = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(uzaverky.navrh(0.seconds)).hodnota
        return assertIs<UzaverkaVysledek.Ok<Uzaverka>>(
            uzaverky.uzavri(n, pocatek?.let(::Halere), konec?.let(::Halere)),
        ).hodnota
    }

    // --- export uzávěrek ---

    @Test
    fun exportUzaverekMaVlastniHlavickuAFormatCsv() = sCore { adresar ->
        val c = jadro(adresar) { trzba(celkem = 10_000) }
        val prvni = c.uzavri(pocatek = 1_000, konec = 10_500)
        c.fixtura().apply {
            val p = trzba(celkem = 5_000)
            storno(p, -2_345)
        }
        val druha = c.uzavri()
        val cil = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisUzaverky(null, null, cil))
        val tab = parsujCsv(cil.bajty)
        assertEquals(UzaverkyCsv.SLOUPCE, tab.hlavicka)
        val meta = tab.typ("EXPORT").single()["info"]!!
        assertTrue(meta.startsWith("format=pokladna-uzaverky;verze=1;prostredi=PLAYGROUND;"), meta)
        assertTrue(meta.contains(";pocet=2;neutralizace=apostrof"), meta)
        val r = tab.typ("UZAVERKA")
        assertEquals(listOf(prvni.id.toString(), druha.id.toString()), r.map { it["id"] })
        assertEquals("100,00", r[0]["prodej_hotove_kc"])
        assertEquals("10,00", r[0]["hotovost_pocatek_kc"])
        assertEquals("105,00", r[0]["hotovost_konec_kc"])
        assertEquals("-5,00", r[0]["rozdil_hotovosti_kc"]) // 105 − (10 + 100)
        assertEquals("50,00", r[1]["prodej_hotove_kc"])
        assertEquals("-23,45", r[1]["storno_hotove_kc"])
        assertEquals(null, r[1]["rozdil_hotovosti_kc"])
        assertEquals(Csv.cas(CAS_PRIPRAVY), r[0]["vytvoreno"])
        assertEquals("1", r[0]["verze"])
        assertEquals("CERT_NEPOUZITELNY", r[0]["fronta_blokace"]) // fixtura nemá certifikát
    }

    @Test
    fun exportUzaverekPodleObdobiAChyby() = sCore { adresar ->
        val c = jadro(adresar) { trzba(celkem = 1_000) }
        c.uzavri()
        c.fixtura().trzba(celkem = 1_000)
        c.uzavri() // obě mají vytvoreno = CAS_PRIPRAVY (hodiny stojí)
        val cil = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisUzaverky(CAS_PRIPRAVY, CAS_PRIPRAVY + 1, cil))
        assertEquals(2, parsujCsv(cil.bajty).typ("UZAVERKA").size)
        val mimo = SbirkaCile()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisUzaverky(CAS_PRIPRAVY + 1, null, mimo))
        assertEquals(0, parsujCsv(mimo.bajty).typ("UZAVERKA").size)
        assertEquals(ExportVysledek.NeplatneObdobi, c.export.zapisUzaverky(10, 10, cil))
        assertEquals(ExportVysledek.ChybaZapisu, c.export.zapisUzaverky(null, null, SbirkaCile(selze = true)))
        (c.export as ExportDb).limitBajtu = 100
        assertEquals(ExportVysledek.PrilisVelky, c.export.zapisUzaverky(null, null, cil))
    }

    @Test
    fun exportUzaverekVJenOvereniNeni() = sCore { adresar ->
        pripravDb(adresar, rezim = RezimDb.JEN_OVERENI) { it.pokladna() }
        val c = Otevirac(adresar).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(ExportVysledek.JenOvereni, c.export.zapisUzaverky(null, null, SbirkaCile()))
    }

    @Test
    fun nazvySouboruUzaverek() {
        val pg = EetEnvironment.PLAYGROUND
        val t = ExportDb.zacatekRoku(2027)
        assertEquals("pokladna_TEST_uzaverky_20270101_20270131_v1.csv", NazvyExportu.uzaverky(pg, t, t + 31 * 86_400))
        assertEquals(
            "pokladna_PROD_uzaverky_zacatek_dosud_v1.csv",
            NazvyExportu.uzaverky(EetEnvironment.PRODUKCE, null, null),
        )
    }

    // --- roční připomenutí ---

    private fun PokladnaCore.fixtura() = TestDb(driver, EetEnvironment.PLAYGROUND)

    /** Rok [STARSI] se dvěma tržbami: první potvrzená, druhá čeká ([druhaPotvrzena] = obě potvrzené). */
    private fun TestDb.rok2026(druhaPotvrzena: Boolean) {
        potvrd(trzbaV(cisloV(STARSI, T1), T1))
        val druha = trzbaV(cisloV(STARSI, T2), T2)
        if (druhaPotvrzena) potvrd(druha)
    }

    /** Záznam úplného exportu roku [STARSI] podle aktuálního stavu DB (jako po `zalozRocni` + prvním zápisu). */
    private fun TestDb.exportZaznam(potvrzeno: Boolean = false, overeno: Boolean = false) {
        val cisel = pocet("cislo_dokladu", "rok = $STARSI")
        val trzeb = d.dotazLong(
            "SELECT count(*) FROM trzba t JOIN cislo_dokladu c ON c.porad_cis = t.porad_cis WHERE c.rok = $STARSI",
        )
        val udalost = d.dotazLong("SELECT coalesce(max(id), 0) FROM udalost")
        d.exec(
            "INSERT INTO export_dat (rok, verze_formatu, trzba_max, udalost_max, pocet_trzeb, pocet_cisel, " +
                "vytvoreno) VALUES ($STARSI, 1, ${maxId("trzba")}, $udalost, $trzeb, $cisel, $cas)",
        )
        d.exec("UPDATE export_dat SET otisk_sha256 = '${"ab".repeat(32)}' WHERE id = ${maxId("export_dat")}")
        if (potvrzeno) d.exec("UPDATE export_dat SET potvrzeno = $cas WHERE id = ${maxId("export_dat")}")
        if (overeno) d.exec("UPDATE export_dat SET overeno = $cas WHERE id = ${maxId("export_dat")}")
    }

    private suspend fun PokladnaCore.pripominky() =
        assertIs<ExportVysledek.Ok<List<RocniExport>>>(export.pripominky()).hodnota.map { it.rok to it.nepotvrzene }

    private suspend fun produkcni(adresar: String, priprava: TestDb.() -> Unit): Pair<Otevirac, PokladnaCore> {
        val o = Otevirac(adresar)
        return o to o.prodejni(EetEnvironment.PRODUKCE, priprava = priprava)
    }

    @Test
    fun pripominkaJenVProdukciSNepotvrzenymiTrzbami() = sCore { adresar ->
        val (_, c) = produkcni(adresar) {
            rok2026(druhaPotvrzena = false)
            cisloV(2027, CAS_PRIPRAVY) // aktuální rok se nepřipomíná
        }
        assertEquals(listOf(STARSI to 1), c.pripominky())
    }

    @Test
    fun vPlaygrounduSePripominkaNeukazuje() = sCore { adresar ->
        val pg = jadro(adresar) { rok2026(druhaPotvrzena = false) }
        assertEquals(emptyList(), pg.pripominky())
    }

    @Test
    fun potvrzenyNeboOverenyNezastaralyExportPripominkuZrusi() = sCore { adresar ->
        val (_, c) = produkcni(adresar) { rok2026(druhaPotvrzena = true) }
        assertEquals(listOf(STARSI to 0), c.pripominky()) // žádný export
        val t = TestDb(c.driver, EetEnvironment.PRODUKCE)
        t.exportZaznam() // zapsaný, ale nepotvrzený ani neověřený
        assertEquals(listOf(STARSI to 0), c.pripominky())
        c.driver.exec("UPDATE export_dat SET overeno = ${t.cas} WHERE id = ${t.maxId("export_dat")}")
        assertEquals(emptyList(), c.pripominky())
    }

    @Test
    fun potvrzeniSamoZrusiPripominku() = sCore { adresar ->
        val (_, c) = produkcni(adresar) {
            rok2026(druhaPotvrzena = true)
            exportZaznam(potvrzeno = true)
        }
        assertEquals(emptyList(), c.pripominky())
    }

    @Test
    fun zastaralyExportPripominkuNezrusi() = sCore { adresar ->
        val (_, c) = produkcni(adresar) {
            rok2026(druhaPotvrzena = true)
            exportZaznam(potvrzeno = true, overeno = true)
        }
        assertEquals(emptyList(), c.pripominky())
        // nové číslo roku po exportu (zastaralost (c)) → připomenutí se vrátí
        TestDb(c.driver, EetEnvironment.PRODUKCE).cisloV(STARSI, T3)
        assertEquals(listOf(STARSI to 0), c.pripominky())
    }

    @Test
    fun odlozeniOCtrnactDniAVracenaPoUplynuti() = sCore { adresar ->
        val (o, c) = produkcni(adresar) { rok2026(druhaPotvrzena = false) }
        assertEquals(listOf(STARSI to 1), c.pripominky())
        assertEquals(ExportVysledek.Ok(Unit), c.export.odloz(STARSI))
        assertEquals(
            "${CAS_PRIPRAVY + 14 * 86_400}",
            c.driver.dotazString("SELECT hodnota FROM nastaveni WHERE klic = 'pripominka_exportu.$STARSI'"),
        )
        assertEquals(emptyList(), c.pripominky())
        o.hodiny.posun(14 * 86_400L - 1)
        assertEquals(emptyList(), c.pripominky())
        o.hodiny.posun(1)
        assertEquals(listOf(STARSI to 1), c.pripominky())
        assertEquals(ExportVysledek.NeplatneObdobi, c.export.odloz(2025))
    }

    @Test
    fun jenOvereniPripominkyNemaAOdlozeniNeprojde() = sCore { adresar ->
        pripravDb(adresar, rezim = RezimDb.JEN_OVERENI) { it.pokladna() }
        val c = Otevirac(adresar).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(emptyList(), c.pripominky())
        assertEquals(ExportVysledek.JenOvereni, c.export.odloz(STARSI))
    }

    @Test
    fun rokyUkazujiPocetOdlozenychDb() = sCore { adresar ->
        val c = jadro(adresar) { rok2026(druhaPotvrzena = true) }
        val r = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota.single()
        assertEquals(0, r.odlozeneDb)
    }
}
