package cz.ok3nko.pokladna.mazani

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.ExportVysledek
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.mazani.MazaniVysledek
import cz.ok3nko.pokladna.core.mazani.PrehledMazani
import cz.ok3nko.pokladna.core.mazani.PrekazkaMazani
import cz.ok3nko.pokladna.core.mazani.SmazanyRok
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.export.BeziciExporty
import cz.ok3nko.pokladna.export.ChybaToku
import cz.ok3nko.pokladna.export.CilAkce
import cz.ok3nko.pokladna.export.OperaceExportu
import cz.ok3nko.pokladna.export.PrikazExportu
import cz.ok3nko.pokladna.export.SouboryExportu
import cz.ok3nko.pokladna.export.StavToku
import cz.ok3nko.pokladna.export.TokUlozeni
import cz.ok3nko.pokladna.export.VysledekToku
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.NavrhRoku
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.jadro.neuspech
import cz.ok3nko.pokladna.uzaverka.celkem
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Instant

private const val KLIC_MAZE = "mazani.maze"
private const val BAJTU_V_MB = 1024L * 1024
private const val ZNAKU_ROKU = 4

/**
 * Smazání roku [rok] (docs/48 kap. 8, 11.1): překážky → čerstvá kopie exportu přes [tok] (uložit a zpětně přečíst z
 * cíle) → návrh z `core` → opsání roku → smazání v aplikačním scope. Nerozhoduje o doméně: co brání a zda smazat,
 * určuje `core`.
 *
 * Návrh drží jen paměť ViewModelu: otočení ho zachová, návrat Zpět a zánik procesu zahodí. `SavedStateHandle` nese
 * jen příznak „maže se“ a stav ukládání kopie; po zániku procesu se mazání nikdy neopakuje.
 */
