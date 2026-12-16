package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.fronta.FakeEet
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.TrezorTestPomoc
import cz.ok3nko.pokladna.core.platform.systemoveHodiny
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.time.TimeSource

/**
 * Opt-in měření prodeje se skutečným trezorem (docs/25 kap. 11, docs/32 kap. 11.1): p50/p95/max `prodejHotove`
 * a první prodej v běhu (načtení trezoru). `-Pandroid.testInstrumentationRunnerArguments.mereni=1`; bez argumentu
 * se přeskočí. Výsledek do `docs/09`.
 *
 * KOSTRA: měří na prázdné PRODUKČNÍ DB (skutečný `AndroidZarizeniTrezor`, skutečné hodiny). Roční a pětiletý vzorek
 * (50 000 / 250 000 tržeb s odpovídajícím stavem řady v trezoru) a „potvrzení času před rokem“ se doplní při
 * skutečném měření (musí se v trezoru založit stavy řady shodné s DB, jinak krok 7 vyhlásí `RESTART_RADY`).
 */
class MereniProdejeTest {
    @Test
    fun mereni() {
        if (!platforma.mereni) {
            println("MereniProdeje PŘESKOČENO (opt-in)")
            return
        }
        TrezorTestPomoc.smazZnacky()
        val adresarTrezoru = TrezorTestPomoc.novyAdresar()
        val adresar = platforma.novyAdresar()
        try {
            val trezor = TrezorTestPomoc.novyTrezor(adresarTrezoru) { System.currentTimeMillis() / 1000 }
            val inst = pripravProdukci(adresar) { t -> t.pokladna(1) }
            assertEquals(true, trezor.ulozZnackuInstalace(EetEnvironment.PRODUKCE, inst))
            assertEquals(true, trezor.ulozCasFs(EetEnvironment.PRODUKCE, System.currentTimeMillis() / 1000 - 60))
            assertIs<Trezor.Nalezeno<String>>(trezor.znackaInstalace(EetEnvironment.PRODUKCE))
            val core = runBlocking { otevri(adresar, trezor) }
            val casy = mutableListOf<Long>()
            try {
                runBlocking {
                    repeat(POCET_PRODEJU) {
                        val z = TimeSource.Monotonic.markNow()
                        core.prodej.prodejHotove(listOf(pol()), h(4_500)).ok()
                        casy += z.elapsedNow().inWholeMilliseconds
                    }
                }
            } finally {
                runBlocking { core.zavri() }
            }
            val serazene = casy.drop(1).sorted()
            println(
                "MereniProdeje ${platforma.nazev}: první prodej ${casy.first()} ms, " +
                    "p50 ${serazene[serazene.size / 2]} ms, p95 ${serazene[serazene.size * 95 / 100]} ms, " +
                    "max ${serazene.last()} ms (n=$POCET_PRODEJU)",
            )
        } finally {
            TrezorTestPomoc.smazZnacky()
            adresarTrezoru.deleteRecursively()
            runBlocking { RegistrDb.vycistiProTesty() }
            platforma.smaz(adresar)
        }
    }

    private suspend fun otevri(adresar: String, trezor: cz.ok3nko.pokladna.core.platform.ZarizeniTrezor): PokladnaCore {
        val v = PokladnaCore.otevri(
            OtevreniParametry(
                EetEnvironment.PRODUKCE,
                RezimDb.PLNY,
                platforma.uloziste(adresar),
                trezor,
                systemoveHodiny(),
                Zalozeni.ZALOZIT,
                FakeEet().parametry,
            ),
        )
        return assertIs<OtevreniVysledek.Ok>(v, "$v").core
    }

    private companion object {
        const val POCET_PRODEJU = 200
    }
}
