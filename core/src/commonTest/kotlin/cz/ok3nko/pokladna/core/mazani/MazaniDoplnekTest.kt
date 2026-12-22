package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.audit
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.BEZ_OVERENEHO_EXPORTU
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.CEKA_NA_DALSI_PRODEJ
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.NENI_NEJSTARSI
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.NEVYRIZENA_QR
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.core.zaloha.ZaplacenaQr
import cz.ok3nko.pokladna.core.zaloha.kodVysledku
import cz.ok3nko.pokladna.core.zaloha.nactiDoNovehoTelefonu
import cz.ok3nko.pokladna.core.zaloha.obnovOk
import cz.ok3nko.pokladna.core.zaloha.vlozCertifikat
import cz.ok3nko.pokladna.core.zaloha.vytvorNeboNull
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Doplněk [RocniMazaniTest]: podmínky, které hlídá jen Kotlin, změny po návrhu, víc let, prázdné roky, uzávěrky. */
class MazaniDoplnekTest {
    private val y = 2026
    private val cas2028 = zacatekRoku(2028) + 30 * DEN

    // --- podmínky, které trigger nezná ---

    /**
     * Bod 11: dva poslední neúspěchy klíče odděluje přijatá tržba mazaného roku. Po jejím smazání by šly za sebou
     * a fronta by se zablokovala (`PODPIS`), mazání se proto vrátí.
     */
    @Test
    fun mazaniNesmiZmenitBlokaci() = sCore { a ->
        val (o, c) = pokladnaSDaty(a) { t ->
            t.celyRok(y)
            val stara = t.prodejV(y, zacatekRoku(2027) - 60)
            t.prijatyProdej(2027)
            val letosni = t.prodejV(2027, zacatekRoku(2027) + 11 * DEN)
            t.lokalniChyba(t.pokus(letosni), DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY)
            t.potvrdV(stara, CAS_MAZANI - DEN)
            t.lokalniChyba(t.pokus(letosni), DuvodPokusu.KLIC_DOCASNE_NEDOSTUPNY)
        }
        val n = c.navrhOk(y)
        val pred = c.obsah()
        assertEquals(MazaniVysledek.Odmitnuto(setOf(CEKA_NA_DALSI_PRODEJ)), c.mazani.smaz(n, "$y"))
        assertEquals(pred, c.obsah(), "transakce se vrátila celá")
        c.zavri()
        pripravDb(a) { it.prijatyProdej(2027, den = 29) }
        val c2 = o.ok()
        c2.smazRok(y)
        c2.overIntegritu()
    }

