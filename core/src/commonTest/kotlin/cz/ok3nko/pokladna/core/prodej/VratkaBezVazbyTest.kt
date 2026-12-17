package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.ID_POKL
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.overInvariantRady
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.sDb
import cz.ok3nko.pokladna.core.db.udalosti
import cz.ok3nko.pokladna.core.db.zpravy
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.pocet
import cz.ok3nko.pokladna.core.fronta.pokusy
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.historie.StrankaHistorie
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Vratka bez vazby (docs/38 kap. 6.3, REQ 23): zápis, první pokus, vstup (`PuvodniCislo`), `PRODEJ_V_POKLADNE`,
 * chybové větve sdílené cesty prodeje (nic se nezmění), položky a doplněk, historie a uzávěrka.
 */
class VratkaBezVazbyTest {

    /** Evidence, na kterou odmítnutí nesmí sáhnout: čísla, součet řad, tržby, položky, pokusy. */
    private fun PokladnaCore.evidence(): List<String> = driver.radky(
        "SELECT (SELECT count(*) FROM cislo_dokladu), (SELECT coalesce(sum(posledni), 0) FROM ciselna_rada), " +
            "(SELECT count(*) FROM trzba), (SELECT count(*) FROM polozka), (SELECT count(*) FROM pokus_odeslani)",
        5,
    )

    /** Výsledek [blok] je [ocekavano] a evidence se nezměnila. */
    private suspend fun PokladnaCore.beze(ocekavano: ProdejVysledek<*>, blok: suspend () -> ProdejVysledek<*>) {
        val pred = evidence()
        assertEquals(ocekavano, blok())
        assertEquals(pred, evidence(), "evidence se změnila ($ocekavano)")
    }

    private suspend fun PokladnaCore.vratka(
        castka: Long = 1_000,
        zpusob: ZpusobVraceni = ZpusobVraceni.HOTOVE,
        duvod: DuvodBezVazby = DuvodBezVazby.PRODEJ_NEDOSTUPNY,
        puvodni: String? = null,
    ) = prodej.vratkaBezVazby(h(castka), zpusob, duvod, puvodni)

    // --- zápis ---

    /** Oba důvody a oba způsoby: sloupce, číslo v téže řadě za prodejem (účel STORNO), Data se záporným celkem. */
    @Test
    fun okObaDuvodyAZpusoby() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val p = c.prodej.prodejHotove(emptyList(), h(5_000)).ok()
        o.hodiny.posun(60)
        val v1 = c.vratka(1_234, ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123").ok()
        val v2 = c.vratka(2_000, ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI, "Pokl-2/15#a_b c.d,e:f;g").ok()
        val v3 = c.vratka(300, ZpusobVraceni.PREVOD, DuvodBezVazby.PRODEJ_NEDOSTUPNY).ok()
        val v4 = c.vratka(400, ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI).ok()
        for ((v, castka) in listOf(v1 to -1_234L, v2 to -2_000L, v3 to -300L, v4 to -400L)) {
            assertEquals(TypTrzby.STORNO, v.typ)
            assertEquals(castka, v.celkem.hodnota)
            assertEquals(o.hodiny.cas, v.datTrzby)
            assertEquals(emptyList(), v.varovani)
        }
        assertEquals(
            listOf(
                "STORNO|-1234|-1234|0|∅|PRODEJ_NEDOSTUPNY|2610000123",
                "STORNO|-2000|0|-2000|∅|JINE_ZARIZENI|Pokl-2/15#a_b c.d,e:f;g",
                "STORNO|-300|0|-300|∅|PRODEJ_NEDOSTUPNY|∅",
                "STORNO|-400|-400|0|∅|JINE_ZARIZENI|∅",
            ),
            c.driver.radky(
                "SELECT typ, celk_trzba, castka_hotove, castka_qr, puvodni_trzba_id, duvod_bez_vazby, " +
                    "puvodni_porad_cis FROM trzba WHERE typ = 'STORNO' ORDER BY id",
                7,
            ),
        )
        // téže řada (rok, Z) za prodejem, účel STORNO
        assertEquals("2700000001", p.poradCis)
        assertEquals(
            listOf("2700000002", "2700000003", "2700000004", "2700000005"),
            listOf(v1, v2, v3, v4).map { it.poradCis },
        )
        assertEquals(
            listOf("1|HOTOVE", "2|STORNO", "3|STORNO", "4|STORNO", "5|STORNO"),
            c.driver.radky(
                "SELECT poradi, ucel FROM cislo_dokladu WHERE rok = 2027 AND zarizeni = 0 ORDER BY poradi",
                2,
            ),
        )
        val data = c.driver.dotazString("SELECT data_xml FROM trzba WHERE id = ${v1.id.hodnota}")!!
        assertTrue(data.contains(" celk_trzba=\"-12.34\""), data)
        assertTrue(data.contains(" porad_cis=\"2700000002\""), data)
        assertFalse(data.contains("2610000123"), "číslo původního prodeje do Dat nepatří")
        overInvariantRady(c.driver)
    }

