@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.overeni

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.Varovani
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.format.EetFormat
import cz.ok3nko.eet.odesilani.DruhChybyPripravy
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.eet.odesilani.PripravenaZprava
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.fronta.FrontaTest
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.fronta.PodpisProcesu
import cz.ok3nko.pokladna.core.fronta.PolitikaProstredi
import cz.ok3nko.pokladna.core.fronta.nedoruceno
import cz.ok3nko.pokladna.core.fronta.pocet
import cz.ok3nko.pokladna.core.fronta.skript
import cz.ok3nko.pokladna.core.fronta.udalostiTypu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.fetchAndIncrement
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * REQ 3 (docs/36 kap. 10.1): test spojení ověřovací zprávou. Fake odesílač a klíče jako ve frontě; bez sítě.
 */
class OvereniSpojeniTest {
    private val tabulky =
        listOf("trzba", "cislo_dokladu", "pokus_odeslani", "ciselna_rada", "rezervace_qr", "varovani")

    /** Počty řádků tabulek, které ověření nesmí změnit, a audity jiných typů než `OVERENI_SPOJENI`. */
    private fun PokladnaCore.snimek(): List<Long> {
        val radky = tabulky.map { pocet("SELECT count(*) FROM $it") }
        val jine = pocet("SELECT count(*) FROM udalost WHERE typ != 'OVERENI_SPOJENI'")
        return radky + jine + pocet("SELECT coalesce(sum(posledni), 0) FROM ciselna_rada")
    }

    private fun overenoOk(
        test: Boolean = true,
        varovani: List<Varovani> = emptyList(),
    ): (PripravenaZprava) -> EetResult = { z -> EetResult.OverenoOk(test, z.uuidZpravy, varovani, false, 200, "tx") }

    /** Chyba s kladným kódem z playgroundu (`test=true`). */
    private fun odmitnutoPg(kod: Int): (PripravenaZprava) -> EetResult =
        { z -> EetResult.Odmitnuto(kod, "x", z.uuidZpravy, true, 200, null) }

    private fun PokladnaCore.certId(): Long = pocet("SELECT id FROM certifikat")

    private suspend fun jenOvereni(
        a: String,
        f: FrontaTest,
        pokladna: Boolean = true,
        cert: Boolean = true,
    ): PokladnaCore {
        pripravDb(a, PLAYGROUND, RezimDb.JEN_OVERENI) { t ->
            if (pokladna) t.pokladna()
            if (cert) t.certifikat(aktivni = true)
        }
        f.o.fronta = NastaveniFronty()
        return assertIs<OtevreniVysledek.Ok>(f.o.otevri(PLAYGROUND, RezimDb.JEN_OVERENI)).core
    }

