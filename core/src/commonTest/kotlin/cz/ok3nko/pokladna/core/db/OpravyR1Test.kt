package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.rada.StavRadyTrezor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Opravy po cíleném ověření 5a (R1, D1–D3): single-flight čtení trezoru, zavírání, rok odložených, chyba čtení. */
@OptIn(ExperimentalAtomicApi::class)
class OpravyR1Test {

    private class Zachyt : LogWriter() {
        val zaznamy = mutableListOf<String>()
        override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
            zaznamy += message
        }
    }

    /** Zaseklé čtení: druhý prodej nespustí další čtení trezoru; pozdní úspěch se použije u dalšího prodeje. */
    @Test
    fun singleFlightAPozdniVysledek() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) }
        c.stavRady.limitCteni = 200.milliseconds
        val pred = o.trezor.cteniStavu
        val pust = AtomicBoolean(false)
        o.trezor.priCteniStavu = {
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // zaseklý Keychain/KeyStore
            }
        }
        try {
            // trezor (až po otevření) zná vyšší stav řady: pozdní výsledek musí zastavit prodej kontrolou (b)
            o.trezor.stavy[PROD] = mutableListOf(StavRady(2027, 1, 9))
            realne(5.seconds) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) }.ok()
            realne(5.seconds) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) }.ok()
            assertEquals(pred + 1, o.trezor.cteniStavu, "běžící čtení se nespouští znovu")
        } finally {
            pust.store(true)
        }
        cekejNa { o.trezor.cteniCasuFs > 0 } // čtení doběhlo (stavy i čas FS)
        assertEquals(ProdejVysledek.RestartRady, c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(pred + 1, o.trezor.cteniStavu, "pozdní úspěch se použil, nové čtení nevzniklo")
    }

    /** D1: zavírání (zrušený scope core) během čtení se nehlásí jako nedostupný trezor (nic do K5). */
    @Test
    fun zavreniBehemCteniNehlasiNedostupnost() = sCore { adresar ->
        val z = Zachyt()
        val o = Otevirac(adresar, logger = Logger(StaticConfig(Severity.Verbose, listOf(z))))
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) }
        c.stavRady.limitCteni = 2.seconds
        val uvnitr = AtomicBoolean(false)
        val pust = AtomicBoolean(false)
        o.trezor.priCteniStavu = {
            uvnitr.store(true)
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // čtení visí, mezitím se DB zavře
            }
        }
        val prodej = async(Dispatchers.Default) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) }
        try {
            cekejNa { uvnitr.load() }
            realne { c.zavri() }
        } finally {
            pust.store(true)
        }
        assertIs<ProdejVysledek.DbNedostupna>(realne { prodej.await() })
        val kod = "kód ${StavRadyTrezor.KOD_CASOVY_LIMIT}"
        assertFalse(z.zaznamy.any { it.contains("nedostupný") && it.contains(kod) }, "${z.zaznamy}")
    }

    /** D2: vadný rokOdl z auditu (2099) nesmí skrýt platný rok odložených (2028) – filtr před max. */
    @Test
    fun vadnyRokOdlNeskryjePlatny() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni { t ->
            t.auditZ("zmena;z=0->0;rokOdl=2099", kdy = t.cas - 20)
            t.auditZ("zmena;z=0->0;rokOdl=2028", kdy = t.cas - 10)
        }
        val v = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, v.duvod)
        // totéž s pamětí volby Z: 2099 v paměti, 2028 v auditu
        val a2 = cesta(adresar, "b").also { platforma.mkdir(it) }
        val c2 = Otevirac(a2).prodejni { t -> t.auditZ("zmena;z=0->0;rokOdl=2028", kdy = t.cas - 10) }
        c2.rokyOdlozenych = 2099
        val v2 = assertIs<ProdejVysledek.NeverohodnyCas>(c2.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, v2.duvod)
    }

    /** D3: výjimka v dotazu při zdravé DB → `Chyba` (ne `Ok(null)`); poškozená DB → `DbNedostupna`. */
    @Test
    fun chybaCteniJeTypovana() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.zapis.zapis { c.driver.execute(null, "ALTER TABLE trzba RENAME COLUMN dat_trzby TO dat_x", 0) }
        assertIs<ProdejVysledek.Chyba>(c.prodej.posledniTrzba())
        assertEquals(ZdraviDb.OK, c.zdravi.value)
        c.brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
        assertIs<ProdejVysledek.DbNedostupna>(c.prodej.propadlaCisla(0, Long.MAX_VALUE))
    }
}
