@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.TestLogWriter
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSNumber
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Doplňky k [OchranaSouboruIosTest] (docs/52 kap. 5.1–5.2): starší instalace se zálohovaným adresářem DB se po
 * otevření vyloučí ze zálohy, opakované otevření je idempotentní, `-wal` a `-shm` otevřené DB dostanou třídu,
 * selhání nastavení (ne jen zpětného čtení) se hlásí podle druhu a počtu a log nenese cestu ani název souboru.
 */
class OchranaSouboruOkrajeIosTest {
    @AfterTest
    fun reset() = OchranaSouboruIos.resetProTest()

    private val sys = OchranaSouboruIos.SystemoveOperace

    private fun zalohovat(adresar: String) {
        val ok = NSURL.fileURLWithPath(adresar, isDirectory = true)
            .setResourceValue(NSNumber(bool = false), forKey = NSURLIsExcludedFromBackupKey, error = null)
        check(ok) { "setResourceValue" }
    }

    /** Podvržené operace: [selzeTrida] = `setAttributes` selže; [vylouceno] = výsledek zpětného čtení zálohy. */
    private class Selhani(
        val selzeTrida: (String) -> Boolean = { false },
        val vylouceno: Boolean? = true,
        val vyluc: Boolean = true,
    ) : OperaceOchrany {
        private val s = OchranaSouboruIos.SystemoveOperace
        val nastavene = mutableListOf<String>()

        override fun soubory(adresar: String) = s.soubory(adresar)
        override fun nastavTridu(cesta: String): Boolean {
            nastavene += cesta.substringAfterLast('/')
            return !selzeTrida(cesta) && s.nastavTridu(cesta)
        }
        override fun trida(cesta: String): Any? = NSFileProtectionCompleteUntilFirstUserAuthentication
        override fun vylucZalohu(adresar: String) = vyluc
        override fun zalohaVyloucena(adresar: String) = vylouceno
        override fun existuje(cesta: String) = s.existuje(cesta)
    }

    /** Adresář DB ze starší verze (zálohovaný): `zajistiAdresar` (cesta `ulozisteDb`) i otevření ho vyloučí. */
    @Test
    fun zalohovanyAdresarSeVylouci() = sCore { a ->
        val adresar = "$a/pokladna"
        Otevirac(adresar).ok().zavri()
        assertEquals(true, sys.zalohaVyloucena(adresar))
        zalohovat(adresar)
        assertEquals(false, sys.zalohaVyloucena(adresar), "výchozí stav testu: starší instalace")
        assertEquals(emptyList(), OchranaSouboruIos.zajistiAdresar(adresar))
        assertEquals(true, sys.zalohaVyloucena(adresar), "ulozisteDb: existující adresář hned")
        zalohovat(adresar)
        val core = Otevirac(adresar).ok()
        try {
            assertEquals(true, sys.zalohaVyloucena(adresar), "po otevření driveru")
        } finally {
            core.zavri()
        }
        assertFalse(OchranaSouboruIos.tridaNeopravitelna)
    }

    /** Otevřená DB ve WAL: `.db`, `-wal` i `-shm` dostanou třídu; opakované zajištění je idempotentní. */
    @Test
    fun walAShmOtevreneDbAIdempotence() = sCore { a ->
        val adresar = "$a/pokladna"
        val core = Otevirac(adresar).ok()
        try {
            val soubory = sys.soubory(adresar)
            assertTrue(soubory.any { it.endsWith(".db") }, "$soubory")
            assertTrue(soubory.any { it.endsWith("-wal") }, "$soubory")
            assertTrue(soubory.any { it.endsWith("-shm") }, "$soubory")
            repeat(2) {
                val z = Selhani()
                assertEquals(emptyList(), OchranaSouboruIos.zajistiSoubory(adresar, z))
                for (n in soubory) assertTrue(n in z.nastavene, "$n: ${z.nastavene}")
                assertTrue("pokladna" in z.nastavene, "adresář")
            }
            assertEquals(true, sys.zalohaVyloucena(adresar))
        } finally {
            core.zavri()
        }
        // druhé otevření téhož adresáře: pořád vyloučeno, bez příznaku
        val znovu = Otevirac(adresar).ok()
        try {
            assertEquals(true, sys.zalohaVyloucena(adresar))
            assertFalse(OchranaSouboruIos.tridaNeopravitelna)
        } finally {
            znovu.zavri()
        }
    }

