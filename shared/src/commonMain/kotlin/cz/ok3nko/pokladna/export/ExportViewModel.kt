package cz.ok3nko.pokladna.export

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Proč se roky nenačetly. */
enum class ChybaNacteniExportu { CEKA_NA_DB, JEN_OVERENI, CHYBA }

/** Karta roku: surová data z `core` a odvozený [stav]. */
class KartaRoku(val evidence: RokEvidence, val stav: StavRoku) {
    val rok: Int get() = evidence.rok

    override fun toString() = "KartaRoku(rok=$rok)"
}

data class ExportUiState(
    val nacita: Boolean = true,
    val chyba: ChybaNacteniExportu? = null,
    val karty: List<KartaRoku> = emptyList(),
    val playground: Boolean = false,
    /** Odložené DB (docs/35 kap. 7.3): > 0 počet, −1 nezjištěno, 0 žádné. */
    val odlozeneDb: Int = 0,
    /** Karta „Záloha“ (docs/41 kap. 6.1); `null` = skrytá (iOS, `JEN_OVERENI`). */
    val zaloha: PrehledZalohyUi = PrehledZalohyUi.Skryto,
    /** Jistě není žádná uzávěrka (tlačítka exportu uzávěrek vypnutá); při chybě čtení `false`. */
    val bezUzaverek: Boolean = false,
    /** Roky smazané z aplikace (docs/48), vzestupně. */
    val smazane: List<SmazanyRok> = emptyList(),
    /** Trvalá překážka nejstaršího roku, je-li za ním další ukončený. */
    val uvaznuti: UvaznutiRoku? = null,
)

/**
 * ViewModel obrazovky Export dat (docs/40 kap. 4.1): karty roků ze `roky()` a [tok] uložení a sdílení. Nerozhoduje
 * o doméně; stav karty je čistá funkce [stavRoku]. Argument [rokVstup] je jen nápověda, který rok zvýraznit
 * (odkaz z připomenutí). Do logu jen typy výsledků.
 */
