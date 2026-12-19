package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.sDb
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.export.SbirkaCile
import cz.ok3nko.pokladna.core.export.TabulkaCsv
import cz.ok3nko.pokladna.core.export.parsujCsv
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.historie.StrankaHistorie
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import kotlin.test.Ignore
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/**
 * Provoz po obnově (docs/43 kap. 2.4, 2.5, 6.2): hodiny a potvrzení roku, uzávěrka, historie, export, storno a další
 * záloha z obnovené DB; a dotazy filtrované podle `OBNOVA_ZALOHY`, které se bez obnovy nesmí změnit.
 * Části s balením se na iOS (stub) přeskočí.
 */
@Suppress("TooManyFunctions") // jeden test na oblast provozu
class ObnovaPokracovaniTest {
    private val den = 86_400L

    private suspend fun PokladnaCore.uzavri(): Uzaverka {
        val n = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(uzaverky.navrh(0.seconds)).hodnota
        return assertIs<UzaverkaVysledek.Ok<Uzaverka>>(uzaverky.uzavri(n, h(0), null)).hodnota
    }

    private suspend fun PokladnaCore.historieVse(): List<String> =
        assertIs<HistorieVysledek.Ok<StrankaHistorie>>(historie.seznam()).hodnota.polozky.map { it.poradCis }

    // --- ROK_PRED_POTVRZENYM (Q3) ---

    /** Trezor nového telefonu potvrzuje budoucí rok (dvě Z): po obnově to jde potvrdit, i přes restart. */
    @Test
    fun budouciRokVTrezoruJdePoObnovePotvrdit() = sCore { a ->
        val stary = staryTelefon(a) ?: return@sCore
        val t = FakeTrezor(produkcni = true)
        t.stavy[PROD] = mutableListOf(StavRady(2028, 4, 3), StavRady(2028, 5, 1))
        val o = novyTelefonProdukce(stary.hodiny.cas, t)
        try {
            var c = o.obnovAOtevri(stary.zip)
            val z = c.zvolPoObnove("rok 2028 v trezoru")
            assertFalse(z in listOf(1, 4, 5))
            val p = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
            assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, p.duvod)
            assertEquals(2028, p.rok)
            c.prodej.potvrdCasTelefonu(assertNotNull(p.potvrzeni, "slepá ulička: rok nejde potvrdit")).ok()
            assertEquals("27${z}0000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
            c.zavri()
            c = o.prod()
            assertEquals("27${z}0000002", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }

    /** Totéž bez obnovy: potvrdit nejde (ani s tokenem jiného důvodu se nic nezapíše). */
    @Test
    fun budouciRokVTrezoruMimoObnovuNejdePotvrdit() = sCore { a ->
        val o = Otevirac(a)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(2028, 4, 3), StavRady(2028, 5, 1))
        val c = o.prodejni(PROD) { it.trzba(porad = it.cislo(z = 1)) }
        val p = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, p.duvod)
        assertNull(p.potvrzeni)
        assertEquals(1, c.cisla().size)
    }

