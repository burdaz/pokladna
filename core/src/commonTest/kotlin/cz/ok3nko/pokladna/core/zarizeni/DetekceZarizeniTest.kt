package cz.ok3nko.pokladna.core.zarizeni

import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Rozhodovací tabulka kroku 7 (docs/24 kap. 4) a porovnání řady (kap. 6.2) – čisté funkce. */
class DetekceZarizeniTest {
    private val inst = "instalace-1"

    private fun v(
        znacka: Trezor<String> = Trezor.Nalezeno(inst),
        zalozeno: Boolean = false,
        odlozene: List<String> = emptyList(),
        prazdna: Boolean = false,
        konfigurace: Boolean = true,
        alias: Trezor<Boolean>? = null,
        certifikat: Boolean = true,
        klon: Boolean = false,
        ios: Boolean = false,
    ) = VstupyZarizeni(znacka, inst, zalozeno, odlozene, prazdna, konfigurace, alias, certifikat, klon, ios)

    private fun rozhodnuti(z: ZaverZarizeni, duvod: DuvodRozhodnuti) =
        assertIs<ZaverZarizeni.Rozhodnuti>(z).also { assertEquals(duvod, it.duvod) }

    @Test
    fun radek3NovaDbVedleOdlozenych() {
        val odl = listOf("pokladna-produkce.db.poskozena-1")
        for (znacka in listOf(Trezor.Chybi, Trezor.Nedostupny(-34018), Trezor.Nalezeno("cizi"))) {
            val r =
                rozhodnuti(
                    DetekceZarizeni.vyhodnot(v(znacka, odlozene = odl, prazdna = true, zalozeno = true)),
                    DuvodRozhodnuti.NOVA_DB,
                )
            assertIs<Podklad.NovaDbOdlozene>(r.podklad)
            assertFalse(r.podklad.potlacitelny)
            assertFalse(r.zapsatZjisteni)
        }
        // nález 10: značka = instalace → ř. 3 neplatí (po vyřešení a zápisu značky)
        assertEquals(ZaverZarizeni.Ok, DetekceZarizeni.vyhodnot(v(odlozene = odl, prazdna = true)))
        // neprázdná evidence → ř. 3 neplatí
        assertIs<ZaverZarizeni.ZapsatZnacku>(
            DetekceZarizeni.vyhodnot(
                v(Trezor.Chybi, zalozeno = false, odlozene = odl, prazdna = false, alias = Trezor.Nalezeno(true)),
            ),
        )
    }