    /** Selhání `setAttributes`: adresář → `ADRESAR_TRIDA` (bez příznaku), každý soubor → jedno `SOUBOR_TRIDA`. */
    @Test
    fun selhaniNastaveniTridyPodleDruhuAPoctu() = sCore { a ->
        listOf("x.db", "x.db-wal", "x.db-shm").forEach { platforma.zapis("$a/$it", byteArrayOf(1)) }
        val adresar = Selhani(selzeTrida = { it == a })
        assertEquals(listOf(Problem.ADRESAR_TRIDA), OchranaSouboruIos.zajistiSoubory(a, adresar))
        assertFalse(OchranaSouboruIos.tridaNeopravitelna, "adresář nepřepíná sondu")
        val dva = Selhani(selzeTrida = { it.endsWith("-wal") || it.endsWith("-shm") })
        assertEquals(List(2) { Problem.SOUBOR_TRIDA }, OchranaSouboruIos.zajistiSoubory(a, dva))
        assertTrue(OchranaSouboruIos.tridaNeopravitelna)
        assertEquals(setOf(a.substringAfterLast('/'), "x.db", "x.db-wal", "x.db-shm"), dva.nastavene.toSet())
    }

    /**
     * Soubor zmizí mezi výpisem a nastavením třídy (`.tmp` snímku, ObnovaTmp, odklad) nebo mezi nastavením
     * a zpětným čtením: není co chránit – bez `SOUBOR_TRIDA` a bez příznaku sondy. Soubor, který dál existuje
     * a třídu nemá, se hlásí dál.
     */
    @Test
    fun souborZmizelyBehemZajisteniNeniProblem() = sCore { a ->
        listOf("x.db", "snimek.tmp", "odklad.tmp").forEach { platforma.zapis("$a/$it", byteArrayOf(1)) }
        val s = OchranaSouboruIos.SystemoveOperace
        val op = object : OperaceOchrany by s {
            override fun nastavTridu(cesta: String): Boolean {
                if (!cesta.endsWith("snimek.tmp")) return s.nastavTridu(cesta)
                NSFileManager.defaultManager.removeItemAtPath(cesta, error = null)
                return false
            }

            override fun trida(cesta: String): Any? {
                if (!cesta.endsWith("odklad.tmp")) return NSFileProtectionCompleteUntilFirstUserAuthentication
                NSFileManager.defaultManager.removeItemAtPath(cesta, error = null)
                return "jina"
            }
        }
        assertEquals(listOf("odklad.tmp", "snimek.tmp", "x.db"), s.soubory(a).sorted(), "výchozí stav testu")
        assertEquals(emptyList(), OchranaSouboruIos.zajistiSoubory(a, op))
        assertFalse(OchranaSouboruIos.tridaNeopravitelna)
        assertEquals(listOf("x.db"), s.soubory(a))
        // kontrola: existující soubor bez třídy je pořád problém
        val trvale = object : OperaceOchrany by s {
            override fun nastavTridu(cesta: String) = !cesta.endsWith("x.db") && s.nastavTridu(cesta)
            override fun trida(cesta: String): Any? = NSFileProtectionCompleteUntilFirstUserAuthentication
        }
        assertEquals(listOf(Problem.SOUBOR_TRIDA), OchranaSouboruIos.zajistiSoubory(a, trvale))
        assertTrue(OchranaSouboruIos.tridaNeopravitelna)
    }

