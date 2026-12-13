package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Příznak a odložení (docs/22 kap. 6.1–6.3, 11 `PoskozeniTest`); invariant „nic se nesmaže“ všude. */
class OdkladaniTest {
    private val p = parametry()
    private val s = p.soubor
    private val nazev = s.nazev
    private val cas = 1_800_000_000L

    private fun odkladani(adresar: String, k: Int = 0): Pair<Odkladani, PoruchoveUpravy> {
        val u = PoruchoveUpravy(platforma.uloziste(adresar).upravy, k)
        return Odkladani(u, s, { cas }) to u
    }

    /** `.db`, `-wal`, `-shm`, `-journal` s náhodným obsahem (bajtová shoda po přesunu). */
    private fun soubory(adresar: String): Map<String, ByteArray> {
        val m = mapOf(
            nazev to deterministickeBajty(8192, 1),
            "$nazev-wal" to Random(2).nextBytes(4096),
            "$nazev-shm" to Random(3).nextBytes(32768),
            "$nazev-journal" to Random(4).nextBytes(512),
        )
        m.forEach { (n, b) -> platforma.zapis(cesta(adresar, n), b) }
        return m
    }

    @Test
    fun odlozeniPresuneVseBajtoveShodne() = vAdresari { adresar ->
        val puvodni = soubory(adresar)
        val pred = otiskyAdresare(adresar)
        val (o, _) = odkladani(adresar)
        val (t, hotovo) = o.odloz(DuvodPoskozeni.HLAVICKA, null)
        assertTrue(hotovo)
        assertEquals("$nazev.poskozena-$cas", t)
        puvodni.forEach { (n, b) -> assertContentEquals(b, platforma.cti(cesta(adresar, t + n.removePrefix(nazev)))) }
        assertEquals(setOf(t, "$t-wal", "$t-shm", "$t-journal"), platforma.vypis(adresar))
        assertEquals(listOf(t), o.odlozene())
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
    }

    /** Kolize: T i jen T-wal obsazené → `-2`, `-3`. */
    @Test
    fun kolizeDostaneDalsiPoradi() = vAdresari { adresar ->
        platforma.zapis(cesta(adresar, "$nazev.poskozena-$cas"), byteArrayOf(1))
        platforma.zapis(cesta(adresar, "$nazev.poskozena-$cas-2-wal"), byteArrayOf(2))
        soubory(adresar)
        val pred = otiskyAdresare(adresar)
        val (t, hotovo) = odkladani(adresar).first.odloz(DuvodPoskozeni.KONTROLA, null)
        assertTrue(hotovo)
        assertEquals("$nazev.poskozena-$cas-3", t)
        overNicSeNesmazalo(pred, otiskyAdresare(adresar))
        assertEquals(listOf("$nazev.poskozena-$cas", "$nazev.poskozena-$cas-2", t), odkladani(adresar).first.odlozene())
    }

    /** Porucha na k-té operaci → další běh dokončí se stejným T; nic se neztratí (bz pož. 1). */
    @Test
    fun poruchaNaKazdeOperaciSeDokonci() {
        var k = 1
        while (true) {
            var konec = false
            vAdresari { adresar ->
                val puvodni = soubory(adresar)
                val pred = otiskyAdresare(adresar)
                val (o, u) = odkladani(adresar, k)
                val (t, hotovo) = o.odloz(DuvodPoskozeni.SQLITE_CORRUPT, null)
                if (u.operaci < k) {
                    konec = true // porucha už nenastala
                    return@vAdresari
                }
                assertFalse(hotovo, "k=$k")
                overNicSeNesmazalo(pred, otiskyAdresare(adresar))
                // další běh: příznak rozhodne
                val (o2, _) = odkladani(adresar)
                val prz = o2.nactiPriznak()
                val (t2, hotovo2) = if (prz?.stav == StavPriznaku.ODKLADANI) {
                    o2.odloz(prz.duvod, prz).also { r -> assertEquals(t, r.first, "k=$k: jiný cíl") }
                } else if (prz == null && !platforma.existuje(cesta(adresar, nazev))) {
                    t to true // selhal až fsync po smazání příznaku: přesun je hotový
                } else {
                    // příznak ODKLADANI se nezapsal → nic se nepřesunulo
                    assertTrue(platforma.existuje(cesta(adresar, nazev)), "k=$k")
                    o2.odloz(DuvodPoskozeni.SQLITE_CORRUPT, prz)
                }
                assertTrue(hotovo2, "k=$k")
                assertNull(o2.nactiPriznak(), "k=$k")
                puvodni.forEach { (n, b) ->
                    assertContentEquals(
                        b,
                        platforma.cti(
                            cesta(
                                adresar,
                                t2 + n.removePrefix(nazev),
                            ),
                        ),
                        "k=$k $n",
                    )
                }
                overNicSeNesmazalo(pred, otiskyAdresare(adresar))
            }
            if (konec) break
            k++
        }
        assertTrue(k > 5, "málo operací: $k")
    }

    @Test
    fun priznakFormatAParser() {
        val prz = Priznak(StavPriznaku.ODKLADANI, cas, 2, DuvodPoskozeni.KONTROLA, cas + 1)
        assertEquals("v1;stav=ODKLADANI;cil=$cas-2;duvod=KONTROLA;cas=${cas + 1}", prz.text())
        assertEquals(prz, Priznak.parse(prz.bajty()))
        for (spatny in listOf(
            "", "v2;stav=ZJISTENO;cil=1;duvod=KONTROLA;cas=1", "v1;stav=JINY;cil=1;duvod=KONTROLA;cas=1",
            "v1;stav=ZJISTENO;cil=../x;duvod=KONTROLA;cas=1", "v1;stav=ZJISTENO;cil=1;duvod=NEZNAMY;cas=1",
            "v1;stav=ZJISTENO;cil=1-0;duvod=KONTROLA;cas=1", "v1;stav=ZJISTENO;cil=1234567890123;duvod=KONTROLA;cas=1",
            "v1;stav=ZJISTENO;cil=1;duvod=KONTROLA;cas=1\n",
            "v1;stav=ZJISTENO;cil=1;duvod=KONTROLA;cas=1" + " ".repeat(300),
        )) {
            assertNull(Priznak.parse(spatny.encodeToByteArray()), spatny)
        }
    }

