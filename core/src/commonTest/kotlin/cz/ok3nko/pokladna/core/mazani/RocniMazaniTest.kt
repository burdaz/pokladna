package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.UpravySouboruDb
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.dotazString
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.export.SbirkaCile
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.BEZ_OVERENEHO_EXPORTU
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.CEKAJICI_TRZBY
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.CEKA_NA_DALSI_PRODEJ
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.NENI_NEJSTARSI
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.NEVYRIZENA_QR
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.ODMITNUTE_TRZBY
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.OTEVRENA_REZERVACE
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.ROK_NEUKONCEN
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.STARSI_ROK_NEJDE
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.STORNO_K_POZDEJSIMU_PRODEJI
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani.TRZBA_V_BEZICIM_ROCE
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Služba ročního mazání (docs/48 kap. 2, 8): úspěch, každá překážka, návrh, soubor a prostředí. */
class RocniMazaniTest {
    private val y = 2026

    // --- úspěch ---

    @Test
    fun smazeJenSvujRok() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val rok26 = "SELECT porad_cis FROM cislo_dokladu WHERE rok = $y"
        val trzby26 = c.driver.radky("SELECT id FROM trzba WHERE porad_cis IN ($rok26)", 1).toSet()
        val cisel26 = c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu WHERE rok = $y")!!.toInt()
        val radaDo = c.driver.dotazLong("SELECT posledni FROM ciselna_rada WHERE rok = $y")
        val p = c.mazani.prehled(y).ok()
        assertEquals(setOf(BEZ_OVERENEHO_EXPORTU), p.prekazky)
        assertEquals(trzby26.size, p.pocetTrzeb)
        assertEquals(cisel26, p.pocetCisel)
        assertEquals(1, p.prevedeStoren)
        assertEquals(trzby26.size, p.mimoUzaverku, "žádná uzávěrka")
        assertEquals(0, p.odmitnute)
        assertEquals(0, p.odlozeneDb)
        assertEquals(false, p.poObnove)

        val n = c.navrhOk(y)
        assertEquals(CAS_MAZANI, n.kontrolovano)
        val pred = c.obsah()
        val s = c.mazani.smaz(n, "$y").ok()
        val po = c.obsah()

        assertEquals(listOf(y, trzby26.size, cisel26), listOf(s.rok, s.pocetTrzeb, s.pocetCisel))
        assertEquals(n.nazevSouboru, s.nazevSouboru)
        assertEquals(c.driver.dotazString("SELECT substr(otisk_sha256, 1, 8) FROM export_dat"), s.otisk8)
        // dva po sobě jdoucí záznamy a nic jiného
        val novy = po.getValue("udalost") - pred.getValue("udalost").toSet()
        assertEquals(2, novy.size)
        val maxId = c.driver.dotazLong("SELECT max(id) FROM trzba")
        assertEquals(
            listOf(
                "ROCNI_MAZANI|rok=$y;trzba_max=$maxId",
                "ROCNI_MAZANI|hotovo;rok=$y;trzeb=${trzby26.size};cisel=$cisel26;rady=0:$radaDo",
            ),
            c.driver.radky("SELECT typ, detail FROM udalost ORDER BY id DESC LIMIT 2", 2).reversed(),
        )
        // z roku nezbylo nic, ostatní řádky jsou beze změny (jen storno z 2027 ztratilo vazbu)
        val zmenene = setOf("udalost", "sqlite_sequence", "trzba")
        for ((t, radky) in po) if (t !in zmenene) assertTrue(pred.getValue(t).containsAll(radky), "$t: zbylé řádky")
        for (t in listOf("polozka", "vydana_uctenka", "pokus_odeslani")) {
            assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM $t WHERE trzba_id NOT IN (SELECT id FROM trzba)"))
        }
        assertEquals(1, (po.getValue("trzba") - pred.getValue("trzba").toSet()).size)
        for (t in listOf("export_dat", "certifikat", "predvolba", "pokladna", "uzaverka", "nastaveni")) {
            assertEquals(pred[t], po[t], t)
        }
        for (t in listOf("ciselna_rada", "cislo_dokladu")) {
            assertEquals(0L, c.driver.dotazLong("SELECT count(*) FROM $t WHERE rok <= $y"), t)
        }
        c.overIntegritu()