@Suppress("LongParameterList", "TooManyFunctions") // jeden tok jedné obrazovky
class MazaniViewModel(
    val rok: Int,
    private val zdroj: ZdrojJadra,
    operace: OperaceExportu,
    soubory: SouboryExportu,
    private val aplikace: CoroutineScope,
    private val handle: SavedStateHandle,
    private val bezici: BeziciExporty,
    private val beziciMazani: BeziciMazani,
    private val logger: Logger? = null,
    private val hlavni: CoroutineDispatcher = Dispatchers.Main.immediate,
    io: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val stav = MutableStateFlow(MazaniUiState(rok))
    val uiState: StateFlow<MazaniUiState> = stav.asStateFlow()

    /** Export, z něhož se uloží příští kopie; `null` = založit nový. */
    private var exportId: Long? = null
    private var odlozeneDb = 0

    val tok: TokUlozeni = TokUlozeni(
        operace,
        soubory,
        viewModelScope,
        aplikace,
        handle,
        sdilet = {},
        logger,
        hlavni = hlavni,
        io = io,
        bezici = bezici,
    )

    private val jadroFlow = zdroj.stav.map { (it as? StavJadra.Otevreno)?.jadro }.distinctUntilChanged()

    init {
        val beh = beziciMazani.najdi(rok)
        if (beh != null) {
            stav.value = MazaniUiState(rok, FazeMazani.Maze)
            sleduj(beh)
        }
        viewModelScope.launch {
            jadroFlow.collectLatest { j ->
                val faze = stav.value.faze
                // rozběhlé nebo dokončené mazání nové načtení nepřepisuje
                if (j != null && faze != FazeMazani.Maze && faze !is FazeMazani.Hotovo) nacti(j, stav.value.problem)
            }
        }
        viewModelScope.launch { tok.stav.collect { prevezmiTok(it) } }
        viewModelScope.launch {
            tok.neulozeno.collect {
                if (it) {
                    pockejNaNacteni()
                    ukazProblem(ProblemMazani.Neulozeno)
                }
            }
        }
    }

    private fun jadro(): Jadro? = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro

    private fun ukazProblem(p: ProblemMazani) = stav.update { it.copy(problem = p) }

    // --- načtení ---

    /** „Zkusit znovu“: přehled znovu od začátku. */
    fun nactiZnovu() {
        val j = jadro() ?: return
        if (stav.value.faze == FazeMazani.Maze) return
        viewModelScope.launch { nacti(j) }
    }

    private suspend fun nacti(j: Jadro, problem: ProblemMazani? = null) {
        stav.value = MazaniUiState(rok, FazeMazani.Nacita, problem)
        val smazane = volej { j.mazani.smazane() }
        val smazany = (smazane as? MazaniVysledek.Ok)?.hodnota?.firstOrNull { it.rok == rok }
        val roky = roky(j)
        val prerusene = handle.remove<String>(KLIC_MAZE) != null
        if (smazany != null) {
            hotovo(smazany, roky)
            return
        }
        val p = problem ?: ProblemMazani.Prerusene.takeIf { prerusene }
        when (val v = volej { j.mazani.prehled(rok) }) {
            is MazaniVysledek.Ok -> podlePrehledu(j, v.hodnota, v.hodnota.prekazky, roky, p)
            else -> stav.value = MazaniUiState(rok, FazeMazani.Nenacteno, naProblem(v.neuspech()))
        }
    }

    /** Chybějící ověřený export kopii nebrání: právě ta ho vytvoří. */
    private suspend fun podlePrehledu(
        j: Jadro,
        prehled: PrehledMazani,
        prekazky: Set<PrekazkaMazani>,
        roky: List<RokEvidence>?,
        problem: ProblemMazani?,
    ) {
        odlozeneDb = prehled.odlozeneDb
        val brani = prekazky - PrekazkaMazani.BEZ_OVERENEHO_EXPORTU
        val evidence = roky?.firstOrNull { it.rok == rok }
        val faze = when {
            roky != null && evidence == null -> FazeMazani.Nelze(listOf(DuvodNelze.NeniVEvidenci))
            brani.isNotEmpty() -> FazeMazani.Nelze(duvody(j, prehled, brani, roky.orEmpty()))
            else -> FazeMazani.Kopie(prehled)
        }
        exportId = evidence?.let(::nejnovejsiOvereny)?.id
        stav.value = MazaniUiState(rok, faze, problem)
    }

    private suspend fun duvody(
        j: Jadro,
        prehled: PrehledMazani,
        prekazky: Set<PrekazkaMazani>,
        roky: List<RokEvidence>,
    ): List<DuvodNelze> {
        val nejstarsi = roky.minOfOrNull { it.rok }
        return prekazky.sorted().map { p ->
            when (p) {
                PrekazkaMazani.ROK_NEUKONCEN -> DuvodNelze.Neukonceny

                PrekazkaMazani.NENI_NEJSTARSI ->
                    nejstarsi?.takeIf { it < rok }?.let(DuvodNelze::NejdrivStarsi) ?: DuvodNelze.NeniVEvidenci

                PrekazkaMazani.STARSI_ROK_NEJDE -> uvizlyStarsi(j, nejstarsi)

                PrekazkaMazani.CEKA_NA_DALSI_PRODEJ -> DuvodNelze.DalsiProdej

                PrekazkaMazani.CEKAJICI_TRZBY -> DuvodNelze.CekajiciTrzby

                PrekazkaMazani.ODMITNUTE_TRZBY -> DuvodNelze.OdmitnuteTrzby(prehled.odmitnute)

                PrekazkaMazani.OTEVRENA_REZERVACE -> DuvodNelze.OtevrenaQr

                PrekazkaMazani.NEVYRIZENA_QR -> DuvodNelze.NevyrizenaQr

                PrekazkaMazani.TRZBA_V_BEZICIM_ROCE -> DuvodNelze.QrVNovemRoce

                PrekazkaMazani.STORNO_K_POZDEJSIMU_PRODEJI -> DuvodNelze.StornoPozdejsiho

                // jen samotná: kopie ji vyřeší, sem se nedostane
                PrekazkaMazani.BEZ_OVERENEHO_EXPORTU -> DuvodNelze.DalsiProdej
            }
        }
    }

    private suspend fun uvizlyStarsi(j: Jadro, nejstarsi: Int?): DuvodNelze {
        val starsi = nejstarsi?.takeIf { it < rok } ?: return DuvodNelze.NeniVEvidenci
        val prehled = (volej { j.mazani.prehled(starsi) } as? MazaniVysledek.Ok)?.hodnota
        val odmitnute = prehled == null || PrekazkaMazani.ODMITNUTE_TRZBY in prehled.prekazky
        return DuvodNelze.StarsiUvizl(starsi, odmitnute)
    }

    private fun nejnovejsiOvereny(r: RokEvidence): ExportInfo? =
        r.exporty.filter { it.overeno != null && !it.zastaraly }.maxByOrNull { it.id }

    private suspend fun roky(j: Jadro): List<RokEvidence>? = try {
        (j.export.roky() as? ExportVysledek.Ok)?.hodnota
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w { "mazani roky vyjimka=${e::class.simpleName}" }
        null
    }

    private suspend fun <T> volej(blok: suspend () -> MazaniVysledek<T>): MazaniVysledek<T> = try {
        blok()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        val typ = e::class.simpleName ?: "Exception"
        logger?.w { "mazani vyjimka=$typ" }
        MazaniVysledek.Chyba(typ)
    }

    // --- čerstvá kopie ---

    /** „Uložit kopii a zkontrolovat“: dialog s upozorněním, pak výběr umístění, zápis a zpětné čtení. */
    fun ulozKopii() {
        if (stav.value.faze !is FazeMazani.Kopie) return
        stav.update { it.copy(problem = null) }
        tok.zavriNeulozeno()
        tok.zahaj(PrikazExportu.KopiePredMazanim(rok, exportId), CilAkce.ULOZIT, odlozeneDb)
    }

    /** „Vytvořit nový export“: kopie vznikne z nově založeného exportu. */
    fun novyExport() {
        exportId = null
        ulozKopii()
    }

    private suspend fun prevezmiTok(s: StavToku) {
        when (s) {
            is StavToku.Hotovo -> {
                pockejNaNacteni()
                val v = s.vysledek
                tok.zavri()
                if (v is VysledekToku.KopieZkontrolovana) souhrn(v.navrh)
            }

            is StavToku.Chyba -> {
                tok.zavri()
                pockejNaNacteni()
                chybaKopie(s.chyba, (s.prikaz as? PrikazExportu.KopiePredMazanim)?.exportId)
            }

            else -> Unit
        }
    }

    /** Po obnově procesu může kopie skončit dřív než přehled; ten by výsledek přepsal. */
    private suspend fun pockejNaNacteni() {
        uiState.first { it.faze != FazeMazani.Nacita }
    }

    private suspend fun souhrn(navrh: NavrhRoku) {
        if (navrh.prehled.rok != rok) return
        val j = jadro() ?: return
        val castka = castka(j)
        stav.value = MazaniUiState(rok, FazeMazani.Souhrn(navrh, castka))
    }

    /** Součet tržeb s datem v roce (po odečtení storen) z přehledu uzávěrek; jen údaj do souhrnu. */
    private suspend fun castka(j: Jadro): Halere? = try {
        (j.uzaverky.prehled(zacatekRoku(rok), zacatekRoku(rok + 1)) as? UzaverkaVysledek.Ok)?.hodnota?.celkem()
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w { "mazani castka vyjimka=${e::class.simpleName}" }
        null
    }

    /** 1. 1. 00:00 v Praze je vždy zimní čas. */
    private fun zacatekRoku(r: Int): Long = Instant.parse("$r-01-01T00:00:00+01:00").epochSeconds

    private suspend fun chybaKopie(chyba: ChybaToku, pouzity: Long?) {
        // id exportu založeného před chybou se použije znovu (opakování nezaloží další)
        if (pouzity != null) exportId = pouzity
        when (chyba) {
            is ChybaToku.KopieOdmitnuta -> odmitnutaKopie(chyba.vysledek, pouzity)

            ChybaToku.Zastaraly, ChybaToku.ObsahSeZmenil, ChybaToku.Neexistuje -> {
                exportId = null
                ukazProblem(ProblemMazani.NovyExport)
            }

            is ChybaToku.NeniUplny -> nactiZnovu()

            ChybaToku.NeverohodnyCas -> ukazProblem(ProblemMazani.Cas)

            else -> ukazProblem(ProblemMazani.Ulozeni(chyba))
        }
    }

    private suspend fun odmitnutaKopie(v: MazaniVysledek<Nothing>, pouzity: Long?) {
        val j = jadro() ?: return
        if (v is MazaniVysledek.Odmitnuto) {
            odmitnutoPrekazkami(j, v.prekazky, pouzity)
        } else {
            if (v == MazaniVysledek.JinaVerzeFormatu) exportId = null
            ukazProblem(naProblem(v))
        }
    }

    private suspend fun odmitnutoPrekazkami(j: Jadro, prekazky: Set<PrekazkaMazani>, pouzity: Long?) {
        val roky = roky(j)
        val prehled = (volej { j.mazani.prehled(rok) } as? MazaniVysledek.Ok)?.hodnota
        val brani = prekazky - PrekazkaMazani.BEZ_OVERENEHO_EXPORTU
        if (brani.isNotEmpty() && prehled != null) {
            podlePrehledu(j, prehled, brani, roky, null)
            return
        }
        // jen „bez ověřeného exportu“: buď mezitím přibyl novější, nebo je potřeba nový
        val novejsi = roky?.firstOrNull { it.rok == rok }?.let(::nejnovejsiOvereny)
            ?.takeIf { pouzity != null && it.id > pouzity }
        exportId = novejsi?.id
        ukazProblem(novejsi?.let { ProblemMazani.StarsiExport(it.nazevSouboru) } ?: ProblemMazani.NovyExport)
    }

    // --- potvrzení a smazání ---

    fun otevriDialog() {
        if (stav.value.faze is FazeMazani.Souhrn) stav.update { it.copy(dialog = true, opsano = "", problem = null) }
    }

    fun zavriDialog() = stav.update { it.copy(dialog = false, opsano = "") }

    fun opsat(text: String) {
        val cislice = text.filter { it.isDigit() }.take(ZNAKU_ROKU)
        stav.update { if (it.dialog) it.copy(opsano = cislice) else it }
    }

    /** „Smazat“ v dialogu; dvojí stisk = jedno smazání (fáze se změní hned). */
    fun smazat() {
        val s = stav.value
        val faze = (s.faze as? FazeMazani.Souhrn)?.takeIf { s.dialog && s.rokOpsan }
        val j = jadro()
        val beh = if (faze != null && j != null) beziciMazani.zaregistruj(rok) else null
        if (faze == null || j == null || beh == null) return
        handle[KLIC_MAZE] = "1"
        stav.value = MazaniUiState(rok, FazeMazani.Maze)
        sleduj(beh, faze, j)
        val opsano = s.opsano
        aplikace.launch(hlavni) {
            val v = overVysledek(j, volej { j.mazani.smaz(faze.navrh, opsano) })
            beh.value = v
            if (v is MazaniVysledek.Ok) bezici.oznamZmenu()
        }
    }

    /** Po nečekané chybě rozhoduje evidence: transakce mohla projít. */
    private suspend fun overVysledek(j: Jadro, v: MazaniVysledek<SmazanyRok>): MazaniVysledek<SmazanyRok> {
        if (v !is MazaniVysledek.Chyba && v !is MazaniVysledek.DbNedostupna) return v
        val smazane = volej { j.mazani.smazane() } as? MazaniVysledek.Ok
        return smazane?.hodnota?.firstOrNull { it.rok == rok }?.let { MazaniVysledek.Ok(it) } ?: v
    }

    /** Převezme výsledek; [souhrn] a [jadroBehu] chybí u obrazovky, která se jen připojila k běžícímu mazání. */
    private fun sleduj(
        beh: StateFlow<MazaniVysledek<SmazanyRok>?>,
        souhrn: FazeMazani.Souhrn? = null,
        jadroBehu: Jadro? = null,
    ) {
        viewModelScope.launch(hlavni) {
            val v = beh.filterNotNull().first()
            beziciMazani.odeber(rok)
            handle.remove<String>(KLIC_MAZE)
            val j = jadroBehu ?: jadro()
            when {
                v is MazaniVysledek.Ok -> hotovo(v.hodnota, j?.let { roky(it) })
                j == null -> stav.value = MazaniUiState(rok, FazeMazani.Nenacteno, naProblem(v.neuspech()))
                else -> poNeuspechu(j, v.neuspech(), souhrn)
            }
        }
    }

    private suspend fun poNeuspechu(j: Jadro, v: MazaniVysledek<Nothing>, souhrn: FazeMazani.Souhrn?) {
        val problem = naProblem(v)
        val znovu = v is MazaniVysledek.MaloMista || v is MazaniVysledek.Chyba || v is MazaniVysledek.DbNedostupna ||
            v == MazaniVysledek.RokNeopsan
        when {
            // návrh dál platí: stačí potvrdit znovu
            znovu && souhrn != null -> stav.value = MazaniUiState(rok, souhrn, problem)

            v is MazaniVysledek.Odmitnuto -> {
                val roky = roky(j)
                val prehled = (volej { j.mazani.prehled(rok) } as? MazaniVysledek.Ok)?.hodnota
                if (prehled == null) {
                    nacti(j)
                } else {
                    podlePrehledu(
                        j,
                        prehled,
                        v.prekazky,
                        roky,
                        ProblemMazani.NovyExport.takeIf {
                            v.prekazky == setOf(PrekazkaMazani.BEZ_OVERENEHO_EXPORTU)
                        },
                    )
                    if (PrekazkaMazani.BEZ_OVERENEHO_EXPORTU in v.prekazky) exportId = null
                }
            }

            else -> {
                nacti(j, problem)
                if (v == MazaniVysledek.JinaVerzeFormatu) exportId = null
            }
        }
    }

    private fun hotovo(smazany: SmazanyRok, roky: List<RokEvidence>?) {
        val letos = PragueTime.rok(smazany.cas)
        val dalsi = roky.orEmpty().any { it.rok != smazany.rok && it.rok < letos && it.exporty.isNotEmpty() }
        stav.value = MazaniUiState(rok, FazeMazani.Hotovo(smazany, dalsi))
    }

    private fun naProblem(v: MazaniVysledek<Nothing>): ProblemMazani = when (v) {
        is MazaniVysledek.Ok<*> -> ProblemMazani.Selhalo
        is MazaniVysledek.Odmitnuto -> ProblemMazani.NovyExport
        MazaniVysledek.RokNeopsan -> ProblemMazani.RokNeopsan
        MazaniVysledek.NavrhVyprsel -> ProblemMazani.Vyprsel
        MazaniVysledek.SouborNesouhlasi -> ProblemMazani.Nesouhlasi
        MazaniVysledek.JinaVerzeFormatu -> ProblemMazani.NovyExport
        MazaniVysledek.NeverohodnyCas -> ProblemMazani.Cas
        is MazaniVysledek.MaloMista -> ProblemMazani.MaloMista((v.chybiBajtu + BAJTU_V_MB - 1) / BAJTU_V_MB)
        MazaniVysledek.JenOvereni -> ProblemMazani.JenOvereni
        is MazaniVysledek.DbNedostupna -> ProblemMazani.Db
        is MazaniVysledek.Chyba -> ProblemMazani.Selhalo
    }
}
