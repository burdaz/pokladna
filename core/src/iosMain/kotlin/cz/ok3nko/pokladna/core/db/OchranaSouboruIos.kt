@file:OptIn(ExperimentalForeignApi::class, BetaInteropApi::class, ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.log.Tagy
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ObjCObjectVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.Foundation.NSError
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileProtectionCompleteUntilFirstUserAuthentication
import platform.Foundation.NSFileProtectionKey
import platform.Foundation.NSFileType
import platform.Foundation.NSFileTypeRegular
import platform.Foundation.NSNumber
import platform.Foundation.NSProcessInfo
import platform.Foundation.NSURL
import platform.Foundation.NSURLIsExcludedFromBackupKey
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.coroutines.cancellation.CancellationException

/** Druh problému ochrany souborů (log jen druh a počet, nikdy cesta ani název). */
internal enum class Problem { ADRESAR_ZALOHA, ADRESAR_TRIDA, SOUBOR_TRIDA }

/**
 * Stav ochrany souborů DB pro ladicí obrazovku Diagnostika (docs/52 kap. 5.2): `null` = v tomto běhu ještě
 * neověřeno; `""` = v pořádku; jinak druhy a počty z posledního ověření (`SOUBOR_TRIDA×2, ADRESAR_ZALOHA×1`),
 * s trvalým příznakem sondy (B5, sonda do konce běhu `null`) navíc token `PRIZNAK_SONDY` i po pozdějším úspěšném
 * ověření. Jen technické tokeny (text řádku je v Compose resources `shared`), nikdy cesta ani název.
 */
fun stavOchranySouboruIos(): String? {
    val p = OchranaSouboruIos.posledniProblemy ?: return null
    val druhy = p.groupingBy { it }.eachCount().entries.map { "${it.key}×${it.value}" }
    val priznak = if (OchranaSouboruIos.tridaNeopravitelna) listOf("PRIZNAK_SONDY") else emptyList()
    return (druhy + priznak).joinToString()
}

/**
 * Operace souborového systému pro [OchranaSouboruIos] (testy podvrhnou selhání nastavení nebo zpětného čtení).
 * Hodnota třídy `null` = atribut chybí (simulátor ochranu dat souborů nepodporuje).
 */
internal interface OperaceOchrany {
    /** Regulární soubory adresáře (jen názvy, bez podadresářů a odkazů); chyba výpisu = prázdný seznam. */
    fun soubory(adresar: String): List<String>
    fun nastavTridu(cesta: String): Boolean
    fun trida(cesta: String): Any?
    fun vylucZalohu(adresar: String): Boolean
    fun zalohaVyloucena(adresar: String): Boolean?
    fun existuje(cesta: String): Boolean
}

/**
 * Ochrana souborů DB na iOS (docs/52 kap. 5.2, Q10 A, Q11 A): adresář DB a všechny regulární soubory v něm (`.db`,
 * `-wal`, `-shm`, `-journal`, snímky, příznak, `.tmp`) dostanou třídu `CompleteUntilFirstUserAuthentication` (CUFUA;
 * třída `Complete` by na pozadí při zamčení vracela `EPERM`) a adresář se vyloučí ze zálohy
 * (`NSURLIsExcludedFromBackupKey`, obsah adresáře s ním). Obojí se čte zpět. Selhání aplikaci nezastaví: log W
 * s druhem a počtem; neopravitelná třída souboru (`SOUBOR_TRIDA`) nastaví příznak, podle kterého sonda chráněných
 * dat ([chranenaDataDostupnaIos]) v tomto běhu vrací `null` (B5).
 *
 * Volá se v [ulozisteDb] (adresář existuje) a po každém otevření driveru ([IosDriverFactory]), tedy i hned po
 * prvním založení adresáře.
 */
internal object OchranaSouboruIos {
    private val neopravitelnaTrida = AtomicBoolean(false)
    private val posledni = AtomicReference<List<Problem>?>(null)
    private val log = Logger.withTag(Tagy.DB)

    /** `true` = v tomto běhu se nepodařilo nastavit nebo ověřit třídu některého souboru DB. */
    val tridaNeopravitelna: Boolean get() = neopravitelnaTrida.load()

    /** Problémy posledního [zajistiSoubory] v tomto běhu; `null` = ještě neproběhlo. */
    val posledniProblemy: List<Problem>? get() = posledni.load()

    /** CUFUA + vyloučení ze zálohy, idempotentní; neexistující adresář = nic. */
    fun zajistiAdresar(adresar: String, op: OperaceOchrany = SystemoveOperace): List<Problem> {
        if (!op.existuje(adresar)) return emptyList()
        val problemy = mutableListOf<Problem>()
        if (!(op.vylucZalohu(adresar) && op.zalohaVyloucena(adresar) == true)) problemy += Problem.ADRESAR_ZALOHA
        if (!tridaOk(adresar, op)) problemy += Problem.ADRESAR_TRIDA
        return problemy
    }

    /** [zajistiAdresar] a CUFUA na všechny regulární soubory adresáře; zapíše log a příznak pro sondu. */
    fun zajistiSoubory(adresar: String, op: OperaceOchrany = SystemoveOperace): List<Problem> {
        val problemy = zajistiAdresar(adresar, op).toMutableList()
        val soubory = if (op.existuje(adresar)) op.soubory(adresar) else emptyList()
        for (n in soubory) {
            val cesta = "$adresar/$n"
            // soubor zmizel mezi výpisem a nastavením/čtením (`.tmp` snímku, ObnovaTmp, odklad) = není co chránit
            if (!tridaOk(cesta, op) && op.existuje(cesta)) problemy += Problem.SOUBOR_TRIDA
        }
        // příznak a poslední problémy platí pro ostrou DB; zkouška ve stejném procesu je nemění (docs/56)
        if (adresar.substringAfterLast('/') != NAZEV_ADRESARE_ZKOUSKY) {
            if (Problem.SOUBOR_TRIDA in problemy) neopravitelnaTrida.store(true)
            posledni.store(problemy.toList())
        }
        if (problemy.isEmpty()) {
            log.i { "Ochrana souborů DB: v pořádku (${soubory.size} souborů), záloha=vyloučeno" }
        } else {
            val souhrn = problemy.groupingBy { it }.eachCount().entries.joinToString { "${it.key}×${it.value}" }
            log.w { "Ochrana souborů DB: $souhrn" }
        }
        return problemy
    }

    /**
     * Helper pro nové soubory v adresáři DB (iOS-B `zapisProudove`, docs/52 kap. 10.1 ř. 2): po
     * `open(O_CREAT|O_EXCL)`, před prvním zápisem. Jen existující regulární soubor (lstat; odkaz, adresář nebo
     * chybějící soubor = chyba). Chyba → [ChybaSouboruException] (volající uklidí jako jiné chyby).
     */
    fun nastavTridu(cesta: String) = memScoped {
        val a = atributy(cesta)
            ?: throw ChybaSouboruException(ChybaSouboruException.ENOENT, ChybaSouboruException.POSIX, pristup = false)
        if (a[NSFileType] != NSFileTypeRegular) throw ChybaSouboruException.neniSoubor()
        val e = alloc<ObjCObjectVar<NSError?>>()
        val ok = NSFileManager.defaultManager.setAttributes(CUFUA, ofItemAtPath = cesta, error = e.ptr)
        if (!ok) throw e.value.naChybuSouboru()
    }

    /** Jen testy: nový běh procesu. */
    internal fun resetProTest() {
        neopravitelnaTrida.store(false)
        posledni.store(null)
    }

    /** Nastaví CUFUA a ověří zpětným čtením; chybějící atribut tolerovaný jen na simulátoru. */
    private fun tridaOk(cesta: String, op: OperaceOchrany): Boolean {
        if (!op.nastavTridu(cesta)) return false
        val t = op.trida(cesta)
        return t == NSFileProtectionCompleteUntilFirstUserAuthentication || (t == null && SIMULATOR)
    }

    private val CUFUA = mapOf<Any?, Any?>(NSFileProtectionKey to NSFileProtectionCompleteUntilFirstUserAuthentication)

    /** Simulátor ochranu dat souborů nepodporuje (atribut chybí); na zařízení proměnná neexistuje. */
    private val SIMULATOR = NSProcessInfo.processInfo.environment["SIMULATOR_DEVICE_NAME"] != null

    internal object SystemoveOperace : OperaceOchrany {
        private val fm get() = NSFileManager.defaultManager

        override fun soubory(adresar: String): List<String> =
            (fm.contentsOfDirectoryAtPath(adresar, error = null) ?: emptyList<Any?>())
                .mapNotNull { it as? String }
                .filter { n -> bezVyjimky { atributy("$adresar/$n")?.get(NSFileType) == NSFileTypeRegular } }

        override fun nastavTridu(cesta: String): Boolean = bezVyjimky {
            fm.setAttributes(CUFUA, ofItemAtPath = cesta, error = null)
        }

        override fun trida(cesta: String): Any? =
            fm.attributesOfItemAtPath(cesta, error = null)?.get(NSFileProtectionKey)

        override fun vylucZalohu(adresar: String): Boolean = bezVyjimky {
            NSURL.fileURLWithPath(adresar, isDirectory = true)
                .setResourceValue(NSNumber(bool = true), forKey = NSURLIsExcludedFromBackupKey, error = null)
        }

        override fun zalohaVyloucena(adresar: String): Boolean? = memScoped {
            // nová instance NSURL: hodnota se nečte z mezipaměti URL, na které se nastavovala
            val hodnota = alloc<ObjCObjectVar<Any?>>()
            val url = NSURL.fileURLWithPath(adresar, isDirectory = true)
            if (!url.getResourceValue(hodnota.ptr, forKey = NSURLIsExcludedFromBackupKey, error = null)) return null
            (hodnota.value as? NSNumber)?.boolValue
        }

        override fun existuje(cesta: String): Boolean = bezVyjimky { atributy(cesta) != null }

        private inline fun bezVyjimky(blok: () -> Boolean): Boolean = try {
            blok()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            false
        }
    }
}
