@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.epochSecondsNow
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.db.EIC
import cz.ok3nko.pokladna.core.db.ID_POKL
import cz.ok3nko.pokladna.core.db.ROK
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dataXml
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.poradCis
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.realneNeboNull
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavCisla
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.UcelCisla
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds

/** docs/28 kap. 7.4, 8 (LhutyTest, StavFrontyTest, StavFrontyFlowTest), 14.1 (LogFrontyTest), ProstrediFrontyTest. */
class StavFrontyTest {
    private suspend fun cz.ok3nko.pokladna.core.PokladnaCore.stav(): StavFronty {
        realne { frontaImpl.prepocitejStav() }
        return fronta.stav.value
    }

    /** REQ 14: `POCATECNI` nese `prepocteno = false`, každý stav z přepočtu `true`. */
    @Test
    fun prepocteno() = sCore { a ->
        assertEquals(false, StavFronty.POCATECNI.prepocteno)
        val c = FrontaTest(a).otevri(trzeb = 0)
        assertEquals(true, c.stav().prepocteno)
    }

    /** Zavření fronty před prvním přepočtem: `prepocteno` zůstává `false`, `aktivni` je `Neaktivni`. */
    @Test
    fun zavreniPredPrvnimPrepoctem() = sCore { a ->
        val c = FrontaTest(a).otevri(trzeb = 0, nastaveni = NastaveniFronty(pasivni = true))
        assertEquals(false, c.fronta.stav.value.prepocteno)
        c.zavri()
        val s = c.fronta.stav.value
        assertEquals(false, s.prepocteno)
        assertIs<AktivitaFronty.Neaktivni>(s.aktivni)
    }

    /** První přepočet po zavření DB (`DbZavrenaException`): `prepocteno` se nezvedne, fronta je `Neaktivni`. */
    @Test
    fun selhaniPrvnihoPrepoctu() = sCore { a ->
        val c = FrontaTest(a).otevri(trzeb = 0, nastaveni = NastaveniFronty(pasivni = true))
        c.zavri()
        realne { c.frontaImpl.prepocitejStav() }
        val s = c.fronta.stav.value
        assertEquals(false, s.prepocteno)
        assertIs<AktivitaFronty.Neaktivni>(s.aktivni)
    }

