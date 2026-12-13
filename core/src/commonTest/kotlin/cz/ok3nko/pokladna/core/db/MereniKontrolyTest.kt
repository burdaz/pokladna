package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertTrue
import kotlin.time.TimeSource

/**
 * Měření `quick_check` / `integrity_check` (docs/22 kap. 3.4, bz pož. 10) na ročním (50 000 tržeb)
 * a pětiletém vzorku. Opt-in: JVM `POKLADNA_MERENI=1 ./gradlew :core:jvmTest --tests '*MereniKontroly*'`,
 * Android `-Pandroid.testInstrumentationRunnerArguments.mereni=1`. Výsledek do docs/09; < 100 ms na
 * Androidu 12 → autor rozhodne o `VZDY_SYNCHRONNE`.
 */
class MereniKontrolyTest {
    @Test
    fun mereni() {
        if (!platforma.mereni) {
            println("MereniKontroly PŘESKOČENO (opt-in)")
            return
        }
        for ((nazev, roky) in listOf("roční" to 1, "pětiletý" to 5)) {
            vAdresari { adresar ->
                val p = parametry(EetEnvironment.PRODUKCE)
                otevriDb(platforma.tovarna(adresar), p).pouzij { d ->
                    val t = TestDb(d, EetEnvironment.PRODUKCE)
                    for (r in 0 until roky) {
                        vTransakci(d) {
                            repeat(TRZEB_ZA_ROK) {
                                val id = t.trzba(porad = t.cislo(rok = ROK + r))
                                t.polozka(id)
                                t.potvrd(id)
                            }
                        }
                    }
                }
                val velikost = platforma.cti(cesta(adresar, p.soubor.nazev)).size
                otevriDb(platforma.tovarna(adresar), p).pouzij { d ->
                    // synchronní kontrola přes pomocník v transakci (pravidlo #26) i varianta na pozadí (bez transakce)
                    val z1 = TimeSource.Monotonic.markNow()
                    val quick = PragmySchematu.quickCheckOk(d)
                    val tq = z1.elapsedNow()
                    val z0 = TimeSource.Monotonic.markNow()
                    val quickPozadi = KontrolaIntegrity.quickCheckOk(d)
                    val tp = z0.elapsedNow()
                    val z2 = TimeSource.Monotonic.markNow()
                    val integrity = PragmySchematu.integrityCheckOk(d)
                    val ti = z2.elapsedNow()
                    println(
                        "MereniKontroly ${platforma.nazev} $nazev vzorek: ${velikost / 1024} KiB, quick_check $tq " +
                            "(na pozadí $tp), integrity_check $ti",
                    )
                    assertTrue(quick)
                    assertTrue(quickPozadi)
                    assertTrue(integrity)
                }
            }
        }
    }

    private companion object {
        const val TRZEB_ZA_ROK = 50_000
    }
}
