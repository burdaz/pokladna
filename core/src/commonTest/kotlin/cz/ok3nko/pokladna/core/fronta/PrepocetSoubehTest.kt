@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeSource

/**
 * Přepočet `StavFronty`, který se potká se zavřením nebo s dalším přepočtem (docs/28 kap. 8.2): starší výsledek nesmí
 * přepsat novější stav. Souběh je řízený háčkem mezi spočítáním a zápisem, nezávisí na náhodě.
 */
class PrepocetSoubehTest {
    @Volatile
    private var druhyHotovy = false

    /** Aktivní čekání v háčku (není `suspend`); `false` = [limit] vypršel. */
    private fun pockej(limit: Duration, podminka: () -> Boolean): Boolean {
        val start = TimeSource.Monotonic.markNow()
        while (!podminka()) if (start.elapsedNow() > limit) return false
        return true
    }

    /** Zavření uprostřed přepočtu: stav zůstane „zavřeno“ a časovač se už nenaplánuje. */
    @Test
    fun prepocetNeprepiseZavreni() = sCore { a ->
        val c = FrontaTest(a).otevri(trzeb = 1, nastaveni = NastaveniFronty(pasivni = true))
        val p = c.frontaImpl.prepocet
        p.hakPredZapisem = {
            p.hakPredZapisem = null
            p.zastav()
        }
        realne { p.prepocitej() }
        assertEquals(AktivitaFronty.Neaktivni(DuvodNeaktivity.ZAVRENO), p.stav.value.aktivni)
        assertNull(p.dalsiProbuzeni, "časovač po zavření")
    }

    /** Zavření uprostřed přepočtu nezahodí plán upozornění na tržbu bez POK (R7, jen PRODUKCE). */
    @Test
    fun zavreniBehemPrepoctuNaplanujeUpozorneni() = sCore { a ->
        val f = FrontaTest(a, EetEnvironment.PRODUKCE)
        val c = f.otevri(trzeb = 1, nastaveni = NastaveniFronty(pasivni = true))
        val p = c.frontaImpl.prepocet
        p.hakPredZapisem = {
            p.hakPredZapisem = null
            p.zastav()
        }
        realne { p.prepocitej() }
        assertEquals(listOf(1_800_000_000L + 86_400), f.eet.planovac.upozorneni.load())
        assertNull(p.dalsiProbuzeni, "časovač po zavření")
    }

    /** Přepočet se starými hodinami, který se zdrží před zápisem, nepřepíše výsledek pozdějšího přepočtu. */
    @Test
    fun starsiPrepocetNeprepiseNovejsi() = sCore { a ->
        val f = FrontaTest(a)
        val c = f.otevri(trzeb = 2, nastaveni = NastaveniFronty(pasivni = true))
        val p = c.frontaImpl.prepocet
        realne {
            coroutineScope {
                p.hakPredZapisem = {
                    p.hakPredZapisem = null
                    f.hodiny.cas += 90_000 // přes 24 h; první přepočet už počítal se starým časem
                    launch(Dispatchers.Default) {
                        p.prepocitej()
                        druhyHotovy = true
                    }
                    // bez zámku druhý přepočet doběhne hned, se zámkem čeká na první: limit háček uvolní (na zařízení,
                    // kde přepočet trvá déle než limit, test vadu nezachytí a projde; hlídá ji běh na JVM)
                    pockej(500.milliseconds) { druhyHotovy }
                }
                p.prepocitej()
            }
        }
        assertTrue(druhyHotovy)
        assertEquals(2, p.stav.value.po24h, "platí výsledek posledního přepočtu")
    }
}
