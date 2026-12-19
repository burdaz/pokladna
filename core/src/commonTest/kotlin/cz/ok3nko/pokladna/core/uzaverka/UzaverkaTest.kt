package cz.ok3nko.pokladna.core.uzaverka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.ROK
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.export.CAS_PRIPRAVY
import cz.ok3nko.pokladna.core.export.cisloV
import cz.ok3nko.pokladna.core.export.trzbaV
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import kotlinx.coroutines.test.TestScope
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.seconds

/**
 * Uzávěrka (docs/35 kap. 6, 12): součty proti nezávislému výpočtu v testu, kombinovaná platba, storna včetně vratky bez
 * vazby, propadlá čísla, `Neaktualni`, `OtevrenaRezervace`, lhůty 24/48 h, navázání po sobě, prázdná uzávěrka,
 * `JEN_OVERENI`, přehled dne (hranice dne v Praze i při změně času).
 */
class UzaverkaTest {
    private suspend fun TestScope.jadro(
        adresar: String,
        rezim: RezimDb = RezimDb.PLNY,
        priprava: TestDb.() -> Unit = {},
    ): PokladnaCore {
        pripravDb(adresar, rezim = rezim) { t ->
            t.pokladna()
            t.priprava()
        }
        return Otevirac(adresar).ok(rezim = rezim)
    }

    private fun PokladnaCore.fixtura() = TestDb(driver, EetEnvironment.PLAYGROUND)

    private suspend fun PokladnaCore.navrh() =
        assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(uzaverky.navrh(0.seconds)).hodnota

    private suspend fun PokladnaCore.uzavri(n: NavrhUzaverky, pocatek: Long? = null, konec: Long? = null): Uzaverka {
        val v = uzaverky.uzavri(n, pocatek?.let(::Halere), konec?.let(::Halere))
        return assertIs<UzaverkaVysledek.Ok<Uzaverka>>(v).hodnota
    }

