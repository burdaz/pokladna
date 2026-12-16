package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * [RelacePokladny] nad skutečnou DB (docs/32 kap. 8.1). Stav začíná `Neotevreno`; DB se otevírá až na výslovný
 * pokyn: první viditelnost aplikace ([znovuOtevrit]), onboarding ([otevri]) nebo worker ([otevriProPozadi]).
 * Otevření je serializované zámkem a ve stavu `Otevreno` vrací existující `Ok` (nikdy druhé `PokladnaCore`).
 *
 * [otevriCore] staví `OtevreniParametry` (jen `di/ModulyProstredi.kt`, P3). Logy: jen `simpleName` a kódy.
 */
internal class RelaceDb(
    private val povolene: Set<PovolenaDb>,
    private val produkcePovolena: Boolean,
    private val scope: CoroutineScope,
    private val logger: Logger?,
    /**
     * Pojistný plán pozadí při nové čekající tržbě (počet `cekajici` vzroste): `core` plánuje až po výsledku prvního
     * pokusu, takže tržba v letu by po okamžitém zavření aplikace neměla plán ve WorkManageru (review 7d2).
     */
    private val priNoveTrzbe: (EetEnvironment) -> Unit = {},
    private val otevriCore: suspend (PovolenaDb, Zalozeni) -> OtevreniVysledek,
) : RelacePokladny {

    private val aktualni = MutableStateFlow<StavRelace>(StavRelace.Neotevreno)
    private val jadra = MutableStateFlow<Map<EetEnvironment, PokladnaCore>>(emptyMap())
    private val zamek = Mutex()

    override val stav: StateFlow<StavRelace> = aktualni.asStateFlow()

    /** Jediná DB režimu PLNY aktivního prostředí, nebo `null`. */
    fun jedinaPlna(): PovolenaDb? = povolene.singleOrNull { it.rezim == RezimDb.PLNY }

    override val prostredi: EetEnvironment? get() = jedinaPlna()?.prostredi

    /** UI/onboarding: otevře jedinou PLNY DB a při `Ok` spustí `zpracuj(START)`. */
    override suspend fun otevri(zalozeni: Zalozeni): OtevreniVysledek = otevriInterni(jedinaPlna(), zalozeni, true)

    /** Worker (7d2): bez `zpracuj(START)` – dávku si spustí worker sám. */
    suspend fun otevriProPozadi(db: PovolenaDb, zalozeni: Zalozeni): OtevreniVysledek =
        otevriInterni(db, zalozeni, false)

    /**
     * První ON_START, návrat bez otevřené DB a tlačítko „Znovu otevřít“ (REQ 11): PLAYGROUND `ZALOZIT`, PRODUKCE
     * `NEZAKLADAT` (zakládá onboarding). Otevřená DB → existující `Ok`.
     */
    override suspend fun znovuOtevrit(): OtevreniVysledek {
        // bez PLNY DB: stejně jako `otevriInterni` trvalá karta, ne věčné „Načítám…“
        val db = jedinaPlna() ?: return otevriInterni(null, Zalozeni.NEZAKLADAT, true)
        val zalozeni = if (db.prostredi == EetEnvironment.PLAYGROUND) Zalozeni.ZALOZIT else Zalozeni.NEZAKLADAT
        return otevriInterni(db, zalozeni, true)
    }

    fun otevrena(p: EetEnvironment): PokladnaCore? = jadra.value[p]

    /** Čekají tržby nebo běží dávka (rozhoduje o plánu při odchodu do pozadí). */
    fun ceka(p: EetEnvironment): Boolean {
        val s = otevrena(p)?.fronta?.stav?.value ?: return false
        return s.cekajici > 0 || s.aktivni == AktivitaFronty.Bezi
    }

    /** Spustí dávku fronty; bez otevřené DB nic. Nehází. */
    suspend fun zpracuj(p: EetEnvironment, s: Spoustec) {
        val core = otevrena(p) ?: return
        try {
            core.fronta.zpracuj(s)
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "zpracuj ${s.kod}: ${e::class.simpleName}" }
        }
    }

    /**
     * Návrat do popředí: přepočet času proti FS a při odemčení i dávka `POPREDI`. Nevyšlo-li dosud otevření (např.
     * přechodná `ChybaIo` nebo nedostupný trezor při prvním ON_START), zkusí se znovu jako při prvním popředí.
     */
    suspend fun poNavratu(odemceno: Boolean) {
        if (jadra.value.isEmpty()) {
            znovuOtevrit()
            return
        }
        for ((p, core) in jadra.value) {
            try {
                core.prepocitejCas()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
                logger?.w(tag = TAG_POZADI) { "prepocitejCas: ${e::class.simpleName}" }
            }
            if (odemceno) zpracuj(p, Spoustec.POPREDI)
        }
    }

    @Suppress("CyclomaticComplexMethod") // nepovolená DB, otevření, PG odložení, spuštění START na jednom místě
    private suspend fun otevriInterni(db: PovolenaDb?, zalozeni: Zalozeni, spustitStart: Boolean): OtevreniVysledek {
        if (db == null || !smiSeOtevrit(db)) {
            val v = OtevreniVysledek.NeocekavanaChyba(NEPOVOLENA_DB)
            // hlavní DB nepovolená (PRODUKCE v iOS release) = trvalá karta, ne věčné „Načítám…“; pozadí stav nemění
            if (db == null || db == jedinaPlna()) aktualni.value = StavRelace.Chyba(v)
            return v
        }
        val hlavni = db == jedinaPlna()
        return zamek.withLock {
            otevrena(db.prostredi)?.let { return@withLock okZ(it) }
            if (hlavni) aktualni.value = StavRelace.Otevira
            val prvni = zavolejOtevreni(db, zalozeni, hlavni)
            logger?.i(tag = TAG_POZADI) { "otevreni: ${popis(prvni)}" }
            // PLAYGROUND: DB odložená jako poškozená (u vývojové verze typicky neshoda otisku schématu, 7b) → hned
            // založit novou; v PG nejsou ostrá data (REQ 11). PRODUKCE a pozadí (NEZAKLADAT) beze změny.
            val novaVyvojovaDb = db.prostredi == EetEnvironment.PLAYGROUND && zalozeni == Zalozeni.ZALOZIT &&
                prvni is OtevreniVysledek.Poskozena && prvni.odlozeniDokonceno
            val vysledek = if (novaVyvojovaDb) zavolejOtevreni(db, zalozeni, hlavni) else prvni
            if (novaVyvojovaDb) logger?.w(tag = TAG_POZADI) { "PG DB odložena, nová: ${popis(vysledek)}" }
            if (vysledek is OtevreniVysledek.Ok) {
                jadra.update { it + (db.prostredi to vysledek.core) }
                scope.launch { hlidejNoveTrzby(vysledek.core, logger) { priNoveTrzbe(db.prostredi) } }
            }
            if (hlavni) aktualni.value = stavZ(vysledek, novaVyvojovaDb, db.prostredi)
            if (vysledek is OtevreniVysledek.Ok && spustitStart) {
                scope.launch { zpracuj(db.prostredi, Spoustec.START) }
            }
            vysledek
        }
    }

    private fun smiSeOtevrit(db: PovolenaDb): Boolean =
        db in povolene && (db.prostredi != EetEnvironment.PRODUKCE || produkcePovolena)

    private suspend fun zavolejOtevreni(db: PovolenaDb, zalozeni: Zalozeni, hlavni: Boolean): OtevreniVysledek = try {
        otevriCore(db, zalozeni)
    } catch (e: CancellationException) {
        if (hlavni) aktualni.value = StavRelace.Neotevreno
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        OtevreniVysledek.NeocekavanaChyba(e::class.simpleName ?: "Vyjimka")
    }

    private companion object {
        const val NEPOVOLENA_DB = "NepovolenaDb"
    }
}