    /** Stav pro Diagnostiku: neověřeno → `null`, v pořádku → `""`, problémy podle druhu a počtu, trvalý příznak sondy. */
    @Test
    fun stavProDiagnostiku() = sCore { a ->
        listOf("x.db", "x.db-wal", "x.db-shm").forEach { platforma.zapis("$a/$it", byteArrayOf(1)) }
        OchranaSouboruIos.resetProTest()
        assertEquals(null, stavOchranySouboruIos(), "nový běh")
        OchranaSouboruIos.zajistiAdresar(a, Selhani(vylouceno = false))
        assertEquals(null, stavOchranySouboruIos(), "jen adresář (ulozisteDb) stav nemění")
        OchranaSouboruIos.zajistiSoubory(a, Selhani())
        assertEquals("", stavOchranySouboruIos())
        OchranaSouboruIos.zajistiSoubory(a, Selhani(vylouceno = false))
        assertEquals("ADRESAR_ZALOHA×1", stavOchranySouboruIos(), "bez příznaku sondy")
        OchranaSouboruIos.zajistiSoubory(a, Selhani(selzeTrida = { !it.endsWith(".db") }, vylouceno = false))
        assertEquals("ADRESAR_ZALOHA×1, ADRESAR_TRIDA×1, SOUBOR_TRIDA×2, PRIZNAK_SONDY", stavOchranySouboruIos())
        OchranaSouboruIos.zajistiSoubory(a, Selhani())
        assertEquals("PRIZNAK_SONDY", stavOchranySouboruIos(), "příznak trvá do konce běhu")
        val text = checkNotNull(stavOchranySouboruIos())
        assertFalse(a in text || "x.db" in text || "/" in text)
        OchranaSouboruIos.resetProTest()
        assertEquals(null, stavOchranySouboruIos())
    }

    /** Vyloučení ze zálohy: nastavení selže, nebo zpětné čtení nevrátí `true` (`false`/`null`) → `ADRESAR_ZALOHA`. */
    @Test
    fun zalohaBezPotvrzeni() = sCore { a ->
        val pripady = listOf(Selhani(vyluc = false), Selhani(vylouceno = false), Selhani(vylouceno = null))
        for (op in pripady) assertEquals(listOf(Problem.ADRESAR_ZALOHA), OchranaSouboruIos.zajistiAdresar(a, op))
        assertFalse(OchranaSouboruIos.tridaNeopravitelna)
    }

    /** Log ochrany nese jen druh a počet: žádná cesta ani název souboru (CLAUDE.md, logy). */
    @Test
    fun logBezCestyANazvu() = sCore { a ->
        val nazev = "tajny-nazev.db"
        platforma.zapis("$a/$nazev", byteArrayOf(1))
        val zapisovac = TestLogWriter(Severity.Verbose)
        val puvodni = Logger.config.logWriterList
        val puvodniUroven = Logger.config.minSeverity
        Logger.setLogWriters(zapisovac)
        Logger.setMinSeverity(Severity.Verbose)
        try {
            OchranaSouboruIos.zajistiSoubory(a, Selhani(selzeTrida = { it.endsWith(nazev) }, vylouceno = false))
            OchranaSouboruIos.zajistiSoubory(a)
        } finally {
            Logger.setLogWriters(puvodni)
            Logger.setMinSeverity(puvodniUroven)
        }
        val zpravy = zapisovac.logs.map { it.message }
        assertTrue(zpravy.any { "SOUBOR_TRIDA" in it && "ADRESAR_ZALOHA" in it }, "$zpravy")
        assertTrue(zpravy.any { "v pořádku" in it }, "$zpravy")
        for (z in zpravy) {
            assertFalse(a in z || nazev in z || a.substringAfterLast('/') in z || "/" in z, "log s cestou: $z")
        }
    }
}
