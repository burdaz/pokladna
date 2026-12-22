package cz.ok3nko.pokladna.core.db

import app.cash.sqldelight.db.SqlDriver
import co.touchlab.kermit.Logger
import cz.ok3nko.pokladna.core.ZdraviDb
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.concurrent.Volatile
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Brána přístupu k DB (docs/22 kap. 5.3, 6.4): zdraví instance a poškození za běhu. Spouštěče
 * poškození: výjimka CORRUPT/NOTADB ([hlidej]), selhaný `quick_check`, Android `onCorruption`.
 *
 * **Režim otevírání** (op N2 2. kola): dokud instance nevznikla, [hlasPoskozeni] nic nezavírá ani
 * nespouští – jen nastaví [poskozeniPriOtevirani]. Režim končí [spust] až po posledním kroku otevření,
 * který může selhat (op S1). Za běhu: `OK → POSKOZENA` (idempotentně přes `compareAndSet`, op N4),
 * příznak `ZJISTENO` (jen kde žádný není) a [poHlaseni] = zavření ve scope registru, nikdy ve scope
 * instance (bz S1). Soubor se přejmenuje až při dalším otevření.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class BranaDb(private val odkladani: Odkladani) {
    /** Zápis příznaku právě jedním vláknem naráz (op nový 2): souběžná hlášení sdílejí `.tmp`. */
    private val zapisuje = AtomicBoolean(false)

    /** Poslední nevyřízené hlášení; vyřídí ho vlákno, které právě zapisuje (nebo další, kdo zámek získá). */
    private val cekajici = AtomicReference<DuvodPoskozeni?>(null)

    private val _zdravi = MutableStateFlow(ZdraviDb.OK)
    val zdravi: StateFlow<ZdraviDb> = _zdravi.asStateFlow()

    @Volatile
    var poskozeniPriOtevirani = false
        private set

    @Volatile
    private var otevirani = true

    @Volatile
    private var poHlaseni: (() -> Unit)? = null

    /** Konec režimu otevírání; [poHlaseni] spustí zavření instance ve scope registru. */
    fun spust(poHlaseni: () -> Unit) {
        this.poHlaseni = poHlaseni
        otevirani = false
    }

    fun overOk() {
        if (_zdravi.value != ZdraviDb.OK) throw DbZavrenaException()
    }

    /**
     * Počítadlo rozběhnutých operací (docs/22 kap. 15, docs/25 kap. 10): zápisy, čtení služeb a [hlasPoskozeni].
     * [zavri] instance nejdřív zavře bránu a pak počká ([pockejNaOperace]), až počítadlo klesne na 0.
     */
    private val pocitadlo = MutableStateFlow(0)

    /** Počet rozběhnutých operací (testy). */
    val operaci: Int get() = pocitadlo.value

    /**
     * Operace nad DB započítaná do [pocitadlo]; při zavřené nebo poškozené instanci [DbZavrenaException]
     * (počítadlo se zvýší **před** kontrolou stavu – souběh se [zavri] tak nikdy neunikne čekání).
     */
    inline fun <T> operace(blok: () -> T): T {
        vstup()
        try {
            overOk()
            return blok()
        } finally {
            vystup()
        }
    }

    @PublishedApi
    internal fun vstup() {
        pocitadlo.update { it + 1 }
    }

    @PublishedApi
    internal fun vystup() {
        pocitadlo.update { it - 1 }
    }

    /**
     * Krok 2 zavření: počká, až doběhnou rozběhnuté operace (nejvýš [limit]). Volat až po [zavri] a nikdy
     * zevnitř operace (čekala by sama na sebe).
     * @return `false` = vypršel limit (zavření pokračuje; zápis na `zapis.dispatcher` stejně doběhne dřív)
     */
    suspend fun pockejNaOperace(limit: Duration = LIMIT_CEKANI): Boolean =
        withTimeoutOrNull(limit) { pocitadlo.first { it <= 0 } } != null

    /**
     * Výjimka s CORRUPT/NOTADB → [hlasPoskozeni]; výjimka se vždy předá dál. Rozhoduje i potlačená výjimka: chybu
     * ukončení transakce připojuje [ZapisDb.zapisovaTransakce] k původní výjimce bloku.
     */
    fun <T> hlidej(blok: () -> T): T = try {
        blok()
    } catch (@Suppress("TooGenericExceptionCaught") t: Throwable) {
        // jen rozpozná poškození a výjimku předá dál beze změny (i zrušení a Error)
        if (jeKorupce(t) || t.suppressedExceptions.any(::jeKorupce)) hlasPoskozeni(DuvodPoskozeni.SQLITE_CORRUPT)
        throw t
    }

    /**
     * Příznak `ZJISTENO` se zapisuje **vždy** (i ve stavu `ZAVRENA` nebo při opakovaném hlášení, op N1);
     * idempotentní je jen přechod stavu a zavření. Počítadlo operací kryje i dobu tohoto volání (docs/22
     * kap. 15, PR 5: zápis příznaku bez zámku × odložení pod zámkem, bz 6) – i při zavřené instanci;
     * zavření spouští [poHlaseni] asynchronně (ve scope registru), takže na sebe nečeká.
     */
    fun hlasPoskozeni(duvod: DuvodPoskozeni) {
        if (otevirani) {
            poskozeniPriOtevirani = true
            return
        }
        vstup()
        try {
            val prechod = _zdravi.compareAndSet(ZdraviDb.OK, ZdraviDb.POSKOZENA)
            zapisPriznak(duvod)
            if (prechod) poHlaseni?.invoke()
        } finally {
            vystup()
        }
    }

    /**
     * Serializovaný zápis `ZJISTENO` (op nový 2): hlášení se uloží do [cekajici]; kdo získá [zapisuje], zapisuje,
     * ostatní se vrátí hned a jejich hlášení vyřídí držitel v další obrátce smyčky. Zápis tak nikdy neběží
     * dvakrát souběžně (sdílený `.tmp`) a žádné hlášení se neztratí. Selhání zápisu nebrání zavření: další
     * otevření najde nezdravou instanci a kontrolu provede znovu.
     */
    private fun zapisPriznak(duvod: DuvodPoskozeni) {
        cekajici.store(duvod)
        while (cekajici.load() != null) {
            if (!zapisuje.compareAndSet(expectedValue = false, newValue = true)) return
            try {
                cekajici.exchange(null)?.let { d -> runCatching { odkladani.zapisZjisteno(d) } }
            } finally {
                zapisuje.store(false)
            }
        }
    }

    /** Krok 1 zavření: nové operace selžou; `POSKOZENA` zůstane. */
    fun zavri() {
        _zdravi.compareAndSet(ZdraviDb.OK, ZdraviDb.ZAVRENA)
    }

    companion object {
        /** docs/25 kap. 10: nejdelší čekání zavření na rozběhnuté operace. */
        val LIMIT_CEKANI: Duration = 5.seconds
    }
}

