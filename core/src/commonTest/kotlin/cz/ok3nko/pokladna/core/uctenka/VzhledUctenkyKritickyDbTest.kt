package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.vydani.EvidenceUctenekDb
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb
import kotlinx.coroutines.test.runTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Kritické testy [VzhledUctenkyDb] a čtení vzhledu v [EvidenceUctenekDb] (docs/51 kap. 4.3, 8.4, 9): atomicita
 * uložení i s `text_paticka = NULL`, `JEN_OVERENI`, poškozené hodnoty všech typů, `cistVzhled = false` a čtení vzhledu
 * v témže úseku jako prodejce.
 */
class VzhledUctenkyKritickyDbTest {
    private val uklid = mutableListOf<() -> Unit>()

    @AfterTest
    fun zavri() {
        uklid.asReversed().forEach { it() }
        uklid.clear()
    }

    private fun db() = DbPripravaUctenek.otevri(EetEnvironment.PLAYGROUND, uklid)

    private fun sluzba(p: DbPripravaUctenek, rezim: RezimDb = RezimDb.PLNY) =
        VzhledUctenkyDb(p.zapis, p.t.db, p.brana, rezim, { CAS })

    private fun evidence(p: DbPripravaUctenek, cistVzhled: Boolean = true, hak: (PokladnaDb.() -> Unit)? = null) =
        EvidenceUctenekDb(p.zapis, p.t.db, p.brana, hakPredZapisem = hak, cistVzhled = cistVzhled)

    private fun klic(p: DbPripravaUctenek) =
        p.t.d.radky("SELECT hodnota FROM nastaveni WHERE klic = '${VzhledUctenkyDb.KLIC_KONEC}'", 1)

    private fun paticka(p: DbPripravaUctenek) = p.t.d.radky("SELECT coalesce(text_paticka, '-') FROM prodejce", 1)

    private fun ulozSurove(p: DbPripravaUctenek, hodnota: String) =
        p.t.db.konfiguraceQueries.ulozitNastaveni(VzhledUctenkyDb.KLIC_KONEC, hodnota)

    private suspend fun VzhledUctenkyService.nactiOk() = assertIs<VysledekVzhledu.Ok<VzhledUctenky>>(nacti()).hodnota

    private suspend fun EvidenceUctenek.vydej(t: TrzbaId) =
        assertIs<VysledekUctenky.Ok<Vydani>>(zaznamenejVydani(t, KanalUctenky.PDF, CAS, null)).hodnota

    private suspend fun EvidenceUctenek.nactiOk(t: TrzbaId) = assertIs<VysledekUctenky.Ok<Vydani>>(nacti(t)).hodnota

    private val novy = OdstavecTextu("Nový text", VelikostTextu.S, true, Zarovnani.VPRAVO)

    private fun slova(n: Int) = CharArray(n) { if (it % 9 == 8 && it != n - 1) ' ' else 'a' }.concatToString()

    /** Poškozené hodnoty klíče konce, které se v DB uloží beze změny (bez osamocených surogátů: ty mění driver). */
    private val poskozene: List<Pair<String, String>> = listOf(
        "neznámá verze" to "T2;M0C1:a",
        "prázdná" to "",
        "bez verze" to "M0C1:a",
        "nepovolený znak" to "T1;M0C1:\u202E",
        "emoji" to "T1;M0C2:\uD83D\uDE00",
        "úvodní nula" to "T1;M0C01:a",
        "data za koncem" to "T1;M0C1:ab",
        "neznámý atribut" to "T1;X0C1:a",
        "9 odstavců" to "T1" + ";M0C1:a".repeat(9),
        "17 řádků" to "T1;M0C33:" + List(17) { "a" }.joinToString("\n"),
        "nad 2048" to "T1;M0C1:a" + ";M0C1:a".repeat(400),
        "nenormalizovaný" to "T1;M0C2:a ",
    )

    // ---- atomicita ulozTexty

