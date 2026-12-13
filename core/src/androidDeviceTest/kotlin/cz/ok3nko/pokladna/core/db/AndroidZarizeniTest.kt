package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.model.TypUdalosti
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Testy jen na zařízení (docs/22 kap. 11: `AndroidLocaleTest`, drift pragmat `ZapisovaTransakceTest`). */
class AndroidZarizeniTest {
    /** [Q3 A]: změna locale → znovuotevření přepíše `android_metadata`, schéma a integrita beze změny. */
    @Test
    fun zmenaLocale() = vAdresari { adresar ->
        val p = parametry()
        val puvodni = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("cs-CZ"))
            otevriDb(platforma.tovarna(adresar), p).close()
            Locale.setDefault(Locale.forLanguageTag("de-DE"))
            otevriDb(platforma.tovarna(adresar), p).pouzij { d ->
                println("AndroidLocale: android_metadata = ${d.dotazString("SELECT locale FROM android_metadata")}")
                assertEquals("de_DE", d.dotazString("SELECT locale FROM android_metadata"))
                assertEquals(ZLATY_SEZNAM_V1, snimekSchematu(d).map { "${it.typ}:${it.nazev}:${it.tabulka}" })
                assertTrue(PragmySchematu.quickCheckOk(d))
                assertEquals(p.instalace, d.dbInfo().instalace)
            }
        } finally {
            Locale.setDefault(puvodni)
        }
    }

    /**
     * D2 = B1 (op V2, bz pož. 9): skutečný drift `synchronous=NORMAL` přes `execPerConnectionSQL`
     * → zápisová transakce ho zjistí, obnoví pragmy na primárním spojení a zapíše.
     */
    @Test
    fun driftPragmat() = vAdresari { adresar ->
        val f = platforma.tovarna(adresar)
        otevriDb(f, parametry()).pouzij { d ->
            val helper = (d as AndroidDriverSHelperem).helper
            helper.writableDatabase.execPerConnectionSQL("PRAGMA synchronous=NORMAL", null)
            assertEquals(listOf(NeshodaPragmy("synchronous", "2", "1")), PragmyDb.over(d))
            var obnoveno = 0
            val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, parametry().soubor, { 0 }))
            val z = ZapisDb(d, pokladnaDb(d), {
                obnoveno++
                f.obnovPragmy(it)
            }, brana)
            z.zapisovaTransakce { udalostQueries.zapsat(1, TypUdalosti.MIGRACE, null) }
            assertEquals(1, obnoveno)
            assertEquals(emptyList(), PragmyDb.over(d))
            assertEquals(1L, d.dotazLong("SELECT count(*) FROM udalost"))
        }
    }
}
