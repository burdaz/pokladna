package cz.ok3nko.pokladna.core.zarizeni

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.ZdrojZ
import cz.ok3nko.pokladna.core.platform.BezpecnyTrezor
import cz.ok3nko.pokladna.core.platform.KOD_VYJIMKA_TREZORU
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Doplňkové čisté případy (docs/24 kap. 2.2, 4, 5.2, 6; tester): hranice `StavRady` a roku, fail-closed
 * detekce, pořadí řádků, porovnání řady s více rozdíly, `volnaZ` při úplném vyčerpání a obranný obal trezoru.
 */
class DetekceDoplnekTest {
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

    @Test
    fun hraniceStavuRady() {
        StavRady(2026, 1, 1)
        StavRady(2099, 9, 9_999_999)
        for ((rok, z, posledni) in listOf(
            Triple(2025, 1, 1L),
            Triple(2100, 1, 1L),
            Triple(2027, 0, 1L),
            Triple(2027, 10, 1L),
            Triple(2027, 1, 0L),
            Triple(2027, 1, 10_000_000L),
            Triple(2027, 1, -1L),
        )) {
            assertFailsWith<IllegalArgumentException>("$rok/$z/$posledni") { StavRady(rok, z, posledni) }
        }
    }

    /** Rok podle hodin jen 2026–2099 v SEČ (silvestr 23:00 UTC = půlnoc SEČ). */
    @Test
    fun hraniceRokuZHodin() {
        assertNull(KrokZarizeni.rokZ(1_767_221_999)) // 31. 12. 2025 23:59:59 SEČ
        assertEquals(2026, KrokZarizeni.rokZ(1_767_222_000)) // 1. 1. 2026 00:00:00 SEČ
        assertEquals(2099, KrokZarizeni.rokZ(4_102_441_199))
        assertNull(KrokZarizeni.rokZ(4_102_441_200))
        assertNull(KrokZarizeni.rokZ(0))
        assertNull(KrokZarizeni.rokZ(-1))
    }