    @Test
    fun kod0VPlaygroundu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.odesilac.skript(overenoOk())
        val pred = c.snimek()
        val v = realne { c.overeni.overSpojeni() }
        val ok = assertIs<VysledekOvereniSpojeni.Ok>(v)
        assertEquals(PLAYGROUND, ok.prostredi)
        assertEquals(emptyList(), ok.varovani)
        val zprava = f.odesilac.odeslane.load().single()
        assertEquals(
            listOf("vysledek=OK;kod=0;cert=${c.certId()};uuid=${zprava.uuidZpravy.lowercase()}"),
            c.udalostiTypu("OVERENI_SPOJENI"),
        )
        // hlavička: ověřovací mód, první zaslání; Data: pevné číslo mimo řadu, celková částka
        val (h, data) = f.odesilac.pripravene.load().single()
        assertEquals(true, h.overeni)
        assertTrue(h.prvniZaslani)
        assertTrue(data.contains("porad_cis=\"${OvereniSpojeniImpl.PORAD_CIS}\""), data)
        assertTrue(data.contains("celk_trzba=\"1.00\""), data)
        assertEquals(true, zprava.overeni)
        assertEquals(pred, c.snimek())
    }

    @Test
    fun varovaniFsSeVraci() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.odesilac.skript(overenoOk(varovani = listOf(Varovani(1, "x"), Varovani(5, "y"))))
        val ok = assertIs<VysledekOvereniSpojeni.Ok>(realne { c.overeni.overSpojeni() })
        assertEquals(listOf(1, 5), ok.varovani)
    }

    @Test
    fun jenOvereniVPlaygroundu() = sCore { a ->
        val f = FrontaTest(a)
        val c = jenOvereni(a, f)
        f.odesilac.skript(overenoOk())
        assertIs<VysledekOvereniSpojeni.Ok>(realne { c.overeni.overSpojeni() })
        assertEquals(1, c.udalostiTypu("OVERENI_SPOJENI").size)
        assertEquals(0L, c.pocet("SELECT count(*) FROM trzba"))
    }

    @Test
    fun produkceJeZavrenaBezJedinehoVolaniEet() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 0) // certifikát i pokladna jsou, brána B-2 je zavřená
        f.odesilac.skript(overenoOk(test = false))
        val pred = c.snimek()
        assertEquals(VysledekOvereniSpojeni.Zavreno, realne { c.overeni.overSpojeni() })
        assertEquals(VysledekOvereniSpojeni.Zavreno, realne { c.overeni.overSpojeni() })
        assertEquals(0, f.eet.tovarna.vytvoreni.load(), "továrna odesílačů se nesmí volat")
        assertEquals(0, f.odesilac.pocet)
        assertTrue(f.odesilac.pripravene.load().isEmpty())
        assertEquals(0, f.eet.klice.podepisovacu.load())
        assertEquals(0, f.eet.klice.podpisu.load())
        assertEquals(emptyList(), c.udalostiTypu("OVERENI_SPOJENI"))
        assertEquals(pred, c.snimek())
    }

    @Test
    fun branaOvereniJeZavrenaJenProProdukci() {
        assertFalse(PolitikaProstredi.overeniPovoleno(PRODUKCE))
        assertTrue(PolitikaProstredi.overeniPovoleno(PLAYGROUND))
        for ((eet, core) in listOf(false to false, true to false, false to true)) {
            assertFalse(PolitikaProstredi.overeniPovolenoPro(PRODUKCE, eet, core), "$eet $core")
        }
        assertTrue(PolitikaProstredi.overeniPovolenoPro(PRODUKCE, true, true))
        assertTrue(PolitikaProstredi.overeniPovolenoPro(PLAYGROUND, false, false))
    }

    /** Fáze 5 (brána otevřená jen v testu): v PRODUKCI musí `test` odpovídat prostředí (`false`). */
    @Test
    fun produkceSOtevrenouBranouKontrolujeTest() = sCore { a ->
        val f = FrontaTest(a, PRODUKCE)
        val c = f.otevri(trzeb = 0)
        val sluzba = OvereniSpojeniImpl(
            PRODUKCE, c.zapis, c.brana, c.db, f.eet.parametry, { f.odesilac }, PodpisProcesu.VYCHOZI, c.ted, { null },
            ::epochSecondsNow, EetFormat::newUuid, null,
        ) { PolitikaProstredi.overeniPovolenoPro(it, branaEet = true, branaCore = true) }
        f.odesilac.skript(overenoOk(test = true))
        assertEquals(VysledekOvereniSpojeni.ProstrediNesedi, realne { sluzba.overSpojeni() })
        f.odesilac.skript(overenoOk(test = false))
        assertEquals(PRODUKCE, assertIs<VysledekOvereniSpojeni.Ok>(realne { sluzba.overSpojeni() }).prostredi)
        assertEquals(
            listOf("PROSTREDI", "OK"),
            c.udalostiTypu("OVERENI_SPOJENI").map { it.substringAfter("vysledek=").substringBefore(';') },
        )
    }

    private fun overeni(
        nazev: String,
        odpoved: (PripravenaZprava) -> EetResult,
        ocekavano: VysledekOvereniSpojeni,
        audit: String,
    ) = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.odesilac.skript(odpoved)
        val pred = c.snimek()
        assertEquals(ocekavano, realne { c.overeni.overSpojeni() }, nazev)
        val u = c.udalostiTypu("OVERENI_SPOJENI").single()
        assertTrue(u.startsWith("vysledek=$audit"), u)
        assertTrue(u.contains(";cert=${c.certId()}"), u)
        assertEquals(pred, c.snimek(), nazev)
    }

    @Test
    fun odmitnutiKladnyKod() = overeni(
        "kód 4",
        odmitnutoPg(4),
        VysledekOvereniSpojeni.Odmitnuto(4),
        "ODMITNUTO;kod=4;",
    )

    @Test
    fun odmitnutiKod2() = overeni("kód 2", odmitnutoPg(2), VysledekOvereniSpojeni.Odmitnuto(2), "ODMITNUTO;kod=2;")

    @Test
    fun kod8JeDocasnaChyba() = overeni(
        "kód 8",
        { z -> EetResult.DocasnaChyba(8, "x", z.uuidZpravy, true, 200, null) },
        VysledekOvereniSpojeni.DocasnaChyba(8),
        "DOCASNA_CHYBA;kod=8;",
    )

    @Test
    fun docasnaChyba() = overeni(
        "kód −1",
        { z -> EetResult.DocasnaChyba(-1, "x", z.uuidZpravy, true, 200, null) },
        VysledekOvereniSpojeni.DocasnaChyba(-1),
        "DOCASNA_CHYBA;kod=-1;",
    )

    @Test
    fun faultServerJeDocasny() = overeni(
        "Fault Server",
        { EetResult.SoapFault(DruhFaultu.SERVER, "soap:Server", "x", 500, null) },
        VysledekOvereniSpojeni.DocasnaChyba(null),
        "NEDORUCENO;",
    )

    @Test
    fun faultClientJeOdmitnuti() = overeni(
        "Fault Client",
        { EetResult.SoapFault(DruhFaultu.CLIENT, "soap:Client", "x", 500, null) },
        VysledekOvereniSpojeni.Odmitnuto(null),
        "NEPLATNA_ODPOVED;",
    )

    @Test
    fun nedoruceno() = overeni(
        "nedoručeno",
        nedoruceno,
        VysledekOvereniSpojeni.Nedoruceno(DuvodNedoruceni.SIT),
        "NEDORUCENO;",
    )

    @Test
    fun neplatnaOdpoved() = overeni(
        "neplatná odpověď",
        { z -> EetResult.NeplatnaOdpoved(DuvodNeplatnosti.STRUKTURA, null, z.uuidZpravy, "x", 200, null) },
        VysledekOvereniSpojeni.NeplatnaOdpoved,
        "NEPLATNA_ODPOVED;",
    )

    @Test
    fun potvrzeniMistoChyby0JeNeplatnaOdpoved() = overeni(
        "Prijato u ověřovací zprávy",
        { z -> EetResult.Prijato("a-b-c-d-ff", z.uuidZpravy, z.datOdesl, true, emptyList(), false, 200, null) },
        VysledekOvereniSpojeni.NeplatnaOdpoved,
        "NEPLATNA_ODPOVED;",
    )

    @Test
    fun cizeUuidJeNeplatnaOdpoved() = overeni(
        "cizí UUID",
        { EetResult.OverenoOk(true, "00000000-0000-4000-8000-000000000000", emptyList(), false, 200, null) },
        VysledekOvereniSpojeni.NeplatnaOdpoved,
        "NEPLATNA_ODPOVED;",
    )

    @Test
    fun testNesediSPlaygroundem() = overeni(
        "test=false z PG",
        overenoOk(test = false),
        VysledekOvereniSpojeni.ProstrediNesedi,
        "PROSTREDI;",
    )

    @Test
    fun testNesediUChybyAOdmitnuti() = overeni(
        "Chyba s test=false z PG",
        { z -> EetResult.Odmitnuto(4, "x", z.uuidZpravy, false, 200, null) },
        VysledekOvereniSpojeni.ProstrediNesedi,
        "PROSTREDI;",
    )

    @Test
    fun bezCertifikatu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0, cert = false)
        assertEquals(VysledekOvereniSpojeni.CertifikatChybi, realne { c.overeni.overSpojeni() })
        assertEquals(0, f.odesilac.pocet)
        assertEquals(emptyList(), c.udalostiTypu("OVERENI_SPOJENI")) // trigger vyžaduje existující certifikát
    }

    @Test
    fun bezPokladny() = sCore { a ->
        val f = FrontaTest(a)
        val c = jenOvereni(a, f, pokladna = false)
        assertEquals(VysledekOvereniSpojeni.Nenakonfigurovano, realne { c.overeni.overSpojeni() })
        assertEquals(0, f.odesilac.pocet)
    }

    private fun certifikatNepouzitelny(platnyOd: String, platnyDo: String) = sCore { a ->
        val f = FrontaTest(a)
        pripravDb(a, PLAYGROUND, RezimDb.JEN_OVERENI) { t ->
            t.pokladna()
            t.vlozCertifikat(
                t.certifikatRadek(aktivni = true) + ("platny_od" to platnyOd) + ("platny_do" to platnyDo),
            )
        }
        f.o.fronta = NastaveniFronty()
        val c = assertIs<OtevreniVysledek.Ok>(f.o.otevri(PLAYGROUND, RezimDb.JEN_OVERENI)).core
        assertEquals(VysledekOvereniSpojeni.CertifikatNepouzitelny, realne { c.overeni.overSpojeni() })
        assertEquals(0, f.odesilac.pocet)
        assertEquals(0, f.eet.klice.podepisovacu.load())
    }

    @Test
    fun prosleCertifikat() = certifikatNepouzitelny("1700000000", "1700000100")

    @Test
    fun certifikatSPlatnostiZaRezervou() = certifikatNepouzitelny("1700000000", "${epochSecondsNow() + 300}")

    @Test
    fun budouciCertifikat() = certifikatNepouzitelny("${epochSecondsNow() + 100_000}", "${epochSecondsNow() + 200_000}")

    @Test
    fun podepisovacSelheje() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.eet.klice.vyjimkaPodepisovace = IllegalStateException("tajne-heslo")
        assertEquals(
            VysledekOvereniSpojeni.LokalniChyba(DruhChybyPripravy.PODPIS),
            realne { c.overeni.overSpojeni() },
        )
        assertEquals(0, f.odesilac.pocet)
        val u = c.udalostiTypu("OVERENI_SPOJENI").single()
        assertEquals("vysledek=LOKALNI_CHYBA;cert=${c.certId()}", u)
        assertFalse(f.log.text().contains("tajne-heslo"))
    }

    @Test
    fun odesliHaziVyjimku() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.odesilac.odpoved = { _, _ -> throw IllegalArgumentException("stare") }
        assertEquals(VysledekOvereniSpojeni.Chyba("IllegalArgumentException"), realne { c.overeni.overSpojeni() })
        assertTrue(c.udalostiTypu("OVERENI_SPOJENI").single().startsWith("vysledek=PRERUSENO;cert="))
    }

    @Test
    fun tovarnaOdmitneProstredi() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        f.eet.tovarna.vyjimka = IllegalArgumentException("nepovolené prostředí")
        assertEquals(VysledekOvereniSpojeni.Zavreno, realne { c.overeni.overSpojeni() })
        assertEquals(0, f.odesilac.pocet)
    }

    @Test
    fun zavrenaDb() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        realne { c.zavri() }
        assertEquals(VysledekOvereniSpojeni.DbNedostupna(ZdraviDb.ZAVRENA), realne { c.overeni.overSpojeni() })
        assertEquals(0, f.odesilac.pocet)
    }

    @Test
    fun mezniDobaNejmene2s() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        val mezni = AtomicInt(0)
        f.odesilac.odpoved = { z, t ->
            mezni.fetchAndIncrement()
            assertEquals(2_000L, t)
            OdeslaniVysledek(EetResult.OverenoOk(true, z.uuidZpravy, emptyList(), false, 200, null), 1, 1)
        }
        assertIs<VysledekOvereniSpojeni.Ok>(realne { c.overeni.overSpojeni() })
        assertEquals(1, mezni.load())
    }

    @Test
    fun cekajiciTrzbaAFrontaZustanouBezeZmeny() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(overenoOk())
        val pred = c.snimek()
        assertIs<VysledekOvereniSpojeni.Ok>(realne { c.overeni.overSpojeni() })
        assertEquals(listOf("CEKA"), c.driver.radky("SELECT stav_eet FROM trzba", 1))
        assertEquals(0L, c.pocet("SELECT count(*) FROM pokus_odeslani"))
        assertEquals(pred, c.snimek())
        assertEquals(1, f.odesilac.pocet) // jen ověřovací zpráva
    }

    @Test
    fun souberneVolaniSeRadiZaSebe() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 0)
        val bezi = AtomicInt(0)
        val nejvic = AtomicInt(0)
        f.odesilac.odpoved = { z, _ ->
            val ted = bezi.fetchAndIncrement() + 1
            if (ted > nejvic.load()) nejvic.store(ted)
            delay(100)
            bezi.store(bezi.load() - 1)
            OdeslaniVysledek(EetResult.OverenoOk(true, z.uuidZpravy, emptyList(), false, 200, null), 1, 1)
        }
        val vysledky = withContext(Dispatchers.Default) {
            val l = mutableListOf<VysledekOvereniSpojeni>()
            val m = Mutex()
            coroutineScope {
                repeat(3) {
                    launch {
                        val v = c.overeni.overSpojeni()
                        m.withLock { l += v }
                    }
                }
            }
            l
        }
        assertEquals(3, vysledky.count { it is VysledekOvereniSpojeni.Ok })
        assertEquals(1, nejvic.load())
        assertNull(vysledky.firstOrNull { it !is VysledekOvereniSpojeni.Ok })
        assertEquals(3, f.odesilac.pocet)
    }
}
