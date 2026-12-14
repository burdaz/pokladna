@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.EetSigner
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.model.TrzbaHlavicka
import cz.ok3nko.eet.odesilani.EetPriprava
import cz.ok3nko.eet.odesilani.Priprava
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.ChybaVstupu
import cz.ok3nko.pokladna.core.prodej.DataTrzby
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.DuvodStorna
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.prodej.ValidaceProdeje
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Doplňkové testy PR 5a (tester): `<v4:Data>` neměnná, NonCancellable u QR a storna, storno (okraje, P3 A),
 * QR (přechod roku, po pádu, N3), `JEN_OVERENI`, fail-closed bez `db_info`, poškození, částky v haléřích.
 */
class ProdejDoplnekTest {

    private fun data(c: cz.ok3nko.pokladna.core.PokladnaCore, id: TrzbaId): String =
        assertNotNull(c.driver.dotazString("SELECT data_xml FROM trzba WHERE id = ${id.hodnota}"))

    private val signer = object : EetSigner {
        override val certificateDer = ByteArray(10)
        override fun sign(data: ByteArray) = ByteArray(256)
    }

    // --- <v4:Data> neměnná (CLAUDE.md, EET; docs/25 kap. 5.6) ---

    /**
     * Data se serializují jednou: změna konfigurace, hodin, storno ani oprava způsobu platby uložená Data
     * nezmění; přímý UPDATE `data_xml` (i v zápisové transakci) odmítne trigger. Opakované zaslání projde
     * `priprav` se stejnými Daty (`prvni_zaslani=false`).
     */
    @Test
    fun dataTrzbyNemenna() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val t = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val puvodni = data(c, t.id)
        val pokladna = cz.ok3nko.pokladna.core.model.Pokladna(EIC, 1, ID_POKL, 0, 2000)
        assertEquals(DataTrzby.sestav(pokladna, t.poradCis, t.datTrzby, 4_500), puvodni)
        c.zapis.zapis { konfiguraceQueries.upravitPokladnu("CZ1212121218", 7, "jina-pokl", 3000, o.hodiny.cas) }
        o.hodiny.posun(3_600)
        val s = c.prodej.storno(t.id, h(4_500), ZpusobVraceni.PREVOD).ok()
        assertEquals(puvodni, data(c, t.id), "Data původní tržby beze změny")
        // storno nese aktuální konfiguraci, původní tržba ne
        val ds = data(c, s.id)
        assertTrue(ds.contains("id_pokl=\"jina-pokl\"") && ds.contains("eic_popl=\"CZ1212121218\""), ds)
        assertTrue(puvodni.contains("id_pokl=\"$ID_POKL\""))
        // přímý zápis do Dat, i se zachováním shody se sloupci
        val e = assertFailsWith<Exception> {
            c.zapis.zapis {
                c.driver.execute(null, "UPDATE trzba SET data_xml = data_xml || '' WHERE id = ${t.id.hodnota}", 0)
            }
        }
        assertTrue(e.zpravy().contains("data trzby jsou nemenna"), e.zpravy())
        assertEquals(puvodni, data(c, t.id))
        for (hl in listOf(TrzbaHlavicka.prvni(o.hodiny.cas, null), TrzbaHlavicka.opakovani(o.hodiny.cas, null))) {
            assertIs<Priprava.Ok>(EetPriprava.priprav(EetEnvironment.PLAYGROUND, signer, hl, puvodni), "$hl")
        }
        overInvariantRady(c.driver)
    }

    /** QR: Data vznikají až při Zaplaceno z aktuální konfigurace a času (rezervace Data nenese). */
    @Test
    fun zaplaceniPouzijeAktualniKonfiguraci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        c.zapis.zapis { konfiguraceQueries.upravitPokladnu(EIC, 2, "po-zmene", 2000, o.hodiny.cas) }
        o.hodiny.posun(120)
        val t = c.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0)).ok()
        val d = data(c, t.id)
        assertTrue(d.contains("id_pokl=\"po-zmene\"") && d.contains("id_jednotky=\"2\""), d)
        assertTrue(d.contains("dat_trzby=\"${EetFormat.dateTime(o.hodiny.cas)}\""), d)
        overInvariantRady(c.driver)
    }

    // --- NonCancellable (oponent 1, docs/25 kap. 3.2) ---

    /**
     * Zrušení volajícího během Zaplaceno → tržba vznikne, rezervace je `POUZITO`, krok po commitu proběhl
     * (snímek rezervací běhu, `NedokoncenaQr`), výsledek je dohledatelný přes `posledniTrzba`.
     */
    @Test
    fun zruseniBehemZaplaceni() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        assertTrue(r.poradCis in c.rezervaceTohotoBehu.load())
        val (uvnitr, pust) = zdrzData(c)
        var vysledek: ProdejVysledek<*>? = null
        val job = launch(Dispatchers.Default) { vysledek = c.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0)) }
        cekejNa { uvnitr.load() }
        job.cancel()
        pust.store(true)
        realne { job.join() }
        assertTrue(job.isCancelled)
        assertNull(vysledek)
        assertEquals(listOf("POUZITO"), c.driver.radky("SELECT stav FROM cislo_dokladu", 1))
        assertEquals(r.poradCis, c.prodej.posledniTrzba().ok()?.poradCis)
        assertNull(c.prodej.otevrenaRezervace().ok())
        assertTrue(r.poradCis !in c.rezervaceTohotoBehu.load(), "krok po commitu proběhl")
        assertTrue(c.upozorneni.value.none { it is UpozorneniPriOtevreni.NedokoncenaQr })
        overInvariantRady(c.driver)
    }

    /** Zrušení během storna v PRODUKCI → storno existuje, stav řady se po commitu zapíše do trezoru. */
    @Test
    fun zruseniBehemStornaVProdukci() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val p = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val (uvnitr, pust) = zdrzData(c)
        val job = launch(Dispatchers.Default) { c.prodej.storno(p.id, h(4_500), ZpusobVraceni.HOTOVE) }
        cekejNa { uvnitr.load() }
        job.cancel()
        pust.store(true)
        realne { job.join() }
        val s = assertNotNull(c.prodej.posledniTrzba().ok())
        assertEquals("2710000002", s.poradCis)
        assertEquals(
            listOf("STORNO|-4500|${p.id.hodnota}"),
            c.driver.radky("SELECT typ, celk_trzba, puvodni_trzba_id FROM trzba WHERE id = ${s.id.hodnota}", 3),
        )
        realne { c.stavRady.dokonci() }
        cekejNa { o.trezor.stavy[PROD]?.toList()?.contains(StavRady(2027, 1, 2)) == true }
        overInvariantRady(c.driver)
    }

    /** `sestavData` stojí, dokud ho test nepustí (transakce je rozběhnutá na dispečeru). */
    private fun zdrzData(c: cz.ok3nko.pokladna.core.PokladnaCore): Pair<AtomicBoolean, AtomicBoolean> {
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        c.sestavData = { p, porad, t, celk ->
            uvnitr.store(true)
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // transakce stojí, dokud test volajícího nezruší
            }
            DataTrzby.sestav(p, porad, t, celk)
        }
        return uvnitr to pust
    }

    // --- storno (docs/25 kap. 5.5) ---

    /** Okraje vstupu storna: částka mimo rozsah, součet položek, zaokrouhlení bez položek, kladné položky. */
    @Test
    fun stornoOkrajeVstupu() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val p = c.prodej.prodejHotove(listOf(pol(cena = 10_000)), h(10_000)).ok()
        fun chyba(v: ProdejVysledek<*>) = assertIs<ProdejVysledek.NeplatnyVstup>(v, "$v").chyba
        assertEquals(ChybaVstupu.CastkaMimoRozsah, chyba(c.prodej.storno(p.id, h(-100), ZpusobVraceni.HOTOVE)))
        assertEquals(
            ChybaVstupu.CastkaMimoRozsah,
            chyba(c.prodej.storno(p.id, h(10_000_000_000), ZpusobVraceni.HOTOVE)),
        )
        // položky storna musí dát −castka (záporné); kladná vratka nesedí
        assertEquals(
            ChybaVstupu.SoucetPolozek,
            chyba(c.prodej.storno(p.id, h(4_500), ZpusobVraceni.HOTOVE, listOf(pol()))),
        )
        assertEquals(
            ChybaVstupu.SoucetPolozek,
            chyba(
                c.prodej.storno(
                    p.id,
                    h(4_000),
                    ZpusobVraceni.HOTOVE,
                    listOf(pol(m = -1000, cena = 4_500, celkem = -4_500)),
                ),
            ),
        )
        assertEquals(
            ChybaVstupu.Doplnek,
            chyba(c.prodej.storno(p.id, h(100), ZpusobVraceni.HOTOVE, doplnek = Doplnek.Zaokrouhleni)),
        )
        assertEquals(1L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"), "neplatný vstup číslo nespotřebuje")
        // celý zbytek po částečných stornech; pak už nic
        c.prodej.storno(p.id, h(1), ZpusobVraceni.HOTOVE).ok()
        c.prodej.storno(p.id, h(9_999), ZpusobVraceni.PREVOD).ok()
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK),
            c.prodej.storno(p.id, h(1), ZpusobVraceni.HOTOVE),
        )
        assertEquals(
            listOf("-1|-1|0", "-9999|0|-9999"),
            c.driver.radky(
                "SELECT celk_trzba, castka_hotove, castka_qr FROM trzba WHERE typ = 'STORNO' ORDER BY id",
                3,
            ),
        )
        overInvariantRady(c.driver)
    }

    /** Storno QR prodeje (rozpad podle způsobu vrácení, ne podle původní platby); Data se záporem. */
    @Test
    fun stornoQrProdejeAZapornaData() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.prodej.rezervujQr(listOf(pol(cena = 10_000)), h(10_000), h(2_000)).ok()
        val p = c.prodej.zaplacenoQr(r.poradCis, h(10_000), h(2_000)).ok()
        val s = c.prodej.storno(p.id, h(10_000), ZpusobVraceni.HOTOVE).ok()
        assertTrue(data(c, s.id).contains("celk_trzba=\"-100.00\""), data(c, s.id))
        assertEquals(
            listOf("-10000|-10000|0"),
            c.driver.radky("SELECT celk_trzba, castka_hotove, castka_qr FROM trzba WHERE id = ${s.id.hodnota}", 3),
        )
        overInvariantRady(c.driver)
    }

    /** P3 A: varování jen u `ODMITNUTA`; u `POTVRZENA` ne; nad zbytek odmítnuté tržby → `StornoNelze`. */
    @Test
    fun stornoOdmitnuteVarovaniJenUOdmitnute() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val a = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        val b = c.prodej.prodejHotove(emptyList(), h(1_000)).ok()
        c.zapis.zapis {
            c.driver.execute(null, "UPDATE trzba SET stav_eet = 'ODMITNUTA' WHERE id = ${a.id.hodnota}", 0)
        }
        assertEquals(
            ProdejVysledek.StornoNelze(DuvodStorna.PREVYSUJE_ZBYTEK),
            c.prodej.storno(a.id, h(1_001), ZpusobVraceni.HOTOVE),
        )
        assertEquals(
            listOf(VarovaniProdeje.PuvodniOdmitnuta),
            c.prodej.storno(a.id, h(400), ZpusobVraceni.HOTOVE).ok().varovani,
        )
        assertEquals(emptyList(), c.prodej.storno(b.id, h(400), ZpusobVraceni.HOTOVE).ok().varovani)
        overInvariantRady(c.driver)
    }

    /**
     * Zaokrouhlení storna je symetrické k prodeji (rozhodnutí autora 14. 12. 2026, docs/25 kap. 5.1): polovina
     * od nuly – prodej 24,50 → 25,00, storno −24,50 → −25,00 (vrácení je placená částka).
     */
    @Test
    fun zaokrouhleniStornaSymetrickeKProdeji() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val p = c.prodej.prodejHotove(listOf(pol(cena = 2_450)), h(2_500), Doplnek.Zaokrouhleni).ok()
        val vratka = listOf(pol(m = -1000, cena = 2_450, celkem = -2_450))
        c.prodej.storno(p.id, h(2_500), ZpusobVraceni.HOTOVE, vratka, Doplnek.Zaokrouhleni).ok()
        assertEquals(
            listOf("50", "-50"),
            c.driver.radky("SELECT cena_celkem FROM polozka WHERE nazev = 'Zaokrouhlení' ORDER BY id", 1),
        )
        overInvariantRady(c.driver)
    }

    /** Polovina od nuly: −24,50 → −25,00 (dřívější „polovina nahoru“ −24,00 už neprojde); hodnoty výpočtu. */
    @Test
    fun zaokrouhleniPolovinaOdNuly() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val p = c.prodej.prodejHotove(listOf(pol(cena = 2_450)), h(2_500), Doplnek.Zaokrouhleni).ok()
        val vratka = listOf(pol(m = -1000, cena = 2_450, celkem = -2_450))
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.SoucetPolozek),
            c.prodej.storno(p.id, h(2_400), ZpusobVraceni.HOTOVE, vratka, Doplnek.Zaokrouhleni),
        )
        val ocekavane = mapOf(2_450L to 50L, -2_450L to -50L, 2_449L to -49L, -2_449L to 49L, 2_451L to 49L, 0L to 0L)
        ocekavane.forEach { (suma, x) -> assertEquals(x, ValidaceProdeje.zaokrouhleni(suma), "Σ = $suma") }
    }

    // --- QR (docs/25 kap. 5.3, 5.4, 3.6) ---

    /**
     * Přechod roku: rezervace 31. 12. 23:59:30, Zaplaceno 1. 1. 0:00:30 → `RR` starého roku, `dat_trzby` nového;
     * další hotovostní prodej zakládá řadu nového roku. V PRODUKCI T2a porovná řadu roku rezervace s trezorem.
     */
    @Test
    fun qrPresNovyRok() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.hodiny.cas = EetFormat.parseDateTime("2027-12-31T23:59:30+01:00")!!
        val c = o.prodejni(EetEnvironment.PRODUKCE)
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        assertEquals("2710000001", r.poradCis)
        o.hodiny.cas += 60
        val t = c.prodej.zaplacenoQr(r.poradCis, h(4_500), h(0)).ok()
        assertEquals("2710000001", t.poradCis)
        assertTrue(data(c, t.id).contains("dat_trzby=\"2028-01-01T00:00:30+01:00\""), data(c, t.id))
        assertEquals("2810000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        realne { c.stavRady.dokonci() }
        cekejNa {
            o.trezor.stavy[PROD]?.toList()?.containsAll(listOf(StavRady(2027, 1, 1), StavRady(2028, 1, 1))) == true
        }
        overInvariantRady(c.driver)
    }

    /** Rezervace z minulého běhu blokuje novou (`RezervaceExistuje`); hotově mezitím jde; propadlou nelze zaplatit. */
    @Test
    fun rezervaceZMinulehoBehu() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni()
        val r = c.prodej.rezervujQr(listOf(pol()), h(4_500), h(500)).ok()
        c.zavri()
        val c2 = o.ok()
        assertEquals(ProdejVysledek.RezervaceExistuje(r.poradCis), c2.prodej.rezervujQr(listOf(pol()), h(4_500)))
        assertEquals("2700000002", c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        assertEquals(r.poradCis, c2.prodej.otevrenaRezervace().ok()?.poradCis)
        // nehotové číslo jako „rezervace“
        assertEquals(ProdejVysledek.RezervaceNeplatna, c2.prodej.zrusQr("2700000002"))
        assertEquals(ProdejVysledek.RezervaceNeplatna, c2.prodej.zaplacenoQr("2700000002", h(4_500), h(0)))
        c2.prodej.zrusQr(r.poradCis).ok()
        assertEquals(ProdejVysledek.RezervaceNeplatna, c2.prodej.zaplacenoQr(r.poradCis, h(4_500), h(500)))
        assertEquals("2700000003", c2.prodej.rezervujQr(listOf(pol()), h(4_500)).ok().poradCis)
        overInvariantRady(c2.driver)
    }

    /** Zaplaceno s Daty, která neprojdou (`NeplatnaData`) → rezervace zůstává, nic nevznikne, jde dokončit později. */
    @Test
    fun zaplaceniNeplatnaDataRezervaceZustava() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val r = c.prodej.rezervujQr(listOf(pol(), pol("Čaj", cena = 500)), h(5_000), h(1_000)).ok()
        c.sestavData = { _, _, _, _ -> null }
        assertEquals(ProdejVysledek.NeplatnaData, c.prodej.zaplacenoQr(r.poradCis, h(5_000), h(1_000)))
        assertEquals(listOf("REZERVOVANO"), c.driver.radky("SELECT stav FROM cislo_dokladu", 1))
        assertEquals(2L, c.driver.dotazLong("SELECT count(*) FROM rezervace_polozka"))
        assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM trzba"))
        c.sestavData = DataTrzby::sestav
        c.prodej.zaplacenoQr(r.poradCis, h(5_000), h(1_000)).ok()
        overInvariantRady(c.driver)
    }

    /** N3 kombinovaná platba: spropitné rovno hotovostní části projde, o haléř víc ne; Data = celá částka. */
    @Test
    fun kombinovanaPlatbaHraniceSpropitneho() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        assertEquals(
            ProdejVysledek.NeplatnyVstup(ChybaVstupu.Doplnek),
            c.prodej.rezervujQr(listOf(pol()), h(5_501), h(1_000), Doplnek.Spropitne(h(1_001))),
        )
        val r = c.prodej.rezervujQr(listOf(pol()), h(5_500), h(1_000), Doplnek.Spropitne(h(1_000))).ok()
        assertEquals(4_500L, r.castkaQr.hodnota)
        val t = c.prodej.zaplacenoQr(r.poradCis, h(5_500), h(1_000)).ok()
        assertTrue(data(c, t.id).contains("celk_trzba=\"55.00\""))
        val rozpad = c.driver.radky("SELECT celk_trzba, castka_hotove, castka_qr FROM trzba", 3)
        assertEquals(listOf("5500|1000|4500"), rozpad)
        overInvariantRady(c.driver)
    }

    // --- JEN_OVERENI (R22) ---

    /**
     * `JEN_OVERENI` i s nakonfigurovanou pokladnou: všechny cesty `JenOvereni` (i potvrzení času), nic nevznikne
     * (řada, číslo, rezervace, audit), trezor se nečte. Obejití služby (přímé přidělení) zastaví trigger.
     */
    @Test
    fun jenOvereniNicNevznikne() = sCore { adresar ->
        val o = Otevirac(adresar)
        pripravDb(adresar, rezim = RezimDb.JEN_OVERENI) { t -> t.pokladna(0) }
        val c = o.ok(rezim = RezimDb.JEN_OVERENI)
        val pred = c.driver.radky("SELECT count(*) FROM udalost", 1)
        val p = c.prodej
        val j = ProdejVysledek.JenOvereni
        assertEquals(j, p.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(j, p.rezervujQr(listOf(pol()), h(4_500), h(1_000)))
        assertEquals(j, p.zaplacenoQr("2700000001", h(4_500), h(0)))
        assertEquals(j, p.zrusQr("2700000001"))
        assertEquals(j, p.storno(TrzbaId(1), h(1), ZpusobVraceni.HOTOVE))
        assertEquals(
            j,
            p.potvrdCasTelefonu(
                TokenPotvrzeni(o.hodiny.cas, DuvodNeverohodnehoCasu.OVERIT_DATUM, EetEnvironment.PLAYGROUND),
            ),
        )
        val tabulky = listOf("ciselna_rada", "cislo_dokladu", "rezervace_qr", "rezervace_polozka", "trzba", "polozka")
        for (tab in tabulky) assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM $tab"), tab)
        assertEquals(pred, c.driver.radky("SELECT count(*) FROM udalost", 1))
        assertNull(p.posledniTrzba().ok())
        assertNull(p.otevrenaRezervace().ok())
        assertEquals(emptyList(), p.propadlaCisla(0, Long.MAX_VALUE).ok())
        assertEquals(0, o.trezor.cteniStavu)
        // obejití služby: trigger rada_jen_plny
        val e = assertFailsWith<Exception> { c.pridel() }
        assertTrue(e.zpravy().contains("jen v rezimu PLNY"), e.zpravy())
        for (tab in tabulky) assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM $tab"), tab)
    }

    // --- fail-closed, poškození ---

    /** Bez `db_info` (fail-closed): prodej i rezervace selžou s rollbackem (`rada_jen_plny`), nic nevznikne. */
    @Test
    fun bezDbInfoProdejSelzeFailClosed() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.zapis.zapis {
            c.driver.execute(null, "DROP TRIGGER db_info_nemazat", 0)
            c.driver.execute(null, "DELETE FROM db_info", 0)
        }
        assertIs<ProdejVysledek.Chyba>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertIs<ProdejVysledek.Chyba>(c.prodej.rezervujQr(listOf(pol()), h(4_500)))
        for (tab in listOf("ciselna_rada", "cislo_dokladu", "trzba", "rezervace_qr")) {
            assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM $tab"), tab)
        }
    }

    /** Poškození zjištěné během transakce → rollback a `DbNedostupna(POSKOZENA)`; další prodej totéž. */
    @Test
    fun poskozeniBehemTransakce() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.sestavData = { _, _, _, _ ->
            c.brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
            throw IllegalStateException("SQLITE_CORRUPT")
        }
        assertEquals(ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA), c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        c.sestavData = DataTrzby::sestav
        assertEquals(ProdejVysledek.DbNedostupna(ZdraviDb.POSKOZENA), c.prodej.prodejHotove(listOf(pol()), h(4_500)))
    }

    // --- částky v haléřích ---

    /** Hranice částek: 1 hal. a 9 999 999 999 hal. (Data `0.01` / `99999999.99`), storno se záporem. */
    @Test
    fun hraniceCastek() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        val a = c.prodej.prodejHotove(emptyList(), h(1)).ok()
        val b = c.prodej.prodejHotove(listOf(pol(cena = 9_999_999_999)), h(9_999_999_999)).ok()
        assertTrue(data(c, a.id).contains("celk_trzba=\"0.01\""), data(c, a.id))
        assertTrue(data(c, b.id).contains("celk_trzba=\"99999999.99\""), data(c, b.id))
        val s = c.prodej.storno(b.id, h(9_999_999_999), ZpusobVraceni.HOTOVE).ok()
        assertTrue(data(c, s.id).contains("celk_trzba=\"-99999999.99\""), data(c, s.id))
        val s1 = c.prodej.storno(a.id, h(1), ZpusobVraceni.PREVOD).ok()
        assertTrue(data(c, s1.id).contains("celk_trzba=\"-0.01\""), data(c, s1.id))
        // 200 maximálních položek: součet ≠ celkem (bez přetečení) → odmítnuto, číslo se nespotřebuje
        val velka = pol(cena = 9_999_999_999)
        assertIs<ProdejVysledek.NeplatnyVstup>(c.prodej.prodejHotove(List(200) { velka }, h(9_999_999_999)))
        assertEquals(4L, c.driver.dotazLong("SELECT posledni FROM ciselna_rada"))
        overInvariantRady(c.driver)
    }
}
