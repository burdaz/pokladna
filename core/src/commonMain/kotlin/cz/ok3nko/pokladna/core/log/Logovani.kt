@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.log

import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.SimpleFormatter
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import co.touchlab.kermit.io.RollingFileLogWriter
import co.touchlab.kermit.io.RollingFileLogWriterConfig
import co.touchlab.kermit.platformLogWriter
import cz.ok3nko.eet.api.EetEnvironment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.io.IOException
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Clock

private const val VYCHOZI_VELIKOST_SOUBORU = 512L * 1024
private const val VYCHOZI_POCET_SOUBORU = 5

/**
 * Konfigurace logu. Porovnatelná (`data class`): platformní vrstva podle ní hlídá, že se logování
 * v procesu neinicializuje dvakrát s jinými parametry.
 *
 * @param adresar adresář logů (musí být mimo zálohy: Android `noBackupFilesDir/logs`, iOS
 *   `Application Support/logs` s vyloučením ze zálohy); vytvoří se, pokud chybí
 * @param ladiciBuild `true` = debug (od Verbose, navíc Logcat/OSLog); `false` = release (od Info, jen soubor)
 */
data class NastaveniLogu(
    val adresar: String,
    val ladiciBuild: Boolean,
    val velikostSouboru: Long = VYCHOZI_VELIKOST_SOUBORU,
    val pocetSouboru: Int = VYCHOZI_POCET_SOUBORU,
) {
    init {
        require(velikostSouboru > 0) { "velikostSouboru musí být kladná" }
        require(pocetSouboru >= 1) { "pocetSouboru musí být aspoň 1" }
    }
}

/**
 * Sestavené logování: [logger] s writery obalenými [RedakceLogWriter], soubory logu a export.
 * Bez globálního stavu – instanci drží platformní vrstva (`shared`, jedna na proces); kód v `core`
 * dostává [Logger] konstruktorem. Dvě instance nad jedním adresářem by se praly o soubory.
 */
