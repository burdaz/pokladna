package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Smlouva [ZarizeniTrezor] (docs/24 kap. 2.2, 10). PR 7 podědí pro skutečný trezor na zařízení –
 * **podmínka merge PR 7** (K7r). [novy] vrátí čistý trezor (bez značek a stavů).
 */
internal abstract class ZarizeniTrezorKontrakt {
    abstract fun novy(): ZarizeniTrezor

    private val prod = EetEnvironment.PRODUKCE
    private val pg = EetEnvironment.PLAYGROUND

    private fun ZarizeniTrezor.stavy(): List<StavRady> =
        assertIs<Trezor.Nalezeno<List<StavRady>>>(stavyRady(prod)).hodnota

    @Test
    fun znackaSeNahradiAProstrediJsouOddelena() {
        val t = novy()
        assertEquals(Trezor.Chybi, t.znackaInstalace(prod))
        assertTrue(t.ulozZnackuInstalace(prod, "11111111-1111-1111-1111-111111111111"))
        assertTrue(t.ulozZnackuInstalace(prod, "22222222-2222-2222-2222-222222222222"))
        assertEquals(Trezor.Nalezeno("22222222-2222-2222-2222-222222222222"), t.znackaInstalace(prod))
        assertEquals(Trezor.Chybi, t.znackaInstalace(pg))
        assertTrue(t.ulozZnackuInstalace(pg, "33333333-3333-3333-3333-333333333333"))
        assertEquals(Trezor.Nalezeno("22222222-2222-2222-2222-222222222222"), t.znackaInstalace(prod))
    }

    @Test
    fun stavRadyPridaZvysiANesnizi() {
        val t = novy()
        if (!t.podporujeStavRady) return
        assertEquals(emptyList(), t.stavy())
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 9)))
        t.ulozStavRady(prod, StavRady(2027, 1, 3)) // nesníží (výsledek libovolný)
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 2, 1)))
        assertEquals(setOf(StavRady(2027, 1, 9), StavRady(2027, 2, 1)), t.stavy().toSet())
        assertEquals(emptyList(), assertIs<Trezor.Nalezeno<List<StavRady>>>(t.stavyRady(pg)).hodnota)
    }

    /** bz S-b: posunuté hodiny nesmí smazat historii (žádné mazání podle roku). */
    @Test
    fun zadneMazaniPodleRoku() {
        val t = novy()
        if (!t.podporujeStavRady) return
        t.ulozStavRady(prod, StavRady(2026, 1, 100))
        t.ulozStavRady(prod, StavRady(2099, 2, 1))
        t.ulozStavRady(prod, StavRady(2027, 3, 7))
        assertEquals(setOf(StavRady(2026, 1, 100), StavRady(2099, 2, 1), StavRady(2027, 3, 7)), t.stavy().toSet())
    }

    /** Strop podle pořadí **prvního** zápisu: zvýšení staré položky ji neomladí. */
    @Test
    fun stropPodlePoradiPrvnihoZapisu() {
        val t = novy()
        if (!t.podporujeStavRady) return
        val vse = (2026..2028).flatMap { r -> (1..9).map { z -> StavRady(r, z, 1) } }
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, vse.size)
        vse.forEach { assertTrue(t.ulozStavRady(prod, it)) }
        assertEquals(vse.toSet(), t.stavy().toSet()) // vrací všechny
        assertTrue(t.ulozStavRady(prod, StavRady(2026, 1, 50))) // zvýšení nejstarší, pořadí zůstává
        assertTrue(t.ulozStavRady(prod, StavRady(2029, 1, 1)))
        val po = t.stavy()
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, po.size)
        assertFalse(po.any { it.rok == 2026 && it.z == 1 }, "odpadne nejdříve založená položka")
        assertTrue(StavRady(2029, 1, 1) in po)
        assertTrue(StavRady(2026, 2, 1) in po)
    }

    @Test
    fun bezPodporyStavu() {
        val t = novy()
        if (t.podporujeStavRady) return
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod))
        assertFalse(t.ulozStavRady(prod, StavRady(2027, 1, 1)))
        assertEquals(Trezor.Nalezeno(emptyList()), t.stavyRady(prod))
    }

    @Test
    fun neznamyAlias() {
        assertEquals(Trezor.Nalezeno(false), novy().existujeAlias("eet-prod-0000000000000000", "x"))
    }

    /** bz 6: neplatné vstupy se odmítnou bez účinku – značka jen jako UUID, alias jen ve vzoru `eet-…`. */
    @Test
    fun neplatneVstupy() {
        val t = novy()
        for (p in EetEnvironment.entries) {
            assertFalse(t.ulozZnackuInstalace(p, ""))
            assertFalse(t.ulozZnackuInstalace(p, "nevalidni uuid / .."))
            assertFalse(t.ulozZnackuInstalace(p, "../eet-instalace-x"))
            assertEquals(Trezor.Chybi, t.znackaInstalace(p))
        }
        for (a in listOf("", "../../x", "eet-instalace-produkce-1", "eet-prod-xyz", "eet-prod-0000000000000000/..")) {
            assertEquals(Trezor.Nalezeno(false), t.existujeAlias(a, "i"), a)
        }
    }

    /** Žádná metoda nehází (podmínka merge PR 7), ani pro podivné vstupy. */
    @Test
    fun zadnaMetodaNehazi() {
        val t = novy()
        for (p in EetEnvironment.entries) {
            t.znackaInstalace(p)
            t.ulozZnackuInstalace(p, "")
            t.ulozZnackuInstalace(p, "nevalidni uuid / ..")
            t.stavyRady(p)
            if (p == prod) t.ulozStavRady(p, StavRady(2099, 9, 9_999_999))
        }
        t.existujeAlias("", "")
        t.existujeAlias("../../x", "y")
        t.podporujeStavRady
        t.prechodneKody
    }
}

internal class FakeTrezorKontraktTest : ZarizeniTrezorKontrakt() {
    override fun novy(): ZarizeniTrezor = FakeTrezor()
}

internal class FakeTrezorBezStavuKontraktTest : ZarizeniTrezorKontrakt() {
    override fun novy(): ZarizeniTrezor = FakeTrezor(podpora = false)
}
