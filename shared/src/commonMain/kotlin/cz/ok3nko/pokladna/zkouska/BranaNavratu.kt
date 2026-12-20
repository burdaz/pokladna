package cz.ok3nko.pokladna.zkouska

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import cz.ok3nko.pokladna.cas.platformniKontext
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.start_loading
import cz.ok3nko.pokladna.resources.zk_back_live
import cz.ok3nko.pokladna.resources.zk_back_money
import cz.ok3nko.pokladna.resources.zk_back_new_live
import cz.ok3nko.pokladna.resources.zk_back_new_resume
import cz.ok3nko.pokladna.resources.zk_back_new_text
import cz.ok3nko.pokladna.resources.zk_back_new_title
import cz.ok3nko.pokladna.resources.zk_back_not_started
import cz.ok3nko.pokladna.resources.zk_back_resume
import cz.ok3nko.pokladna.resources.zk_back_text
import cz.ok3nko.pokladna.resources.zk_back_title
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

/** Co ukáže kořen ostré části po návratu ze zkoušky. */
enum class Brana {
    /** Žádná zkouška: ostrá navigace. */
    OTEVRENA,
    NACITAM,

    /** Přechodová obrazovka „Zkouška skončila, teď jste v OSTRÉM provozu“. */
    PRECHOD,

    /** Ostrá pokladna ještě není založená: pokračovat ve zkoušce, nebo začít naostro. */
    NENASTAVENO,
}

/**
 * Rozhodnutí brány (docs/45 kap. 3.5). Ostrou navigaci pustí jen výslovné „značka není“; chyba evidence přechodovou
 * obrazovku neskryje. [zalozena] = ostrá pokladna existuje, čerstvě zjištěno při každém návratu
 * ([ostraPokladnaZalozena]); `null` = ještě se zjišťuje.
 */
fun brana(znacka: StavZnacky, zalozena: Boolean?): Brana = when (znacka) {
    StavZnacky.NENI -> Brana.OTEVRENA

    StavZnacky.NEZJISTENO -> Brana.NACITAM

    StavZnacky.JE -> when (zalozena) {
        null -> Brana.NACITAM
        false -> Brana.NENASTAVENO
        true -> Brana.PRECHOD
    }
}

/**
 * Existuje ostrá pokladna? Čte se pokaždé znovu (stav Startu se po založení pokladny nepřepočítá). Počká, až se
 * evidence otevře; jen výslovné „není“ vrátí `false`, chyba evidence i nečitelná pokladna jsou `true` (přechodová
 * obrazovka „teď jste v ostrém provozu“, ne „pokladna není nastavená“).
 */
internal suspend fun ostraPokladnaZalozena(zdroj: ZdrojJadra): Boolean =
    when (val s = zdroj.stav.first { it != StavJadra.Neotevreno && it != StavJadra.Otevira }) {
        is StavJadra.ZadnaDb -> false
        is StavJadra.Otevreno -> s.jadro.pokladna() != CtenaPokladna.Zadna
        else -> true
    }

/**
 * Kořen ostré části: dokud značka zkoušky existuje, [ostraCast] se **vůbec nesloží** (překryv by nezakryl dialogy,
 * mají vlastní okno). Po potvrzení začne ostrá navigace od úvodní obrazovky. `collectAsState` záměrně bez životního
 * cyklu: značku ověřuje `onStart` Activity synchronně a první snímek už ji musí vidět.
 */