/**
 * Zápisová transakce s kontrolou pragmat (D2 = B1, docs/22 kap. 10): pragmy se čtou **uvnitř**
 * transakce na zapisujícím spojení; při neshodě se nic nezapíše, pragmy se obnoví (nejvýš 1× za život
 * instance, op N6 2. kola) a transakce se jednou zopakuje, jinak [NeshodaPragmatZapisException].
 * Mimo `ZapisDb` žádné `transaction {}` (PR 5+).
 */
internal class ZapisDb(
    private val d: SqlDriver,
    private val db: PokladnaDb,
    private val obnovPragmy: (SqlDriver) -> Unit,
    private val brana: BranaDb,
    private val neshody: (SqlDriver) -> List<NeshodaPragmy> = PragmyDb::porovnejNaSpojeni,
) {
    /** docs/16 kap. 3.1: zápisy sériově; na něm se i zavírá driver (kap. 5.3). */
    val dispatcher: CoroutineDispatcher = Dispatchers.IO.limitedParallelism(1)

    @Volatile
    private var obnoveno = false

    /**
     * Zápis na [dispatcher], započítaný do operací brány (docs/25 kap. 10). **Závazné (docs/28 kap. 11.2):** [dispatcher]
     * je `limitedParallelism(1)`, transakce jsou tedy serializované; invarianty fronty EET (T4 × úklid osiřelých
     * pokusů,
     * registr běžících pokusů) na tom stojí.
     */
    suspend fun <T> zapis(blok: PokladnaDb.() -> T): T =
        withContext(dispatcher) { brana.operace { zapisovaTransakce(blok) } }

    /**
     * Jako [zapis], navíc [poCommitu] **bez suspenze hned po commitu, na [dispatcher] a před jeho uvolněním**
     * (docs/28 kap. 4.1, 11.2): registr běžících pokusů fronty se tak změní v témže úseku jako commit T4 a úklid
     * osiřelých pokusů (jiná transakce na témže dispečeru) ho nikdy nevidí v mezistavu. Suspendující [poCommitu]
     * by tuto vlastnost porušil – proto je to obyčejná funkce. Výjimka z [poCommitu] se propaguje.
     */
    suspend fun <T> zapis(blok: PokladnaDb.() -> T, poCommitu: (T) -> Unit): T =
        withContext(dispatcher) { brana.operace { zapisovaTransakce(blok).also(poCommitu) } }

    fun <T> zapisovaTransakce(blok: PokladnaDb.() -> T): T {
        brana.overOk()
        check(d.currentTransaction() == null) { "Vnořená zápisová transakce" }
        var posledni = emptyList<NeshodaPragmy>()
        repeat(2) { pokus ->
            val r: Vysledek<T> = brana.hlidej {
                transakceSPuvodniVyjimkou {
                    val n = neshody(d)
                    if (n.isEmpty()) Vysledek.Hotovo(db.blok()) else Vysledek.Neshoda(n)
                }
            }
            when (r) {
                is Vysledek.Hotovo -> return r.hodnota

                is Vysledek.Neshoda -> {
                    posledni = r.neshody
                    if (pokus == 0 && !obnoveno) {
                        obnoveno = true
                        obnovPragmy(d) // mimo transakci
                    } else {
                        throw NeshodaPragmatZapisException(posledni)
                    }
                }
            }
        }
        throw NeshodaPragmatZapisException(posledni)
    }

    /**
     * Transakce, ze které vždy vyjde **původní** výjimka bloku; chyba ukončení se k ní připojí jako potlačená.
     * SQLDelight 2.4.1 ji jinak nahradí chybou ukončení: po SQLITE_FULL nebo IOERR vrátí transakci sám SQLite
     * a následný `ROLLBACK` skončí „cannot rollback - no transaction is active“, takže by se ztratil kód příčiny.
     */
    private fun <T> transakceSPuvodniVyjimkou(blok: () -> T): T {
        var puvodni: Throwable? = null
        val vysledek = runCatching {
            db.transactionWithResult {
                // výjimku si jen zapamatuje, transakce se vrátí beze změny
                runCatching(blok).onFailure { puvodni = it }.getOrThrow()
            }
        }
        puvodni?.let { p ->
            vysledek.exceptionOrNull()?.let { if (it !== p) p.addSuppressed(it) }
            throw p
        }
        return vysledek.getOrThrow() // i chyba BEGIN nebo COMMIT
    }

    private sealed interface Vysledek<out T> {
        class Hotovo<T>(val hodnota: T) : Vysledek<T>
        class Neshoda(val neshody: List<NeshodaPragmy>) : Vysledek<Nothing>
    }
}

/**
 * Driver se zavírá **právě jednou** (op S1, bz 5): při chybě otevření i při zavření instance.
 * Výjimka z `close()` se nepropaguje (Q10: `otevri` nikdy nevyhodí výjimku ze zavírání), loguje se
 * jen typ – zpráva může obsahovat cestu.
 */
@OptIn(ExperimentalAtomicApi::class)
internal class ZaviracDriveru(private val d: SqlDriver, private val log: Logger?) {
    private val zavreno = AtomicBoolean(false)

    fun zavri() {
        if (!zavreno.compareAndSet(expectedValue = false, newValue = true)) return
        runCatching { d.close() }.onFailure {
            log?.w { "Zavření driveru selhalo: ${it::class.simpleName} kód=${sqliteKod(it)}" }
        }
    }
}

/** Obsluha nezachycených výjimek korutin DB (bz 5): jen typ, bez zprávy (může obsahovat cestu). */
internal fun obsluhaVyjimek(log: Logger?): CoroutineExceptionHandler =
    CoroutineExceptionHandler { _, t -> log?.e { "Nezachycená výjimka DB: ${t::class.simpleName}" } }
