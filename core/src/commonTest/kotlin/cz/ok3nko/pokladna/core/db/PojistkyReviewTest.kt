package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.prodej.DuvodBlokaceProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.rada.StavRadyTrezor
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Pojistky z review kódu 5a (oponent N1, N3; bezpecak 3, 5). */
@OptIn(ExperimentalAtomicApi::class)
class PojistkyReviewTest {

    /** Oponent N1: zaseklé čtení trezoru → po limitu `Nedostupny` (audit), prodej nečeká natrvalo. */
    @Test
    fun zasekleCteniTrezoruMaLimit() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t -> t.trzba(porad = t.cislo(z = 1)) } // bez OVERIT_DATUM
        c.stavRady.limitCteni = 200.milliseconds
        val pust = AtomicBoolean(false)
        o.trezor.priCteniStavu = {
            @Suppress("ControlFlowWithEmptyBody")
            while (!pust.load()) {
                // zaseklý Keychain/KeyStore
            }
        }
        try {
            val v = realne(5.seconds) { c.prodej.prodejHotove(listOf(pol()), h(4_500)) }
            v.ok()
            assertTrue(c.udalosti().contains("TREZOR_NEDOSTUPNY|op=STAVY;kod=${StavRadyTrezor.KOD_CASOVY_LIMIT}"))
        } finally {
            pust.store(true)
        }
    }

    /** Oponent N3: upozornění z kroku 7 nesmí přepsat blokaci K5 stavu řady v běhu na „neblokuje“. */
    @Test
    fun upozorneniBlokujeIPriChybeKroku7() = sCore { adresar ->
        val o = Otevirac(adresar)
        o.trezor.stavyVysledek = Trezor.Nedostupny(-3) // krok 7 (ř. 6, kontrola řady) – nedostupné stavy
        val ted = o.hodiny.cas
        val c = o.prodejni(EetEnvironment.PRODUKCE) { t ->
            t.trzba(porad = t.cislo(z = 1))
            for (i in 1..3) {
                t.db.udalostQueries.zapsat(
                    ted - i * 86_400L,
                    TypUdalosti.TREZOR_NEDOSTUPNY,
                    "op=STAVY;kod=-9",
                )
            }
        }
        assertNotNull(c.krok7.trezorNedostupny)
        assertEquals(
            ProdejVysledek.ZarizeniNeovereno(DuvodBlokaceProdeje.TREZOR_DLOUHODOBE),
            c.prodej.prodejHotove(listOf(pol()), h(4_500)),
        )
        val u = c.upozorneni.value.filterIsInstance<UpozorneniPriOtevreni.TrezorNedostupny>()
        assertEquals(listOf(true), u.map { it.blokuje }, "$u")
    }

    /** Bezpecak 3: stav řady do trezoru jen s rokem přidělení ≤ rok(teď). */
    @Test
    fun poCommituHlidaRok() = sCore { adresar ->
        val c = Otevirac(adresar).prodejni(EetEnvironment.PRODUKCE)
        withContext(c.zapis.dispatcher) {
            assertFailsWith<IllegalArgumentException> { c.stavRady.poCommitu(StavRady(2028, 1, 1)) }
            c.stavRady.poCommitu(StavRady(2026, 1, 1)) // starší rok (přidělení před půlnocí) projde
        }
    }

    /** Bezpecak 5: token potvrzení z jiného prostředí neplatí. */
    @Test
    fun tokenJinehoProstrediNeplati() = sCore { adresar ->
        val o = Otevirac(adresar)
        val c = o.prodejni(EetEnvironment.PRODUKCE, casFs = false)
        val n = assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.prodejHotove(listOf(pol()), h(4_500)))
        assertEquals(DuvodNeverohodnehoCasu.OVERIT_DATUM, n.duvod)
        val cizi = TokenPotvrzeni(o.hodiny.cas, DuvodNeverohodnehoCasu.OVERIT_DATUM, EetEnvironment.PLAYGROUND)
        assertIs<ProdejVysledek.NeverohodnyCas>(c.prodej.potvrdCasTelefonu(cizi))
        assertTrue(c.udalosti().none { it.contains("potvrzeno;") })
        c.prodej.potvrdCasTelefonu(n.potvrzeni!!).ok()
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
    }
}