    /** Fail-closed: alias „nezjišťoval se“ nebo `Chybi` u ř. 9–11 → `ZNACKA_CHYBI`, ne zápis značky. */
    @Test
    fun aliasNezjistenyJeZnackaChybi() {
        for (alias in listOf(null, Trezor.Chybi)) {
            val z = assertIs<ZaverZarizeni.Rozhodnuti>(DetekceZarizeni.vyhodnot(v(Trezor.Chybi, alias = alias)))
            assertEquals(DuvodRozhodnuti.ZNACKA_CHYBI, z.duvod)
            assertTrue(z.zapsatZjisteni)
        }
        // nakonfigurováno, prázdná evidence (pokladna bez prodeje) → ř. 9 jen s aliasem, jinak ř. 10
        assertEquals(
            ZaverZarizeni.ZapsatZnacku(DuvodObnovy.ALIAS, kontrolaRady = true),
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, prazdna = true, alias = Trezor.Nalezeno(true))),
        )
        // nenakonfigurováno, ale evidence neprázdná (řada bez pokladny) → ř. 9–11, ne ř. 8
        assertEquals(
            ZaverZarizeni.Preskoceno(OperaceTrezoru.ALIAS, -3),
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, konfigurace = false, alias = Trezor.Nedostupny(-3))),
        )
    }

    /** Pořadí: ř. 3 jen s prázdnou evidencí; jinak u `Nedostupny` ř. 2, u cizí značky ř. 5, u vlastní ř. 6. */
    @Test
    fun poradiRadku3() {
        val odl = listOf("pokladna-produkce.db.poskozena-1")
        assertEquals(
            ZaverZarizeni.Preskoceno(OperaceTrezoru.ZNACKA, -1),
            DetekceZarizeni.vyhodnot(v(Trezor.Nedostupny(-1), odlozene = odl, prazdna = false)),
        )
        assertEquals(
            DuvodRozhodnuti.JINA_INSTALACE,
            assertIs<ZaverZarizeni.Rozhodnuti>(
                DetekceZarizeni.vyhodnot(v(Trezor.Nalezeno("cizi"), odlozene = odl)),
            ).duvod,
        )
        assertEquals(ZaverZarizeni.Ok, DetekceZarizeni.vyhodnot(v(odlozene = odl, prazdna = false)))
        // ř. 3 i při nevyřešeném klonu a bez certifikátu (nezávisí na trezoru ani aliasu)
        val r3 = assertIs<ZaverZarizeni.Rozhodnuti>(
            DetekceZarizeni.vyhodnot(v(Trezor.Chybi, odlozene = odl, prazdna = true, klon = true, certifikat = false)),
        )
        assertEquals(DuvodRozhodnuti.NOVA_DB, r3.duvod)
        assertIs<Podklad.NovaDbOdlozene>(r3.podklad)
        // iOS nemění rozhodnutí (jen puvodniTelefonPovolen v kroku 7)
        val android = assertIs<ZaverZarizeni.Rozhodnuti>(DetekceZarizeni.vyhodnot(v(Trezor.Chybi, ios = false)))
        val ios = assertIs<ZaverZarizeni.Rozhodnuti>(DetekceZarizeni.vyhodnot(v(Trezor.Chybi, ios = true)))
        assertEquals(android.duvod, ios.duvod)
        assertEquals(Situace.spocti(android.podklad), Situace.spocti(ios.podklad))
    }

    /** Situace: jiné rozdíly, jiné Z, jiná instalace nebo jiný seznam odložených = jiná situace. */
    @Test
    fun situaceRozlisuje() {
        fun s(p: Podklad) = Situace.spocti(p)
        val r1 = listOf(RozdilRady(2027, 1, 5, 10))
        assertNotEquals(
            s(Podklad.RestartRady(inst, 1, r1)),
            s(Podklad.RestartRady(inst, 1, listOf(RozdilRady(2027, 1, 5, 11)))),
        )
        assertNotEquals(
            s(Podklad.RestartRady(inst, 1, r1)),
            s(Podklad.RestartRady(inst, 1, listOf(RozdilRady(2027, 1, null, 10)))),
        )
        assertNotEquals(s(Podklad.RestartRady(inst, 1, r1)), s(Podklad.RestartRady(inst, 2, r1)))
        assertNotEquals(s(Podklad.RestartRady(inst, 1, r1)), s(Podklad.RestartRady("jina", 1, r1)))
        assertNotEquals(s(Podklad.NovaDbOdlozene(inst, listOf("a"))), s(Podklad.NovaDbOdlozene(inst, listOf("a", "b"))))
        assertNotEquals(s(Podklad.NovaDbOdlozene(inst, listOf("a"))), s(Podklad.NovaDbOdlozene("jina", listOf("a"))))
        assertNotEquals(s(Podklad.CiziZnacka(inst, "x")), s(Podklad.CiziZnacka("jina", "x")))
        // stejná instalace a značka = stejná situace (stabilita mezi běhy)
        assertEquals(s(Podklad.CiziZnacka(inst, "x")), s(Podklad.CiziZnacka(inst, "x")))
        // podklad ZNACKA_CHYBI nezávisí na Z ani roce (jen instalace) – kopíruje se s DB, proto nepotlačitelný
        assertFalse(Podklad.ZnackaChybi(inst).potlacitelny)
        assertFalse(Podklad.RestartRady(inst, 1, r1).potlacitelny)
        assertFalse(Podklad.NovaDbOdlozene(inst, emptyList()).potlacitelny)
        assertTrue(Podklad.CiziZnacka(inst, "x").potlacitelny)
    }

    /** Více rozdílů seřazených podle roku; potvrzení budoucího roku i položkami jiných Z. */
    @Test
    fun porovnaniViceRozdilu() {
        val stavy = listOf(
            StavRady(2029, 1, 2),
            StavRady(2028, 1, 7),
            StavRady(2027, 1, 3),
            StavRady(2029, 4, 1), // potvrzuje 2029 (dvě různá Z)
            StavRady(2030, 1, 1), // osamělý
        )
        assertEquals(
            listOf(RozdilRady(2027, 1, 2, 3), RozdilRady(2028, 1, 6, 7), RozdilRady(2029, 1, null, 2)),
            DetekceZarizeni.porovnejRadu(stavy, mapOf((2027 to 1) to 2L, (2028 to 1) to 6L), 1, 2027),
        )
        // DB napřed ve všech rocích → bez rozdílu
        assertEquals(
            emptyList(),
            DetekceZarizeni.porovnejRadu(
                stavy,
                mapOf((2027 to 1) to 3L, (2028 to 1) to 7L, (2029 to 1) to 2L),
                1,
                2027,
            ),
        )
        assertEquals(emptyList(), DetekceZarizeni.porovnejRadu(emptyList(), mapOf((2027 to 1) to 3L), 1, 2027))
    }

    /** [K4 A]: všech 9 Z jen měkce → nabídnou se všechna; všech 9 tvrdě → žádné. */
    @Test
    fun volnaZPriUplnemVycerpani() {
        val mekke = (1..9).map { VyloucenaZ(it, 2026, ZdrojZ.TREZOR, false) }
        assertEquals((1..9).toList(), VolbaZVysledek.Volba(mekke, emptyList()).volnaZ)
        val tvrdeAMekke = mekke.take(8) + VyloucenaZ(9, 2027, ZdrojZ.DB_RADA, true)
        assertEquals((1..8).toList(), VolbaZVysledek.Volba(tvrdeAMekke, emptyList()).volnaZ)
        // totéž Z měkce i tvrdě → tvrdost vyhrává
        val obe = listOf(VyloucenaZ(5, 2026, ZdrojZ.TREZOR, false), VyloucenaZ(5, null, ZdrojZ.DB_POKLADNA, true)) +
            (1..9).filter { it != 5 }.map { VyloucenaZ(it, 2026, ZdrojZ.TREZOR, false) }
        assertEquals((1..9).filter { it != 5 }, VolbaZVysledek.Volba(obe, emptyList()).volnaZ)
    }

    /** Obranný obal: výjimka z **každé** metody i vlastnosti → `Nedostupny(KOD_VYJIMKA_TREZORU)` / `false`; log jen `simpleName`. */
    @Test
    fun obalTrezoruZachytiVse() {
        val tajne = "/var/tajne/eet-prod-0123456789abcdef"
        val hazejici = object : ZarizeniTrezor {
            override fun znackaInstalace(prostredi: EetEnvironment): Trezor<String> = throw IllegalStateException(tajne)
            override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String): Boolean =
                throw IllegalStateException(tajne)
            override val podporujeStavRady: Boolean get() = throw IllegalStateException(tajne)
            override fun stavyRady(prostredi: EetEnvironment): Trezor<List<StavRady>> = throw RuntimeException(tajne)
            override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady): Boolean =
                throw IllegalStateException(tajne)
            override fun existujeAlias(alias: String, instalace: String): Trezor<Boolean> =
                throw IllegalArgumentException(tajne)
            override val prechodneKody: Set<Int> get() = throw IllegalStateException(tajne)
            override fun casFs(prostredi: EetEnvironment): Trezor<Long> = throw IllegalStateException(tajne)
            override fun ulozCasFs(prostredi: EetEnvironment, cas: Long): Boolean = throw IllegalStateException(tajne)
        }
        val zaznamy = mutableListOf<String>()
        val log = Logger(
            StaticConfig(
                minSeverity = Severity.Verbose,
                logWriterList = listOf(object : LogWriter() {
                    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
                        zaznamy += message + (throwable?.message ?: "")
                    }
                }),
            ),
        )
        val b = BezpecnyTrezor(hazejici, log)
        val p = EetEnvironment.PRODUKCE
        assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), b.znackaInstalace(p))
        assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), b.stavyRady(p))
        assertEquals(Trezor.Nedostupny(KOD_VYJIMKA_TREZORU), b.existujeAlias("a", "i"))
        val w = b.ulozZnackuInstalace(p, "u")
        assertFalse(w.ok)
        assertEquals(KOD_VYJIMKA_TREZORU, w.kod)
        assertNull(b.podporujeStavRady)
        assertEquals(emptySet(), b.prechodneKody)
        assertEquals(6, zaznamy.size)
        zaznamy.forEach { assertFalse(tajne in it, it) }
        // false bez výjimky → kód 0 (KOD_ZAPIS_ODMITNUT)
        assertNotEquals(KOD_VYJIMKA_TREZORU, BezpecnyTrezor.KOD_ZAPIS_ODMITNUT)
    }
}