    @Test
    fun radek2Nedostupny() {
        assertEquals(
            ZaverZarizeni.Preskoceno(OperaceTrezoru.ZNACKA, -34018),
            DetekceZarizeni.vyhodnot(v(Trezor.Nedostupny(-34018))),
        )
        assertEquals(
            ZaverZarizeni.Preskoceno(OperaceTrezoru.ZNACKA, KOD_VYJIMKA_TREZORU),
            DetekceZarizeni.vyhodnot(v(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), prazdna = true)),
        )
    }

    @Test
    fun radky4a5CiziZnacka() {
        val r4 =
            rozhodnuti(DetekceZarizeni.vyhodnot(v(Trezor.Nalezeno("cizi"), prazdna = true)), DuvodRozhodnuti.NOVA_DB)
        val r5 =
            rozhodnuti(
                DetekceZarizeni.vyhodnot(v(Trezor.Nalezeno("cizi"), prazdna = false)),
                DuvodRozhodnuti.JINA_INSTALACE,
            )
        assertIs<Podklad.CiziZnacka>(r4.podklad)
        assertTrue(r4.podklad.potlacitelny)
        assertFalse(r4.zapsatZjisteni)
        assertTrue(r5.zapsatZjisteni)
        // op S1: ř. 4 a ř. 5 mají stejný podklad (po prvním prodeji zůstane potlačený)
        assertEquals(Situace.spocti(r4.podklad), Situace.spocti(r5.podklad))
        // jiná značka = jiná situace
        val jina =
            rozhodnuti(DetekceZarizeni.vyhodnot(v(Trezor.Nalezeno("jina"), prazdna = true)), DuvodRozhodnuti.NOVA_DB)
        assertNotEquals(Situace.spocti(r4.podklad), Situace.spocti(jina.podklad))
    }

    @Test
    fun radek6Vlastni() {
        assertEquals(ZaverZarizeni.Ok, DetekceZarizeni.vyhodnot(v()))
        assertEquals(ZaverZarizeni.Ok, DetekceZarizeni.vyhodnot(v(prazdna = true, konfigurace = false)))
    }

    @Test
    fun radky7a8() {
        assertEquals(
            ZaverZarizeni.ZapsatZnacku(null, false),
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, zalozeno = true, prazdna = true, konfigurace = false)),
        )
        assertEquals(
            ZaverZarizeni.ZapsatZnacku(DuvodObnovy.BEZ_KONFIGURACE, false),
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, prazdna = true, konfigurace = false, certifikat = false)),
        )
        // ř. 8 jen bez konfigurace **a** s prázdnou evidencí
        rozhodnuti(
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, prazdna = true, konfigurace = true, certifikat = false)),
            DuvodRozhodnuti.ZNACKA_CHYBI,
        )
        rozhodnuti(
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, prazdna = false, konfigurace = false, certifikat = false)),
            DuvodRozhodnuti.ZNACKA_CHYBI,
        )
    }

    @Test
    fun radky9a10a11() {
        assertEquals(
            ZaverZarizeni.ZapsatZnacku(DuvodObnovy.ALIAS, true),
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, alias = Trezor.Nalezeno(true))),
        )
        for (alias in listOf(Trezor.Nalezeno(false), null)) {
            val r = rozhodnuti(DetekceZarizeni.vyhodnot(v(Trezor.Chybi, alias = alias)), DuvodRozhodnuti.ZNACKA_CHYBI)
            assertIs<Podklad.ZnackaChybi>(r.podklad)
            assertFalse(r.podklad.potlacitelny)
            assertTrue(r.zapsatZjisteni)
        }
        // bez aktivního certifikátu
        rozhodnuti(DetekceZarizeni.vyhodnot(v(Trezor.Chybi, certifikat = false)), DuvodRozhodnuti.ZNACKA_CHYBI)
        // [K2 A]: nevyřešený klon vypne ř. 9 i s nalezeným aliasem
        rozhodnuti(
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, alias = Trezor.Nalezeno(true), klon = true)),
            DuvodRozhodnuti.ZNACKA_CHYBI,
        )
        assertEquals(
            ZaverZarizeni.Preskoceno(OperaceTrezoru.ALIAS, -1),
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, alias = Trezor.Nedostupny(-1))),
        )
    }

    /** Alias se zjišťuje jen u `Chybi` ∧ ¬založeno ∧ ¬ř. 8 ∧ ¬klon ∧ aktivní certifikát. */
    @Test
    fun aliasJenKdyzMaSmysl() {
        assertTrue(DetekceZarizeni.zjistovatAlias(Trezor.Chybi, false, true, false, false, true))
        assertTrue(DetekceZarizeni.zjistovatAlias(Trezor.Chybi, false, false, false, false, true))
        assertTrue(DetekceZarizeni.zjistovatAlias(Trezor.Chybi, false, true, true, false, true))
        assertFalse(DetekceZarizeni.zjistovatAlias(Trezor.Nalezeno("x"), false, true, false, false, true))
        assertFalse(DetekceZarizeni.zjistovatAlias(Trezor.Nedostupny(1), false, true, false, false, true))
        assertFalse(DetekceZarizeni.zjistovatAlias(Trezor.Chybi, true, true, false, false, true))
        assertFalse(DetekceZarizeni.zjistovatAlias(Trezor.Chybi, false, false, true, false, true))
        assertFalse(DetekceZarizeni.zjistovatAlias(Trezor.Chybi, false, true, false, true, true))
        assertFalse(DetekceZarizeni.zjistovatAlias(Trezor.Chybi, false, true, false, false, false))
    }

    @Test
    fun podkladyJsouOddelene() {
        val p = listOf(
            Podklad.CiziZnacka(inst, "x"),
            Podklad.NovaDbOdlozene(inst, listOf("a")),
            Podklad.ZnackaChybi(inst),
            Podklad.RestartRady(inst, 1, listOf(RozdilRady(2027, 1, null, 3))),
        )
        assertEquals(4, p.map { Situace.spocti(it) }.toSet().size)
        p.forEach { assertTrue(Regex("^[0-9a-f]{16}$").matches(Situace.spocti(it))) }
        assertEquals(25, Situace.prefix(Situace.spocti(p[0])).length)
        // pořadí odložených neovlivní situaci
        assertEquals(
            Situace.spocti(Podklad.NovaDbOdlozene(inst, listOf("a", "b"))),
            Situace.spocti(Podklad.NovaDbOdlozene(inst, listOf("b", "a"))),
        )
        // jiná instalace = jiná situace (ZNACKA_CHYBI)
        assertNotEquals(Situace.spocti(Podklad.ZnackaChybi(inst)), Situace.spocti(Podklad.ZnackaChybi("jina")))
    }

    // --- restart řady (kap. 6.2) ---

    @Test
    fun restartPodleRokuAZ() {
        val stavy = listOf(StavRady(2027, 1, 10), StavRady(2027, 2, 50), StavRady(2026, 1, 99))
        assertEquals(
            listOf(RozdilRady(2027, 1, 5, 10)),
            DetekceZarizeni.porovnejRadu(stavy, mapOf((2027 to 1) to 5L), 1, 2027),
        )
        // (vDb ?: 0): řada v DB chybí
        assertEquals(listOf(RozdilRady(2027, 1, null, 10)), DetekceZarizeni.porovnejRadu(stavy, emptyMap(), 1, 2027))
        // trezor smí být pozadu
        assertEquals(emptyList(), DetekceZarizeni.porovnejRadu(stavy, mapOf((2027 to 1) to 10L), 1, 2027))
        assertEquals(emptyList(), DetekceZarizeni.porovnejRadu(stavy, mapOf((2027 to 1) to 11L), 1, 2027))
        // předchozí rok se nehlásí, jiné Z se nesrovnává
        assertEquals(emptyList(), DetekceZarizeni.porovnejRadu(stavy, mapOf((2027 to 1) to 10L), 1, 2027))
        assertEquals(emptyList(), DetekceZarizeni.porovnejRadu(listOf(StavRady(2027, 3, 9)), emptyMap(), 1, 2027))
    }

    /** bz S-b: budoucí rok jen potvrzený (řada v DB, nebo ≥ 2 položky trezoru s různým Z). */
    @Test
    fun budouciRokJenPotvrzeny() {
        val osamely = listOf(StavRady(2099, 1, 1))
        assertEquals(emptyList(), DetekceZarizeni.porovnejRadu(osamely, emptyMap(), 1, 2027))
        val dveZ = listOf(StavRady(2028, 1, 3), StavRady(2028, 2, 1))
        assertEquals(listOf(RozdilRady(2028, 1, null, 3)), DetekceZarizeni.porovnejRadu(dveZ, emptyMap(), 1, 2027))
        val dvakratStejneZ = listOf(StavRady(2028, 1, 3))
        assertEquals(emptyList(), DetekceZarizeni.porovnejRadu(dvakratStejneZ, emptyMap(), 1, 2027))
        // potvrzený řadou v DB (jiné Z)
        assertEquals(
            listOf(RozdilRady(2028, 1, null, 3)),
            DetekceZarizeni.porovnejRadu(dvakratStejneZ, mapOf((2028 to 5) to 1L), 1, 2027),
        )
    }
}