    @Test
    fun selhaniVynulovaniPatickyZachovaPredchoziKlic() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        ulozSurove(p, "T1;M0C5:Stary")
        p.t.sql("CREATE TRIGGER test_blok_prodejce BEFORE UPDATE ON prodejce BEGIN SELECT RAISE(ABORT, 'test'); END")
        assertIs<VysledekVzhledu.Chyba>(s.ulozTexty(listOf(novy)))
        assertEquals(listOf("T1;M0C5:Stary"), klic(p), "přepsaný klíč se vrátil s transakcí")
        assertEquals(listOf("Stará patička"), paticka(p))
        assertEquals(listOf(OdstavecTextu("Stary")), s.nactiOk().konec)
    }

    @Test
    fun selhaniZapisuKliceNicNezapise() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        p.t.sql(
            "CREATE TRIGGER test_blok_klice BEFORE INSERT ON nastaveni WHEN NEW.klic = 'uctenka.text.konec' " +
                "BEGIN SELECT RAISE(ABORT, 'test'); END",
        )
        assertIs<VysledekVzhledu.Chyba>(s.ulozTexty(listOf(novy)))
        assertEquals(emptyList(), klic(p))
        assertEquals(listOf("Stará patička"), paticka(p), "patička se bez klíče nesmí vynulovat")
        // účtenka dál ukazuje starou patičku jako záložní odstavec (nic se nezměnilo)
        assertEquals(VzhledUctenky(listOf(OdstavecTextu("Stará patička"))), s.nactiOk())
    }

    @Test
    fun uspesneUlozeniPrepiseKlicAVynulujePatickuNaJedenkrat() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        ulozSurove(p, "T1;M0C5:Stary")
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(listOf(novy)))
        assertEquals(listOf(KodekVzhledu.zakodujText(listOf(novy))), klic(p))
        assertEquals(listOf("-"), paticka(p))
        // ostatní údaje prodejce beze změny, `zmeneno` = čas uložení
        assertEquals(
            listOf("$JMENO_PRODEJCE|12345678|Medová 1|∅|∅|∅|∅|$CAS"),
            p.t.d.radky(
                "SELECT jmeno, ico, adresa, provozovna, vychozi_popis, iban, qr_zprava, zmeneno FROM prodejce",
                8,
            ),
        )
    }

    @Test
    fun neplatneUdajeAniLimitNezmeniUlozenyKlicAniPaticku() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        ulozSurove(p, "T1;M0C5:Stary")
        val neplatne = listOf(
            List(9) { OdstavecTextu("a") },
            listOf(OdstavecTextu(slova(201))),
            listOf(OdstavecTextu("a\u202Eb"), OdstavecTextu("c\u0301")),
            List(3) { OdstavecTextu(slova(168), VelikostTextu.S) },
        )
        for (n in neplatne) {
            val v = assertIs<VysledekVzhledu.NeplatneUdaje>(s.ulozTexty(n))
            assertTrue(v.chyby.isNotEmpty())
            assertEquals(listOf("T1;M0C5:Stary"), klic(p))
            assertEquals(listOf("Stará patička"), paticka(p))
        }
        // všechny chyby naráz (znak i kombinující znak v různých odstavcích)
        assertEquals(
            VysledekVzhledu.NeplatneUdaje(listOf(ChybaVzhledu.ZnakMimoSadu(0, 1), ChybaVzhledu.KombinujiciZnak(1, 1))),
            s.ulozTexty(neplatne[2]),
        )
    }

    @Test
    fun ulozeneMaximumSeVratiBezeZmenyVeSluzbeIVUctence() = runTest {
        val p = db()
        val s = sluzba(p)
        val max = List(8) { OdstavecTextu(slova(if (it < 4) 62 else 63), VelikostTextu.S, it % 2 == 0) }
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(max))
        assertEquals(max, s.nactiOk().konec)
        assertEquals(max, evidence(p).vydej(p.trzba()).vzhled.konec)
    }

    // ---- JEN_OVERENI

    @Test
    fun jenOvereniCteAleNicNezapiseANevaliduje() = runTest {
        val p = db()
        p.nastavPaticku("Stará patička")
        ulozSurove(p, "T1;M0C5:Stary")
        val s = sluzba(p, RezimDb.JEN_OVERENI)
        assertEquals(listOf(OdstavecTextu("Stary")), s.nactiOk().konec, "čtení funguje i v režimu ověření")
        for (vstup in listOf(listOf(novy), emptyList(), List(9) { OdstavecTextu("a\u202E") })) {
            assertEquals(VysledekVzhledu.JenOvereni, s.ulozTexty(vstup), "JenOvereni má přednost před validací")
        }
        assertEquals(listOf("T1;M0C5:Stary"), klic(p))
        assertEquals(listOf("Stará patička"), paticka(p))
    }

    // ---- poškozené hodnoty

    @Test
    fun kazdaPoskozenaHodnotaJePrazdnaBezPatickyANezabraniVydani() = runTest {
        for ((nazev, hodnota) in poskozene) {
            val p = db()
            val s = sluzba(p)
            p.nastavPaticku("Stará patička")
            val t = p.trzba()
            ulozSurove(p, hodnota)
            assertEquals(listOf(hodnota), klic(p), "$nazev: driver uložil hodnotu beze změny")
            assertEquals(VzhledUctenky(emptyList(), poskozeno = true), s.nactiOk(), nazev)
            val e = evidence(p)
            val prvni = e.vydej(t)
            assertEquals(VzhledUctenky(emptyList(), poskozeno = true), prvni.vzhled, nazev)
            assertEquals(1, prvni.poradi)
            assertEquals(VzhledUctenky(emptyList(), poskozeno = true), e.nactiOk(t).vzhled, nazev)
            assertEquals(1L, p.t.pocet("vydana_uctenka"), "$nazev: vydání se zapsalo")
            // sestavená účtenka nemá ani starou patičku, ani oddělovač navíc
            val radky = SestaveniUctenky.sestav(prvni, TEXTY).radky
            assertFalse(radky.any { it is Radek.Text && "patička" in it.text }, nazev)
            // nové uložení poškození opraví
            assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(listOf(novy)), nazev)
            assertEquals(VzhledUctenky(listOf(novy)), e.vydej(t).vzhled, nazev)
        }
    }

    @Test
    fun ciselnaHodnotaVTextovemSloupciJePoskozena() = runTest {
        val p = db()
        p.nastavPaticku("Stará patička")
        p.t.sql("INSERT INTO nastaveni (klic, hodnota) VALUES ('uctenka.text.konec', 12)")
        val v = evidence(p).vydej(p.trzba()).vzhled
        assertTrue(v.poskozeno)
        assertEquals(emptyList(), v.konec)
    }

    @Test
    fun vyjimkaPriCteniKliceJePoskozeniNeChybaVydani() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        val t = p.trzba()
        // čtení `nastaveni` selže (tabulka chybí): vzhled = poškozeno, vydání proběhne
        p.t.sql("ALTER TABLE nastaveni RENAME TO nastaveni_test")
        val v = evidence(p).vydej(t)
        assertEquals(VzhledUctenky(emptyList(), poskozeno = true), v.vzhled)
        assertEquals(JMENO_PRODEJCE, v.prodejce.jmeno)
        assertEquals(1L, p.t.pocet("vydana_uctenka"))
        assertEquals(VzhledUctenky(emptyList(), poskozeno = true), s.nactiOk())
    }

    // ---- zkouška (cistVzhled = false)

    @Test
    fun zkouskaNeciZadnyVzhledAniPatickuAniPoskozeni() = runTest {
        val p = db()
        val t = p.trzba()
        val zkouska = evidence(p, cistVzhled = false)
        p.nastavPaticku("Stará patička")
        assertEquals(VzhledUctenky.ZADNY, zkouska.vydej(t).vzhled, "bez klíče: ani záložní patička")
        for ((nazev, hodnota) in poskozene) {
            ulozSurove(p, hodnota)
            val v = zkouska.vydej(t).vzhled
            assertEquals(VzhledUctenky.ZADNY, v, nazev)
            assertFalse(v.poskozeno, nazev)
        }
        p.t.sql("ALTER TABLE nastaveni RENAME TO nastaveni_test")
        assertEquals(VzhledUctenky.ZADNY, zkouska.vydej(t).vzhled, "zkouška klíč vůbec nečte")
        assertEquals(VzhledUctenky.ZADNY, zkouska.nactiOk(t).vzhled)
    }

    // ---- čtení v témže úseku jako prodejce

    @Test
    fun vzhledAProdejceZJednohoCteniPredZapisem() = runTest {
        val p = db()
        p.nastavPaticku("Stará patička")
        val t = p.trzba()
        var hakBezel = false
        // souběžná změna prodejce i konce uvnitř transakce vydání, po přečtení podkladu
        val e = evidence(p) {
            if (!hakBezel) {
                hakBezel = true
                konfiguraceQueries.ulozitNastaveni(VzhledUctenkyDb.KLIC_KONEC, KodekVzhledu.zakodujText(listOf(novy)))
                konfiguraceQueries.ulozitProdejce("Jiné jméno", "12345678", "Medová 1", null, null, null, null, null, 1)
            }
        }
        val prvni = e.vydej(t)
        assertTrue(hakBezel)
        // vydání je jeden konzistentní snímek: staré jméno i stará patička jako záložní odstavec
        assertEquals(JMENO_PRODEJCE, prvni.prodejce.jmeno)
        assertEquals(VzhledUctenky(listOf(OdstavecTextu("Stará patička"))), prvni.vzhled)
        val druhe = e.vydej(t)
        assertEquals("Jiné jméno", druhe.prodejce.jmeno)
        assertEquals(VzhledUctenky(listOf(novy)), druhe.vzhled)
    }

    @Test
    fun prvniUlozeniMeziVydanimiNikdyNeukazeBezKonce() = runTest {
        val p = db()
        val s = sluzba(p)
        p.nastavPaticku("Stará patička")
        val t = p.trzba()
        val e = evidence(p)
        val stara = VzhledUctenky(listOf(OdstavecTextu("Stará patička")))
        assertEquals(stara, e.vydej(t).vzhled)
        assertEquals(VysledekVzhledu.Ok(Unit), s.ulozTexty(listOf(novy)))
        assertEquals(VzhledUctenky(listOf(novy)), e.vydej(t).vzhled)
        assertEquals(VzhledUctenky(listOf(novy)), e.nactiOk(t).vzhled)
        assertEquals(VzhledUctenky(listOf(novy)), s.nactiOk())
    }

    private companion object {
        const val CAS = 1_800_000_000L
    }
}