    /** Okamžitý první pokus po vzniku (fake FS): pokus PRODEJ, `prvni_zaslani = 1`, potvrzení. */
    @Test
    fun okamzityPrvniPokus() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        val v = realne {
            c.prodej.vratkaBezVazby(h(1_000), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI, "X-1").ok()
        }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertEquals(listOf("PRIJATO|||1"), c.pokusy())
        assertEquals(
            1L,
            c.pocet("SELECT count(*) FROM pokus_odeslani WHERE spoustec = 'PRODEJ' AND trzba_id = ${v.id.hodnota}"),
        )
    }

    // --- vstup ---

    /** `PuvodniCislo` pro každý důvod (i prázdný řetězec); číslo dokladu se nespotřebuje. */
    @Test
    fun puvodniCisloNeplatne() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        val chyba = ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
        val nedostupny =
            listOf("", "261000012", "26100001234", "26100001x3", " 2610000123", "2610000123 ", "２６１０００01２３")
        for (s in nedostupny) {
            c.beze(chyba) { c.vratka(duvod = DuvodBezVazby.PRODEJ_NEDOSTUPNY, puvodni = s) }
        }
        val jine = listOf("", "x".repeat(26), "a@b", "č1", "a\tb", "a'b", "a+b", "a\u0000b", "a\u00A0b")
        for (s in jine) {
            c.beze(chyba) { c.vratka(duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = s) }
        }
        // formát se nekontroluje proti druhému důvodu: „A-1“ platí jen u JINE_ZARIZENI
        c.beze(chyba) { c.vratka(duvod = DuvodBezVazby.PRODEJ_NEDOSTUPNY, puvodni = "A-1") }
        c.vratka(duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "A-1").ok()
        c.vratka(duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "x".repeat(25)).ok()
        overInvariantRady(c.driver)
    }

    /**
     * Číslo v této DB: vlastní prodej → `PRODEJ_V_POKLADNE` (storno z Historie); propadlé a otevřené QR, storno
     * a vratka → `CISLO_TETO_POKLADNY`. Nic se nezmění.
     */
    @Test
    fun prodejVPokladne() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val p = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        val qr = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        c.prodej.zrusQr(qr.poradCis).ok()
        val s = c.prodej.storno(p.id, h(100), ZpusobVraceni.HOTOVE).ok()
        val v = c.vratka(duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "Cizi-1").ok()
        val otevrena = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        val prodej = ProdejVysledek.StornoNelze(DuvodStorna.PRODEJ_V_POKLADNE, p.id)
        val cislo = ProdejVysledek.StornoNelze(DuvodStorna.CISLO_TETO_POKLADNY)
        val pripady = listOf(p.poradCis to prodej) +
            listOf(qr.poradCis, s.poradCis, v.poradCis, otevrena.poradCis).map { it to cislo }
        for ((porad, ocekavano) in pripady) {
            for (duvod in DuvodBezVazby.entries) {
                c.beze(ocekavano) { c.vratka(duvod = duvod, puvodni = porad) }
            }
        }
        overInvariantRady(c.driver)
    }

    /**
     * Budoucí číslo vlastní řady (rok a Z pokladny, pořadí nad posledním v DB) → `PuvodniCislo` pro oba důvody,
     * i číslo, které by vratka dostala sama (dřív `Chyba` z triggeru). Jiné Z, jiný rok a cizí formát projdou.
     */
    @Test
    fun budouciCisloVlastniRady() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        val chyba = ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)
        for (porad in listOf("2700000002", "2700000003", "2709999999")) {
            for (duvod in DuvodBezVazby.entries) {
                c.beze(chyba) { c.vratka(duvod = duvod, puvodni = porad) }
            }
        }
        // jiné Z, jiný rok (i následující), cizí formát u JINE_ZARIZENI
        c.vratka(duvod = DuvodBezVazby.PRODEJ_NEDOSTUPNY, puvodni = "2710000002").ok()
        c.vratka(duvod = DuvodBezVazby.PRODEJ_NEDOSTUPNY, puvodni = "2600000009").ok()
        c.vratka(duvod = DuvodBezVazby.PRODEJ_NEDOSTUPNY, puvodni = "2800000009").ok()
        c.vratka(duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "27000000099").ok()
        c.vratka(duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "270-000099").ok()
        overInvariantRady(c.driver)
    }

    /**
     * PRODUKCE: maximum řady bere i trezor. Číslo mezi posledním v DB a trezorem (vydala ho ztracená DB) kontrolou
     * vratky projde – zastaví ho až restart řady při přidělení; číslo nad trezorem → `PuvodniCislo` (bez auditu).
     */
    @Test
    fun budouciCisloSTrezorem() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 5))
        val udalosti = c.udalosti()
        c.beze(ProdejVysledek.NeplatnyVstup(ChybaVstupu.PuvodniCislo)) { c.vratka(puvodni = "2710000006") }
        assertEquals(udalosti, c.udalosti(), "odmítnutí vstupu bez auditu")
        c.beze(ProdejVysledek.RestartRady) { c.vratka(puvodni = "2710000005") }
        assertTrue(c.udalosti().any { it.startsWith("RESTART_RADY|zjisteno;rok=2027;z=1;") }, "${c.udalosti()}")
    }

    // --- kontroly sdílené cesty ---

    @Test
    fun neverohodnyCas() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        o.hodiny.cas -= 3_600
        val pred = c.evidence()
        val v = assertIs<ProdejVysledek.NeverohodnyCas>(c.vratka(puvodni = "2610000123"))
        assertEquals(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM, v.duvod)
        assertEquals(pred, c.evidence())
    }

    @Test
    fun zarizeniNeovereno() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.zapisUspeje = false
        val c = o.prod()
        c.beze(ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ZNACKA_NEZAPSANA)) { c.vratka() }
    }

    /** Brána B-2 otevřená fází 5: v PRODUKCI vratka vznikne i bez testovacího háku. */
    @Test
    fun branaB2VProdukciOtevrena() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.branaProdejeOtevrena = false
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val pred = c.pocet("SELECT count(*) FROM trzba WHERE typ = 'STORNO'")
        c.vratka(duvod = DuvodBezVazby.JINE_ZARIZENI, puvodni = "A-1").ok()
        assertEquals(pred + 1, c.pocet("SELECT count(*) FROM trzba WHERE typ = 'STORNO'"))
    }

    /** Restart řady (trezor má vyšší číslo): `RestartRady`, číslo nevznikne; další pokus zastaví rozhodnutí. */
    @Test
    fun restartRady() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 5))
        c.beze(ProdejVysledek.RestartRady) { c.vratka() }
        c.beze(ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.ROZHODNUTI_ZARIZENI)) { c.vratka() }
    }

    @Test
    fun jenOvereni() = sCore { adresar ->
        val o = Otevirac(adresar)
        pripravDb(adresar, rezim = RezimDb.JEN_OVERENI) { t -> t.pokladna(0) }
        val c = o.ok(rezim = RezimDb.JEN_OVERENI)
        c.beze(ProdejVysledek.JenOvereni) { c.vratka(puvodni = "2610000123") }
    }

    @Test
    fun nenakonfigurovano() = sCore { adresar ->
        val c = Otevirac(adresar).ok()
        c.beze(ProdejVysledek.Nenakonfigurovano) { c.vratka() }
    }

    // --- položky a doplněk ---

    @Test
    fun polozkyADoplnek() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val vratka = listOf(pol("Vratka", m = -1000, cena = 2_440, celkem = -2_440))
        val nd = DuvodBezVazby.PRODEJ_NEDOSTUPNY
        val p = c.prodej
        c.beze(ProdejVysledek.NeplatnyVstup(ChybaVstupu.Doplnek)) {
            p.vratkaBezVazby(h(2_400), ZpusobVraceni.PREVOD, nd, null, vratka, Doplnek.Zaokrouhleni)
        }
        c.beze(ProdejVysledek.NeplatnyVstup(ChybaVstupu.Doplnek)) {
            p.vratkaBezVazby(h(2_440), ZpusobVraceni.HOTOVE, nd, null, vratka, Doplnek.Spropitne(h(10)))
        }
        c.beze(ProdejVysledek.NeplatnyVstup(ChybaVstupu.SoucetPolozek)) {
            p.vratkaBezVazby(h(2_000), ZpusobVraceni.HOTOVE, nd, null, vratka)
        }
        for (castka in listOf(0L, -1L, ValidaceProdeje.MAX_CASTKA + 1)) {
            c.beze(ProdejVysledek.NeplatnyVstup(ChybaVstupu.CastkaMimoRozsah)) { c.vratka(castka) }
        }
        val v = p.vratkaBezVazby(h(2_400), ZpusobVraceni.HOTOVE, nd, "2610000001", vratka, Doplnek.Zaokrouhleni).ok()
        assertEquals(
            listOf("Vratka|-1000|-2440", "Zaokrouhlení|1000|40"),
            c.driver.radky(
                "SELECT nazev, mnozstvi_tisicin, cena_celkem FROM polozka WHERE trzba_id = ${v.id.hodnota} " +
                    "ORDER BY poradi",
                3,
            ),
        )
        p.vratkaBezVazby(h(2_440), ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI, polozky = vratka).ok()
        overInvariantRady(c.driver)
    }

    // --- historie a uzávěrka ---

    @Test
    fun historieAUzaverka() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val od = o.hodiny.cas
        val p = c.prodej.prodejHotove(emptyList(), h(5_000)).ok()
        val s = c.prodej.storno(p.id, h(1_000), ZpusobVraceni.HOTOVE).ok()
        o.hodiny.posun(60)
        val v1 = c.vratka(700, ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123").ok()
        val v2 = c.vratka(300, ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI).ok()
        val seznam = assertIs<HistorieVysledek.Ok<StrankaHistorie>>(realne { c.historie.seznam() }).hodnota
        assertEquals(
            listOf(v2.id to true, v1.id to true, s.id to false, p.id to false),
            seznam.polozky.map { it.id to it.bezVazby },
        )
        val d1 = assertIs<HistorieVysledek.Ok<DetailTrzby>>(realne { c.historie.detail(v1.id) }).hodnota
        assertEquals(DuvodBezVazby.PRODEJ_NEDOSTUPNY, d1.duvodBezVazby)
        assertEquals("2610000123", d1.puvodniPoradCis)
        assertNull(d1.puvodni)
        assertNull(d1.zbytekKStornu)
        assertEquals(-700L, d1.radek.celkem.hodnota)
        val d2 = assertIs<HistorieVysledek.Ok<DetailTrzby>>(realne { c.historie.detail(v2.id) }).hodnota
        assertEquals(DuvodBezVazby.JINE_ZARIZENI, d2.duvodBezVazby)
        assertNull(d2.puvodniPoradCis)
        // prodej: vratka bez vazby (jiné číslo) se do zbytku nepočítá
        val dp = assertIs<HistorieVysledek.Ok<DetailTrzby>>(realne { c.historie.detail(p.id) }).hodnota
        assertEquals(4_000L, dp.zbytekKStornu?.hodnota)
        assertEquals(listOf(s.id), dp.storna.map { it.id })
        val u = assertIs<UzaverkaVysledek.Ok<SouhrnTrzeb>>(c.uzaverky.prehled(od, o.hodiny.cas + 1)).hodnota
        assertEquals(-1_000L, u.vratkyBezVazby.hodnota)
        assertEquals(3, u.pocetStoren)
        assertEquals(-1_700L, u.stornoHotove.hodnota)
        assertEquals(-300L, u.stornoPrevod.hodnota)
    }

    // --- validace (čistá) ---

    /** Hranice formátu čísla původního prodeje (jako trigger `trzba_storno`). */
    @Test
    fun hraniceFormatu() {
        val nd = DuvodBezVazby.PRODEJ_NEDOSTUPNY
        val jz = DuvodBezVazby.JINE_ZARIZENI
        assertTrue(ValidaceProdeje.puvodniCisloOk(nd, "0000000000"))
        assertTrue(ValidaceProdeje.puvodniCisloOk(nd, "9999999999"))
        val spatneNd =
            listOf("", "123456789", "12345678901", "123456789a", "12345678 9", "123456789\u0660", "１２３４５６７８９０")
        for (s in spatneNd) assertFalse(ValidaceProdeje.puvodniCisloOk(nd, s), s)
        for (s in listOf("1", "x".repeat(25), "aZ09.,:;/#_ -", " ", "-", "_")) {
            assertTrue(ValidaceProdeje.puvodniCisloOk(jz, s), s)
        }
        val spatneJz =
            listOf("", "x".repeat(26), "a\u0000", "a\n", "ä", "a\u00A0", "a\uD83D\uDE00", "[", "*", "?", "\\")
        for (s in spatneJz + "'") assertFalse(ValidaceProdeje.puvodniCisloOk(jz, s), s)
    }

    /**
     * Rozdílový test proti triggeru `trzba_storno`: pro každý znak ASCII (1–127) a vybrané znaky mimo ASCII rozhodne
     * [ValidaceProdeje.puvodniCisloOk] stejně jako trigger (vložení storna bez vazby přímým SQL).
     */
    @Test
    fun shodaSTriggerem() = sDb { t ->
        val znaky = (1..127).map { it.toChar().toString() } + listOf("č", "\u00A0", "\u0660", "１", "\uD83D\uDE00")
        val kandidati = DuvodBezVazby.entries.flatMap { d ->
            val vzor = if (d == DuvodBezVazby.PRODEJ_NEDOSTUPNY) "123456789" else "Ab"
            val delky = listOf("", "5".repeat(9), "5".repeat(10), "5".repeat(11), "6".repeat(25), "6".repeat(26))
            (znaky.map { vzor + it } + delky).map { d to it }
        }
        for ((duvod, s) in kandidati) {
            val prijato = runCatching { t.stornoBezVazby(-1, duvod.kod, s) }.isSuccess
            assertEquals(prijato, ValidaceProdeje.puvodniCisloOk(duvod, s), "$duvod '${s.map { it.code }}'")
        }
        // NUL jako v produkci: vazbou parametru labelu `vlozit` (v literálu SQL by NUL nešel předat). Hlavní stráž je
        // Kotlin (NUL do DB nepustí). JVM driver předá NUL celé a trigger ho odmítne formátem; nativní driver (iOS,
        // sqlite3_bind_text s délkou −1) řetězec na NUL ořízne – pak se uloží jen platná část bez NUL.
        val sNul = listOf("Ab\u0000", "\u0000", "Ab\u0000x@", "123456789\u0000", "1234567890\u0000", "12345\u000067890")
        for (duvod in DuvodBezVazby.entries) {
            for (s in sNul) {
                val popis = "$duvod '${s.map { it.code }}'"
                assertFalse(ValidaceProdeje.puvodniCisloOk(duvod, s), popis)
                val v = runCatching { t.vratkaParametrem(duvod, s) }
                val e = v.exceptionOrNull()
                if (e != null) {
                    // odmítnutí formátem triggeru, ne jinou chybou (driver, jiná stráž)
                    assertTrue(e.zpravy().contains("puvodni porad_cis neni"), popis)
                } else {
                    val ulozeno = t.db.trzbaQueries.historieDoplnek(v.getOrThrow()).executeAsOne().puvodni_porad_cis
                    assertEquals(s.substringBefore('\u0000'), ulozeno, popis)
                }
            }
        }
        // kontrola, že cesta parametrem jinak projde
        t.vratkaParametrem(DuvodBezVazby.JINE_ZARIZENI, "Ab")
    }

    /** Storno bez vazby přes label `trzbaQueries.vlozit` (hodnoty vázané parametrem jako v `ProdejServiceImpl`). */
    private fun TestDb.vratkaParametrem(duvod: DuvodBezVazby, puvodniPoradCis: String): Long {
        val porad = cislo(UcelCisla.STORNO)
        // last_insert_rowid jen ve stejném spojení: nativní driver mimo transakci čte jiným spojením
        return db.transactionWithResult {
            db.trzbaQueries.vlozit(
                prostredi!!, TypTrzby.STORNO, porad, EIC, 1, ID_POKL, cas, -1, -1, 0,
                dataXml(porad, -1), null, duvod, puvodniPoradCis, cas,
            )
            db.trzbaQueries.vlozenoId().executeAsOne()
        }
    }
}
