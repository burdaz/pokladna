@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.DuvodNedoruceni
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.crypto.DruhChybyPodpisu
import cz.ok3nko.eet.crypto.EetPodpisException
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.cekejNa
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.exec
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.model.Spoustec
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * docs/31 kap. 5.7 a 14 (C5 A, rozhodnutí autora 15. 12. 2026): háček aktivace certifikátu a řez certifikátu na úrovni
 * fronty, případy (a)–(e). Bez PR 4b se aktivace/obnova klíče simuluje auditem (`CERTIFIKAT_AKTIVACE`,
 * `CERTIFIKAT_IMPORT` s `opakovany=1`) se stejným aktivním certifikátem; háček = `FrontaEet.poAktivaciCertifikatu`.
 */
class HakAktivaceFrontaTest {
    private fun PokladnaCore.maxPokus(): Long = driver.dotazLong("SELECT coalesce(max(id), 0) FROM pokus_odeslani")!!

    /**
     * Aktivace certifikátu [id] jako v PR 4 (docs/31 kap. 5.2, 5.5) proti skutečným triggerům: deaktivace aktivního,
     * audit `CERTIFIKAT_AKTIVACE` (`udalost_certifikat_detail`, `udalost_certifikat_rez`) a hned `aktivni = 1`
     * (`certifikat_aktivace_audit` vyžaduje audit jako poslední záznam). Na zápisovém dispečeru bez suspenze mezi
     * příkazy, takže fronta mezi audit a aktivaci nic nezapíše.
     */
    private suspend fun PokladnaCore.aktivuj(id: Long, zmena: String) = withContext(zapis.dispatcher) {
        val pred = driver.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1")?.takeIf { it != id }
        driver.exec("UPDATE certifikat SET aktivni = 0 WHERE aktivni = 1")
        driver.exec(
            "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'CERTIFIKAT_AKTIVACE', " +
                "'id=$id;predchozi=${pred ?: "-"};zmena=$zmena;pokus=${maxPokus()}')",
        )
        driver.exec("UPDATE certifikat SET aktivni = 1 WHERE id = $id")
    }

    /** Opakovaný import s obnovou klíče (docs/31 kap. 5.5) – audit proti triggerům tvaru a řezu. */
    private suspend fun PokladnaCore.auditObnovyKlice() = withContext(zapis.dispatcher) {
        driver.exec(
            "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'CERTIFIKAT_IMPORT', " +
                "'id=1;otisk=0123456789abcdef;opakovany=1;klic=OBNOVEN;pokus=${maxPokus()}')",
        )
    }