    @Test
    fun souctyOdpovidajiNezavislemuVypoctu() = sCore { adresar ->
        // nezávislý výpočet: seznam (typ, hotově, převodem, stav) – očekávané součty se sčítají v testu
        class T(val typ: String, val hotove: Long, val qr: Long, val stav: StavEet)
        val ocekavane = mutableListOf<T>()
        val c = jadro(adresar) {
            val prodej1 = trzba(celkem = 10_000)
            potvrd(prodej1)
            ocekavane += T("PRODEJ", 10_000, 0, StavEet.POTVRZENA)
            trzba(celkem = 12_000, hotove = 5_000, qr = 7_000) // kombinovaná platba
            ocekavane += T("PRODEJ", 5_000, 7_000, StavEet.CEKA)
            odmitni(trzba(celkem = 4_500))
            ocekavane += T("PRODEJ", 4_500, 0, StavEet.ODMITNUTA)
            storno(prodej1, -2_000)
            ocekavane += T("STORNO", -2_000, 0, StavEet.CEKA)
            // storno vratkou převodem (vazba na prodej, hotovost 0, převod −1 000)
            vloz(
                "trzba",
                stornoSVazbouRadek(prodej1, -1_000) + ("castka_hotove" to "0") + ("castka_qr" to "-1000"),
            )
            ocekavane += T("STORNO", 0, -1_000, StavEet.CEKA)
            stornoBezVazby(-1_500, "JINE_ZARIZENI")
            ocekavane += T("STORNO", -1_500, 0, StavEet.CEKA)
            // dvě propadlá čísla jiného účelu (jedno QR zrušené, jedno nedokončené)
            cisloV(ROK, CAS_PRIPRAVY - 5, UcelCisla.QR, StavCisla.PROPADLO)
            cisloV(ROK, CAS_PRIPRAVY - 4, UcelCisla.QR, StavCisla.PROPADLO)
        }
        val n = c.navrh()
        val s = n.souhrn
        val prodeje = ocekavane.filter { it.typ == "PRODEJ" }
        val storna = ocekavane.filter { it.typ == "STORNO" }
        assertEquals(prodeje.size, s.pocetProdeju)
        assertEquals(storna.size, s.pocetStoren)
        assertEquals(prodeje.sumOf { it.hotove }, s.prodejHotove.hodnota)
        assertEquals(prodeje.sumOf { it.qr }, s.prodejQr.hodnota)
        assertEquals(storna.sumOf { it.hotove }, s.stornoHotove.hodnota)
        assertEquals(storna.sumOf { it.qr }, s.stornoPrevod.hodnota)
        assertEquals(-1_500, s.vratkyBezVazby.hodnota)
        assertEquals(2, s.pocetPropadlych)
        assertEquals(ocekavane.count { it.stav == StavEet.POTVRZENA }, s.eetPotvrzeno)
        assertEquals(ocekavane.count { it.stav == StavEet.CEKA }, s.eetCeka)
        assertEquals(ocekavane.count { it.stav == StavEet.ODMITNUTA }, s.eetOdmitnuto)
        assertEquals(CAS_PRIPRAVY, s.casOd)
        assertEquals(CAS_PRIPRAVY, s.casDo)
        assertEquals(5, n.nepotvrzene.size) // CEKA ×4 + ODMITNUTA
        assertEquals(1, n.nepotvrzene.count { it.stav == StavEet.ODMITNUTA })

        val u = c.uzavri(n, pocatek = 50_000, konec = 70_000)
        assertEquals(s.prodejHotove, u.souhrn.prodejHotove)
        assertEquals(s.prodejQr, u.souhrn.prodejQr)
        assertEquals(s.stornoHotove, u.souhrn.stornoHotove)
        assertEquals(s.stornoPrevod, u.souhrn.stornoPrevod)
        assertEquals(s.vratkyBezVazby, u.souhrn.vratkyBezVazby)
        assertEquals(2, u.souhrn.pocetPropadlych)
        assertEquals(s.eetCeka, u.souhrn.eetCeka)
        assertEquals(CAS_PRIPRAVY, u.vytvoreno)
        assertEquals(s.eetCeka, u.frontaCeka)
        assertEquals(s.eetOdmitnuto, u.frontaOdmitnuto)
        assertEquals(emptySet(), u.blokace)
        // očekávaná hotovost: 50 000 + prodej hotově 19 500 + storno hotově −3 500 = 66 000; konec 70 000 → +4 000
        assertEquals(Halere(4_000), u.rozdilHotovosti)
        val ulozene = assertIs<UzaverkaVysledek.Ok<List<Uzaverka>>>(c.uzaverky.seznam()).hodnota
        assertEquals(u.id, ulozene.single().id)
    }

    @Test
    fun otevrenaRezervaceBraniUzavreni() = sCore { adresar ->
        lateinit var porad: String
        val c = jadro(adresar) {
            trzba(celkem = 1_000)
            porad = rezervace()
        }
        val n = c.navrh()
        assertEquals(UzaverkaVysledek.OtevrenaRezervace(porad), c.uzaverky.uzavri(n, null, null))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM uzaverka"))
    }

    @Test
    fun jineTrzbaDoNezVNavrhuJeNeaktualni() = sCore { adresar ->
        val c = jadro(adresar) { trzba(celkem = 1_000) }
        val n = c.navrh()
        c.fixtura().trzba(celkem = 2_000) // tržba přibyla po návrhu
        assertEquals(UzaverkaVysledek.Neaktualni, c.uzaverky.uzavri(n, null, null))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM uzaverka"))
        // nový návrh obsahuje obě tržby
        assertEquals(2, c.uzavri(c.navrh()).souhrn.pocetProdeju)
        // starý návrh po uzavření: znovu Neaktualni (rozsah už je uzavřený)
        assertEquals(UzaverkaVysledek.Neaktualni, c.uzaverky.uzavri(n, null, null))
    }

