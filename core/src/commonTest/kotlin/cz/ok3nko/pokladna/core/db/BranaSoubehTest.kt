package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.ZdraviDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlin.concurrent.atomics.AtomicInt
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.concurrent.atomics.decrementAndFetch
import kotlin.concurrent.atomics.incrementAndFetch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.time.Duration.Companion.seconds

/**
 * Op nový 2: souběžná hlášení poškození za běhu (např. Android `onCorruption` + CORRUPT v zápisu) zapisují
 * příznak sériově – sdílený `.tmp` se nerozbije a vznikne **právě jeden** platný příznak `ZJISTENO`.
 */
@OptIn(ExperimentalAtomicApi::class)
class BranaSoubehTest {
    private val s = parametry().soubor

    /** Úpravy, které v [UpravySouboruDb.zapisNovy] volají [behemZapisu] (souběžné hlášení uprostřed zápisu). */
    private class UpravySHakem(private val d: UpravySouboruDb) : UpravySouboruDb by d {
        var zapisu = 0
        var behemZapisu: (() -> Unit)? = null

        override fun zapisNovy(n: NazevSouboru.Smazatelny, obsah: ByteArray) {
            zapisu++
            behemZapisu?.also { behemZapisu = null }?.invoke()
            d.zapisNovy(n, obsah)
        }
    }

    private fun overJedenPlatnyPriznak(adresar: String, duvod: DuvodPoskozeni? = null) {
        val prz = assertNotNull(Priznak.parse(platforma.cti(cesta(adresar, s.priznak.nazev))))
        assertEquals(StavPriznaku.ZJISTENO, prz.stav)
        if (duvod != null) assertEquals(duvod, prz.duvod)
        assertFalse(platforma.existuje(cesta(adresar, s.priznakTmp.nazev)), "zbyl .tmp příznaku")
    }

    /** Deterministicky: druhé hlášení přijde během zápisu prvního → jediný zápis, žádný `.tmp`, zavření 1×. */
    @Test
    fun hlaseniBehemZapisu() = vAdresari { adresar ->
        val u = UpravySHakem(platforma.uloziste(adresar).upravy)
        val brana = BranaDb(Odkladani(u, s, { 5 }))
        var zavreni = 0
        brana.spust { zavreni++ }
        u.behemZapisu = { brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA) }
        brana.hlasPoskozeni(DuvodPoskozeni.SQLITE_CORRUPT)
        assertEquals(1, u.zapisu)
        assertEquals(1, zavreni)
        assertEquals(ZdraviDb.POSKOZENA, brana.zdravi.value)
        overJedenPlatnyPriznak(adresar, DuvodPoskozeni.SQLITE_CORRUPT)
    }

    /** Selže-li zápis prvního hlášení, hlášení přijaté během něj se vyřídí v další obrátce (nic se neztratí). */
    @Test
    fun hlaseniBehemNezdarenehoZapisu() = vAdresari { adresar ->
        val u = UpravySHakem(platforma.uloziste(adresar).upravy)
        val brana = BranaDb(Odkladani(u, s, { 5 }))
        brana.spust { }
        u.behemZapisu = {
            brana.hlasPoskozeni(DuvodPoskozeni.KONTROLA)
            throw ChybaSouboruException(ChybaSouboruException.EIO, ChybaSouboruException.POSIX, false)
        }
        brana.hlasPoskozeni(DuvodPoskozeni.SQLITE_CORRUPT)
        assertEquals(2, u.zapisu)
        overJedenPlatnyPriznak(adresar, DuvodPoskozeni.KONTROLA)
    }

    /** Skutečný souběh vláken: dvě hlášení naráz, opakovaně → vždy právě jeden platný příznak, zavření 1×. */
    @Test
    fun soubehDvouHlaseni() = runTest(timeout = 60.seconds) {
        withContext(Dispatchers.Default) {
            repeat(OPAKOVANI) { i ->
                val adresar = platforma.novyAdresar()
                try {
                    val brana = BranaDb(Odkladani(platforma.uloziste(adresar).upravy, s, { i.toLong() }))
                    val zavreni = AtomicInt(0)
                    brana.spust { zavreni.incrementAndFetch() }
                    val start = AtomicInt(2)
                    listOf(DuvodPoskozeni.SQLITE_CORRUPT, DuvodPoskozeni.KONTROLA).map { d ->
                        async {
                            start.decrementAndFetch()
                            while (start.load() > 0) Unit // obě vlákna vyrazí současně
                            brana.hlasPoskozeni(d)
                        }
                    }.awaitAll()
                    assertEquals(1, zavreni.load(), "opakování $i")
                    overJedenPlatnyPriznak(adresar)
                } finally {
                    platforma.smaz(adresar)
                }
            }
        }
    }

    private companion object {
        const val OPAKOVANI = 50
    }
}