    /** Potvrzení roku ze starého telefonu po další obnově neplatí: nový telefon se zeptá znovu. */
    @Test
    fun potvrzeniRokuSePriDalsiObnoveNeprebira() = sCore { a ->
        val stary = staryTelefon(a) ?: return@sCore
        fun trezor() = FakeTrezor(produkcni = true).apply {
            stavy[PROD] = mutableListOf(StavRady(2028, 4, 3), StavRady(2028, 5, 1))
        }
        val druhy = novyTelefonProdukce(stary.hodiny.cas, trezor())
        val treti = novyTelefonProdukce(stary.hodiny.cas + 600, trezor())
        try {
            var c = druhy.obnovAOtevri(stary.zip)
            c.zvolPoObnove("druhý")
            c.prodejPoPotvrzeni("druhý")
            druhy.hodiny.posun(300)
            val zip = assertNotNull(c.vytvorNeboNull()).bajty
            c.zavri()
            c = treti.obnovAOtevri(zip)
            c.zvolPoObnove("třetí")
            val p = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
            assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, p.duvod)
            c.prodejPoPotvrzeni("třetí")
            c.zavri()
        } finally {
            platforma.smaz(druhy.adresar)
            platforma.smaz(treti.adresar)
        }
    }

    // --- špatné hodiny starého telefonu a další záloha ---

    /**
     * Starý telefon měl hodiny napřed o dny, rok i tři roky a po opravě prodával dál. Nový se správným časem (nebo
     * o den pozadu) začne prodávat a jeho záloha se zase obnoví na třetím telefonu.
     */
    @Test
    fun staryTelefonSHodinamiNapredADalsiObnova() = sCore { a ->
        for ((i, napred) in listOf(3 * den, 366 * den, 3 * 366 * den).withIndex()) {
            val popis = "starý telefon napřed o ${napred / den} dní"
            val adr = "$a/stary$i".also(platforma::mkdir)
            val stary = staryTelefon(adr, prodeju = 1, provoz = { hod ->
                hod.cas += napred
                prodejPoPotvrzeni("$popis, napřed")
                hod.cas -= napred - 600
                prodejPoPotvrzeni("$popis, opraveno")
            }) ?: return@sCore
            val o = novyTelefonProdukce(stary.hodiny.cas - if (i == 0) den else 0L)
            val treti = novyTelefonProdukce(stary.hodiny.cas + den)
            try {
                var c = o.obnovAOtevri(stary.zip)
                assertEquals(stary.data, c.dataTrzeb(), popis)
                c.zvolPoObnove(popis)
                val cislo = c.prodejPoPotvrzeni(popis)
                assertFalse(cislo in stary.cisla, popis)
                val zip = assertNotNull(c.vytvorNeboNull()).bajty
                val data = c.dataTrzeb()
                c.zavri()
                c = treti.obnovAOtevri(zip)
                assertEquals(data, c.dataTrzeb(), "$popis: třetí telefon")
                c.zvolPoObnove("$popis: třetí telefon")
                c.prodejPoPotvrzeni("$popis: třetí telefon")
                assertEquals(c.cisla().size, c.cisla().toSet().size)
                c.zavri()
            } finally {
                platforma.smaz(o.adresar)
                platforma.smaz(treti.adresar)
            }
        }
    }

    // --- uzávěrka, historie, storno, export ---

    @Test
    fun uzaverkaHistorieAStornoNavazuji() = sCore { a ->
        var prvniUzaverka = 0L
        val stary = staryTelefon(a, prodeju = 2, provoz = {
            prvniUzaverka = uzavri().id
            prodejPoPotvrzeni("po uzávěrce")
        }) ?: return@sCore
        val o = novyTelefonProdukce(stary.hodiny.cas + 600)
        try {
            val c = o.obnovAOtevri(stary.zip)
            // evidence jde otevřít ještě před volbou Z
            assertEquals(stary.cisla.reversed(), c.historieVse())
            c.zvolPoObnove("uzávěrka")
            val nove = c.prodejPoPotvrzeni("uzávěrka")
            // storno prodeje ze zálohy: plná částka pod novým Z, podruhé už ne
            val st = c.prodej.storno(TrzbaId(1), h(4_500), ZpusobVraceni.HOTOVE).ok()
            assertEquals(nove.take(3), st.poradCis.take(3))
            assertFalse(c.prodej.storno(TrzbaId(1), h(1), ZpusobVraceni.HOTOVE) is ProdejVysledek.Ok<*>)
            assertEquals((stary.cisla + nove + st.poradCis).reversed(), c.historieVse())
            val u = c.uzavri()
            assertEquals(2, u.souhrn.pocetProdeju, "tržba ze zálohy po poslední uzávěrce a nový prodej")
            assertEquals(1, u.souhrn.pocetStoren)
            assertEquals(h(9_000), u.souhrn.prodejHotove)
            val seznam = assertIs<UzaverkaVysledek.Ok<List<Uzaverka>>>(c.uzaverky.seznam()).hodnota
            assertEquals(listOf(u.id, prvniUzaverka), seznam.map { it.id })
            c.zavri()
        } finally {
            platforma.smaz(o.adresar)
        }
    }

    /** Roční export a Historie po obnově na přelomu roku: loňské tržby ze zálohy jsou v exportu potvrzené. */
    @Test
    fun rocniExportPoObnove() = rocniExport { tab -> assertEquals(3, tab.trzby().size, "tržby v exportu") }

    /** Umělý pokus doplněný obnovou se v exportu nepočítá a je označený (docs/43 kap. 2.5). */
    @Ignore // CHYBÍ: export umělý pokus započítá (pocet_pokusu = 2) a vykáže ho jako první odeslání v čase zálohy
    @Test
    fun umelyPokusVRocnimExportu() = rocniExport { tab ->
        for (t in tab.trzby()) {
            assertEquals("1", t["pocet_pokusu"])
            assertNull(t["prvni_pokus_odesl"])
            assertEquals("DOPLNENO_OBNOVOU", t["prvni_pokus_vysledek"])
        }
    }

    private fun TabulkaCsv.trzby() = radky.filter { it["pocet_pokusu"] != null && it["pok"] != null }

    private fun rocniExport(over: (TabulkaCsv) -> Unit) = sCore { a ->
        val f = FrontaTest(a)
        val stary = f.otevri(trzeb = 0, cert = false) { vlozCertifikat(it) }
        repeat(3) { stary.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        val zip = stary.vytvorNeboNull()?.bajty
        stary.zavri()
        if (zip == null) return@sCore
        val novy = platforma.novyAdresar()
        try {
            val n = FrontaTest(novy)
            n.hodiny.cas = EetFormat.parseDateTime("2028-01-02T10:00:00+01:00")!!
            n.odesilac.skript(prijatoPg())
            obnovOk(novy, n.hodiny.cas, zip)
            val c = n.o.ok()
            realne { c.fronta.zpracuj(Spoustec.RUCNE) }
            cekejNa { c.stavyTrzeb().all { it == "POTVRZENA" } }
            cekejNa { !c.frontaImpl.pruchodBezi }
            assertEquals(
                listOf("0"),
                c.driver.radky("SELECT DISTINCT prvni_zaslani FROM pokus_odeslani WHERE stav = 'PRIJATO'", 1),
                "tržbu mohl odeslat už starý telefon: prvni_zaslani=false",
            )
            val roky = assertIs<ExportVysledek.Ok<List<RokEvidence>>>(c.export.roky()).hodnota
            assertEquals(listOf(2027 to 3), roky.filter { it.pocetTrzeb > 0 }.map { it.rok to it.pocetTrzeb })
            val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(2027)).hodnota
            val cil = SbirkaCile()
            assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zapisRocni(e.id, cil))
            assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.potvrd(e.id))
            over(parsujCsv(cil.bajty))
            assertEquals(3, c.historieVse().size)
            c.zavri()
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Export založený před zálohou je po obnově zastaralý, nový jde založit (docs/43 kap. 2.7, `export_dat_*`). */
    @Test
    fun exportZeZalohyJePoObnoveZastaraly() = sCore { a ->
        val f = FrontaTest(a)
        val c0 = f.otevri(trzeb = 0, cert = false) { vlozCertifikat(it) }
        c0.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        f.odesilac.skript(prijatoPg())
        realne { c0.fronta.zpracuj(Spoustec.RUCNE) }
        cekejNa { c0.stavyTrzeb() == listOf("POTVRZENA") && !c0.frontaImpl.pruchodBezi }
        f.hodiny.cas = EetFormat.parseDateTime("2028-01-02T10:00:00+01:00")!!
        val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c0.export.zalozRocni(2027)).hodnota
        assertIs<ExportVysledek.Ok<ExportInfo>>(c0.export.zapisRocni(e.id, SbirkaCile()))
        val zip = c0.vytvorNeboNull()?.bajty
        c0.zavri()
        if (zip == null) return@sCore
        val novy = platforma.novyAdresar()
        try {
            obnovOk(novy, f.hodiny.cas + 600, zip)
            val c = Otevirac(novy, FakeHodiny(f.hodiny.cas + 600)).ok()
            assertEquals(ExportVysledek.Zastaraly, c.export.potvrd(e.id))
            val novyExport = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(2027)).hodnota
            assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zapisRocni(novyExport.id, SbirkaCile()))
            c.zavri()
        } finally {
            platforma.smaz(novy)
        }
    }

    /** Řetěz obnov DB s řádky ve všech tabulkách: každá další záloha projde validátorem bez nálezu. */
    @Test
    fun retezObnovSeVsemiTabulkami() = sCore { a ->
        pripravNaplnenou(a)
        var c = assertIs<OtevreniVysledek.Ok>(Otevirac(a).otevri()).core
        var zip = c.vytvorNeboNull()?.bajty
        val data = c.dataTrzeb()
        c.zavri()
        var cas = CAS_ZALOHY
        // druhý telefon pozadu o den, třetí napřed, čtvrtý zase pozadu
        for ((i, posun) in listOf(-den, 5 * den, -2 * den).withIndex()) {
            val b = zip ?: return@sCore
            cas += posun
            val novy = platforma.novyAdresar()
            try {
                obnovOk(novy, cas, b)
                c = Otevirac(novy, FakeHodiny(cas)).ok()
                assertEquals(data, c.dataTrzeb(), "telefon $i")
                assertEquals(i + 1L, c.driver.dotazLong("SELECT count(*) FROM udalost WHERE typ = 'OBNOVA_ZALOHY'"))
                assertEquals(
                    0L,
                    c.driver.dotazLong("SELECT count(*) FROM cislo_dokladu WHERE stav = 'REZERVOVANO'"),
                    "rezervace propadla",
                )
                val z = assertNotNull(c.vytvorNeboNull())
                assertNull(z.varovani?.odmitnuti, "záloha z telefonu $i nejde obnovit")
                zip = z.bajty
                c.zavri()
            } finally {
                platforma.smaz(novy)
            }
        }
    }

    // --- dotazy filtrované podle OBNOVA_ZALOHY ---

    /** Bez záznamu `OBNOVA_ZALOHY` dávají upravené dotazy totéž co znění před Z3b; po něm starší záznamy neplatí. */
    @Test
    fun dotazyAudituBezObnovyBezeZmeny() = sDb { t ->
        val q = t.db.udalostQueries
        val typ = TypUdalosti.NEVEROHODNY_CAS
        val detaily = listOf("potvrzeno;duvod=A;ted=1;idT=0;idC=0", "potvrzeno;duvod=B;ted=2;idT=0;idC=0", "jiny")
        fun zapis() = detaily.forEachIndexed { i, d -> q.zapsat(t.cas - 100 + i * 100, typ, d) }
        zapis()
        zapis()
        val kde = "FROM udalost WHERE typ = 'NEVEROHODNY_CAS'"
        fun over(popis: String, odId: Long) {
            val navic = "AND id > $odId"
            for (od in listOf(0L, t.cas - 100, t.cas, t.cas + 1, t.cas + 101)) {
                assertEquals(
                    t.d.dotazLong("SELECT count(*) $kde AND cas >= $od $navic"),
                    q.pocetTypuOd(typ, od).executeAsOne(),
                    "$popis pocetTypuOd($od)",
                )
                assertEquals(
                    t.d.dotazLong("SELECT count(*) $kde AND detail = 'jiny' AND cas >= $od $navic"),
                    q.pocetTypuSDetailemOd(typ, "jiny", od).executeAsOne(),
                    "$popis pocetTypuSDetailemOd($od)",
                )
                assertEquals(
                    t.d.dotazLong("SELECT count(*) $kde AND substr(detail, 1, 9) = 'potvrzeno' AND cas >= $od $navic"),
                    q.pocetTypuSPrefixemOd(typ, "potvrzeno", od).executeAsOne(),
                    "$popis pocetTypuSPrefixemOd($od)",
                )
            }
            assertEquals(
                t.d.dotazLong("SELECT max(id) $kde AND substr(detail, 1, 17) = 'potvrzeno;duvod=A' $navic"),
                q.posledniTypuSPrefixem(typ, "potvrzeno;duvod=A").executeAsOneOrNull()?.id,
                "$popis posledniTypuSPrefixem",
            )
            assertEquals(
                t.d.dotazLong("SELECT max(id) $kde AND substr(detail, 1, 10) = 'potvrzeno;' $navic"),
                q.posledniPotvrzeniCasu("potvrzeno;duvod=A;", "potvrzeno;duvod=B;", "nic").executeAsOneOrNull()?.id,
                "$popis posledniPotvrzeniCasu",
            )
        }
        assertEquals(0L, q.idPosledniObnovy().executeAsOne())
        over("bez obnovy", 0)
        assertEquals(6L, q.pocetTypuOd(typ, 0).executeAsOne())
        q.zapsat(t.cas, TypUdalosti.OBNOVA_ZALOHY, "id=x")
        val obnova = t.maxId("udalost")
        assertEquals(obnova, q.idPosledniObnovy().executeAsOne())
        over("po obnově", obnova)
        assertNull(q.posledniTypuSPrefixem(typ, "potvrzeno;").executeAsOneOrNull())
        zapis() // rozhoduje id: záznamy s časem před obnovou, ale zapsané po ní platí
        over("nové po obnově", obnova)
        assertEquals(3L, q.pocetTypuOd(typ, 0).executeAsOne())
    }

    /** Lhůty 24 h a 48 h bez obnovy na sekundu stejné jako dřív; po obnově se posouvá jen 24 h. */
    @Test
    fun lhutyBezObnovyBezeZmeny() = sDb { t ->
        t.pokladna()
        t.trzba()
        t.odmitni(t.trzba())
        val q = t.db.trzbaQueries
        val hranice = listOf(0L, -300, -301, den - 1, den, den + 1, 2 * den - 1, 2 * den, 2 * den + 1)
        fun over(popis: String, zaklad24: Long) {
            for (posun in hranice) {
                val ref = t.cas + posun
                val po24 = if (ref - zaklad24 >= den || t.cas > ref + 300) 1L else 0L
                val po48 = if (posun >= 2 * den) 1L else 0L
                val budouci = if (t.cas > ref + 300) 1L else 0L
                val ocekavano = listOf(1L, po24, po48, budouci)
                val c = q.souhrnCeka(ref).executeAsOne()
                assertEquals(ocekavano, listOf(c.pocet, c.po24h, c.po48h, c.budouci), "$popis čeká $posun")
                val o = q.souhrnOdmitnute(ref).executeAsOne()
                assertEquals(ocekavano, listOf(o.pocet, o.po24h, o.po48h, o.budouci), "$popis odmítnuté $posun")
                val dalsi = listOf(zaklad24 + den, t.cas + 2 * den).filter { it > ref }.minOrNull()
                assertEquals(dalsi, q.nejblizsiHraniceCeka(ref).executeAsOne().hranice, "$popis čeká $posun")
                assertEquals(dalsi, q.nejblizsiHraniceOdmitnute(ref).executeAsOne().hranice, "$popis odmítnuté $posun")
            }
        }
        over("bez obnovy", t.cas)
        t.db.udalostQueries.zapsat(t.cas + 3_600, TypUdalosti.OBNOVA_ZALOHY, "id=x")
        over("po obnově", t.cas + 3_600)
    }

    /** PLAYGROUND: po obnově se Z nevolí a řada pokračuje za posledním číslem ze zálohy. */
    @Test
    fun playgroundPokracujeVRade() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni { vlozCertifikat(it) }
        val posledni = List(3) { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis }.last()
        val zip = c.vytvorNeboNull()?.bajty
        c.zavri()
        if (zip == null) return@sCore
        val novy = platforma.novyAdresar()
        try {
            obnovOk(novy, o.hodiny.cas, zip, EetEnvironment.PLAYGROUND)
            val c2 = Otevirac(novy, FakeHodiny(o.hodiny.cas)).ok()
            assertTrue(c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis > posledni)
            c2.zavri()
        } finally {
            platforma.smaz(novy)
        }
    }
}