    @Test
    fun uzavreniNaNavazujeAPocatekHotovostiJeKonecPredchozi() = sCore { adresar ->
        val c = jadro(adresar) { trzba(celkem = 3_000) }
        val prvni = c.uzavri(c.navrh(), pocatek = 1_000, konec = 4_000)
        assertEquals(1, prvni.souhrn.pocetProdeju)
        assertEquals(Halere(0), prvni.rozdilHotovosti) // 1 000 + 3 000 − 4 000
        c.fixtura().trzba(celkem = 500)
        c.fixtura().trzba(celkem = 700)
        val n = c.navrh()
        assertEquals(Halere(4_000), n.navrhPocatku)
        assertEquals(2, n.souhrn.pocetProdeju) // jen tržby po první uzávěrce
        assertEquals(Halere(1_200), n.souhrn.prodejHotove)
        val druha = c.uzavri(n, pocatek = 4_000, konec = null)
        assertNull(druha.rozdilHotovosti)
        val l = assertIs<UzaverkaVysledek.Ok<List<Uzaverka>>>(c.uzaverky.seznam()).hodnota
        assertEquals(listOf(druha.id, prvni.id), l.map { it.id }) // od nejnovější
        val dalsi = assertIs<UzaverkaVysledek.Ok<List<Uzaverka>>>(c.uzaverky.seznam(predId = druha.id)).hodnota
        assertEquals(listOf(prvni.id), dalsi.map { it.id })
        assertEquals(0L, c.driver.dotazLong("SELECT trzba_po FROM uzaverka WHERE id = ${prvni.id}"))
        assertEquals(
            c.driver.dotazLong("SELECT trzba_do FROM uzaverka WHERE id = ${prvni.id}"),
            c.driver.dotazLong("SELECT trzba_po FROM uzaverka WHERE id = ${druha.id}"),
        )
    }

    @Test
    fun prazdnaUzaverkaJePovolenaIPoSobe() = sCore { adresar ->
        val c = jadro(adresar)
        val a = c.uzavri(c.navrh())
        assertEquals(0, a.souhrn.pocetProdeju + a.souhrn.pocetStoren)
        assertNull(a.souhrn.casOd)
        assertNull(a.souhrn.casDo)
        val b = c.uzavri(c.navrh())
        assertEquals(a.id + 1, b.id)
    }

    @Test
    fun druheUzavreniTehozNavrhuJeNeaktualniIKdyzJePrazdny() = sCore { adresar ->
        val c = jadro(adresar)
        val n = c.navrh()
        c.uzavri(n)
        assertEquals(UzaverkaVysledek.Neaktualni, c.uzaverky.uzavri(n, null, null))
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM uzaverka"))
    }

    @Test
    fun blokaceSeUkladajiAParsujiZpet() = sCore { adresar ->
        val c = jadro(adresar) {
            db.uzaverkaQueries.vlozit(
                cas, 0, 0, null, null, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0,
                "CERT_NEPOUZITELNY,PODPIS", null, null, 1,
            )
        }
        val u = assertIs<UzaverkaVysledek.Ok<List<Uzaverka>>>(c.uzaverky.seznam()).hodnota.single()
        assertEquals(setOf(Blokace.CERT_NEPOUZITELNY, Blokace.PODPIS), u.blokace)
    }

    @Test
    fun propadlaCislaPoPredchoziUzaverce() = sCore { adresar ->
        val c = jadro(adresar) { cisloV(ROK, CAS_PRIPRAVY - 100, UcelCisla.QR, StavCisla.PROPADLO) }
        val prvni = c.uzavri(c.navrh())
        assertEquals(1, prvni.souhrn.pocetPropadlych) // první uzávěrka bere všechna
        // propadlé číslo uzavřené po vzniku první uzávěrky
        c.fixtura().cisloV(ROK, CAS_PRIPRAVY - 1, UcelCisla.QR, StavCisla.PROPADLO) // uzavřeno v čase vzniku uzávěrky
        // číslo uzavřené „v budoucnosti“ (hodiny šly zpět) se nepočítá (uzavren ≤ teď)
        c.fixtura().cisloV(ROK, CAS_PRIPRAVY + 100, UcelCisla.QR, StavCisla.PROPADLO)
        assertEquals(1, c.uzavri(c.navrh()).souhrn.pocetPropadlych)
    }