    @Test
    fun lhutyHraniceAVBudoucnosti() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2) // dat_trzby = 1 800 000 000 = hodiny
        val s0 = c.stav()
        assertEquals(2, s0.cekajici)
        assertEquals(0, s0.po24h)
        assertEquals(1_800_000_000L, s0.nejstarsiBezPok)
        assertEquals(AktivitaFronty.Necinna, s0.aktivni)
        // časovač: nejbližší hranice 24 h
        assertEquals(1_800_000_000L + 86_400, c.frontaImpl.dalsiProbuzeni)
        f.hodiny.cas += 86_399
        assertEquals(0, c.stav().po24h)
        f.hodiny.cas += 1
        assertEquals(2, c.stav().po24h)
        assertEquals(1_800_000_000L + 172_800, c.frontaImpl.dalsiProbuzeni)
        f.hodiny.cas += 86_400
        assertEquals(2, c.stav().po48h)
        // hodiny zpět: tržby v budoucnosti nad 300 s → varování 24 h (F5)
        f.hodiny.cas = 1_800_000_000L - 301
        val b = c.stav()
        assertEquals(2, b.vBudoucnosti)
        assertEquals(2, b.po24h)
        // ODMITNUTA se počítá také
        f.hodiny.cas = 1_800_000_000L + 90_000
        f.odesilac.skript(odmitnuto(3))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val s = c.stav()
        assertEquals(1, s.odmitnute)
        assertEquals(1, s.cekajici)
        assertEquals(2, s.po24h)
    }

    /** docs/52 kap. 4.2 (K2): `nejstarsiCeka` = nejstarší `dat_trzby` mezi `CEKA`, bez `ODMITNUTA`. */
    @Test
    fun nejstarsiCekaBezOdmitnutych() = sCore { a ->
        val f = FrontaTest(a)
        // id 1: nejstarší (bude odmítnutá), id 2: novější, zůstane CEKA
        val c = f.otevri(trzeb = 0) { t ->
            val starsi = t.cas - 1_000
            for (dat in listOf(starsi, t.cas)) {
                // číslo dokladu s časem přidělení = dat_trzby (trigger trzba_shoda_cisla)
                val n = t.dalsiPoradi()
                val porad = poradCis(ROK, t.zVychozi, n)
                val rok = ROK.toLong()
                val z = t.zVychozi.toLong()
                val ucel = UcelCisla.HOTOVE
                val stav = StavCisla.POUZITO
                t.db.ciselnaRadaQueries.vlozitCislo(porad, rok, z, n, ucel, stav, dat, dat)
                t.db.trzbaQueries.vlozit(
                    t.prostredi!!, TypTrzby.PRODEJ, porad, EIC, 1, ID_POKL, dat, 10_000, 10_000, 0,
                    dataXml(porad, 10_000), null, null, null, dat,
                )
            }
        }
        val pred = c.stav()
        assertEquals(1_800_000_000L - 1_000, pred.nejstarsiCeka)
        f.odesilac.skript(odmitnuto(3), docasna(-1))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val s = c.stav()
        assertEquals(1, s.odmitnute)
        assertEquals(1, s.cekajici)
        // odmítnutá se do `nejstarsiBezPok` počítá, do `nejstarsiCeka` ne
        assertEquals(1_800_000_000L - 1_000, s.nejstarsiBezPok)
        assertEquals(1_800_000_000L, s.nejstarsiCeka)
    }

    /**
     * Dávka počítá s veřejnou [REZERVA_DAVKY_MS], ze které iOS odvozuje nejmenší rozpočet úlohy (`DruhUlohy`,
     * docs/52 kap. 4.2, D2); kopie v `shared` není, takže se hodnoty nemohou rozejít.
     */
    @Test
    fun rezervaDavkyJeVerejnaKonstanta() {
        assertEquals(REZERVA_DAVKY_MS, FrontaEet.REZERVA_MS)
        assertEquals(2_000L, REZERVA_DAVKY_MS)
    }

    /**
     * `aktualniStav` (docs/52 kap. 4.5, O1): přepočet začne až po zavolání. Posun hodin DB nemění, takže `stav.value`
     * zůstane starý (bez 24 h), čerstvý stav už tržbu po 24 h nese.
     */
    @Test
    fun aktualniStavPrepocitaPoZavolani() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        assertEquals(0, c.stav().po24h)
        f.hodiny.cas += 25 * 3_600L
        assertEquals(0, c.fronta.stav.value.po24h, "bez změny DB se přepočet sám nespustí")
        val s = realne { c.fronta.aktualniStav() }
        assertTrue(s.prepocteno)
        assertEquals(1, s.po24h)
        assertEquals(s, c.fronta.stav.value)
    }

    /** Po zavření fronty `aktualniStav` DB nečte a vrací poslední stav s `Neaktivni`. */
    @Test
    fun aktualniStavPoZavreni() = sCore { a ->
        val c = FrontaTest(a).otevri(trzeb = 1)
        c.stav()
        realne { c.zavri() }
        val s = realne { c.fronta.aktualniStav() }
        assertIs<AktivitaFronty.Neaktivni>(s.aktivni)
    }

    /** `konecBackoffuTrzeb` = `min(dalsi_pokus_po)` (docs/52 kap. 4.5, O2); bez backoffu tržby `null`. */
    @Test
    fun konecBackoffuTrzeb() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        assertNull(c.stav().konecBackoffuTrzeb)
        f.odesilac.skript(docasna(8))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertEquals(1L, c.pocet("SELECT count(*) FROM trzba WHERE dalsi_pokus_po IS NOT NULL"))
        val ocekavany = c.pocet("SELECT min(dalsi_pokus_po) FROM trzba")
        assertEquals(ocekavany, c.stav().konecBackoffuTrzeb)
    }

    @Test
    fun nejstarsiCekaPrazdnaFronta() = sCore { a ->
        val c = FrontaTest(a).otevri(trzeb = 0)
        assertNull(c.stav().nejstarsiCeka)
    }

    /** K2: blokovaná fronta (kód 4 → `CERTIFIKAT_ODMITNUT`, tržby zůstávají `CEKA`) se do `nejstarsiCeka` počítá. */
    @Test
    fun nejstarsiCekaVcetneBlokovanych() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(odmitnuto(4))
        assertEquals(VysledekDavky.Blokovano(Blokace.CERTIFIKAT_ODMITNUT), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val s = c.stav()
        assertTrue(Blokace.CERTIFIKAT_ODMITNUT in s.blokace, "${s.blokace}")
        assertEquals(2, s.cekajici)
        assertEquals(0, s.odmitnute)
        assertEquals(1_800_000_000L, s.nejstarsiCeka)
        assertEquals(s.nejstarsiBezPok, s.nejstarsiCeka, "bez odmítnutých se obě pole shodují")
    }

    /** Po přijetí všech tržeb je `nejstarsiCeka` `null` (iOS zruší připomínky, P8). */
    @Test
    fun nejstarsiCekaPoPrijetiVsech() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        assertEquals(1_800_000_000L, c.stav().nejstarsiCeka)
        f.odesilac.skript(prijatoPg())
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        cekejNa { c.stavyTrzeb().all { it == "POTVRZENA" } }
        val s = c.stav()
        assertEquals(0, s.cekajici)
        assertNull(s.nejstarsiCeka)
        assertNull(s.nejstarsiBezPok)
    }

    /** Hodiny zpět (tržby „v budoucnosti“): `nejstarsiCeka` je dál skutečné `dat_trzby`, ne čas zařízení. */
    @Test
    fun nejstarsiCekaPriHodinachZpet() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.hodiny.cas = 1_800_000_000L - 3_600
        val s = c.stav()
        assertEquals(1, s.vBudoucnosti)
        assertEquals(1_800_000_000L, s.nejstarsiCeka)
    }

    /** Odmítnutá se počítá do lhůt (R7), ale UI ji musí umět odečíst: sama se neodesílá. */
    @Test
    fun odmitnuteVeLhutachJsouZvlast() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.hodiny.cas = 1_800_000_000L + 90_000
        f.odesilac.skript(odmitnuto(3))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val den = c.stav()
        assertEquals(2, den.po24h)
        assertEquals(1, den.odmitnutePo24h)
        assertEquals(0, den.odmitnutePo48h)
        f.hodiny.cas = 1_800_000_000L + 172_800
        val dva = c.stav()
        assertEquals(2, dva.po48h)
        assertEquals(1, dva.odmitnutePo24h)
        assertEquals(1, dva.odmitnutePo48h)
        // čas v budoucnosti: jen ve vBudoucnosti, ne podruhé v odmitnutePo24h
        f.hodiny.cas = 1_800_000_000L - 301
        val b = c.stav()
        assertEquals(2, b.vBudoucnosti)
        assertEquals(0, b.odmitnutePo24h)
        assertEquals(0, b.odmitnutePo48h)
    }

    @Test
    fun stavZmenyAZavreni() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        cekejNa { c.fronta.stav.value.cekajici == 1 }
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        cekejNa { c.fronta.stav.value.cekajici == 0 && c.fronta.stav.value.posledniPrijeti != null }
        val flow = realne { c.fronta.stavTrzby(TrzbaId(1)).first() }
        assertIs<StavEetTrzby.Potvrzena>(flow)
        c.zavri()
        assertEquals(AktivitaFronty.Neaktivni(DuvodNeaktivity.ZAVRENO), c.fronta.stav.value.aktivni)
        // stavTrzby po zavření skončí
        assertEquals(emptyList(), realne { c.fronta.stavTrzby(TrzbaId(1)).toList() })
        assertEquals(VysledekDavky.Neaktivni(DuvodNeaktivity.ZAVRENO), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
    }

    /**
     * D3: ≥ 5× kód 8 a nejstarší ≥ 24 h. Posun hodin o 30 000 s (> 1 h) vždy ukončí backoff tržby
     * (`dalsi_pokus_po`), takže přepočet stavu správně zařadí `PLAN` (review PR 6, op 1) a ten odešle další pokus.
     * Dřív test posouval hodiny i po pátém ručním pokusu: na pomalém zařízení (emulátor API 31) stihl `PLAN` šestý
     * pokus – ze závěrečného `c.stav()`, nebo z přepočtu kolektoru, který doběhl až po posunu (pak `PLAN` i `RUCNE`
     * v téže iteraci).
     *
     * Teď pokusy 2–5 dělá `PLAN` a test na každý počká. Determinismus nestojí na počtu zařazených `PLAN`, ale na tom,
     * že pokus s kódem 8 zapíše `dalsi_pokus_po > teď` ve
     * stejné transakci, průchody běží po jednom a hodiny se posunou až po dokončení průchodu: pro jednu hodnotu hodin
     * vznikne nejvýš jeden pokus, další `PLAN` je prázdný průchod. Po pátém pokusu se hodiny neposouvají.
     */
    @Test
    fun opakovana8D3() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript(docasna(8))
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        for (n in 2L..5L) {
            f.hodiny.posun(30_000) // nejstarší 8 po čtyřech posunech: 120 000 s ≥ 24 h
            c.stav() // konec backoffu tržby → PLAN
            val hotovo = realneNeboNull(10.seconds) {
                while (c.pocet(POKUSU_8) != n || c.frontaImpl.pruchodBezi) delay(10)
            }
            assertNotNull(hotovo, "PLAN po konci backoffu tržby neodeslal pokus $n (pokusů ${c.pocet(POKUSU_8)})")
            // hranice D3: po 4. pokusu je nejstarší 8 starší než 24 h (90 000 s), ale pokusů je méně než 5
            if (n == 4L) assertEquals(0, c.stav().opakovana8)
        }
        assertEquals(1, c.stav().opakovana8)
        val st = assertIs<StavEetTrzby.Ceka>(realne { c.fronta.stavTrzby(TrzbaId(1)).first() })
        assertTrue(st.opakovana8)
        assertEquals(5, st.pokusu)
        assertEquals(5L, c.pocet("SELECT count(*) FROM pokus_odeslani"))
    }

    @Test
    fun n14CasovacACertifikat() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.eet.klice.priPodpisu = {
            throw cz.ok3nko.eet.crypto.EetPodpisException(cz.ok3nko.eet.crypto.DruhChybyPodpisu.KLIC_CHYBI, null, "X")
        }
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val s = c.stav()
        assertEquals(setOf(Blokace.PODPIS), s.blokace)
        val po = s.podpisAutomatPo!!
        assertEquals(f.hodiny.cas + 900, po)
        assertEquals(po, c.frontaImpl.dalsiProbuzeni)
        // N14: po 15 min jeden automatický pokus; PRIJATO → pokračuje (op 6)
        f.eet.klice.priPodpisu = {}
        f.hodiny.posun(900)
        c.stav() // časovač zařadí PLAN
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        // certifikát: probuzení na platny_do − 600 (fixture 1 900 000 000)
        val c2s = c.stav()
        assertTrue(c2s.blokace.isEmpty())
        assertEquals(1_900_000_000L - 600, c.frontaImpl.dalsiProbuzeni)
    }

    @Test
    fun upozorneniJenVProdukci() = sCore { a ->
        val f = FrontaTest(a, EetEnvironment.PRODUKCE)
        val c = f.otevri(trzeb = 1)
        cekejNa { f.eet.planovac.upozorneni.load().isNotEmpty() }
        assertEquals(listOf(1_800_000_000L + 86_400), f.eet.planovac.upozorneni.load())
        c.stav()
        assertEquals(1, f.eet.planovac.upozorneni.load().size) // jen při změně hranice
    }

    @Test
    fun upozorneniVPlaygrounduNe() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        c.stav()
        assertTrue(f.eet.planovac.upozorneni.load().isEmpty())
        assertEquals(0, f.eet.planovac.zruseni.load())
    }

    /** Noční rozhodnutí (vstupy F10 (a)): 3× po sobě SIT s výjimkou programu → log E a příznak ve StavFronty. */
    @Test
    fun opakovanySitSVyjimkouProgramu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript({ EetResult.Nedoruceno(DuvodNedoruceni.SIT, "IllegalArgumentException", null, null) })
        repeat(2) { realne { c.fronta.zpracuj(Spoustec.RUCNE) } }
        assertFalse(c.stav().opakovanaChybaSite)
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertTrue(c.stav().opakovanaChybaSite)
        assertTrue(f.log.text().contains("Error Fronta Opakovaná chyba sítě"), f.log.text())
        // běžná chyba sítě příznak nenastaví
        f.odesilac.skript(nedoruceno)
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        assertFalse(c.stav().opakovanaChybaSite)
    }

    /** kap. 14.1: log bez POK, EIČ, Dat a zpráv výjimek. */
    @Test
    fun logFronty() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3)
        f.odesilac.skript(prijatoPg(), odmitnuto(3), { z ->
            EetResult.NeplatnaOdpoved(
                cz.ok3nko.eet.api.DuvodNeplatnosti.POK_NEPLATNY,
                "TAJNE-POK",
                z.uuidZpravy,
                "TAJNE",
                200,
                null,
            )
        })
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        f.eet.klice.vyjimkaPodepisovace = IllegalStateException("TAJNE alias")
        realne { c.fronta.uvolnitBlokaci(Blokace.PODPIS) }
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        val text = f.log.text()
        val poky = c.pocet("SELECT count(*) FROM trzba WHERE pok IS NOT NULL")
        assertTrue(poky >= 1)
        for (z in f.odesilac.odeslane.load()) {
            assertFalse(
                text.contains(pokPro(z.uuidZpravy, EetEnvironment.PLAYGROUND)),
                text,
            )
        }
        assertFalse(text.contains(EIC), text)
        assertFalse(text.contains("<v4:Data"), text)
        assertFalse(text.contains("TAJNE"), text)
        assertFalse(text.contains("THROWABLE"), text)
        assertTrue(text.contains("Info Fronta Pokus"), text)
    }

    // ---------------------------------------------------------------- prostředí (ProstrediFrontyTest)

    @Test
    fun odesilacJinehoProstrediNepovoleno() = sCore { a ->
        val f = FrontaTest(a)
        f.o.eet = cz.ok3nko.pokladna.core.platform.ParametryEet(
            FakeOdesilacFactory(mapOf(EetEnvironment.PLAYGROUND to FakeOdesilac(EetEnvironment.PRODUKCE))),
            f.eet.klice,
            f.eet.planovac,
            7,
        )
        val c = f.otevri(trzeb = 1)
        assertEquals(VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(emptyList(), c.pokusy())
        assertEquals(setOf(Blokace.PROSTREDI_NEPOVOLENO), c.stav().blokace)
        assertTrue(f.log.text().contains("PROSTREDI_NEPOVOLENO"))
    }

    @Test
    fun vytvorIaeTrvaleJinaVyjimkaZnovu() = sCore { a ->
        val f = FrontaTest(a)
        f.eet.tovarna.vyjimka = IllegalStateException("engine")
        val c = f.otevri(trzeb = 1)
        assertEquals(VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertTrue(f.eet.planovac.plany.load().isNotEmpty())
        f.eet.tovarna.vyjimka = null
        assertEquals(VysledekDavky.Hotovo, realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        c.zavri()
        f.eet.tovarna.vyjimka = IllegalArgumentException("nepovolené")
        val c2 = f.o.ok()
        assertEquals(VysledekDavky.Hotovo, realne { c2.fronta.zpracuj(Spoustec.RUCNE) }) // nic nečeká
        realne { c2.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c2.fronta.stav.value.blokace == setOf(Blokace.PROSTREDI_NEPOVOLENO) }
        f.eet.tovarna.vyjimka = null
        assertEquals(
            VysledekDavky.Blokovano(Blokace.PROSTREDI_NEPOVOLENO),
            realne {
                c2.fronta.zpracuj(Spoustec.RUCNE)
            },
        )
    }

    @Test
    fun jenOvereniNeaktivni() = sCore { a ->
        val f = FrontaTest(a)
        pripravDb(a, EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI)
        f.o.fronta = NastaveniFronty()
        val c = assertIs<OtevreniVysledek.Ok>(f.o.otevri(EetEnvironment.PLAYGROUND, RezimDb.JEN_OVERENI)).core
        assertEquals(VysledekDavky.Neaktivni(DuvodNeaktivity.JEN_OVERENI), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(0, f.eet.tovarna.vytvoreni.load())
    }

    /**
     * bz 3 (docs/28 kap. 13.4, test „hodiny −590 s“): hodiny telefonu pozadu o 590 s, FS vrátí skutečný `dat_prij`.
     * Po `PRIJATO` se `dat_prij` nebere jako ověřený čas (|dat_prij − dat_odesl| > 300 s) → další prodej neblokován.
     */
    @Test
    fun hodinyMinus590PoPrijatoProdejNeblokovan() = sCore { a ->
        val f = FrontaTest(a)
        f.o.hodiny.cas = epochSecondsNow()
        val c = f.otevri(trzeb = 0, nastaveni = NastaveniFronty(realnyCas = { f.o.hodiny.cas }))
        f.odesilac.skript(prijatoPgPlus(590))
        realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() }
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        assertNull(
            c.pocetNull(
                "SELECT dat_prij FROM pokus_odeslani WHERE stav = 'PRIJATO' AND odchylka_casu_s IS NOT NULL " +
                    "AND abs(odchylka_casu_s) <= ${cz.ok3nko.pokladna.core.cas.VypocetCasu.MEZ_DB_S}",
            ),
        )
        val druhy = realne { c.prodej.prodejHotove(listOf(pol()), h(4_500)) }
        assertIs<ProdejVysledek.Ok<*>>(druhy, "$druhy")
        // kontrola: se starou tolerancí 600 s by čas FS (dat_prij) prodej blokoval (ted < dat_prij − 300)
        assertTrue(f.o.hodiny.cas < f.o.hodiny.cas + 590 - 300)
    }

    private fun prijatoPgPlus(s: Long): (cz.ok3nko.eet.odesilani.PripravenaZprava) -> EetResult = { z ->
        EetResult.Prijato(
            pokPro(z.uuidZpravy, EetEnvironment.PLAYGROUND),
            z.uuidZpravy,
            z.datOdesl + s,
            true,
            emptyList(),
            false,
            200,
            "tx",
        )
    }

    private fun cz.ok3nko.pokladna.core.PokladnaCore.pocetNull(sql: String): Long? = driver.dotazLong(sql)

    private companion object {
        /** Dokončené pokusy s kódem 8 (stav `PROBIHA` se nepočítá). */
        const val POKUSU_8 = "SELECT count(*) FROM pokus_odeslani WHERE stav = 'DOCASNA_CHYBA' AND kod_chyby = 8"
    }
}