@Composable
fun BranaNavratu(
    prepinac: PrepinacZkousky = koinInject(),
    zdroj: ZdrojJadra = koinInject(),
    ostraCast: @Composable () -> Unit,
) {
    if (!prepinac.dostupny) {
        ostraCast()
        return
    }
    val znacka by prepinac.znacka.collectAsState()
    val drzak = viewModel { DrzakOstreCasti() }
    if (znacka == StavZnacky.NENI) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides drzak.vlastnik, content = ostraCast)
        return
    }
    // až po odebrání ostré navigace z kompozice: její ViewModely nesmí přežít do další
    LaunchedEffect(Unit) { drzak.zahod() }
    val zalozena by produceState<Boolean?>(null, zdroj) { value = ostraPokladnaZalozena(zdroj) }
    val nezacala by prepinac.nezacala.collectAsState()
    val scope = rememberCoroutineScope()
    val kontext = platformniKontext()
    val akce = remember(prepinac, kontext) {
        NavratAkce(
            onNaostro = { scope.launch { prepinac.potvrdNavrat() } },
            onZpetDoZkousky = { scope.launch { prepinac.otevri(nova = false, kontext = kontext) } },
        )
    }
    when (val b = brana(znacka, zalozena)) {
        Brana.OTEVRENA, Brana.NACITAM -> Text(
            stringResource(Res.string.start_loading),
            modifier = Modifier.safeDrawingPadding().padding(PokladnaTheme.rozmery.okraj),
        )

        Brana.PRECHOD, Brana.NENASTAVENO -> NavratObsah(b == Brana.PRECHOD, nezacala, akce)
    }
}

/**
 * ViewModely ostré navigace ve vlastním úložišti, které přežije novou Activity, ale při zkoušce se zahodí. Jinak by
 * starý `ProdejViewModel` po návratu dál odebíral stav společné `ProdejRelace` a bral novému jeho výsledky.
 *
 * Úložiště nemá výchozí továrnu ani `SavedStateRegistry` Activity: ViewModel se `SavedStateHandle` patří jen do
 * položky navigace (ta je má), ne přímo do ostré části mimo trasy. Platí jen v ostrém provozu na Androidu.
 */
internal class DrzakOstreCasti : ViewModel() {
    var vlastnik: ViewModelStoreOwner by mutableStateOf(VlastnikVm())
        private set

    fun zahod() {
        vlastnik.viewModelStore.clear()
        vlastnik = VlastnikVm()
    }

    override fun onCleared() = vlastnik.viewModelStore.clear()

    private class VlastnikVm : ViewModelStoreOwner {
        override val viewModelStore = ViewModelStore()
    }
}

class NavratAkce(val onNaostro: () -> Unit, val onZpetDoZkousky: () -> Unit) {
    companion object {
        val Zadne = NavratAkce({}, {})
    }
}

/**
 * Přechodová obrazovka. Tlačítka jsou hned pod textem, ne dole (tam jsou tlačítka prodeje), a první chvíli
 * nereagují, aby je netrefilo rozběhnuté ťukání.
 */
@Composable
fun NavratObsah(zalozena: Boolean, nezacala: Boolean, akce: NavratAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    var povoleno by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(PRODLEVA_TLACITEK_MS)
        povoleno = true
    }
    Column(
        modifier = modifier.fillMaxSize().safeDrawingPadding().padding(rozmery.okraj)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(rozmery.mezera),
    ) {
        Text(
            stringResource(if (zalozena) Res.string.zk_back_title else Res.string.zk_back_new_title),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        if (nezacala) StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.zk_back_not_started))
        Text(
            stringResource(if (zalozena) Res.string.zk_back_text else Res.string.zk_back_new_text),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(stringResource(Res.string.zk_back_money), style = MaterialTheme.typography.bodyLarge)
        if (zalozena) {
            PlnaAkce(stringResource(Res.string.zk_back_live), akce.onNaostro, enabled = povoleno)
            SekundarniAkce(stringResource(Res.string.zk_back_resume), akce.onZpetDoZkousky, enabled = povoleno)
        } else {
            PlnaAkce(stringResource(Res.string.zk_back_new_resume), akce.onZpetDoZkousky, enabled = povoleno)
            SekundarniAkce(stringResource(Res.string.zk_back_new_live), akce.onNaostro, enabled = povoleno)
        }
    }
}

private const val PRODLEVA_TLACITEK_MS = 1_000L