    @Test
    fun frontaCekaOdmitnutoAPoLhutach24A48Hodin() = sCore { adresar ->
        val hodina = 3_600L
        val c = jadro(adresar) {
            fun cekajici(stari: Long) = trzbaV(cisloV(ROK, CAS_PRIPRAVY - stari), CAS_PRIPRAVY - stari)
            cekajici(1 * hodina)
            cekajici(25 * hodina)
            cekajici(49 * hodina)
            odmitni(cekajici(30 * hodina))
        }
        val u = c.uzavri(c.navrh())
        assertEquals(3, u.frontaCeka)
        assertEquals(1, u.frontaOdmitnuto)
        assertEquals(3, u.frontaPo24h) // 25 h a 49 h čekající + 30 h odmitnutá
        assertEquals(1, u.frontaPo48h)
        assertEquals(3, u.souhrn.eetCeka)
        assertEquals(1, u.souhrn.eetOdmitnuto)
    }

    @Test
    fun neplatnyVstupAJenOvereni() = sCore { adresar ->
        val c = jadro(adresar)
        val n = c.navrh()
        assertEquals(
            UzaverkaVysledek.NeplatnyVstup(listOf("hotovostPocatek")),
            c.uzaverky.uzavri(n, Halere(-1), null),
        )
        assertEquals(UzaverkaVysledek.NeplatnyVstup(listOf("obdobi")), c.uzaverky.prehled(10, 10))
        assertEquals(UzaverkaVysledek.NeplatnyVstup(listOf("limit")), c.uzaverky.seznam(limit = 0))
    }

    /** Výchozí limit doslání se čte z DB: zavřená DB je výsledek, ne výjimka do UI. */
    @Test
    fun navrhNadZavrenouDbJeDbNedostupna() = sCore { adresar ->
        val c = jadro(adresar)
        c.zavri()
        assertIs<UzaverkaVysledek.DbNedostupna>(c.uzaverky.navrh())
        assertIs<UzaverkaVysledek.DbNedostupna>(c.uzaverky.navrh(0.seconds))
    }

    @Test
    fun podleIdVratiUlozenouNeboNull() = sCore { adresar ->
        val c = jadro(adresar) { trzba(celkem = 12_000, hotove = 5_000, qr = 7_000) }
        val u = c.uzavri(c.navrh(), pocatek = 1_000, konec = 6_000)
        val ctena = assertIs<UzaverkaVysledek.Ok<Uzaverka?>>(c.uzaverky.podleId(u.id)).hodnota
        assertEquals(u.id, ctena?.id)
        assertEquals(Halere(7_000), ctena?.souhrn?.prodejQr)
        assertEquals(Halere(0), ctena?.rozdilHotovosti) // QR část do hotovosti nepatří
        assertEquals(UzaverkaVysledek.Ok(null), c.uzaverky.podleId(u.id + 1))
    }

    @OptIn(JenProTesty::class)
    @Test
    fun podleIdVJenOvereniJeJenCteni() = sCore { adresar ->
        val c = jadro(adresar, rezim = RezimDb.JEN_OVERENI)
        assertEquals(UzaverkaVysledek.Ok(null), c.uzaverky.podleId(1))
        assertEquals(UzaverkaVysledek.JenOvereni, c.uzaverky.uzavri(TestovaciTovarny.navrhUzaverky(), null, null))
    }

    @OptIn(JenProTesty::class)
    @Test
    fun navrhZTovarnySkutecneCoreOdmitne() = sCore { adresar ->
        val c = jadro(adresar)
        assertEquals(UzaverkaVysledek.Neaktualni, c.uzaverky.uzavri(TestovaciTovarny.navrhUzaverky(), null, null))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM uzaverka"))
    }

