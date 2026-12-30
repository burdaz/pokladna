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
import cz.ok3nko.pokladna.resources.zk_back_unavailable_money
import cz.ok3nko.pokladna.resources.zk_back_unavailable_text
import cz.ok3nko.pokladna.resources.zk_end_confirm
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.getKoin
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

    /** Tato verze ostrý provoz nemá (iPhone): pokračovat ve zkoušce, nebo ji ukončit. */
    NEDOSTUPNO,
}

/**
 * Rozhodnutí brány (docs/45 kap. 3.5). Ostrou navigaci pustí jen výslovné „značka není“; chyba evidence přechodovou
 * obrazovku neskryje. [ostra] = čerstvě zjištěno při každém návratu ([ostraPokladna]); `null` = ještě se zjišťuje.
 */
internal fun brana(znacka: StavZnacky, ostra: OstraPokladna?): Brana = when (znacka) {
    StavZnacky.NENI -> Brana.OTEVRENA

    StavZnacky.NEZJISTENO -> Brana.NACITAM

    StavZnacky.JE -> when (ostra) {
        null -> Brana.NACITAM
        OstraPokladna.NENI -> Brana.NENASTAVENO
        OstraPokladna.NEDOSTUPNA -> Brana.NEDOSTUPNO
        OstraPokladna.ZALOZENA -> Brana.PRECHOD
    }
}

/**
 * Kořen ostré části: dokud značka zkoušky existuje, [ostraCast] se **vůbec nesloží** (překryv by nezakryl dialogy,
 * mají vlastní okno). Po potvrzení začne ostrá navigace od úvodní obrazovky. `collectAsState` záměrně bez životního
 * cyklu: značku ověřuje `onStart` Activity synchronně a první snímek už ji musí vidět.
 *
 * Na iPhonu se tu místo přechodové obrazovky složí běžící zkouška ([zkusebniCast], docs/56 kap. 4.1), a to až po
 * zahození ostrých ViewModelů: starý `ProdejViewModel` by jinak převzal výsledky společné `ProdejRelace`.
 *
 * @param ram téma a pruhy ostré části kolem všeho kromě [zkusebniCast], která má vlastní
 */
@Composable
internal fun BranaNavratu(
    ram: @Composable (obsah: @Composable () -> Unit) -> Unit,
    zkusebniCast: @Composable (ZkusebniBeh, BehZkousky) -> Unit,
    prepinac: PrepinacZkousky = koinInject(),
    rizeni: BehZkousky? = getKoin().getOrNull(),
    ostraCast: @Composable () -> Unit,
) {
    if (!prepinac.dostupny) {
        ram(ostraCast)
        return
    }
    val znacka by prepinac.znacka.collectAsState()
    val drzak = viewModel { DrzakOstreCasti() }
    if (znacka == StavZnacky.NENI) {
        CompositionLocalProvider(LocalViewModelStoreOwner provides drzak.vlastnik) { ram(ostraCast) }
        return
    }
    // až po odebrání ostré navigace z kompozice: její ViewModely nesmí přežít do další
    var zahozeno by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        drzak.zahod()
        zahozeno = true
    }
    val beh = rizeni?.beh?.collectAsState()?.value
    val spousti = rizeni?.spousti?.collectAsState()?.value == true
    if (rizeni != null && beh != null && zahozeno) {
        zkusebniCast(beh, rizeni)
    } else {
        ram { Navrat(prepinac, znacka, zkouskaBezi = spousti || beh != null) }
    }
}

/** Přechodová obrazovka po konci zkoušky; [zkouskaBezi] = zkouška se teprve spouští. */
@Composable
private fun Navrat(
    prepinac: PrepinacZkousky,
    znacka: StavZnacky,
    zkouskaBezi: Boolean,
    zdroj: ZdrojJadra = koinInject(),
    soubory: SouboryProdukce = koinInject(),
) {
    val ostra by produceState<OstraPokladna?>(null, zdroj) { value = ostraPokladna(zdroj, soubory) }
    val nezacala by prepinac.nezacala.collectAsState()
    val scope = rememberCoroutineScope()
    val kontext = platformniKontext()
    val akce = remember(prepinac, kontext) {
        NavratAkce(
            onNaostro = { scope.launch { prepinac.potvrdNavrat() } },
            onZpetDoZkousky = { scope.launch { prepinac.otevri(nova = false, kontext = kontext) } },
        )
    }
    when (val b = if (zkouskaBezi) Brana.NACITAM else brana(znacka, ostra)) {
        Brana.OTEVRENA, Brana.NACITAM -> Text(
            stringResource(Res.string.start_loading),
            modifier = Modifier.safeDrawingPadding().padding(PokladnaTheme.rozmery.okraj),
        )

        Brana.PRECHOD, Brana.NENASTAVENO, Brana.NEDOSTUPNO -> NavratObsah(b, nezacala, akce)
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
 * nereagují, aby je netrefilo rozběhnuté ťukání. [druh] = `PRECHOD`, `NENASTAVENO`, nebo `NEDOSTUPNO`.
 */
@Composable
internal fun NavratObsah(druh: Brana, nezacala: Boolean, akce: NavratAkce, modifier: Modifier = Modifier) {
    val rozmery = PokladnaTheme.rozmery
    val zalozena = druh == Brana.PRECHOD
    val nedostupno = druh == Brana.NEDOSTUPNO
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
            stringResource(
                when {
                    zalozena -> Res.string.zk_back_text
                    nedostupno -> Res.string.zk_back_unavailable_text
                    else -> Res.string.zk_back_new_text
                },
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            stringResource(if (nedostupno) Res.string.zk_back_unavailable_money else Res.string.zk_back_money),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (zalozena) {
            PlnaAkce(stringResource(Res.string.zk_back_live), akce.onNaostro, enabled = povoleno)
            SekundarniAkce(stringResource(Res.string.zk_back_resume), akce.onZpetDoZkousky, enabled = povoleno)
        } else {
            PlnaAkce(stringResource(Res.string.zk_back_new_resume), akce.onZpetDoZkousky, enabled = povoleno)
            SekundarniAkce(
                stringResource(if (nedostupno) Res.string.zk_end_confirm else Res.string.zk_back_new_live),
                akce.onNaostro,
                enabled = povoleno,
            )
        }
    }
}

private const val PRODLEVA_TLACITEK_MS = 1_000L