    /** Vadný nebo dlouhý příznak = ZJISTENO s důvodem PRIZNAK; ODKLADANI se na ZJISTENO nepřepíše. */
    @Test
    fun vadnyPriznakAZjisteno() = vAdresari { adresar ->
        val (o, _) = odkladani(adresar)
        platforma.zapis(cesta(adresar, s.priznak.nazev), ByteArray(300) { 'a'.code.toByte() })
        val prz = assertNotNull(o.nactiPriznak())
        assertEquals(StavPriznaku.ZJISTENO, prz.stav)
        assertEquals(DuvodPoskozeni.PRIZNAK, prz.duvod)
        // ZJISTENO se zapíše jen tam, kde příznak není
        val odkladaci = Priznak(StavPriznaku.ODKLADANI, 5, 1, DuvodPoskozeni.HLAVICKA, 5)
        platforma.zapis(cesta(adresar, s.priznak.nazev), odkladaci.bajty())
        o.zapisZjisteno(DuvodPoskozeni.SQLITE_CORRUPT)
        assertEquals(odkladaci, o.nactiPriznak())
    }

    /** Pád při zápisu příznaku (`.tmp` zůstal, příznak ne) → žádný příznak, zdravá DB se neodloží. */
    @Test
    fun zbylyTmpNeniPriznak() = vAdresari { adresar ->
        platforma.zapis(cesta(adresar, s.priznakTmp.nazev), ByteArray(0))
        val (o, _) = odkladani(adresar)
        assertNull(o.nactiPriznak())
        o.zapisZjisteno(DuvodPoskozeni.KONTROLA) // zbylý .tmp se smaže a zapíše znovu
        assertEquals(StavPriznaku.ZJISTENO, o.nactiPriznak()?.stav)
        assertFalse(platforma.existuje(cesta(adresar, s.priznakTmp.nazev)))
    }

    @Test
    fun presunNikdyNeprepise() = vAdresari { adresar ->
        val u = platforma.uloziste(adresar).upravy
        platforma.zapis(cesta(adresar, nazev), byteArrayOf(1))
        platforma.zapis(cesta(adresar, s.odlozeny(cas, 1).nazev), byteArrayOf(2))
        assertFailsWith<ChybaSouboruException> { u.presun(s.db, s.odlozeny(cas, 1)) }
        assertContentEquals(byteArrayOf(2), platforma.cti(cesta(adresar, s.odlozeny(cas, 1).nazev)))
        assertContentEquals(byteArrayOf(1), platforma.cti(cesta(adresar, nazev)))
        assertFalse(u.presun(s.snimek(1, 1), s.snimek(1, 2)))
    }

    /** Výpis odložených: kotvený regex, jen toto prostředí, i osiřelý T-wal. */
    /** Bz (ověření oprav 2b): každý typovaný název má tvar `pokladna-<p>.…` bez `/` a bez `..`. */
    @Test
    fun nazevSouboruJenVAdresariDb() {
        val spatne = listOf(
            "../x",
            "pokladna-playground.db/../x",
            "pokladna-playground..db",
            "pokladna-playground.db.poskozena-1/x",
            "pokladna-jine.db",
            "x/pokladna-playground.db",
            "pokladna-playground.",
            "pokladna-playground.db ",
            "",
        )
        for (n in spatne) {
            assertFailsWith<IllegalArgumentException>(n) { NazevSouboru.Odlozeny.zeSouboruDb(n, 1, 1) }
            assertFailsWith<IllegalArgumentException>(n) { NazevSouboru.Db.zeSouboruDb(n) }
            assertFailsWith<IllegalArgumentException>(n) { NazevSouboru.Pomocny.zeSouboruDb(n) }
            assertFailsWith<IllegalArgumentException>(n) { NazevSouboru.Snimek.zeSouboruDb(n, 1, 1) }
        }
        // všechny názvy ze SouborDb tvar splňují
        for (sd in listOf(s, SouborDb(EetEnvironment.PRODUKCE))) {
            val vse = sd.sPomocnymi(sd.db) + sd.sPomocnymi(sd.odlozeny(SouborDb.MAX_CAS, SouborDb.MAX_N)) +
                sd.snimek(Long.MAX_VALUE, SouborDb.MAX_N) + sd.snimekTmp(1, 2) + sd.priznak + sd.priznakTmp
            assertEquals(12, vse.size)
        }
    }

    @Test
    fun vypisOdlozenych() {
        val v = listOf(
            "$nazev.poskozena-12", "$nazev.poskozena-12-wal", "$nazev.poskozena-13-2-shm", "$nazev.poskozena-14-wal",
            "pokladna-produkce.db.poskozena-15", "$nazev.poskozena-x", "x$nazev.poskozena-16",
            "$nazev.poskozena-17.bak",
            "$nazev.poskozena-1234567890123",
        )
        assertEquals(
            listOf("$nazev.poskozena-12", "$nazev.poskozena-13-2", "$nazev.poskozena-14"),
            s.odlozeneZVypisu(v).map { it.nazev },
        )
    }
}