@Suppress("LongParameterList", "TooManyFunctions") // akce jedné obrazovky
class ExportViewModel(
    val rokVstup: Int?,
    private val zdroj: ZdrojJadra,
    operace: OperaceExportu,
    soubory: SouboryExportu,
    aplikace: CoroutineScope,
    handle: SavedStateHandle,
    private val logger: Logger? = null,
    sdilet: suspend (String) -> Unit = ::sdilejExport,
    hlavni: CoroutineDispatcher = Dispatchers.Main.immediate,
    io: CoroutineDispatcher = Dispatchers.Default,
    bezici: BeziciExporty = BeziciExporty(),
) : ViewModel() {
    private val stav = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = stav.asStateFlow()

    val tok: TokUlozeni = TokUlozeni(
        operace,
        soubory,
        viewModelScope,
        aplikace,
        handle,
        sdilet,
        logger,
        hlavni = hlavni,
        io = io,
        bezici = bezici,
    )

    private val jadroFlow: Flow<Jadro?> = zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged()

    init {
        viewModelScope.launch { jadroFlow.collectLatest { j -> if (j == null) bezDb() else nacti(j) } }
        // po dokončení nebo chybě toku se karty načtou znovu (`overeno` se zapsalo i bez ViewModelu); stejně po
        // potvrzení sdílení („Ano“ vypne připomenutí a změní stav karty roku)
        viewModelScope.launch {
            var predchozi: StavToku = tok.stav.value
            tok.stav.drop(1).distinctUntilChanged().collect { s ->
                val potvrzeno = s == StavToku.Klid && predchozi == StavToku.Pripravuje
                if (s is StavToku.Hotovo || s is StavToku.Chyba || potvrzeno) obnov()
                predchozi = s
            }
        }
        viewModelScope.launch { soubory.uklidBezpecne(logger) }
    }

    private fun bezDb() {
        stav.value = stav.value.copy(nacita = false, chyba = ChybaNacteniExportu.CEKA_NA_DB)
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    /** Znovu načte roky (po návratu na obrazovku, po dokončení toku). */
    fun obnov() {
        val j = jadro() ?: return
        viewModelScope.launch { nacti(j) }
    }

    fun zkusitZnovu() = obnov()

    private suspend fun nacti(j: Jadro) {
        val v = try {
            j.export.roky()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export roky vyjimka=${e::class.simpleName}" }
            ExportVysledek.Chyba(e::class.simpleName ?: "Exception")
        }
        val playground = j.prostredi == EetEnvironment.PLAYGROUND
        // odložené DB hlásí i jádro při otevření: varování platí i bez jediného roku s čísly dokladů
        val odlozena = j.upozorneni.value.filterIsInstance<UpozorneniPriOtevreni.OdlozeneDb>()
        val zUpozorneni = odlozena.sumOf { it.nazvy.size }
        val zaloha = nactiPrehledZalohy(j, logger)
        val bezUzaverek = bezUzaverek(j)
        val smazane = smazaneRoky(j)
        val uvaznuti = (v as? ExportVysledek.Ok)?.let { uvaznuti(j, it.hodnota) }
        stav.value = when (v) {
            is ExportVysledek.Ok -> {
                val roky = v.hodnota.sortedByDescending { it.rok }
                ExportUiState(
                    nacita = false,
                    karty = roky.map { KartaRoku(it, stavRoku(it)) },
                    playground = playground,
                    odlozeneDb = odlozene(roky, zUpozorneni),
                    zaloha = zaloha,
                    bezUzaverek = bezUzaverek,
                    smazane = smazane,
                    uvaznuti = uvaznuti,
                )
            }

            is ExportVysledek.JenOvereni ->
                ExportUiState(nacita = false, chyba = ChybaNacteniExportu.JEN_OVERENI, playground = playground)

            else -> {
                logger?.w { "export roky ${v::class.simpleName}" }
                ExportUiState(
                    nacita = false,
                    chyba = ChybaNacteniExportu.CHYBA,
                    playground = playground,
                    odlozeneDb = zUpozorneni,
                    zaloha = zaloha,
                    bezUzaverek = bezUzaverek,
                    smazane = smazane,
                    uvaznuti = uvaznuti,
                )
            }
        }
    }

    /** Jen text na mladších kartách: proč nejstarší rok smazat nejde. Chyba čtení = obecné „nejdřív starší“. */
    private suspend fun uvaznuti(j: Jadro, roky: List<RokEvidence>): UvaznutiRoku? {
        val ukoncene = roky.filter { PrekazkaUplnosti.ROK_NEUKONCEN !in it.prekazkyUplnosti }
        if (ukoncene.size < 2) return null
        val prekazky = try {
            (j.mazani.prehled(ukoncene.minOf { it.rok }) as? MazaniVysledek.Ok)?.hodnota?.prekazky
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            logger?.w { "export uvaznuti vyjimka=${e::class.simpleName}" }
            null
        }.orEmpty()
        return when {
            PrekazkaMazani.ODMITNUTE_TRZBY in prekazky -> UvaznutiRoku.ODMITNUTE_TRZBY
            PrekazkaMazani.STORNO_K_POZDEJSIMU_PRODEJI in prekazky -> UvaznutiRoku.STORNO
            else -> null
        }
    }

    /** Jen doklad na obrazovce; chyba čtení ho nechá prázdný a jde do logu. */
    private suspend fun smazaneRoky(j: Jadro): List<SmazanyRok> = try {
        (j.mazani.smazane() as? MazaniVysledek.Ok)?.hodnota.orEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w { "export smazane vyjimka=${e::class.simpleName}" }
        emptyList()
    }

    /** `true` jen po úspěšném přečtení prázdného seznamu; chyba export nezakazuje (tu ohlásí tok). */
    private suspend fun bezUzaverek(j: Jadro): Boolean = try {
        val v = j.uzaverky.seznam(limit = 1)
        v is UzaverkaVysledek.Ok && v.hodnota.isEmpty()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w { "export uzaverky vyjimka=${e::class.simpleName}" }
        false
    }

    /** −1 (nezjištěno) má přednost před počtem; jinak největší z počtů v rocích a z upozornění jádra. */
    private fun odlozene(roky: List<RokEvidence>, zUpozorneni: Int): Int {
        val hodnoty = roky.map { it.odlozeneDb }
        return if (hodnoty.any { it < 0 }) -1 else maxOf(hodnoty.maxOrNull() ?: 0, zUpozorneni)
    }

    // --- akce karet ---

    /** Úplný roční export podle stavu karty: bez relevantního exportu `zalozRocni`, jinak stejné id. */
    fun uloz(rok: Int, cil: CilAkce) = zahajRocni(rok, cil, novy = false)

    /** [Vytvořit nový export]: vynutí `zalozRocni` (starý export zůstane bez ověření). */
    fun vytvorNovy(rok: Int, cil: CilAkce = CilAkce.ULOZIT) = zahajRocni(rok, cil, novy = true)

    private fun zahajRocni(rok: Int, cil: CilAkce, novy: Boolean) {
        val id = if (novy) null else relevantniId(rok)
        tok.zahaj(PrikazExportu.Rocni(rok, id), cil, stav.value.odlozeneDb)
    }

    private fun relevantniId(rok: Int): Long? =
        stav.value.karty.firstOrNull { it.rok == rok }?.evidence?.let(::relevantniExport)?.id

    /** „Zkusit znovu“: odložené DB podle druhu příkazu (u zálohy z jejího přehledu, jinak z roků). */
    fun zkusitZnovuTok() {
        val zalohaChyba = (tok.stav.value as? StavToku.Chyba)?.prikaz == PrikazExportu.Zaloha
        tok.zkusitZnovu(if (zalohaChyba) stav.value.zaloha.odlozeneDb else stav.value.odlozeneDb)
    }

    /** Karta „Záloha“: uložit zálohu, nebo ji poslat či sdílet (dialog 6.2 je jediné potvrzení obsluhy). */
    fun zalohuj(cil: CilAkce) = tok.zahaj(PrikazExportu.Zaloha, cil, stav.value.zaloha.odlozeneDb)

    /** Všechny uzávěrky (docs/40 kap. 4.4): uložit, nebo poslat; nic se nepotvrzuje ani nezaznamenává. */
    fun exportujUzaverky(cil: CilAkce) = tok.zahaj(PrikazExportu.Uzaverky, cil, stav.value.odlozeneDb)

    /** Neúplný export probíhajícího nebo blokovaného roku: uložit, nebo poslat (sdílení se nepotvrzuje). */
    fun ulozNeuplny(rok: Int, cil: CilAkce = CilAkce.ULOZIT) =
        tok.zahaj(PrikazExportu.RocniNeuplny(rok), cil, stav.value.odlozeneDb)
}
