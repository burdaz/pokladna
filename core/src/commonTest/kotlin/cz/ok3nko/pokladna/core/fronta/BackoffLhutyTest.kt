package cz.ok3nko.pokladna.core.fronta

import cz.ok3nko.eet.api.EetEnvironment.PLAYGROUND
import cz.ok3nko.eet.api.EetEnvironment.PRODUKCE
import cz.ok3nko.eet.transport.OVERENI_PODPISU_ODPOVEDI
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds

/** docs/28 kap. 7, 8.1, 10: backoff (injektovaná náhoda a hodiny), lhůty, politika prostředí. */
class BackoffLhutyTest {
    /** Náhoda bez jitteru (nextDouble = 0.5 → ×1.0). */
    private object Stred : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextDouble(): Double = 0.5
    }

    private object Min : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextDouble(): Double = 0.0
    }

    private object Max : Random() {
        override fun nextBits(bitCount: Int): Int = 0
        override fun nextDouble(): Double = 0.999_999
    }

    @Test
    fun globalniKrokyAStrop() {
        val h = FakeHodiny()
        val b = BackoffGlobalni(h, Stred)
        val delky = List(8) { b.poChybe(DruhBackoffu.NEDORUCENO).inWholeMilliseconds }
        assertEquals(listOf(15_000L, 30_000, 60_000, 120_000, 300_000, 600_000, 600_000, 600_000), delky)
        assertEquals(600_000.milliseconds, b.zbyva())
        h.monotonic += 600_000
        assertNull(b.zbyva())
        b.reset()
        assertEquals(15_000L, b.poChybe(DruhBackoffu.NEDORUCENO).inWholeMilliseconds)
    }

    @Test
    fun jitterADocasnaMinimum() {
        val h = FakeHodiny()
        assertEquals(12_000L, BackoffGlobalni(h, Min).poChybe(DruhBackoffu.NEDORUCENO).inWholeMilliseconds)
        assertTrue(BackoffGlobalni(h, Max).poChybe(DruhBackoffu.NEDORUCENO).inWholeMilliseconds in 17_999..18_000)
        // po dočasné chybě nejméně 1 min
        assertEquals(60_000L, BackoffGlobalni(h, Min).poChybe(DruhBackoffu.DOCASNA).inWholeMilliseconds)
    }

    @Test
    fun sitRusiJenNedoruceno() {
        val h = FakeHodiny()
        val b = BackoffGlobalni(h, Stred)
        b.poChybe(DruhBackoffu.DOCASNA)
        b.zrusPoNedoruceni()
        assertTrue(b.aktivni())
        b.reset()
        b.poChybe(DruhBackoffu.NEDORUCENO)
        b.zrusPoNedoruceni()
        assertFalse(b.aktivni())
        // kroky zůstanou
        assertEquals(30_000L, b.poChybe(DruhBackoffu.NEDORUCENO).inWholeMilliseconds)
    }

    @Test
    fun backoffTrzby() {
        val t = 1_000_000L
        assertEquals(t + 60, BackoffTrzby.dalsiPokusPo(t, 1, Stred))
        assertEquals(t + 120, BackoffTrzby.dalsiPokusPo(t, 2, Stred))
        assertEquals(t + 1920, BackoffTrzby.dalsiPokusPo(t, 6, Stred))
        assertEquals(t + 3600, BackoffTrzby.dalsiPokusPo(t, 7, Stred))
        assertEquals(t + 3600, BackoffTrzby.dalsiPokusPo(t, 1000, Max)) // strop i s jitterem
        assertEquals(t + 48, BackoffTrzby.dalsiPokusPo(t, 1, Min))
        assertEquals(t + 60, BackoffTrzby.dalsiPokusPo(t, 0, Stred))
    }

    @Test
    fun lhutyHranice() {
        val ref = 10_000_000L
        assertEquals(Lhuta.OK, Lhuty.lhuta(ref - 86_399, ref))
        assertEquals(Lhuta.VAROVANI_24H, Lhuty.lhuta(ref - 86_400, ref))
        assertEquals(Lhuta.VAROVANI_24H, Lhuty.lhuta(ref - 172_799, ref))
        assertEquals(Lhuta.KRITICKE_48H, Lhuty.lhuta(ref - 172_800, ref))
        // budoucí: do 300 s OK, pak varování (fail-safe, F5)
        assertEquals(Lhuta.OK, Lhuty.lhuta(ref + 300, ref))
        assertEquals(Lhuta.VAROVANI_24H, Lhuty.lhuta(ref + 301, ref))
        assertEquals(ref + 5, Lhuty.tedRef(ref, ref + 5, null))
        assertEquals(ref + 9, Lhuty.tedRef(ref, ref + 5, ref + 9))
        assertEquals(ref, Lhuty.tedRef(ref, ref - 5, null))
    }

    @Test
    fun politikaProstrediTabulka() {
        for (eet in listOf(false, true)) {
            for (core in listOf(false, true)) {
                assertNull(PolitikaProstredi.vyhodnotPro(PLAYGROUND, RezimDb.PLNY, eet, core))
                assertEquals(
                    Blokace.PROSTREDI_NEPOVOLENO,
                    PolitikaProstredi.vyhodnotPro(PLAYGROUND, RezimDb.JEN_OVERENI, eet, core),
                )
                assertEquals(
                    if (eet && core) null else Blokace.PROSTREDI_NEPOVOLENO,
                    PolitikaProstredi.vyhodnotPro(PRODUKCE, RezimDb.PLNY, eet, core),
                )
            }
        }
        // produkční volání: brána otevřená fází 5 (docs/37 kap. 13), jiný režim než PLNY dál zavřený
        assertNull(PolitikaProstredi.vyhodnot(PRODUKCE, RezimDb.PLNY))
        assertNull(PolitikaProstredi.vyhodnot(PLAYGROUND, RezimDb.PLNY))
        assertEquals(Blokace.PROSTREDI_NEPOVOLENO, PolitikaProstredi.vyhodnot(PRODUKCE, RezimDb.JEN_OVERENI))
        // alias svázaný s otiskem certifikátu: přesný tvar AliasKlice (prefix + otisk16), review po merge PR 6
        val otisk = "0123456789abcdef" + "f".repeat(48)
        assertTrue(PolitikaProstredi.aliasOdpovida("eet-pg-0123456789abcdef", otisk, PLAYGROUND))
        assertTrue(PolitikaProstredi.aliasOdpovida("eet-prod-0123456789abcdef", otisk, PRODUKCE))
        assertFalse(PolitikaProstredi.aliasOdpovida("eet-prod-0123456789abcdef", otisk, PLAYGROUND))
        assertFalse(PolitikaProstredi.aliasOdpovida("eet-pg-0123456789abcdef", otisk, PRODUKCE))
        assertFalse(PolitikaProstredi.aliasOdpovida("eet-pg-xyz", otisk, PLAYGROUND))
        assertFalse(PolitikaProstredi.aliasOdpovida("eet-pg-0123456789ABCDEF", otisk, PLAYGROUND))
        // platný tvar, ale alias jiného certifikátu (jiný otisk16)
        assertFalse(PolitikaProstredi.aliasOdpovida("eet-pg-fedcba9876543210", otisk, PLAYGROUND))
        // otisk mimo tvar → false, ne výjimka
        assertFalse(PolitikaProstredi.aliasOdpovida("eet-pg-0123456789abcdef", "0123456789abcdef", PLAYGROUND))
        assertFalse(PolitikaProstredi.aliasOdpovida("eet-pg-0123456789abcdef", otisk.uppercase(), PLAYGROUND))
    }

    /**
     * Tripwire (kap. 10.3, docs/37 kap. 13): fáze 5 otevřela bránu B-2 v obou vrstvách najednou. Obě hodnoty musí
     * být `const` (jinak [BRANA_B2_CONST] nejde přeložit – konstantu nejde nahradit vlastností s getterem) a stejné:
     * přepnutí jen jedné vrstvy je chyba (zavřít produkci = obě `false`, jedním PR).
     */
    @Test
    fun tripwireKonstanty() {
        assertTrue(OVERENI_PODPISU_ODPOVEDI)
        assertTrue(PolitikaProstredi.OSTRY_PROVOZ_CORE)
        assertTrue(BRANA_B2_CONST)
        assertNull(PolitikaProstredi.vyhodnot(PRODUKCE, RezimDb.PLNY))
        assertTrue(PolitikaProstredi.overeniPovoleno(PRODUKCE))
    }

    private companion object {
        /** Překladová kontrola: obě konstanty brány B-2 jsou `const val` (kap. 10.3, docs/37 kap. 13 bod 6). */
        const val BRANA_B2_CONST = OVERENI_PODPISU_ODPOVEDI && PolitikaProstredi.OSTRY_PROVOZ_CORE
    }
}