class Logovani internal constructor(
    val nastaveni: NastaveniLogu,
    /** Writery loggeru (už s redakcí) – `shared` je předá i globálnímu Kermitu jako pojistku. */
    val writery: List<LogWriter>,
    /** Nejnižší zapisovaná úroveň: debug Verbose, release Info. */
    val minUroven: Severity,
    private val souborovy: NeblokujiciLogWriter?,
    private val hodiny: Clock,
    /** Problémy při sestavení (např. adresář logů nelze vytvořit → bez souboru). Prázdné = vše v pořádku. */
    val problemy: List<String>,
) {
    val logger: Logger = Logger(StaticConfig(minSeverity = minUroven, logWriterList = writery), "")

    private val zamekExportu = Mutex()

    private val prostrediRef = AtomicReference<String?>(null)

    /** Zprávy zahozené kvůli plné frontě (diagnostika; uvádí se i v hlavičce exportu). */
    val zahozeneZpravy: Long get() = souborovy?.zahozeneZpravy ?: 0

    /** Prostředí zaznamenané [zaznamenejProstredi], jinak `null`. */
    val prostredi: String? get() = prostrediRef.load()

    /**
     * Zapíše řádek `prostředí=…` a zapamatuje si ho pro hlavičku exportu. Volá se při otevření
     * DB prostředí (PokladnaCore – pozdější PR).
     */
    fun zaznamenejProstredi(prostredi: EetEnvironment) {
        val text = when (prostredi) {
            EetEnvironment.PLAYGROUND -> "playground"
            EetEnvironment.PRODUKCE -> "produkce"
        }
        prostrediRef.store(text)
        logger.i(tag = Tagy.LOG) { "prostředí=$text" }
    }

    /** Existující soubory logu od nejstaršího po nejnovější (absolutní cesty). */
    fun soubory(): List<String> =
        ExportLogu.souboryLogu(nastaveni).filter { SystemFileSystem.exists(it) }.map { it.toString() }

    /**
     * Připraví soubor k odeslání: nejdřív uklidí staré exporty ([uklidExporty]), pak do
     * [cilovyAdresar] zapíše `pokladna-log-<UTC>.txt` s hlavičkou a obsahem souborů logu od
     * nejstaršího, každý řádek znovu redigovaný. Zapisuje se do `.tmp` a přejmenuje atomicMove,
     * sdílení tak nikdy nedostane rozepsaný soubor; souběžné exporty se řadí za sebou (Mutex).
     * I/O běží na `Dispatchers.IO`.
     *
     * @param cilovyAdresar musí končit `export-logu` (Android `cacheDir/export-logu`, iOS `tmp/export-logu`)
     * @return absolutní cesta k vytvořenému souboru
     * @throws kotlinx.io.IOException když export nejde zapsat (volající zobrazí chybu)
     */
    suspend fun pripravExport(hlavicka: HlavickaExportu, cilovyAdresar: String): String =
        zamekExportu.withLock {
            withContext(Dispatchers.IO) {
                uklidExporty(cilovyAdresar)
                ExportLogu.zapis(
                    cilovyAdresar = Path(cilovyAdresar),
                    hlavicka = hlavicka,
                    prostredi = prostredi,
                    zahozeno = zahozeneZpravy,
                    soubory = ExportLogu.souboryLogu(nastaveni),
                    ted = hodiny.now(),
                    problemy = problemy,
                ).toString()
            }
        }

    /**
     * Smaže staré exporty: jen `pokladna-log-*.txt` přímo v [cilovyAdresar] (nerekurzivně), starší
     * 24 h; nejnovější vždy ponechá (sdílení na Androidu čte soubor až po návratu `startActivity`).
     * Volat při startu a před exportem. Chyba I/O se jen zapíše do logu (úklid je best-effort).
     *
     * @throws IllegalArgumentException když [cilovyAdresar] nekončí `export-logu` (chyba programu)
     */
    fun uklidExporty(cilovyAdresar: String) {
        try {
            ExportLogu.uklid(Path(cilovyAdresar), hodiny.now())
        } catch (e: IOException) {
            logger.w(e, tag = Tagy.LOG) { "úklid exportů logu selhal" }
        }
    }

    /** Ukončí neblokující frontu (testy). */
    internal fun zavri() {
        souborovy?.zavri()
    }

    companion object {
        /** Základ názvu souborů: `pokladna.log`, `pokladna-1.log`, … */
        const val NAZEV = "pokladna"

        /**
         * Sestaví logování. Release: jen soubor, od Info. Debug: soubor + [platformniWriter], od Verbose.
         * Platformní writer se v release vůbec nevytvoří (OEM bugreporty sbírají Logcat).
         * Nikdy nevyhodí kvůli souborům: nejde-li adresář vytvořit, pokračuje bez souborového writeru
         * (v release pak bez logu) a problém uvede v [problemy] a zapíše platformnímu writeru (debug).
         */
        fun vytvor(
            nastaveni: NastaveniLogu,
            platformniWriter: () -> LogWriter = { platformLogWriter() },
        ): Logovani = vytvor(nastaveni, platformniWriter, Clock.System)

        // Obecný catch je záměrný: selhání logování (I/O, konfigurace Kermitu) nesmí shodit aplikaci.
        @Suppress("TooGenericExceptionCaught")
        internal fun vytvor(nastaveni: NastaveniLogu, platformniWriter: () -> LogWriter, hodiny: Clock): Logovani {
            val problemy = mutableListOf<String>()
            val souborovy = try {
                val adresar = Path(nastaveni.adresar)
                SystemFileSystem.createDirectories(adresar)
                val rotacni = RollingFileLogWriter(
                    config = RollingFileLogWriterConfig(
                        logFileName = NAZEV,
                        logFilePath = adresar,
                        rollOnSize = nastaveni.velikostSouboru,
                        maxLogFiles = nastaveni.pocetSouboru,
                        logTag = false,
                        prependTimestamp = false,
                    ),
                    messageStringFormatter = SimpleFormatter,
                )
                NeblokujiciLogWriter(rotacni, hodiny)
            } catch (e: Exception) {
                // záměrně obecně: selhání logování (I/O, konfigurace Kermitu) nesmí shodit aplikaci
                problemy += "soubor logu nelze použít (${e::class.simpleName}: ${e.message}), loguje se bez souboru"
                null
            }
            val writery = buildList {
                if (souborovy != null) add(RedakceLogWriter(souborovy))
                if (nastaveni.ladiciBuild) add(RedakceLogWriter(platformniWriter()))
            }
            val minUroven = if (nastaveni.ladiciBuild) Severity.Verbose else Severity.Info
            return Logovani(nastaveni, writery, minUroven, souborovy, hodiny, problemy).also { l ->
                problemy.forEach { l.logger.w(tag = Tagy.LOG) { it } }
            }
        }
    }
}

/**
 * Jedna instance [Logovani] na proces: platformní vrstva (`shared`) ji drží jako `private val` na
 * nejvyšší úrovni. Vláknově bezpečné; opakované volání se stejným nastavením vrátí tutéž instanci,
 * s jiným vyhodí `IllegalStateException` (dvě instance nad jedním adresářem by se praly o soubory).
 */
class InstanceLogovani {
    private val zamek = zamekLogu()
    private var instance: Logovani? = null

    /** Dosud vytvořená instance, nebo `null`. */
    val aktualni: Logovani? get() = zamek.drz { instance }

    /** [vytvor] se volá nejvýš jednou a pod zámkem – může tedy i nastavit platformní okolí. */
    fun ziskej(nastaveni: NastaveniLogu, vytvor: (NastaveniLogu) -> Logovani = { Logovani.vytvor(it) }): Logovani =
        zamek.drz {
            val existujici = instance
            if (existujici != null) {
                check(existujici.nastaveni == nastaveni) { "Logování už je inicializované s jinými parametry" }
                existujici
            } else {
                vytvor(nastaveni).also { instance = it }
            }
        }
}

/** Zámek pro [InstanceLogovani]. */
internal interface ZamekLogu {
    fun <T> drz(blok: () -> T): T
}

/** JVM/Android `synchronized`, iOS `NSRecursiveLock`. */
internal expect fun zamekLogu(): ZamekLogu