        fun udaje(x: SmazanyRok) = listOf<Any>(x.rok, x.pocetTrzeb, x.pocetCisel, x.cas, x.nazevSouboru, x.otisk8)
        assertEquals(udaje(s), udaje(c.mazani.smazane().ok().single()))
        // smazaný rok se už nenabízí a prodej pokračuje
        val roky = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota
        assertEquals(listOf(2027), roky.map { it.rok })
        assertTrue(NENI_NEJSTARSI in c.prekazky(y))
        assertIs<ProdejVysledek.Ok<*>>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
    }

    /** Data čekajícího storna (N11) se nemění, jen vazba (`data_xml` bajtově stejné). */
    @Test
    fun prevedeneStornoMaStejnaData() = sCore { a ->
        var id = 0L
        val (_, c) = pokladnaSDaty(a) { t -> id = t.dvaRoky() }
        val sql = "SELECT hex(data_xml), porad_cis, celk_trzba, dat_trzby, stav_eet, puvodni_porad_cis " +
            "FROM trzba WHERE id = $id"
        val pred = c.driver.radky(sql, 6)
        c.smazRok(y)
        assertEquals(pred, c.driver.radky(sql, 6))
        assertEquals(
            listOf("∅|PRODEJ_NEDOSTUPNY"),
            c.driver.radky("SELECT puvodni_trzba_id, duvod_bez_vazby FROM trzba WHERE id = $id", 2),
        )
    }

    @Test
    fun rokyVzestupne() = sCore { a ->
        val (o, c) = pokladnaSDaty(a, cas = zacatekRoku(2028) + 30 * DEN) { t ->
            t.celyRok(2026)
            t.celyRok(2027)
            t.prijatyProdej(2028)
        }
        assertEquals(setOf(NENI_NEJSTARSI, BEZ_OVERENEHO_EXPORTU), c.prekazky(2027))
        c.smazRok(2026)
        o.hodiny.posun(60)
        // export 2027 založený před smazáním 2026 by zastaral, nový projde
        c.smazRok(2027)
        assertEquals(listOf(2026, 2027), c.mazani.smazane().ok().map { it.rok })
        c.overIntegritu()
    }

    // --- překážky ---

    private data class Pripad(
        val popis: String,
        val ceka: Set<PrekazkaMazani>,
        val rok: Int = 2026,
        val cas: Long = CAS_MAZANI,
        val napln: (TestDb) -> Unit,
    )

    private val vRoce = zacatekRoku(2026) + 300 * DEN

    private val pripady = listOf(
        Pripad("bez překážky kromě exportu", emptySet()) { it.dvaRoky() },
        Pripad("rok běží", setOf(ROK_NEUKONCEN), rok = 2027) { it.dvaRoky() },
        Pripad("poslední číslo je z mazaného roku", setOf(CEKA_NA_DALSI_PRODEJ)) { it.celyRok(2026) },
        Pripad("FS nepřijala pozdější rok", setOf(CEKA_NA_DALSI_PRODEJ)) { t ->
            t.celyRok(2026)
            t.prerus(t.pokus(t.prodejV(2027, zacatekRoku(2027) + DEN)))
        },
        Pripad("čekající tržba", setOf(CEKAJICI_TRZBY)) { t ->
            t.prodejV(2026, vRoce)
            t.dvaRoky()
        },
        Pripad("odmítnutá tržba", setOf(ODMITNUTE_TRZBY)) { t ->
            t.odmitni(t.prodejV(2026, vRoce))
            t.dvaRoky()
        },
        Pripad("otevřená QR letos", setOf(OTEVRENA_REZERVACE)) { t ->
            t.dvaRoky()
            t.rezervaceV(2027, CAS_MAZANI - 60)
        },
        Pripad("nevyřízená QR", setOf(NEVYRIZENA_QR)) { t ->
            t.nevyrizenaQrV(2026, vRoce)
            t.dvaRoky()
        },
        Pripad("QR přes Silvestra", setOf(TRZBA_V_BEZICIM_ROCE)) { it.silvestr() },
        Pripad("storno k pozdějšímu prodeji", setOf(STORNO_K_POZDEJSIMU_PRODEJI)) { it.stornoKPozdejsimu() },
        Pripad("starší rok nejde", setOf(STARSI_ROK_NEJDE), rok = 2027, cas = zacatekRoku(2028) + 30 * DEN) { t ->
            t.odmitni(t.prodejV(2026, vRoce))
            t.dvaRokyBezCekajicich()
            t.prijatyProdej(2028)
        },
    )

    private fun TestDb.dvaRokyBezCekajicich() {
        celyRok(2026)
        prijatyProdej(2027)
    }

    private fun TestDb.silvestr() {
        celyRok(2026)
        val (_, id) = qrProdejV(2026, zacatekRoku(2027) - 60, zaplaceno = zacatekRoku(2027) + 60)
        potvrdV(id, zacatekRoku(2027) + 90)
        prijatyProdej(2027)
    }

    private fun TestDb.stornoKPozdejsimu() {
        celyRok(2026)
        val p = prijatyProdej(2027)
        potvrdV(stornoV(p, -100, 2026, vRoce), vRoce)
        prijatyProdej(2027, den = 12)
    }

    @Test
    fun kazdaPrekazkaZvlast() = sCore { a ->
        for (p in pripady) {
            val adresar = platforma.novyAdresar()
            try {
                val (_, c) = pokladnaSDaty(adresar, p.cas, napln = p.napln)
                val ceka = if (ROK_NEUKONCEN in p.ceka) p.ceka else p.ceka + BEZ_OVERENEHO_EXPORTU
                assertEquals(ceka, c.prekazky(p.rok), "${p.popis} ($a)")
                c.zavri()
            } finally {
                platforma.smaz(adresar)
            }
        }
    }

    @Test
    fun poctyOdmitnutych() = sCore { a ->
        val (_, c) = pokladnaSDaty(a) { t ->
            repeat(2) { t.odmitni(t.prodejV(2026, vRoce)) }
            t.dvaRoky()
        }
        assertEquals(2, c.mazani.prehled(y).ok().odmitnute)
    }

    /** QR přes Silvestra: letos odmítnuto, o rok později projde (Q3 A). */
    @Test
    fun qrPresSilvestraORokPozdeji() = sCore { a ->
        val (o, c) = pokladnaSDaty(a) { it.silvestr() }
        val (id, bajty) = c.ulozExport(y)
        assertEquals(MazaniVysledek.Odmitnuto(setOf(TRZBA_V_BEZICIM_ROCE)), c.mazani.navrh(id, bajty))
        c.zavri()
        pripravDb(a) { it.prijatyProdej(2028) }
        o.hodiny.cas = zacatekRoku(2028) + 30 * DEN
        val c2 = o.ok()
        assertEquals(1, c2.smazRok(y).let { c2.mazani.smazane().ok().size })
        c2.overIntegritu()
    }

    /**
     * Hodiny o rok napřed: běžící rok se bere nejvýš z času přijetí FS, rok s QR zaplacenou přes Silvestra proto
     * neprojde. V PRODUKCI pozdější rok nedoloží přijetí bez ověřeného podpisu.
     */
    @Test
    fun hodinyNapredNepustiQrPresSilvestra() = sCore { a ->
        for (prostredi in listOf(EetEnvironment.PLAYGROUND, PROD)) {
            val adresar = platforma.novyAdresar()
            val (o, c) = pokladnaSDaty(adresar, prostredi = prostredi) { it.silvestr() }
            val (id, bajty) = c.ulozExport(y)
            o.hodiny.cas = zacatekRoku(2028) + 30 * DEN
            assertEquals(setOf(TRZBA_V_BEZICIM_ROCE, BEZ_OVERENEHO_EXPORTU), c.prekazky(y), "$prostredi ($a)")
            assertEquals(MazaniVysledek.Odmitnuto(setOf(TRZBA_V_BEZICIM_ROCE)), c.mazani.navrh(id, bajty))
            c.zavri()
            if (prostredi == PROD) {
                val prijeti = zacatekRoku(2028) + DEN
                pripravDb(adresar, PROD) { t -> t.potvrdV(t.prodejV(2028, prijeti), prijeti, podpis = null) }
                val c2 = o.ok(PROD)
                assertTrue(TRZBA_V_BEZICIM_ROCE in c2.prekazky(y), "neověřený podpis")
                c2.zavri()
            }
            platforma.smaz(adresar)
        }
    }

    /** Podkladem je jen nejnovější ověřený export roku; starší, i když nezastaral, už ne. */
    @Test
    fun jenNejnovejsiOverenyExport() = sCore { a ->
        val (o, c) = pokladnaSDaty(a)
        val (id1, bajty1) = c.ulozExport(y)
        val stary = c.mazani.navrh(id1, bajty1).ok()
        o.hodiny.posun(60)
        val (id2, bajty2) = c.ulozExport(y)
        c.mazani.navrh(id1, bajty1).ok() // novější export ještě není ověřený
        val novy = c.mazani.navrh(id2, bajty2).ok()
        val pred = c.obsah()
        val bezExportu = MazaniVysledek.Odmitnuto(setOf(BEZ_OVERENEHO_EXPORTU))
        assertEquals(bezExportu, c.mazani.navrh(id1, bajty1))
        assertEquals(bezExportu, c.mazani.smaz(stary, "$y"))
        assertEquals(pred, c.obsah())
        assertEquals(novy.nazevSouboru, c.mazani.smaz(novy, "$y").ok().nazevSouboru)
    }

    /** Nový prodej → doslání starých tržeb → poslední pokus je ze starého roku, čeká se na další prodej. */
    @Test
    fun doslaniStarychCekaNaDalsiProdej() = sCore { a ->
        val (o, c) = pokladnaSDaty(a) { t ->
            val stara = t.prodejV(2026, vRoce)
            t.dvaRoky()
            t.potvrdV(stara, CAS_MAZANI - DEN)
        }
        assertEquals(setOf(CEKA_NA_DALSI_PRODEJ, BEZ_OVERENEHO_EXPORTU), c.prekazky(y))
        c.zavri()
        pripravDb(a) { it.prijatyProdej(2027, den = 29) }
        val c2 = o.ok()
        assertEquals(setOf(BEZ_OVERENEHO_EXPORTU), c2.prekazky(y))
        c2.smazRok(y)
    }

    // --- soubor a návrh ---

    @Test
    fun jinySouborNeprojde() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val (id, bajty) = c.ulozExport(y)
        for (vadny in listOf(ByteArray(0), bajty.copyOf(bajty.size - 1), bajty + 10, "cizí".encodeToByteArray())) {
            assertEquals(MazaniVysledek.SouborNesouhlasi, c.mazani.navrh(id, vadny))
        }
        assertEquals(setOf(BEZ_OVERENEHO_EXPORTU), c.prekazky(y), "neověřil se")
        assertEquals(MazaniVysledek.Odmitnuto(setOf(BEZ_OVERENEHO_EXPORTU)), c.mazani.navrh(id + 1, bajty))
        c.mazani.navrh(id, bajty).ok()
        // už ověřený export: dřívější `overeno` kontrolu čerstvé kopie nenahradí
        assertEquals(MazaniVysledek.SouborNesouhlasi, c.mazani.navrh(id, bajty.copyOf(bajty.size - 1)))
        assertEquals(emptyList(), c.mazani.smazane().ok())
    }

    @Test
    fun navrhPlatiPulHodiny() = sCore { a ->
        val (o, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        val pred = c.obsah()
        o.hodiny.cas = CAS_MAZANI + 1_801
        assertEquals(MazaniVysledek.NavrhVyprsel, c.mazani.smaz(n, "$y"))
        o.hodiny.cas = CAS_MAZANI - 1
        assertEquals(MazaniVysledek.NavrhVyprsel, c.mazani.smaz(n, "$y"))
        assertEquals(pred, c.obsah())
        o.hodiny.cas = CAS_MAZANI + 1_800
        c.mazani.smaz(n, "$y").ok()
        // týž návrh podruhé: rok už v evidenci není
        assertIs<MazaniVysledek.Odmitnuto>(c.mazani.smaz(n, "$y"))
    }

    @Test
    fun opsanyRokMusiSedet() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        for (text in listOf("", "2027", " 2026", "2026 ", "02026", "ano")) {
            assertEquals(MazaniVysledek.RokNeopsan, c.mazani.smaz(n, text), "„$text“")
        }
        c.mazani.smaz(n, "2026").ok()
    }

    /** Návrh jiné otevřené pokladny (jiné prostředí, znovuotevření) neplatí. */
    @Test
    fun navrhJineInstance() = sCore { a ->
        val (o, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        c.zavri()
        val c2 = o.ok()
        assertEquals(MazaniVysledek.NavrhVyprsel, c2.mazani.smaz(n, "$y"))
        assertIs<MazaniVysledek.DbNedostupna>(c.mazani.smaz(n, "$y"))
        assertIs<MazaniVysledek.DbNedostupna>(c.mazani.prehled(y))
    }

    /** Mezi návrhem a smazáním něco přibylo: překážky se ověřují znovu v transakci. */
    @Test
    fun prekazkaPoNavrhu() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val n = c.navrhOk(y)
        assertIs<ProdejVysledek.Ok<*>>(c.prodej.rezervujQr(listOf(pol()), h(4_500)))
        val pred = c.obsah()
        assertEquals(MazaniVysledek.Odmitnuto(setOf(OTEVRENA_REZERVACE)), c.mazani.smaz(n, "$y"))
        assertEquals(pred, c.obsah())
    }

    /** Export jiné verze generátoru: soubor nejde znovu vytvořit ani ověřit, nový export projde. */
    @Test
    fun jinaVerzeFormatu() = sCore { a ->
        val (_, c) = pokladnaSDaty(a) { t ->
            t.dvaRoky()
            t.exportRoku(2026)
            t.bezTriggeru("export_dat_nemenny") { t.sql("UPDATE export_dat SET verze_formatu = 9") }
        }
        val stary = c.driver.dotazLong("SELECT id FROM export_dat")!!
        assertEquals(MazaniVysledek.JinaVerzeFormatu, c.mazani.navrh(stary, ByteArray(1)))
        assertEquals(ExportVysledek.JinaVerzeFormatu, c.export.zapisRocni(stary, SbirkaCile()))
        val s = c.smazRok(y)
        assertEquals(s.nazevSouboru, c.mazani.smazane().ok().single().nazevSouboru)
    }

    @Test
    fun maloMista() = sCore { a ->
        var volno: Long? = null
        val o = Otevirac(a, FakeHodiny(CAS_MAZANI), upravy = { u ->
            object : UpravySouboruDb by u {
                override fun volneMisto() = volno ?: u.volneMisto()
            }
        })
        pripravDb(a) { t ->
            t.pokladna()
            t.dvaRoky()
        }
        val c = o.ok()
        val n = c.navrhOk(y)
        volno = 1_000
        val v = assertIs<MazaniVysledek.MaloMista>(c.mazani.smaz(n, "$y"))
        assertTrue(v.chybiBajtu > 10L * 1024 * 1024)
        volno = null
        c.mazani.smaz(n, "$y").ok()
    }

    @Test
    fun jenOvereni() = sCore { a ->
        pripravDb(a, rezim = RezimDb.JEN_OVERENI)
        val c = Otevirac(a, FakeHodiny(CAS_MAZANI)).ok(rezim = RezimDb.JEN_OVERENI)
        assertEquals(MazaniVysledek.JenOvereni, c.mazani.prehled(y))
        assertEquals(MazaniVysledek.JenOvereni, c.mazani.navrh(1, ByteArray(1)))
        assertEquals(MazaniVysledek.JenOvereni, c.mazani.smazane())
    }

    /** Nesmysl v čase návrhu: hodiny před posledním prodejem → `NeverohodnyCas`, nic se nesmaže ani nezapíše. */
    @Test
    fun neverohodneHodiny() = sCore { a ->
        val (o, c) = pokladnaSDaty(a)
        val (id, bajty) = c.ulozExport(y)
        o.hodiny.cas = zacatekRoku(2026) + 100 * DEN
        val pred = c.obsah()
        assertEquals(MazaniVysledek.NeverohodnyCas, c.mazani.navrh(id, bajty))
        assertEquals(pred, c.obsah())
    }

    /** Vratka bez vazby k prodeji ze smazaného roku. */
    @Test
    fun vratkaKeSmazanemuProdeji() = sCore { a ->
        val (_, c) = pokladnaSDaty(a)
        val porad = assertNotNull(c.driver.dotazString("SELECT porad_cis FROM trzba ORDER BY id LIMIT 1"))
        c.smazRok(y)
        val v = c.prodej.vratkaBezVazby(h(500), ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, porad)
        assertIs<ProdejVysledek.Ok<*>>(v, "$v")
    }
}
