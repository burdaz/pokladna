@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.EetPodpisException
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.pokladna.core.OdpovediVolby
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.PROD
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.pripravProdukci
import cz.ok3nko.pokladna.core.db.prod
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.stavCisla
import cz.ok3nko.pokladna.core.db.volba
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.SbirkaCile
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.docasna
import cz.ok3nko.pokladna.core.fronta.nedoruceno
import cz.ok3nko.pokladna.core.fronta.odmitnuto
import cz.ok3nko.pokladna.core.fronta.pokusy
import cz.ok3nko.pokladna.core.fronta.prijatoPg
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.fronta.stavyTrzeb
import cz.ok3nko.pokladna.core.fronta.udalostiTypu
import cz.ok3nko.pokladna.core.konfigurace.FakeSpravaKlicu
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.PG_A
import cz.ok3nko.pokladna.core.konfigurace.PG_B
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.TEXTY
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * Skutečná záloha z běžné DB **nesmí být odmítnuta** (docs/43 kap. 2.7): stavy vznikají jen přes služby `core`
 * (prodej, fronta s fake odesílačem, import certifikátu, volba Z, uzávěrka, export), záloha přes `Zaloha.vytvor()`.
 * Na iOS (balení zatím stub) se obnova přeskočí.
 */
@Suppress("TooManyFunctions") // jeden test na stav z provozu
class ObnovaProvozTest {
    /** Záloha otevřené DB projde celou obnovou na novém telefonu se stejným časem; `null` = bez balení. */
    private suspend fun PokladnaCore.obnovitelna(cas: Long, popis: String): NahledObnovy? {
        val z = vytvorNeboNull() ?: return null
        val (v, novy) = nactiDoNovehoTelefonu(z.bajty, prostredi, cas = cas)
        platforma.smaz(novy)
        assertEquals("Ok", kodVysledku(v), "skutečná záloha odmítnuta: $popis")
        return assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v).hodnota
    }

    private suspend fun PokladnaCore.klid() {
        cekejNa { !frontaImpl.pruchodBezi }
        realne { delay(200) }
        cekejNa { !frontaImpl.pruchodBezi }
    }

    private suspend fun PokladnaCore.odesli() {
        realne { fronta.zpracuj(Spoustec.RUCNE) }
        klid()
    }

    private suspend fun PokladnaCore.importuj(k: FakeSpravaKlicu, p12: NactenyP12) {
        val s = spravaCertifikatu(k)
        val r = s.importuj(p12)
        val v = if (r is ImportVysledek.VyzadujePotvrzeni) s.importuj(p12, r.varovani) else r
        assertIs<ImportVysledek.Aktivovan>(v)
    }

    private suspend fun FrontaTest.sCertifikatem(trzeb: Int): PokladnaCore = otevri(trzeb = 0, cert = false) { t ->
        vlozCertifikat(t)
        repeat(trzeb) { t.trzba() }
    }

    private suspend fun PokladnaCore.uzavri() {
        val n = assertIs<UzaverkaVysledek.Ok<NavrhUzaverky>>(uzaverky.navrh(0.seconds)).hodnota
        assertIs<UzaverkaVysledek.Ok<*>>(uzaverky.uzavri(n, h(100_000), h(50_000)))
    }

    /** Kód 4 (tržby čekají, blokace), výměna certifikátu, doslání, opakovaný import téhož certifikátu. */
    @Test
    fun kod4AVymenaCertifikatu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3, cert = false)
        val k = FakeSpravaKlicu()
        f.odesilac.skript(odmitnuto(4))
        c.importuj(k, PG_A)
        cekejNa { f.odesilac.pocet == 1 }
        c.klid()
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), realne { c.frontaImpl.blokace() }.blokace)
        c.obnovitelna(f.hodiny.cas, "blokace kódem 4")
        f.hodiny.posun(3_600)
        f.odesilac.skript(prijatoPg())
        c.importuj(k, PG_B)
        cekejNa { c.stavyTrzeb().all { it == "POTVRZENA" } }
        c.klid()
        c.importuj(k, PG_B)
        c.klid()
        assertTrue(c.udalostiTypu("CERTIFIKAT_IMPORT").any { "opakovany=1" in it })
        val n = c.obnovitelna(f.hodiny.cas, "po výměně certifikátu") ?: return@sCore
        assertEquals(2L, n.pocetCertifikatu)
        assertEquals(0L, n.ceka)
    }

    /** Všechny druhy neúspěchu jedné tržby, kód 8 opakovaně, odmítnutí, zásah a nakonec přijetí. */
    @Test
    fun vsechnyDruhyPokusuAzPoPrijeti() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.sCertifikatem(trzeb = 1)
        f.eet.klice.priPodpisu = { throw EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, null, "X") }
        c.odesli()
        f.eet.klice.priPodpisu = {}
        f.odesilac.skript(docasna(8)) // uvolnění blokace hned odesílá
        realne { c.fronta.uvolnitBlokaci(Blokace.PODPIS) }
        c.klid()
        val odpovedi = listOf(
            docasna(8),
            docasna(8),
            docasna(8),
            docasna(-1),
            nedoruceno,
            { z -> EetResult.NeplatnaOdpoved(DuvodNeplatnosti.POK_NEPLATNY, null, z.uuidZpravy, "x", 200, null) },
            { _ -> EetResult.SoapFault(DruhFaultu.SERVER, "Server", "x", 500, null) },
            odmitnuto(3),
        )
        for (r in odpovedi) {
            f.hodiny.posun(7_200)
            f.odesilac.skript(r)
            c.odesli()
            c.obnovitelna(f.hodiny.cas, "po pokusech ${c.pokusy()}")
        }
        val stavy = c.pokusy().map { it.substringBefore('|') }.toSet()
        val ocekavane = "LOKALNI_CHYBA DOCASNA_CHYBA NEDORUCENO NEPLATNA_ODPOVED ODMITNUTO".split(' ').toSet()
        assertEquals(ocekavane, stavy)
        assertEquals(listOf("ODMITNUTA"), c.stavyTrzeb())
        f.odesilac.skript(prijatoPg())
        realne { c.fronta.znovuZaradit(TrzbaId(1)) }
        c.odesli()
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        c.obnovitelna(f.hodiny.cas, "po zásahu a přijetí")
    }

    /** Záloha během odesílání (pokus `PROBIHA`), po přerušení a po opakovaném přijetí. */
    @Test
    fun beziciAPrerusenyPokus() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.sCertifikatem(trzeb = 2)
        f.odesilac.odpoved = { _, _ ->
            CompletableDeferred<Unit>().await()
            error("nedosažitelné")
        }
        val davka = async(Dispatchers.Default) { runCatching { c.fronta.zpracuj(Spoustec.RUCNE) } }
        cekejNa { f.odesilac.pocet == 1 }
        assertEquals(listOf("PROBIHA|||1"), c.pokusy())
        c.obnovitelna(f.hodiny.cas, "během odesílání")
        c.frontaImpl.zastavAPockej(500.milliseconds)
        realne { davka.await() }
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        c.zavri()
        val c2 = f.o.ok()
        c2.obnovitelna(f.hodiny.cas, "po přerušení")
        f.odesilac.skript(prijatoPg())
        c2.odesli()
        cekejNa { c2.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        c2.klid()
        c2.obnovitelna(f.hodiny.cas, "po opakovaném odeslání")
    }

    /** Běžný den: doplatky, kombinovaná QR platba, zrušená QR, storna, vratky bez dokladu, účtenky, uzávěrky. */
    @Test
    fun beznyDenSeVsemiDruhyProdeje() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni { vlozCertifikat(it) }
        val uloz = c.db.konfiguraceQueries::ulozitProdejce
        uloz("Včelařství Novák", "12345678", "Medová 1", null, null, null, null, null, o.hodiny.cas)
        val p = c.prodej.prodejHotove(listOf(pol(cena = 10_000)), h(10_000)).ok()
        o.hodiny.posun(30)
        val qr = c.prodej.rezervujQr(listOf(pol(cena = 10_000)), h(10_000), h(4_000)).ok()
        c.obnovitelna(o.hodiny.cas, "otevřená QR platba")
        o.hodiny.posun(90)
        val kombinovana = c.prodej.zaplacenoQr(qr.poradCis, h(10_000), h(4_000)).ok()
        val zrusena = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        o.hodiny.posun(10)
        c.prodej.zrusQr(zrusena.poradCis).ok()
        c.prodej.storno(p.id, h(3_000), ZpusobVraceni.HOTOVE).ok()
        c.prodej.storno(p.id, h(7_000), ZpusobVraceni.PREVOD).ok()
        c.prodej.storno(kombinovana.id, h(10_000), ZpusobVraceni.PREVOD).ok()
        c.prodej.vratkaBezVazby(h(1_234), ZpusobVraceni.HOTOVE, DuvodBezVazby.PRODEJ_NEDOSTUPNY, "2610000123").ok()
        c.prodej.vratkaBezVazby(h(50), ZpusobVraceni.PREVOD, DuvodBezVazby.JINE_ZARIZENI, "P-2/15#a_b c.d,e:f;g").ok()
        val bezPolozek = c.prodej.vratkaBezVazby(h(50), ZpusobVraceni.HOTOVE, DuvodBezVazby.JINE_ZARIZENI).ok()
        for (t in listOf(p.id, kombinovana.id, bezPolozek.id)) {
            assertIs<VysledekUctenky.Ok<*>>(c.uctenky.vydej(t, KanalUctenky.PDF, null, TEXTY))
            assertIs<VysledekUctenky.Ok<*>>(c.uctenky.vydej(t, KanalUctenky.DISPLEJ, null, TEXTY))
        }
        c.uzavri()
        c.uzavri() // prázdná uzávěrka hned po první
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.uzavri()
        val n = c.obnovitelna(o.hodiny.cas, "běžný den") ?: return@sCore
        assertEquals(9L, n.pocetTrzeb)
    }

    /** Změna EIČ a pokladny s neodeslanými tržbami původního EIČ. */
    @Test
    fun zmenaEicAPokladny() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni { vlozCertifikat(it) }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.posun(60)
        assertEquals(
            ZmenaZVysledek.Zmeneno(true),
            c.konfigurace.upravPokladnu(
                UdajePokladny("CZ9900000001", 11, "MOBIL/ab_1 #2", 3_000),
                VarovaniUdaju.entries.toSet(),
            ),
        )
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val n = c.obnovitelna(o.hodiny.cas, "změna EIČ") ?: return@sCore
        assertEquals("CZ9900000001", n.pokladna!!.eic)
    }

    /**
     * PRODUKCE: QR zaplacená před restartem řady – změna Z během roku, čekající na vyřízení, pak zaevidovaná
     * ([zaevidovat]) nebo odmítnutá.
     */
    private fun qrPoRestartu(zaevidovat: Boolean) = sCore { a ->
        val o = Otevirac(a)
        var porad = ""
        val inst = pripravProdukci(a) { t ->
            t.pokladna(1)
            vlozCertifikat(t)
            porad = t.rezervace(6_000, 10_000, polozek = 2, rok = STARSI)
        }
        o.trezor.znacka = Trezor.Nalezeno(inst)
        o.trezor.stavy[PROD] = mutableListOf(StavRady(STARSI, 1, 3))
        val c = o.prod()
        o.hodiny.posun(600)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.zaplacenoQr(porad, h(10_000), h(4_000)))
        c.obnovitelna(o.hodiny.cas, "před volbou Z po restartu řady")
        o.hodiny.posun(600)
        val volba = c.volba(c.rozhodnutiZarizeni.value!!)
        assertEquals(ZmenaZVysledek.Zmeneno(true), c.zvolZ(volba, 2, "MOBIL-AB23", OdpovediVolby(null, false)))
        assertEquals("PROPADLO/NEDOKONCENO", c.stavCisla(porad))
        c.obnovitelna(o.hodiny.cas, "propadlá QR čeká na vyřízení")
        o.hodiny.posun(600)
        if (zaevidovat) {
            c.prodej.zaevidujPropadlouQr(porad, h(10_000), h(4_000)).ok()
        } else {
            c.prodej.odmitniPropadlouQr(porad).ok()
        }
        val n = c.obnovitelna(o.hodiny.cas, "vyřízená QR po restartu") ?: return@sCore
        assertEquals(if (zaevidovat) 1L else 0L, n.pocetTrzeb)
        assertEquals(2, n.pokladna!!.z)
        assertTrue(n.vyloucenaZ.map { it.z }.containsAll(listOf(1, 2)), "${n.vyloucenaZ.map { it.z }}")
    }

    @Test
    fun qrPoRestartuZaevidovana() = qrPoRestartu(zaevidovat = true)

    @Test
    fun qrPoRestartuOdmitnuta() = qrPoRestartu(zaevidovat = false)

    /** Dva roky přes Nový rok (SEČ), roční export s potvrzením a uzávěrka přes přelom roku. */
    @Test
    fun dvaRokySRocnimExportem() = sCore { a ->
        val f = FrontaTest(a)
        f.hodiny.cas = EetFormat.parseDateTime("2027-12-31T23:59:30+01:00")!!
        val c = f.otevri(trzeb = 0, cert = false) { vlozCertifikat(it) }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        val qr = c.prodej.rezervujQr(listOf(pol()), h(4_500)).ok()
        f.hodiny.posun(60) // QR přidělená v roce 2027, zaplacená v roce 2028
        val t = c.prodej.zaplacenoQr(qr.poradCis, h(4_500), h(0)).ok()
        assertEquals("2700000002", t.poradCis)
        assertEquals("2800000001", c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok().poradCis)
        c.odesli()
        cekejNa { c.stavyTrzeb().all { it == "POTVRZENA" } }
        c.klid()
        val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(2027)).hodnota
        c.obnovitelna(f.hodiny.cas, "založený export bez otisku")
        assertIs<ExportVysledek.Ok<*>>(c.export.zapisRocni(e.id, SbirkaCile()))
        assertIs<ExportVysledek.Ok<*>>(c.export.potvrd(e.id))
        c.uzavri()
        val n = c.obnovitelna(f.hodiny.cas, "dva roky s ročním exportem") ?: return@sCore
        assertEquals(3L, n.pocetTrzeb)
        assertEquals("2800000001", n.posledniCislo)
    }

    /** Hodiny telefonu šly o den zpět, obsluha potvrdila čas a prodávala dál; vrací otevřenou pokladnu. */
    private suspend fun Otevirac.posHodinyZpet(): PokladnaCore {
        val c = prodejni { vlozCertifikat(it) }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        hodiny.cas -= 86_400
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        c.prodej.potvrdCasTelefonu(assertNotNull(n.potvrzeni)).ok()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        return c
    }

    @Test
    fun potvrzenyCasPoDohnaniHodin() = sCore { a ->
        val o = Otevirac(a)
        val c = o.posHodinyZpet()
        o.hodiny.posun(86_400)
        c.obnovitelna(o.hodiny.cas, "potvrzený čas, záloha po dohnání hodin")
    }

    /** Vrácení hodin v toleranci kontroly (300 s) nechá poslední tržbu v budoucnosti; záloha projde. */
    @Test
    fun trzbaVBudoucnostiDoPetiMinut() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni { vlozCertifikat(it) }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        o.hodiny.cas -= 300
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.obnovitelna(o.hodiny.cas, "tržba 300 s v budoucnosti")
    }

    /**
     * Telefon měl při prodeji hodiny napřed, po opravě obsluha čas potvrdila a prodává dál. Tržba z budoucnosti je
     * v evidenci natrvalo; časy po záloze obnovu nezastaví, jen varují (rozhodnutí autora): záloha se vytvoří i obnoví,
     * vytvoření ani náhled neodmítne a varování ukáže počet záznamů z budoucnosti.
     */
    @Test
    fun trzbaVBudoucnostiPoPotvrzeniCasu() = sCore { a ->
        val o = Otevirac(a)
        val c = o.posHodinyZpet()
        val z = c.vytvorNeboNull() ?: return@sCore
        val pri = assertNotNull(z.varovani?.casy, "vytvoření zálohy má varovat před časy z budoucnosti")
        assertTrue(pri.pocet > 0)
        val (v, novy) = nactiDoNovehoTelefonu(z.bajty, c.prostredi, cas = o.hodiny.cas)
        platforma.smaz(novy)
        val n = assertIs<ObnovaVysledek.Ok<NahledObnovy>>(v, "časy z budoucnosti obnovu nezastaví").hodnota
        assertNotNull(n.varovaniCasu, "náhled má varovat před časy z budoucnosti")
    }

    /**
     * Hodiny telefonu byly při odeslání pozadu o víc než 24 h: FS tržbu přijala a `dat_prij` je správný čas, tedy
     * po zálože. Obnova projde s varováním (dříve falešné odmítnutí `dat_prij`).
     */
    @Test
    fun hodinyPozaduOViceNezDenPriPrijeti() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.sCertifikatem(trzeb = 1)
        f.odesilac.skript(prijatoPg(datPrij = f.hodiny.cas + 2 * 86_400))
        c.odesli()
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
        f.hodiny.posun(2 * 86_400)
        val n = c.obnovitelna(f.hodiny.cas, "dat_prij o dva dny po odeslání") ?: return@sCore
        assertNotNull(n.varovaniCasu, "dat_prij po záloze se ukáže jako varování")
    }
}