private fun stavZ(v: OtevreniVysledek, novaVyvojovaDb: Boolean, prostredi: EetEnvironment): StavRelace = when {
    v is OtevreniVysledek.Ok -> StavRelace.Otevreno(v.core, novaVyvojovaDb)

    // jen PRODUKCE (`NEZAKLADAT`); v PG by `Chybi` byla chyba programu → fail-closed karta, ne onboarding
    v is OtevreniVysledek.Chybi && prostredi == EetEnvironment.PRODUKCE ->
        StavRelace.ZadnaDb(odlozene = v.odlozene.isNotEmpty())

    else -> StavRelace.Chyba(v)
}

private fun popis(v: OtevreniVysledek): String = when (v) {
    is OtevreniVysledek.ChybaIo -> "ChybaIo kod=${v.kod}"
    is OtevreniVysledek.NeocekavanaChyba -> "NeocekavanaChyba typ=${v.typ}"
    else -> v::class.simpleName ?: "?"
}

/** Pojistný plán při nové čekající tržbě (nárůst `cekajici`); výjimka akce se jen zaloguje. */
private suspend fun hlidejNoveTrzby(core: PokladnaCore, logger: Logger?, akce: () -> Unit) =
    hlidejNarust(core.fronta.stav.map { it.cekajici }) {
        try {
            akce()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w(tag = TAG_POZADI) { "priNoveTrzbe: ${e::class.simpleName}" }
        }
    }

/** Zavolá [akce] při každém nárůstu hodnoty proti předchozí (první hodnota je jen výchozí). */
internal suspend fun hlidejNarust(hodnoty: Flow<Int>, akce: () -> Unit) {
    var predchozi: Int? = null
    hodnoty.collect { h ->
        val pred = predchozi
        predchozi = h
        if (pred != null && h > pred) akce()
    }
}

private fun okZ(core: PokladnaCore): OtevreniVysledek.Ok = OtevreniVysledek.Ok(core, core.upozorneni.value)
