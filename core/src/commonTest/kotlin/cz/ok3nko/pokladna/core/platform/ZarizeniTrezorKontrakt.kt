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

    /** Druh trezoru (docs/32 kap. 3.1, O-8a-2): skutečné trvalé trezory `true`, paměťové náhrady `false`. */
    open val ocekavaneProdukcni: Boolean = false

    @Test
    fun produkcniPodleDruhu() {
        assertEquals(ocekavaneProdukcni, novy().produkcni)
    }

    /** Platný (i prázdný) stav se neodkládá, nic se neztratí. */
    @Test
    fun odlozVadnyStavNaPlatnemStavuNedela() {
        val t = novy()
        for (p in EetEnvironment.entries) assertFalse(t.odlozVadnyStav(p))
        if (!t.podporujeStavRady) return
        assertTrue(t.ulozStavRady(prod, StavRady(2027, 1, 5)))
        assertFalse(t.odlozVadnyStav(prod))
        assertEquals(listOf(StavRady(2027, 1, 5)), t.stavy())
    }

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

    /**
     * Strop podle roku (docs/25 kap. 2.2, mění smlouvu 2c): nejdřív roky < rok položky − 1 (nejstarší),
     * pak budoucí roky (nejvzdálenější), pak rok − 1; rok zapisované položky nikdy. Zvýšení nic nevyklízí.
     */
    @Test
    fun stropVyklizeniPodleRoku() {
        val t = novy()
        if (!t.podporujeStavRady) return
        val vse = (2026..2028).flatMap { r -> (1..9).map { z -> StavRady(r, z, 1) } }
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, vse.size)
        vse.forEach { assertTrue(t.ulozStavRady(prod, it)) }
        assertEquals(vse.toSet(), t.stavy().toSet()) // vrací všechny
        assertTrue(t.ulozStavRady(prod, StavRady(2026, 1, 50))) // zvýšení existující: nic se nevyklízí
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, t.stavy().size)
        // (1) rok položky 2029: vyklidí se roky < 2028 (nejstarší 2026), 2028 zůstává
        assertTrue(t.ulozStavRady(prod, StavRady(2029, 1, 1)))
        assertEquals(8, t.stavy().count { it.rok == 2026 })
        assertEquals(9, t.stavy().count { it.rok == 2028 })
        assertTrue(StavRady(2029, 1, 1) in t.stavy())
        // (2) zápis do minulého roku 2027 vyklidí nejvzdálenější budoucí rok (2029) dřív než 2026
        val t2 = novy()
        (listOf(2099, 2030) + (2027..2028)).flatMap { r -> (1..9).map { z -> StavRady(r, z, 1) } }
            .take(ZarizeniTrezor.MAX_STAVU_RADY).forEach { t2.ulozStavRady(prod, it) }
        assertTrue(t2.ulozStavRady(prod, StavRady(2026, 1, 1)))
        val po2 = assertIs<Trezor.Nalezeno<List<StavRady>>>(t2.stavyRady(prod)).hodnota
        assertEquals(8, po2.count { it.rok == 2099 }, "osamělý rok 2099 se vyklízí jako první z budoucích")
        assertEquals(9, po2.count { it.rok == 2030 })
        assertTrue(StavRady(2026, 1, 1) in po2, "rok zapisované položky se nevyklízí")
        // rok − 1 se vyklízí až po minulých a budoucích: rok položky 2029, plno 2028 (rok − 1), 2026 a 2030
        val t3 = novy()
        listOf(2028, 2026, 2030).flatMap { r -> (1..9).map { z -> StavRady(r, z, 1) } }
            .forEach { t3.ulozStavRady(prod, it) }
        assertTrue(t3.ulozStavRady(prod, StavRady(2029, 1, 1)))
        assertTrue(t3.ulozStavRady(prod, StavRady(2029, 2, 1)))
        val po3 = assertIs<Trezor.Nalezeno<List<StavRady>>>(t3.stavyRady(prod)).hodnota
        assertEquals(listOf(7, 9, 9), listOf(2026, 2028, 2030).map { r -> po3.count { it.rok == r } })
    }

    /** P1 A: čas FS – monotónní maximum, prostředí oddělená, mimo 2026–2099 se nezapíše. */
    @Test
    fun casFsMonotonniMaximum() {
        val t = novy()
        assertEquals(Trezor.Chybi, t.casFs(prod))
        assertTrue(t.ulozCasFs(prod, 1_800_000_000))
        t.ulozCasFs(prod, 1_799_000_000) // nesníží (výsledek libovolný)
        assertEquals(Trezor.Nalezeno(1_800_000_000L), t.casFs(prod))
        assertFalse(t.ulozCasFs(prod, 0))
        assertFalse(t.ulozCasFs(prod, 4_200_000_000)) // rok 2103
        assertEquals(Trezor.Nalezeno(1_800_000_000L), t.casFs(prod))
        assertEquals(Trezor.Chybi, t.casFs(pg))
    }

    /**
     * Meze 2026–2099 podle **pražského** roku (SEČ, `PragueTime.rok`), ne UTC: 31. 12. 2025 23:00:00 UTC je už
     * 1. 1. 2026 v Praze (platné), 31. 12. 2099 23:00:00 UTC už rok 2100 (neplatné). Mimo meze nic nezapíše.
     */
    @Test
    fun casFsMezeRokuVPrazskemCase() {
        val t = novy()
        assertFalse(t.ulozCasFs(prod, ZACATEK_2026 - 1), "31. 12. 2025 23:59:59 SEČ")
        assertEquals(Trezor.Chybi, t.casFs(prod))
        assertTrue(t.ulozCasFs(prod, ZACATEK_2026), "1. 1. 2026 00:00:00 SEČ = 31. 12. 2025 23:00:00 UTC")
        assertEquals(Trezor.Nalezeno(ZACATEK_2026), t.casFs(prod))
        assertFalse(t.ulozCasFs(prod, ZACATEK_2100), "1. 1. 2100 00:00:00 SEČ = 31. 12. 2099 23:00:00 UTC")
        assertEquals(Trezor.Nalezeno(ZACATEK_2026), t.casFs(prod))
        assertTrue(t.ulozCasFs(prod, ZACATEK_2100 - 1), "31. 12. 2099 23:59:59 SEČ")
        assertEquals(Trezor.Nalezeno(ZACATEK_2100 - 1), t.casFs(prod))
        assertEquals(Trezor.Chybi, t.casFs(pg), "prostředí oddělená")
    }

    /**
     * Pořadí vyklízení v rámci roku = pořadí **prvního** zápisu (docs/25 kap. 2.2), ne číslo Z ani poslední zápis:
     * rok 2026 se plní od Z 9 dolů a Z 9 se před přetečením zvýší – odpadne přesto první (Z 9), pak Z 8.
     */
    @Test
    fun vyklizeniVRamciRokuPodlePrvnihoZapisu() {
        val t = novy()
        if (!t.podporujeStavRady) return
        (9 downTo 1).forEach { z -> assertTrue(t.ulozStavRady(prod, StavRady(2026, z, 1))) }
        (2027..2028).forEach { r -> (1..9).forEach { z -> assertTrue(t.ulozStavRady(prod, StavRady(r, z, 1))) } }
        assertTrue(t.ulozStavRady(prod, StavRady(2026, 9, 77))) // zvýšení nemění pořadí prvního zápisu
        assertTrue(t.ulozStavRady(prod, StavRady(2029, 1, 1)))
        val po = t.stavy()
        assertEquals(ZarizeniTrezor.MAX_STAVU_RADY, po.size)
        assertTrue(po.none { it.rok == 2026 && it.z == 9 }, "odpadla dříve založená (2026, 9): $po")
        assertTrue(po.any { it.rok == 2026 && it.z == 1 })
        assertTrue(t.ulozStavRady(prod, StavRady(2029, 2, 1)))
        assertTrue(t.stavy().none { it.rok == 2026 && it.z == 8 }, "pak (2026, 8)")
        assertEquals(7, t.stavy().count { it.rok == 2026 })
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
            t.casFs(p)
            t.odlozVadnyStav(p)
            if (p == prod) t.ulozStavRady(p, StavRady(2099, 9, 9_999_999))
        }
        t.existujeAlias("", "")
        t.existujeAlias("../../x", "y")
        t.podporujeStavRady
        t.prechodneKody
        t.produkcni
    }

    private companion object {
        /** 1. 1. 2026 00:00:00 SEČ (= 31. 12. 2025 23:00:00 UTC). */
        const val ZACATEK_2026 = 1_767_222_000L

        /** 1. 1. 2100 00:00:00 SEČ (= 31. 12. 2099 23:00:00 UTC). */
        const val ZACATEK_2100 = 4_102_441_200L
    }
}

internal class FakeTrezorKontraktTest : ZarizeniTrezorKontrakt() {
    override fun novy(): ZarizeniTrezor = FakeTrezor()
}

internal class FakeTrezorBezStavuKontraktTest : ZarizeniTrezorKontrakt() {
    override fun novy(): ZarizeniTrezor = FakeTrezor(podpora = false)
}
