package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.zarizeni.CteniZ
import cz.ok3nko.pokladna.core.zarizeni.CteniZarizeni
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.time.TimeSource

/**
 * Měření zpevněného čtení odložené DB (docs/24 kap. 5.1, 10) na ročním (50 000 tržeb) a pětiletém vzorku –
 * podklad pro rozpočty 2 s / 5 s. Opt-in jako `MereniKontrolyTest`: JVM `POKLADNA_MERENI=1`, Android
 * `-Pandroid.testInstrumentationRunnerArguments.mereni=1`. Výsledek do docs/09.
 */
class MereniCteniOdlozenychTest {
    @Test
    fun mereni() {
        if (!platforma.mereni) {
            println("MereniCteniOdlozenych PŘESKOČENO (opt-in)")
            return
        }
        for ((nazev, roky) in listOf("roční" to 1, "pětiletý" to 5)) {
            vAdresari { adresar ->
                val zdroj = cesta(adresar, "zdroj")
                platforma.mkdir(zdroj)
                pripravDb(zdroj, PROD) { t ->
                    t.pokladna(1)
                    for (r in 0 until roky) {
                        vTransakci(t.d) {
                            repeat(TRZEB_ZA_ROK) { t.trzba(porad = t.cislo(rok = ROK + r, z = 1)) }
                        }
                    }
                }
                val n = SouborDb(PROD).odlozeny(1, 1)
                val data = platforma.cti(cesta(zdroj, SouborDb(PROD).nazev))
                platforma.zapis(cesta(adresar, n.nazev), data)
                val cteni = CteniZarizeni(platforma.uloziste(adresar), SouborDb(PROD))
                val z = TimeSource.Monotonic.markNow()
                val v = cteni.precti(n, PROD, 60_000)
                val t = z.elapsedNow()
                println("MereniCteniOdlozenych ${platforma.nazev} $nazev vzorek: ${data.size / 1024} KiB, čtení $t")
                assertIs<CteniZ.Precteno>(v)
            }
        }
    }

    private companion object {
        const val TRZEB_ZA_ROK = 50_000
    }
}