    /** Triggery schématu: aktivace bez auditu a řez nad posledním pokusem se odmítnou. */
    @Test
    fun triggeryAktivaceARezu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1) { t -> t.certifikat(aktivni = false) }
        withContext(c.zapis.dispatcher) {
            c.driver.exec("UPDATE certifikat SET aktivni = 0 WHERE aktivni = 1")
            assertFails { c.driver.exec("UPDATE certifikat SET aktivni = 1 WHERE id = 2") }
            assertFails {
                c.driver.exec(
                    "INSERT INTO udalost (cas, typ, detail) VALUES (1, 'CERTIFIKAT_AKTIVACE', " +
                        "'id=2;predchozi=-;zmena=NOVY;pokus=${c.maxPokus() + 1}')",
                )
            }
        }
        c.aktivuj(2, "NOVY")
        assertEquals(2L, c.driver.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1"))
    }

    /** (a) `ZNOVU_AKTIVOVAN` po kódu 4 → právě jeden pokus (další kód 4 blokaci obnoví). */
    @Test
    fun aZnovuAktivovanPoKodu4JedenPokus() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 3)
        f.odesilac.skript(odmitnuto(4))
        assertEquals(VysledekDavky.Blokovano(Blokace.CERTIFIKAT_ODMITNUT), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertEquals(1, f.odesilac.pocet)
        c.aktivuj(1, "ZNOVU") // A → (neaktivní) → A: znovu aktivovaný týž certifikát
        assertEquals(emptySet(), realne { c.frontaImpl.blokace() }.blokace)
        c.frontaImpl.poAktivaciCertifikatu(zmena = true)
        cekejNa { f.odesilac.pocet == 2 }
        cekejNa { !c.frontaImpl.pruchodBezi && realne { c.frontaImpl.blokace() }.blokace.isNotEmpty() }
        realne { delay(300) }
        assertEquals(2, f.odesilac.pocet) // právě jeden pokus, nový kód 4 blokaci obnovil
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), realne { c.frontaImpl.blokace() }.blokace)
    }

    /** (a) totéž s restartem mezi commitem aktivace a háčkem: řez je v DB, dávka `START` pošle jeden pokus. */
    @Test
    fun aRestartMeziAktivaciAHackem() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(odmitnuto(4), prijatoPg())
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        c.aktivuj(1, "ZNOVU")
        c.zavri() // „pád“ před háčkem
        val c2 = f.o.ok()
        assertEquals(VysledekDavky.Hotovo, realne { c2.fronta.zpracuj(Spoustec.START) })
        assertEquals(listOf("POTVRZENA", "POTVRZENA"), c2.stavyTrzeb())
        assertEquals(3, f.odesilac.pocet)
    }

    /** (b) `KLIC_OBNOVEN` po `PODPIS` → pokus. */
    @Test
    fun bKlicObnovenPoPodpisu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.eet.klice.priPodpisu = { throw EetPodpisException(DruhChybyPodpisu.KLIC_CHYBI, null, "X") }
        assertEquals(VysledekDavky.Blokovano(Blokace.PODPIS), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        f.eet.klice.priPodpisu = {}
        c.auditObnovyKlice()
        assertEquals(emptySet(), realne { c.frontaImpl.blokace() }.blokace)
        c.frontaImpl.poAktivaciCertifikatu(zmena = true)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
        // řez klíče kód 4 neuvolní (jen řez aktivace) – ověřuje čistý test VyhodnoceniBlokaciTest.rezCertifikatu
    }

    /** (c) blokace `EIC` nebo `SYSTEMOVA` se aktivací neuvolní → žádný pokus. */
    @Test
    fun cEicASystemovaBezPokusu() = sCore { a ->
        val f = FrontaTest(a)
        // certifikáty 2 a 3 neaktivní (nové certifikáty pro aktivaci NOVY)
        val c = f.otevri(trzeb = 3) { t ->
            t.certifikat(aktivni = false)
            t.certifikat(aktivni = false)
        }
        f.odesilac.skript(odmitnuto(6))
        assertEquals(VysledekDavky.Blokovano(Blokace.EIC), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        c.aktivuj(2, "NOVY")
        c.frontaImpl.poAktivaciCertifikatu(zmena = true)
        realne { delay(500) }
        assertEquals(1, f.odesilac.pocet)
        assertEquals(setOf(Blokace.EIC), realne { c.frontaImpl.blokace() }.blokace)
        // SYSTEMOVA (2× stejný kód) – totéž
        f.odesilac.skript(odmitnuto(3))
        realne { c.fronta.uvolnitBlokaci(Blokace.EIC) }
        cekejNa { f.odesilac.pocet == 2 && !c.frontaImpl.pruchodBezi } // kód 3 → ODMITNUTA, konec
        assertEquals(VysledekDavky.Blokovano(Blokace.SYSTEMOVA), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        val pred = f.odesilac.pocet
        c.aktivuj(3, "NOVY")
        c.frontaImpl.poAktivaciCertifikatu(zmena = true)
        realne { delay(500) }
        assertEquals(pred, f.odesilac.pocet)
    }

    /** (d) `BEZ_ZMENY` bez blokace → `PLAN` respektuje globální backoff (opakovaný import ho neobchází). */
    @Test
    fun dBezZmenyPlanRespektujeBackoff() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 1)
        f.odesilac.skript({ EetResult.Nedoruceno(DuvodNedoruceni.SIT, "x", null, null) })
        assertIs<VysledekDavky.Backoff>(realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        assertTrue(c.frontaImpl.backoff.aktivni())
        c.frontaImpl.poAktivaciCertifikatu(zmena = false)
        realne { delay(500) }
        assertEquals(1, f.odesilac.pocet)
        // změna certifikátu (CERTIFIKAT) globální backoff ignoruje
        f.odesilac.skript(prijatoPg())
        c.frontaImpl.poAktivaciCertifikatu(zmena = true)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA") }
    }

    /** (e) háček nikdy nezapíše `ZASAH_BLOKACE` (ani pro žádný případ výše). */
    @Test
    fun eBezZasahu() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2)
        f.odesilac.skript(odmitnuto(4), prijatoPg())
        realne { c.fronta.zpracuj(Spoustec.RUCNE) }
        c.aktivuj(1, "ZNOVU")
        c.frontaImpl.poAktivaciCertifikatu(zmena = true)
        c.frontaImpl.poAktivaciCertifikatu(zmena = false)
        cekejNa { c.stavyTrzeb() == listOf("POTVRZENA", "POTVRZENA") }
        assertEquals(emptyList(), c.udalostiTypu("ZASAH_BLOKACE"))
    }

    /** Skutečné A → B → A: kód 4 od A, aktivace B, znovu A → kód 4 od A už neplatí, právě jeden pokus. */
    @Test
    fun aBaKod4OdANeplati() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2) { t -> t.certifikat(aktivni = false) } // A = 1 aktivní, B = 2
        f.odesilac.skript(odmitnuto(4))
        assertEquals(VysledekDavky.Blokovano(Blokace.CERTIFIKAT_ODMITNUT), realne { c.fronta.zpracuj(Spoustec.RUCNE) })
        c.aktivuj(2, "NOVY")
        assertEquals(emptySet(), realne { c.frontaImpl.blokace() }.blokace)
        c.aktivuj(1, "ZNOVU")
        assertEquals(1L, c.driver.dotazLong("SELECT id FROM certifikat WHERE aktivni = 1"))
        assertEquals(emptySet(), realne { c.frontaImpl.blokace() }.blokace) // řez aktivace A
        c.frontaImpl.poAktivaciCertifikatu(zmena = true)
        cekejNa { f.odesilac.pocet == 2 }
        cekejNa { !c.frontaImpl.pruchodBezi && realne { c.frontaImpl.blokace() }.blokace.isNotEmpty() }
        realne { delay(300) }
        assertEquals(2, f.odesilac.pocet) // právě jeden pokus; nový kód 4 blokaci obnovil
        assertEquals(setOf(Blokace.CERTIFIKAT_ODMITNUT), realne { c.frontaImpl.blokace() }.blokace)
    }
}
