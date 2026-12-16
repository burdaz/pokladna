package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RegistrDb
import cz.ok3nko.pokladna.core.db.STARSI
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.vTransakci
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/**
 * Měření exportu (docs/35 kap. 7.6, 12): 50 000 čísel (tržeb) přes 5 let, ročního úplného (10 000 řádků) i celého
 * průběžného (50 000 řádků) exportu. Opt-in jako ostatní `Mereni*Test`: JVM `POKLADNA_MERENI=1 ./gradlew :core:jvmTest
 * --tests '*MereniExportu*'` (bez příznaku se přeskočí); Android
 * `-Pandroid.testInstrumentationRunnerArguments.mereni=1`; iOS `SIMCTL_CHILD_POKLADNA_MERENI=1`.
 */
class MereniExportuTest {
    private class Pocitadlo : CilExportu {
        var bajtu = 0L

        override fun zapis(bajty: ByteArray, od: Int, delka: Int) {
            bajtu += delka
        }
    }

    @Test
    fun mereni() = sCoreDlouhy { adresar ->
        if (!platforma.mereni) {
            println("MereniExportu PŘESKOČENO (opt-in)")
            return@sCoreDlouhy
        }
        val rokuPocet = 5
        val trzebZaRok = 10_000
        val priprava = TimeSource.Monotonic.markNow()
        pripravDb(adresar) { t ->
            t.pokladna()
            vTransakci(t.d) {
                for (r in 0 until rokuPocet) {
                    repeat(trzebZaRok) {
                        val id = t.trzba(porad = t.cislo(rok = STARSI + r))
                        t.polozka(id)
                        t.potvrd(id)
                    }
                }
            }
        }
        val tPriprava = priprava.elapsedNow()
        val o = Otevirac(adresar)
        o.hodiny.cas = 1_930_000_000L // jaro 2031: všechny roky 2026–2030 skončily a hodiny jsou věrohodné
        val c = o.ok()

        val z1 = TimeSource.Monotonic.markNow()
        val e = assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zalozRocni(STARSI)).hodnota
        val cil1 = Pocitadlo()
        assertIs<ExportVysledek.Ok<ExportInfo>>(c.export.zapisRocni(e.id, cil1))
        val tRocni = z1.elapsedNow()

        val z2 = TimeSource.Monotonic.markNow()
        val cil2 = Pocitadlo()
        assertIs<ExportVysledek.Ok<Unit>>(c.export.zapisObdobi(0, Long.MAX_VALUE, cil2))
        val tVse = z2.elapsedNow()

        println(
            "MereniExportu ${platforma.nazev}: příprava ${tPriprava.format()}, roční úplný (založení + zápis) " +
                "$trzebZaRok řádků ${cil1.bajtu / 1024} KiB za ${tRocni.format()}, " +
                "průběžný ${rokuPocet * trzebZaRok} řádků ${cil2.bajtu / 1024} KiB za ${tVse.format()}",
        )
        assertTrue(cil1.bajtu > 0 && cil2.bajtu > cil1.bajtu)
    }

    private fun Duration.format() = toString()

    /** Jako `sCore`, ale s dlouhým limitem (příprava 50 000 tržeb trvá víc než výchozích 60 s). */
    private fun sCoreDlouhy(blok: suspend TestScope.(String) -> Unit): TestResult = runTest(timeout = 15.minutes) {
        val adresar = platforma.novyAdresar()
        try {
            blok(adresar)
        } finally {
            RegistrDb.vycistiProTesty()
            platforma.smaz(adresar)
        }
    }
}
