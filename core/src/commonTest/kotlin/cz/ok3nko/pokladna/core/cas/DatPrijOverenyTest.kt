package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.TestDb
import cz.ok3nko.pokladna.core.db.h
import cz.ok3nko.pokladna.core.db.ok
import cz.ok3nko.pokladna.core.db.pol
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.realne
import cz.ok3nko.pokladna.core.db.sCore
import cz.ok3nko.pokladna.core.db.sDb
import cz.ok3nko.pokladna.core.model.StavPokusu
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.uuid.Uuid

/** docs/29 kap. 1.4, 12: label `datPrijOvereny` (pravidlo 4) je platné měření prvního zaslání s `|o_s| ≤ 287`. */
class DatPrijOverenyTest {
    private fun TestDb.prijato(datPrij: Long, odchylkaS: Long?): Long {
        val p = pokus(trzba())
        ukonci(
            p,
            StavPokusu.PRIJATO,
            pok = pokProstredi(Uuid.random().toString()),
            datPrij = datPrij,
            odchylkaCasuS = odchylkaS,
        )
        return datPrij
    }

    private fun TestDb.overeny() = db.pokusQueries.datPrijOvereny(VypocetCasu.MEZ_DB_S).executeAsOneOrNull()?.dat_prij

    @Test
    fun mez287A288() = sDb { t ->
        assertNull(t.overeny())
        t.prijato(t.cas + 10_000, 288)
        assertNull(t.overeny(), "288 mez nesplní")
        t.prijato(t.cas + 20_000, -288)
        assertNull(t.overeny())
        val a = t.prijato(t.cas + 5_000, 287)
        assertEquals(a, t.overeny())
        val b = t.prijato(t.cas + 6_000, -287)
        assertEquals(b, t.overeny(), "nejnovější z platných")
    }

    @Test
    fun opakovaniAPokusyPredPr8SeNepocitaji() = sDb { t ->
        t.prijato(t.cas + 50_000, null) // odchylka_casu_s NULL: opakování, zahozené měření, pokus před PR 8
        assertNull(t.overeny())
    }

    @Test
    fun bezZdrojeNeblokujePravidlo4() = sCore { a ->
        val o = Otevirac(a)
        // dat_prij o 3 600 s napřed bez měření (legacy pokus) nebo o 590 s napřed (hodiny pozadu, měření mimo mez)
        val c = o.prodejni(PRODUKCE) { t ->
            t.prijato(t.cas + 3_600, null)
            t.prijato(t.cas + 590, -590)
        }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
        c.stavRady.dokonci()
    }

    @Test
    fun overenyCasVMeziPravidlo4NeblokujeAni() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni(PRODUKCE) { t -> t.prijato(t.cas + 287, -287) }
        c.prodej.prodejHotove(listOf(pol()), h(4_500)).ok() // ted ≥ dat_prij − 300
        c.stavRady.dokonci()
    }

    /** `ZapisCasuFs`: souběh zápisů (paměť nikdy neklesne), výsledné maximum doputuje do trezoru. */
    @Test
    fun zapisCasuFsSoubehMaxNeklesne() = sCore { a ->
        val o = Otevirac(a)
        val c = o.prodejni(PRODUKCE)
        c.stavRady.nactiJednou()
        val zaklad = o.hodiny.cas
        withContext(Dispatchers.Default) {
            (1..40).map { i -> async { c.stavRady.poPrijeti(zaklad + (i * 7L % 200), true) } }.awaitAll()
        }
        realne { c.stavRady.dokonci() } // limit 2 s musí běžet v reálném čase, ve virtuálním by vypršel hned
        val maximum = zaklad + (1..40).maxOf { it * 7L % 200 }
        assertEquals(maximum, c.stavRady.casFs)
        assertEquals(maximum, o.trezor.casyFs[PRODUKCE])
        // rok mimo 2026–2099 a PRODUKCE bez podpisu: nic
        c.stavRady.poPrijeti(zaklad - 1, true)
        assertEquals(maximum, c.stavRady.casFs)
    }
}
