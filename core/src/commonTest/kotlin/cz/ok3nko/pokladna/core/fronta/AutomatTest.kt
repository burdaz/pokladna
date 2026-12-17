@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DruhFaultu
import cz.ok3nko.eet.api.DuvodNeplatnosti
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.eet.odesilani.OdeslaniVysledek
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.radky
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** docs/28 kap. 4, 6, 15 (AutomatTest, DataPokusuTest, ZabraniTest): přechody T4–T10, klasifikace v dávce. */
class AutomatTest {
    @Test
    fun davkaOdesleVsechnyCekajici() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("POTVRZENA", "POTVRZENA", "POTVRZENA"), c.stavyTrzeb())
        assertEquals(List(3) { "PRIJATO|||1" }, c.pokusy())
        assertEquals(3, f.odesilac.pocet)
        // hlavička: ostrý mód, certifikát z DB pod aliasem prostředí
        assertTrue(f.eet.klice.aliasy.load().all { it.startsWith("eet-pg-") })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(3, f.odesilac.pocet) // potvrzená tržba se nikdy neodešle
    }

    @Test
    fun opakovaniNoveUuidStejnaDataPrvniZaslaniFalse() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val data = c.driver.radky("SELECT data_xml FROM trzba", 1)
        f.odesilac.skript(nedoruceno, prijatoPg())
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("NEDORUCENO|SIT||1", "PRIJATO|||0"), c.pokusy())
        val z = f.odesilac.odeslane.load()
        assertNotEquals(z[0].uuidZpravy, z[1].uuidZpravy)
        assertTrue(z[0].prvniZaslani)
        assertTrue(!z[1].prvniZaslani)
        assertEquals(data, c.driver.radky("SELECT data_xml FROM trzba", 1)) // Data se nemění
        val uuidDb = c.driver.radky("SELECT uuid_zpravy FROM pokus_odeslani ORDER BY id", 1)
        assertEquals(z.map { it.uuidZpravy }, uuidDb)
    }

    @Test
    fun k6PrvniOsmickaPokracujeDruhaBackoff() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3)
        f.odesilac.skript(docasna(8), docasna(8), prijatoPg())
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("DOCASNA_CHYBA||8|1", "DOCASNA_CHYBA||8|1"), c.pokusy())
        // backoff tržby (kód 8) nastaven, třetí tržba nečekala
        assertEquals(2L, c.pocet("SELECT count(*) FROM trzba WHERE dalsi_pokus_po IS NOT NULL"))
        assertTrue(c.frontaImpl.backoff.aktivni())
        // PLAN backoff respektuje, PRODEJ ne; backoff tržeb přeskočí, RUCNE ho ignoruje
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.PLAN) })
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PRODEJ) })
        assertEquals("POTVRZENA", c.stavyTrzeb()[2])
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb().take(2))
        // N10: PRIJATO zrušilo backoff tržeb z kódu 8
        assertEquals(0L, c.pocet("SELECT count(*) FROM trzba WHERE dalsi_pokus_po IS NOT NULL"))
    }

    @Test
    fun rucneIgnorujeBackoffTrzby() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(
            { z -> EetResult.NeplatnaOdpoved(DuvodNeplatnosti.STRUKTURA, null, z.uuidZpravy, "p", 200, null) },
            prijatoPg(),
        )
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PRODEJ) })
        assertEquals(1L, c.pocet("SELECT count(*) FROM trzba WHERE dalsi_pokus_po IS NOT NULL"))
        // PRODEJ backoff tržby respektuje
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.PRODEJ) })
        assertEquals(1, f.odesilac.pocet)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("POTVRZENA"), c.stavyTrzeb())
    }

    @Test
    fun o4bDveNeplatnePoSobeKonecABackoff() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3)
        f.odesilac.skript({ z ->
            EetResult.NeplatnaOdpoved(DuvodNeplatnosti.POK_NEPLATNY, "X", z.uuidZpravy, "p", 200, null)
        })
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(2, f.odesilac.pocet)
        assertEquals(listOf("duvod=POK_NEPLATNY"), c.udalostiTypu("NEPLATNA_ODPOVED"))
        // 1×/24 h
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(1, c.udalostiTypu("NEPLATNA_ODPOVED").size)
    }

    @Test
    fun odmitnutiAR29Systemova() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3)
        f.odesilac.skript(odmitnuto(3))
        assertEquals(VysledekDavky.KonecPoOdmitnuti, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals("ODMITNUTA", c.stavyTrzeb()[0])
        // druhé stejné odmítnutí → SYSTEMOVA (R29), audit s verzí
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertTrue(
            c.udalostiTypu("BLOKACE").any {
                it.startsWith("blokace=SYSTEMOVA;zdroj=POKUS;") &&
                    it.endsWith(";verze=7")
            },
        )
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(2, f.odesilac.pocet)
        // zásah řezem uvolní
        f.odesilac.skript(prijatoPg())
        assertEquals(ZasahVysledek.Ok, realne { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) })
        cekejNa { c.stavyTrzeb()[2] == "POTVRZENA" }
        assertEquals(ZasahVysledek.NeniCo, realne { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) })
    }

    @Test
    fun kod4TrzbaCekaCertifikatOdmitnut() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(odmitnuto(4))
        assertEquals(VysledekDavky.Blokovano(Blokace.CERTIFIKAT_ODMITNUT), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("CEKA", "CEKA"), c.stavyTrzeb())
        assertEquals(1, f.odesilac.pocet)
    }

    @Test
    fun kod6EicAFaultClient() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(odmitnuto(6))
        assertEquals(VysledekDavky.Blokovano(Blokace.EIC), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals("ODMITNUTA", c.stavyTrzeb()[0])
    }

    @Test
    fun faultServerJeDocasnyFaultClientOdmitnuti() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript({ EetResult.SoapFault(DruhFaultu.SERVER, "soap:Server", "x", 500, null) })
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("DOCASNA_CHYBA|FAULT_SERVER||1"), c.pokusy())
        f.odesilac.skript({ EetResult.SoapFault(DruhFaultu.CLIENT, "soap:Client", "x", 500, null) })
        assertEquals(VysledekDavky.KonecPoOdmitnuti, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals("ODMITNUTO|FAULT_CLIENT||0", c.pokusy()[1])
        assertEquals(listOf("ODMITNUTA"), c.stavyTrzeb())
    }

    @Test
    fun kritickaNeplatnaBlokujeOdpovedProstredi() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript({ z ->
            EetResult.Prijato(
                pokPro(z.uuidZpravy, cz.ok3nko.eet.api.EetEnvironment.PRODUKCE),
                z.uuidZpravy,
                z.datOdesl,
                false,
                emptyList(),
                false,
                200,
                null,
            )
        })
        assertEquals(VysledekDavky.Blokovano(Blokace.ODPOVED_PROSTREDI), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("NEPLATNA_ODPOVED|TEST_PRIZNAK||1"), c.pokusy())
        assertTrue(c.driver.radky("SELECT text FROM pokus_odeslani", 1).single().startsWith("pok="))
        assertEquals(VysledekDavky.Blokovano(Blokace.ODPOVED_PROSTREDI), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(1, f.odesilac.pocet)
    }

    @Test
    fun znovuZaraditAudituje() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(odmitnuto(3))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(listOf("ODMITNUTA"), c.stavyTrzeb())
        f.odesilac.skript(prijatoPg())
        assertEquals(ZasahVysledek.Ok, realne { c.fronta.znovuZaradit(TrzbaId(1)) })
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertTrue(c.udalostiTypu("ZASAH_ODMITNUTA").single().startsWith("trzba=1;pokus="))
        assertEquals(ZasahVysledek.NeniCo, realne { c.fronta.znovuZaradit(TrzbaId(1)) })
        assertEquals(ZasahVysledek.NelzeUvolnit, realne { c.fronta.uvolnitBlokaci(Blokace.CERT_NEPOUZITELNY) })
    }

    @Test
    fun lokalniChybyPripravy() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.eet.klice.priPodpisu = {
            throw cz.ok3nko.eet.crypto.EetPodpisException(
                cz.ok3nko.eet.crypto.DruhChybyPodpisu.KLIC_DOCASNE_NEDOSTUPNY,
                null,
                "X",
            )
        }
        assertEquals(VysledekDavky.CekaNaOdemceni, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("LOKALNI_CHYBA|KLIC_DOCASNE_NEDOSTUPNY||1"), c.pokusy())
        // D-f: druhý v popředí → PODPIS
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.eet.klice.priPodpisu =
            {
                throw cz.ok3nko.eet.crypto.EetPodpisException(
                    cz.ok3nko.eet.crypto.DruhChybyPodpisu.KLIC_CHYBI,
                    null,
                    "X",
                )
            }
        realne { c.fronta.uvolnitBlokaci(Blokace.PODPIS) }
        cekejNa { c.pokusy().size == 3 && !c.pokusy()[2].startsWith("PROBIHA") }
        assertEquals("LOKALNI_CHYBA|KLIC_CHYBI||1", c.pokusy()[2])
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(0, f.odesilac.pocet)
        // výjimka z podepisovače → PODPIS
        f.eet.klice.priPodpisu = {}
        f.eet.klice.vyjimkaPodepisovace = IllegalStateException("tajný alias")
        realne { c.fronta.uvolnitBlokaci(Blokace.PODPIS) }
        cekejNa { c.pokusy().size == 4 && !c.pokusy()[3].startsWith("PROBIHA") }
        assertEquals("LOKALNI_CHYBA|PODPIS||1", c.pokusy()[3])
        assertTrue(
            c.driver.radky("SELECT text FROM pokus_odeslani WHERE id = 4", 1).single() ==
                "podepisovac: IllegalStateException",
        )
    }

    @Test
    fun sestaveniJeSystemova() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.eet.klice.vyjimkaPodepisovace = null
        // vadný certifikát v podpisu se projeví jako PODPIS; SESTAVENI vyvolá chyba vlastního kódu – tu simuluje
        // odesílač s vadnou přípravou
        val o = object : cz.ok3nko.eet.odesilani.EetOdesilac by f.odesilac {
            override fun priprav(
                signer: cz.ok3nko.eet.crypto.EetSigner,
                hlavicka: cz.ok3nko.eet.model.TrzbaHlavicka,
                dataElement: String,
            ) = cz.ok3nko.eet.odesilani.Priprava.Chyba(cz.ok3nko.eet.odesilani.DruhChybyPripravy.SESTAVENI, "test")
        }
        f.eet.tovarna.vyjimka = null
        val tov = FakeOdesilacFactory(mapOf(f.prostredi to o))
        c.zavri()
        f.o.eet = cz.ok3nko.pokladna.core.platform.ParametryEet(tov, f.eet.klice, f.eet.planovac, 7)
        val c2 = f.o.ok()
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c2.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("LOKALNI_CHYBA|SESTAVENI||1"), c2.pokusy())
        assertTrue(c2.udalostiTypu("BLOKACE").single().startsWith("blokace=SYSTEMOVA;zdroj=POKUS;pokus=1"))
        // aktualizace aplikace (jiná verze) blokaci uvolní
        c2.zavri()
        f.o.eet = cz.ok3nko.pokladna.core.platform.ParametryEet(tov, f.eet.klice, f.eet.planovac, 8)
        val c3 = f.o.ok()
        assertEquals(emptySet(), c3.frontaImpl.blokace().blokace)
    }

    @Test
    fun zastaralaAzTrikratPakKonec() = sCore { a ->
        val f = FrontaTest(a)
        // dat_odesl 100 s v minulosti → zpráva hned zastaralá (jeCerstva podle reálných hodin)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(realnyCas = { epochSecondsNow() - 100 }))
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(List(3) { "LOKALNI_CHYBA|ZASTARALA||1" }, c.pokusy())
        assertEquals(0, f.odesilac.pocet)
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        // 6 po sobě → PODPIS
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(6, c.pokusy().size)
    }

    @Test
    fun chybaZOdesliRychlaZastaralaJeZastarala() = sCore { a ->
        val f = FrontaTest(a)
        // stáří 49 s: před odesli čerstvá; odesílač počká reálně 2 s a hodiny posune o 999 ms
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(realnyCas = { epochSecondsNow() - 49 }))
        f.odesilac.odpoved = { _, _ ->
            delay(2_100)
            f.hodiny.monotonic += 999
            throw IllegalArgumentException("Zpráva starší")
        }
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals("LOKALNI_CHYBA|ZASTARALA||1", c.pokusy()[0])
    }

    @Test
    fun chybaZOdesliPoIoZastaralaJePrerusenoBezSystemove() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(realnyCas = { epochSecondsNow() - 49 }))
        f.odesilac.odpoved = { _, _ ->
            delay(2_100)
            f.hodiny.monotonic += 1000
            throw IllegalStateException("x")
        }
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        assertTrue(c.udalostiTypu("BLOKACE").isEmpty())
    }

    @Test
    fun chybaZOdesliCerstvaJePrerusenoASystemova() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.odpoved = { _, _ -> throw IllegalArgumentException("x") }
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        assertTrue(c.udalostiTypu("BLOKACE").single().startsWith("blokace=SYSTEMOVA;zdroj=ODESLI;pokus=1;"))
        assertTrue(f.log.text().contains("Chyba programu z odesli: IllegalArgumentException"))
        // IAE při platných ostatních kontrolách = jednorázovost (zpráva mohla odejít dřív) → další pokus prvni = 0
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.odesilac.skript(prijatoPg())
        realne { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        assertEquals("PRIJATO|||0", c.pokusy()[1])
    }

    /**
     * Q-a = A (autor 15. 12. 2026): jiná chyba programu z `odesli` u čerstvé zprávy (ISE z kontroly před I/O) →
     * `LOKALNI_CHYBA`/`SESTAVENI` + `SYSTEMOVA`; nic neodešlo, další pokus `prvni_zaslani = 1` (R24).
     */
    @Test
    fun chybaZOdesliCerstvaPredIoJeLokalniSestaveni() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.odpoved = { _, _ -> throw IllegalStateException("brána") }
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(listOf("LOKALNI_CHYBA|SESTAVENI||1"), c.pokusy())
        assertEquals(listOf("odesli: IllegalStateException"), c.driver.radky("SELECT text FROM pokus_odeslani", 1))
        assertTrue(c.udalostiTypu("BLOKACE").single().startsWith("blokace=SYSTEMOVA;zdroj=POKUS;pokus=1;verze=7"))
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(1, f.odesilac.pocet)
        f.odesilac.skript(prijatoPg())
        realne { c.fronta.uvolnitBlokaci(Blokace.SYSTEMOVA) }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        assertEquals("PRIJATO|||1", c.pokusy()[1]) // nic neodešlo → první zaslání
    }

    @Test
    fun zpracujNikdyNehazi() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.odpoved = { _, _ -> throw UnsupportedOperationException("cizí") }
        val v = realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertIs<VysledekDavky.Chyba>(v)
        assertEquals("UnsupportedOperationException", v.typ)
        // pokus nezůstal PROBIHA (T9)
        assertEquals(listOf("PRERUSENO|||1"), c.pokusy())
        assertEquals(
            VysledekDavky.Hotovo,
            realne {
                f.odesilac.skript(prijatoPg())
                c.fronta.zpracuj(Spoustec.RUCNE)
            },
        )
    }

    @Test
    fun stavTrzbyFlow() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        val s0 = realne { c.fronta.stavTrzby(TrzbaId(1)).first() }
        assertIs<StavEetTrzby.Ceka>(s0)
        assertEquals(0, s0.pokusu)
        assertEquals(StavEetTrzby.Neexistuje, realne { c.fronta.stavTrzby(TrzbaId(99)).first() })
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val s1 = assertIs<StavEetTrzby.Potvrzena>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() })
        assertTrue(s1.pok.endsWith("-ff"))
        assertTrue(!s1.toString().contains(s1.pok)) // bz 11
    }

    @Test
    fun casFsMez() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        // PG: podpis_overen ze skutečného zdroje (docs/37 kap. 8.3: fake odpověď bez ověřeného podpisu → 0),
        // odchylka_casu_s od PR 8 z platného měření prvního zaslání
        // (fake odesílač vrací dat_prij podle reálných hodin zprávy, `Hodiny` testu jsou umělé → hodnota se liší)
        assertEquals(1L, c.driver.dotazLong("SELECT count(*) FROM pokus_odeslani WHERE odchylka_casu_s IS NOT NULL"))
        assertEquals(0L, c.driver.dotazLong("SELECT podpis_overen FROM pokus_odeslani"))
    }

    @Suppress("unused")
    private fun nepouzite(o: OdeslaniVysledek) = o
}