    @OptIn(JenProTesty::class)
    @Test
    fun ocekavanaHotovostOdpovidaRozdilu() {
        val r = Random(40)
        repeat(200) {
            val prodej = r.nextLong(0, 10_000_000)
            val storno = -r.nextLong(0, 1_000_000)
            val pocatek = r.nextLong(0, 1_000_000)
            val konec = r.nextLong(0, 10_000_000)
            val s = TestovaciTovarny.souhrnTrzeb(
                prodejHotove = Halere(prodej),
                prodejQr = Halere(r.nextLong(0, 1_000_000)),
                stornoHotove = Halere(storno),
                stornoPrevod = Halere(-r.nextLong(0, 1_000_000)),
            )
            assertEquals(Halere(pocatek + prodej + storno), s.ocekavanaHotovost(Halere(pocatek)))
            val u = TestovaciTovarny.uzaverka(
                souhrn = s,
                hotovostPocatek = Halere(pocatek),
                hotovostKonec = Halere(konec),
            )
            assertEquals(Halere(konec - (pocatek + prodej + storno)), u.rozdilHotovosti)
        }
    }

    @Test
    fun jenOvereniNeuzavira() = sCore { adresar ->
        val c = jadro(adresar, rezim = RezimDb.JEN_OVERENI)
        assertEquals(UzaverkaVysledek.JenOvereni, c.uzaverky.navrh(0.seconds))
        val nula = Halere(0)
        val souhrn = SouhrnTrzeb(0, 0, nula, nula, nula, nula, nula, 0, 0, 0, 0, null, null)
        val n = NavrhUzaverky(0, 0, 0, souhrn, emptyList(), c.fronta.stav.value, null)
        assertEquals(UzaverkaVysledek.JenOvereni, c.uzaverky.uzavri(n, null, null))
        // přehled je jen čtení
        assertIs<UzaverkaVysledek.Ok<SouhrnTrzeb>>(c.uzaverky.prehled(0, 10))
    }

    @Test
    fun prehledDneMaHranicePulnociVPrazeIPriZmeneCasu() = sCore { adresar ->
        val jaro = 1_798_761_600L + 86_400L * (31 + 28 + 27) // 28. 3. 2027 00:00 UTC (přechod na letní čas)
        val podzim = 1_798_761_600L + 86_400L * 303 // 31. 10. 2027 00:00 UTC (přechod na zimní čas)
        for ((nazev, t0, zacatek) in listOf(
            Triple("jaro", jaro + 43_200, "2027-03-28T00:00:00+01:00"),
            Triple("podzim", podzim + 43_200, "2027-10-31T00:00:00+02:00"),
        )) {
            val zacatekDne = UzaverkyDb.zacatekDne(t0)
            assertEquals(zacatek, PragueTime.format(zacatekDne), nazev)
            assertEquals(zacatekDne, UzaverkyDb.zacatekDne(zacatekDne), nazev)
            // předchozí den začíná taky o půlnoci (23 nebo 25 hodin před tímto)
            assertEquals("T00:00:00", PragueTime.format(UzaverkyDb.zacatekDne(zacatekDne - 1)).substring(10, 19), nazev)
        }
        val c = jadro(adresar)
        // dva dny kolem půlnoci v Praze: 14. 1. 2027 23:30 a 15. 1. 2027 00:10 (+01:00)
        val pulnoc = UzaverkyDb.zacatekDne(CAS_PRIPRAVY)
        val t = c.fixtura()
        t.trzbaV(t.cisloV(ROK, pulnoc - 1_800), pulnoc - 1_800, celkem = 1_000)
        t.trzbaV(t.cisloV(ROK, pulnoc + 600), pulnoc + 600, celkem = 2_000)
        val den = assertIs<UzaverkaVysledek.Ok<SouhrnTrzeb>>(c.uzaverky.prehledDne(CAS_PRIPRAVY)).hodnota
        assertEquals(1, den.pocetProdeju)
        assertEquals(Halere(2_000), den.prodejHotove)
        val predchozi = assertIs<UzaverkaVysledek.Ok<SouhrnTrzeb>>(c.uzaverky.prehledDne(pulnoc - 1)).hodnota
        assertEquals(Halere(1_000), predchozi.prodejHotove)
    }
}