    /** Bod 7: QR zaplacená před obnovou s číslem mazaného roku; s číslem jiného roku nevadí. */
    @Test
    fun zaplacenaQrZObnovy() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        fun PokladnaCore.zaplacene(vararg porad: String) = db.konfiguraceQueries.ulozitNastaveni(
            ZaplacenaQr.KLIC,
            ZaplacenaQr.format(porad.map { ZaplacenaQr(it, 100, CAS_MAZANI) }),
        )
        c.zaplacene("2700000099")
        assertEquals(setOf(BEZ_OVERENEHO_EXPORTU), c.prekazky(y))
        val n = c.navrhOk(y)
        c.zaplacene("2700000099", "2600000099")
        assertEquals(setOf(NEVYRIZENA_QR), c.prekazky(y))
        val pred = c.obsah()
        assertEquals(MazaniVysledek.Odmitnuto(setOf(NEVYRIZENA_QR)), c.mazani.smaz(n, "$y"))
        assertEquals(pred, c.obsah())
        c.zaplacene("2700000099")
        c.mazani.smaz(n, "$y").ok()
    }

    /** Přehled hlásí hranici `dat_prij` (bod 3) stejně jako trigger: 1. 1. 0:00 v Praze. */
    @Test
    fun prijetiFsNaHraniciRoku() = sCore { a ->
        for ((posun, ceka) in listOf(-1L to setOf(CEKA_NA_DALSI_PRODEJ), 0L to emptySet())) {
            val adresar = platforma.novyAdresar()
            val (_, c) = pokladnaSDaty(adresar) { t ->
                t.celyRok(y)
                t.potvrdV(t.prodejV(2027, zacatekRoku(2027) + DEN), zacatekRoku(2027) + posun)
            }
            assertEquals(ceka + BEZ_OVERENEHO_EXPORTU, c.prekazky(y), "$posun ($a)")
            c.zavri()
            platforma.smaz(adresar)
        }
    }

    // --- změna dat mezi návrhem a potvrzením ---

    /** Prodej, storno loňského prodeje a další export po návrhu: maže se jen rok, nové doklady zůstanou. */
    @Test
    fun noveDokladyPoNavrhu() = sCore { a ->
        var lonsky = 0L
        val (o, c) = pokladnaSDaty(a) { t ->
            lonsky = t.celyRok(y)
            t.prijatyProdej(2027)
            t.prijatyProdej(2027, den = 12)
        }
        val n = c.navrhOk(y)
        assertEquals(0, n.prehled.prevedeStoren)
        o.hodiny.posun(60)
        val prodej = c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val storno = c.prodej.storno(TrzbaId(lonsky), h(500), ZpusobVraceni.HOTOVE).ok()
        c.ulozExport(y) // novější, neověřený export platnost návrhu nemění
        val data = "SELECT hex(data_xml) FROM trzba WHERE id IN (${prodej.id.hodnota}, ${storno.id.hodnota})"
        val pred = c.driver.radky(data, 1)
        val s = c.mazani.smaz(n, "$y").ok()
        assertEquals(n.nazevSouboru, s.nazevSouboru, "dokladem je soubor z návrhu")
        assertEquals(pred, c.driver.radky(data, 1))
        assertEquals(
            listOf("∅|PRODEJ_NEDOSTUPNY"),
            c.driver.radky("SELECT puvodni_trzba_id, duvod_bez_vazby FROM trzba WHERE id = ${storno.id.hodnota}", 2),
        )
        c.overIntegritu()
    }

    /** Obnova evidence po návrhu (jiná data pod stejným exportem): export neplatí, nic se nesmaže. */
    @Test
    fun obnovaPoNavrhu() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        TestDb(c.driver, c.prostredi).audit(TypUdalosti.OBNOVA_ZALOHY, "test", CAS_MAZANI)
        val pred = c.obsah()
        assertEquals(MazaniVysledek.Odmitnuto(setOf(BEZ_OVERENEHO_EXPORTU)), c.mazani.smaz(n, "$y"))
        assertEquals(pred, c.obsah())
    }

    /** Export z návrhu zastaral, i když mezitím vznikl nový ověřený: dokladem smazání smí být jen soubor z návrhu. */
    @Test
    fun navrhSeZastaralymExportem() = sCore { a ->
        val (o, c) = pokladnaSDaty(a)
        val stary = c.navrhOk(y)
        TestDb(c.driver, c.prostredi).audit(TypUdalosti.OBNOVA_ZALOHY, "test", CAS_MAZANI)
        o.hodiny.posun(60)
        val novy = c.navrhOk(y)
        val pred = c.obsah()
        assertEquals(MazaniVysledek.Odmitnuto(setOf(BEZ_OVERENEHO_EXPORTU)), c.mazani.smaz(stary, "$y"))
        assertEquals(pred, c.obsah())
        assertEquals(novy.nazevSouboru, c.mazani.smaz(novy, "$y").ok().nazevSouboru)
    }

    /** Hodiny po návrhu uskočily před poslední prodej, ale zůstaly v platnosti návrhu. */
    @Test
    fun hodinyZpetPoNavrhu() = sCore { a ->
        val (o, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        o.hodiny.cas = CAS_MAZANI + 1_500
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.cas = CAS_MAZANI + 10
        val pred = c.obsah()
        assertEquals(MazaniVysledek.NeverohodnyCas, c.mazani.smaz(n, "$y"))
        assertEquals(pred, c.obsah())
        o.hodiny.cas = CAS_MAZANI + 1_600
        c.mazani.smaz(n, "$y").ok()
    }

    // --- cizí export ---

    @Test
    fun ciziExport() = sCore { a ->
        val (o, c) = pokladnaSDaty(a, cas = cas2028) { t ->
            t.celyRok(2026)
            t.celyRok(2027)
            t.prijatyProdej(2028)
        }
        val (id26, e26) = c.ulozExport(2026)
        val (id27, e27) = c.ulozExport(2027)
        assertEquals(MazaniVysledek.SouborNesouhlasi, c.mazani.navrh(id26, e27), "soubor jiného roku")
        assertEquals(MazaniVysledek.SouborNesouhlasi, c.mazani.navrh(id27, e26))
        // dřívější kopie téhož roku, jeden změněný bajt při stejné délce
        o.hodiny.posun(60)
        val (id26b, e26b) = c.ulozExport(2026)
        assertEquals(MazaniVysledek.SouborNesouhlasi, c.mazani.navrh(id26b, e26), "starší export téhož roku")
        val zmeneny = e26b.copyOf().also { it[it.size / 2] = (it[it.size / 2] + 1).toByte() }
        assertEquals(MazaniVysledek.SouborNesouhlasi, c.mazani.navrh(id26b, zmeneny))
        assertEquals(0L, c.driver.dotazLong("SELECT count(overeno) FROM export_dat"), "nic se neověřilo")
        // správný soubor roku, který není na řadě
        assertEquals(MazaniVysledek.Odmitnuto(setOf(NENI_NEJSTARSI)), c.mazani.navrh(id27, e27))
        val n = c.mazani.navrh(id26b, e26b).ok()
        assertEquals(2026, c.mazani.smaz(n, "2026").ok().rok)
        // export 2027 je starší než smazání 2026
        assertEquals(MazaniVysledek.Odmitnuto(setOf(BEZ_OVERENEHO_EXPORTU)), c.mazani.navrh(id27, e27))
    }

    // --- víc let a prázdné roky ---

    /** Dvě mazání po sobě se storny přes hranici obou let; poslední rok smazat nejde a záloha je obnovitelná. */
    @Test
    fun dveMazaniSeStornemPresRoky() = sCore { a ->
        val (o, c) = pokladnaSDaty(a, cas = cas2028) { t ->
            vlozCertifikat(t)
            val b26 = t.celyRok(2026)
            t.potvrdV(t.stornoV(b26, -100, 2027, zacatekRoku(2027) + DEN), zacatekRoku(2027) + DEN)
            val b27 = t.celyRok(2027)
            t.potvrdV(t.stornoV(b27, -200, 2028, zacatekRoku(2028) + DEN), zacatekRoku(2028) + DEN)
            t.prijatyProdej(2028)
        }
        for (rok in listOf(2026, 2027)) {
            val n = c.navrhOk(rok)
            assertEquals(1, n.prehled.prevedeStoren, "$rok")
            val s = c.mazani.smaz(n, "$rok").ok()
            assertEquals(n.prehled.pocetTrzeb, s.pocetTrzeb)
            c.overIntegritu()
            o.hodiny.posun(60)
        }
        val vazby = "SELECT duvod_bez_vazby, substr(puvodni_porad_cis, 1, 2) FROM trzba WHERE typ = 'STORNO'"
        assertEquals(listOf("PRODEJ_NEDOSTUPNY|27"), c.driver.radky(vazby, 2))
        assertEquals(listOf("2028"), c.driver.radky("SELECT rok FROM ciselna_rada", 1))
        assertTrue(PrekazkaMazani.ROK_NEUKONCEN in c.prekazky(2028))
        val smazane = c.mazani.smazane().ok().map { listOf(it.rok, it.pocetTrzeb, it.nazevSouboru) }
        assertEquals(listOf<Any>(2026, 2027), smazane.map { it[0] })
        val z = c.vytvorNeboNull() ?: return@sCore
        assertNull(z.varovani?.odmitnuti)
        c.zavri()

        val novy = platforma.novyAdresar()
        obnovOk(novy, o.hodiny.cas + 60, z.bajty)
        val c2 = Otevirac(novy, o.hodiny).ok()
        assertEquals(smazane, c2.mazani.smazane().ok().map { listOf(it.rok, it.pocetTrzeb, it.nazevSouboru) })
        c2.overIntegritu()
        c2.zavri()
        platforma.smaz(novy)
    }

    /** Rok bez jediné tržby (jen zrušená QR) jde vyexportovat i smazat, záloha pak projde validátorem. */
    @Test
    fun rokBezTrzeb() = sCore { a ->
        val (_, c) = pokladnaSDaty(a) { t ->
            vlozCertifikat(t)
            val zrusena = t.rezervaceV(y, zacatekRoku(2027) - DEN)
            t.db.ciselnaRadaQueries.propadnout(zacatekRoku(2027) - DEN + 60, DuvodPropadnuti.ZRUSENO, zrusena)
            t.prijatyProdej(2027)
        }
        val p = c.mazani.prehled(y).ok()
        assertEquals(listOf(0, 1), listOf(p.pocetTrzeb, p.pocetCisel))
        val s = c.smazRok(y)
        assertEquals(listOf(0, 1), listOf(s.pocetTrzeb, s.pocetCisel))
        assertEquals(listOf(s.nazevSouboru), c.mazani.smazane().ok().map { it.nazevSouboru })
        c.overIntegritu()
        val z = c.vytvorNeboNull() ?: return@sCore
        assertNull(z.varovani?.odmitnuti)
        val (v, novy) = nactiDoNovehoTelefonu(z.bajty, cas = CAS_MAZANI + 60)
        platforma.smaz(novy)
        assertEquals("Ok", kodVysledku(v))
    }

    /** Rok, ve kterém se neprodávalo, v evidenci není: smazat ho nejde a mazání okolních let nebrání. */
    @Test
    fun rokBezCisel() = sCore { a ->
        val (_, c) = pokladnaSDaty(a, cas = cas2028) { t ->
            t.celyRok(2026)
            t.prijatyProdej(2028)
        }
        assertEquals(ExportVysledek.Neexistuje, c.export.zalozRocni(2027))
        c.smazRok(2026)
        val pred = c.obsah()
        for (rok in listOf(2025, 2026, 2027)) {
            val p = c.mazani.prehled(rok).ok()
            assertTrue(NENI_NEJSTARSI in p.prekazky, "$rok: ${p.prekazky}")
            assertEquals(listOf(0, 0), listOf(p.pocetTrzeb, p.pocetCisel), "$rok")
        }
        assertEquals(pred, c.obsah())
    }

    // --- čtenáři po smazání ---

    private suspend fun PokladnaCore.uzavri(): Uzaverka {
        val n = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(uzaverky.navrh())
        return assertIs<UzaverkaVysledek.Ok<Uzaverka>>(uzaverky.uzavri(n.hodnota, null, null)).hodnota
    }

    /** Uzávěrky před smazáním zůstanou beze změny, další navážou a záloha projde. */
    @Test
    fun uzaverkyKolemMazani() = sCore { a ->
        val (o, c) = pokladnaSDaty(a) { t ->
            vlozCertifikat(t)
            t.dvaRoky()
        }
        assertNotEquals(0, c.mazani.prehled(y).ok().mimoUzaverku)
        c.uzavri()
        assertEquals(0, c.mazani.prehled(y).ok().mimoUzaverku)
        val snimek = c.obsah().getValue("uzaverka")
        o.hodiny.posun(60)
        c.smazRok(y)
        assertEquals(snimek, c.obsah().getValue("uzaverka"))
        o.hodiny.posun(60)
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        assertEquals(1, c.uzavri().souhrn.pocetProdeju, "jen prodej po poslední uzávěrce")
        val z = c.vytvorNeboNull() ?: return@sCore
        assertNull(z.varovani?.odmitnuti, "navázání uzávěrek po mazání")
    }

    @Test
    fun detailSmazaneTrzby() = sCore { a ->
        var smazana = 0L
        val (_, c) = pokladnaSDaty(a) { t ->
            smazana = t.celyRok(y)
            t.prijatyProdej(2027)
        }
        assertIs<HistorieVysledek.Ok<*>>(c.historie.detail(TrzbaId(smazana)))
        c.smazRok(y)
        assertEquals<Any>(HistorieVysledek.NeniTrzba, c.historie.detail(TrzbaId(smazana)))
    }

    /** V PRODUKCI bez ověřeného podpisu odpovědi FS pozdější přijetí nestačí. */
    @Test
    fun produkcePotrebujeOverenyPodpis() = sCore { a ->
        val (_, c) = pokladnaSDaty(a, prostredi = PROD) { t ->
            t.celyRok(y)
            t.potvrdV(t.prodejV(2027, zacatekRoku(2027) + DEN), zacatekRoku(2027) + DEN, podpis = null)
        }
        assertEquals(setOf(CEKA_NA_DALSI_PRODEJ, BEZ_OVERENEHO_EXPORTU), c.prekazky(y))
    }
}
