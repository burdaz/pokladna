package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.RegistrDb
import cz.ok3nko.pokladna.core.db.SouborDb
import cz.ok3nko.pokladna.core.db.platforma
import cz.ok3nko.pokladna.core.db.pripravDb
import cz.ok3nko.pokladna.core.db.vTransakci
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/**
 * Měření zálohy (docs/41 kap. 2.3, 3.2): 10 000 tržeb s položkami – doba vytvoření, velikost DB a ZIPu a nejdelší
 * čekání zápisu na `zapis.dispatcher` během zálohy (prodej po dobu kroku 3 čeká). Opt-in jako ostatní
 * `Mereni*Test`: JVM `POKLADNA_MERENI=1 ./gradlew :core:jvmTest --tests '*MereniZalohy*'` (bez příznaku se přeskočí);
 * Android `-Pandroid.testInstrumentationRunnerArguments.mereni=1`; iOS `SIMCTL_CHILD_POKLADNA_MERENI=1`.
 */
class MereniZalohyTest {
    @Test
    fun mereni() = sCoreDlouhy { _ ->
        if (!platforma.mereni) {
            println("MereniZalohy PŘESKOČENO (opt-in)")
            return@sCoreDlouhy
        }
        for (trzeb in listOf(10_000, 50_000)) {
            val adresar = platforma.novyAdresar()
            try {
                zmer(adresar, trzeb)
            } finally {
                RegistrDb.vycistiProTesty()
                platforma.smaz(adresar)
            }
        }
    }

    private suspend fun TestScope.zmer(adresar: String, trzeb: Int) {
        val priprava = TimeSource.Monotonic.markNow()
        pripravDb(adresar) { t ->
            t.pokladna()
            vlozCertifikat(t)
            vTransakci(t.d) {
                repeat(trzeb) {
                    val id = t.trzba(porad = t.cislo())
                    t.polozka(id)
                    t.potvrd(id)
                }
            }
        }
        val tPriprava = priprava.elapsedNow()
        val c = Otevirac(adresar).ok()
        if (!c.uloziste.baleni.podporovano) {
            println("MereniZalohy ${platforma.nazev}: balení zatím nepodporováno")
            return
        }

        // zápisy v průběhu zálohy: nejdelší doba jednoho zápisu na zapis.dispatcher
        var nejdelsiZapis = Duration.ZERO
        var zapisu = 0
        val z = TimeSource.Monotonic.markNow()
        val vytvoreni = async(Dispatchers.Default) { c.zaloha.vytvor() }
        val zapisy = async(Dispatchers.Default) {
            while (!vytvoreni.isCompleted) {
                val t0 = TimeSource.Monotonic.markNow()
                c.zapis.zapis { konfiguraceQueries.ulozitNastaveni("mereni", "$zapisu") }
                nejdelsiZapis = maxOf(nejdelsiZapis, t0.elapsedNow())
                zapisu++
            }
        }
        val v = assertIs<ZalohaVysledek.Ok<VytvorenaZaloha>>(vytvoreni.await()).hodnota
        val tZaloha = z.elapsedNow()
        zapisy.await()

        val obsah = c.uloziste.baleni.zkontroluj(v.bajty)
        val m = ManifestZalohy.parse(obsah.manifest)
        val zk = TimeSource.Monotonic.markNow()
        withContext(Dispatchers.Default) { c.zaloha.zkontrolujUlozenou(v.info, v.bajty) }
        val tKontrola = zk.elapsedNow()

        println(
            "MereniZalohy ${platforma.nazev}: příprava $tPriprava, $trzeb tržeb, DB ${m.dbBajtu / 1024} KiB, " +
                "ZIP ${v.bajty.size / 1024} KiB, vytvoření $tZaloha, kontrola uloženého $tKontrola, " +
                "$zapisu zápisů během zálohy, nejdelší zápis $nejdelsiZapis",
        )
        assertTrue(v.bajty.isNotEmpty() && m.dbBajtu > v.bajty.size)

        // obnova, část Vstup (docs/43): rozbalení, otisk schématu, integrita a validátor
        val novy = platforma.novyAdresar()
        try {
            val hodiny = cz.ok3nko.pokladna.core.platform.FakeHodiny(v.info.vytvoreno)
            val o = ObnovaZalohy.vytvor(platforma.uloziste(novy), cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND, hodiny)
            val ov = TimeSource.Monotonic.markNow()
            val vysledek = withContext(Dispatchers.Default) { o.nacti(v.bajty) }
            val tObnova = ov.elapsedNow()
            println(
                "MereniObnovy ${platforma.nazev}: $trzeb tržeb, vstup a validace $tObnova, " +
                    "výsledek ${vysledek::class.simpleName}",
            )
            // doba jednotlivých pravidel validátoru (nejpomalejší nahoře), nad kopií bez časového omezení
            val rozbaleno = platforma.novyAdresar()
            try {
                val tmp = SouborDb(cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND).obnovaTmp
                platforma.zapis("$rozbaleno/${tmp.nazev}", c.uloziste.baleni.rozbalDb(v.bajty))
                CteniZdroje(platforma.uloziste(rozbaleno)).otevri(tmp, true, 1_800_000) { z ->
                    val casy = ValidatorEvidence.SQL_PRAVIDLA.map { p ->
                        val t = TimeSource.Monotonic.markNow()
                        z.porusena(p, v.info.vytvoreno + 300)
                        p.kod to t.elapsedNow()
                    }.sortedByDescending { it.second }
                    println("MereniObnovy pravidla $trzeb: " + casy.take(4).joinToString { "${it.first}=${it.second}" })
                }
            } finally {
                platforma.smaz(rozbaleno)
            }
            assertTrue(vysledek is ObnovaVysledek.Ok<*>, "vstup obnovy skončil jako ${vysledek::class.simpleName}")
        } finally {
            RegistrDb.vycistiProTesty()
            platforma.smaz(novy)
        }
    }

    /** Jako `sCore`, ale s dlouhým limitem (příprava 10 000 tržeb trvá víc než výchozích 60 s). */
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
