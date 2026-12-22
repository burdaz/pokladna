package cz.ok3nko.pokladna.zkouska

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.UzaverkaVysledek
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.common_back
import cz.ok3nko.pokladna.resources.zk_end_confirm
import cz.ok3nko.pokladna.resources.zk_end_money
import cz.ok3nko.pokladna.resources.zk_end_none
import cz.ok3nko.pokladna.resources.zk_end_period
import cz.ok3nko.pokladna.resources.zk_end_save
import cz.ok3nko.pokladna.resources.zk_end_summary
import cz.ok3nko.pokladna.resources.zk_end_title
import cz.ok3nko.pokladna.resources.zk_end_unknown
import cz.ok3nko.pokladna.ui.components.PlnaAkce
import cz.ok3nko.pokladna.ui.components.SekundarniAkce
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum
import cz.ok3nko.pokladna.ui.formaty.formatKc
import cz.ok3nko.pokladna.ui.theme.PokladnaTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Řádný konec zkoušky (docs/45 kap. 3.5); jeden na zkušební proces. O konec žádá pruh, tlačítko Zpět na první
 * obrazovce a připomínka před prodejem; [ukonceno] sleduje `ZkusebniActivity`, která otevře ostrou část.
 */
class KonecZkousky {
    private val zadost = MutableStateFlow(false)
    private val konec = MutableStateFlow(false)

    /** Zobrazit dialog s přehledem. */
    val dialog: StateFlow<Boolean> = zadost.asStateFlow()

    /** Obsluha konec potvrdila a evidence zkoušky je zavřená. */
    val ukonceno: StateFlow<Boolean> = konec.asStateFlow()

    fun pozadej() {
        zadost.value = true
    }

    fun zrus() {
        zadost.value = false
    }

    internal fun ukonci() {
        konec.value = true
    }
}

/** Přehled zkušebních prodejů v dialogu. */
sealed interface PrehledZkousky {
    data object Nacitam : PrehledZkousky

    /** Nejde zjistit (DB neotevřená, chyba čtení). */
    data object Neznamy : PrehledZkousky

    class Znamy(val pocet: Int, val celkem: Long, val prvni: Long?, val posledni: Long?) : PrehledZkousky
}

internal fun prehledZkousky(s: SouhrnTrzeb) = PrehledZkousky.Znamy(
    pocet = s.pocetProdeju + s.pocetStoren,
    celkem = s.prodejHotove.hodnota + s.prodejQr.hodnota + s.stornoHotove.hodnota + s.stornoPrevod.hodnota,
    prvni = s.casOd,
    posledni = s.casDo,
)

/** @param zavriEvidenci zavře zkušební DB; nepovede-li se do [LIMIT_ZAVRENI_MS], proces se ukončí i tak. */
class KonecZkouskyViewModel(
    private val konec: KonecZkousky,
    private val zdroj: ZdrojJadra,
    private val zavriEvidenci: suspend () -> Unit,
) : ViewModel() {
    private val stav = MutableStateFlow<PrehledZkousky>(PrehledZkousky.Nacitam)
    val prehled: StateFlow<PrehledZkousky> = stav.asStateFlow()
    val dialog: StateFlow<Boolean> = konec.dialog

    private var ukoncuje = false

    init {
        viewModelScope.launch {
            konec.dialog.collectLatest { zobrazen ->
                if (zobrazen) {
                    stav.value = PrehledZkousky.Nacitam
                    stav.value = nacti()
                }
            }
        }
    }

    private suspend fun nacti(): PrehledZkousky = try {
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro
        when (val v = j?.uzaverky?.prehled(0, Long.MAX_VALUE)) {
            is UzaverkaVysledek.Ok -> prehledZkousky(v.hodnota)
            else -> PrehledZkousky.Neznamy
        }
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        PrehledZkousky.Neznamy
    }

    fun zpet() = konec.zrus()

    fun ukoncit() {
        if (ukoncuje) return
        ukoncuje = true
        // zavření jádra nejde zrušit (`NonCancellable`), proto běží zvlášť a limit platí jen pro čekání na něj
        val zavreni = viewModelScope.launch {
            try {
                zavriEvidenci()
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                // proces se za okamžik ukončí; SQLite si při dalším otevření poradí sám
            }
        }
        viewModelScope.launch {
            withTimeoutOrNull(LIMIT_ZAVRENI_MS) { zavreni.join() }
            konec.ukonci()
        }
    }

    internal companion object {
        const val LIMIT_ZAVRENI_MS = 3_000L
    }
}

/** Dialog konce zkoušky nad celým grafem; [onUlozitSeznam] vede na Export (neúplný roční export). */
@Composable
fun KonecZkouskyDialog(onUlozitSeznam: () -> Unit, viewModel: KonecZkouskyViewModel = koinViewModel()) {
    val zobrazen by viewModel.dialog.collectAsStateWithLifecycle()
    val prehled by viewModel.prehled.collectAsStateWithLifecycle()
    if (!zobrazen) return
    AlertDialog(
        onDismissRequest = viewModel::zpet,
        title = { Text(stringResource(Res.string.zk_end_title)) },
        text = { TextKonce(prehled) },
        confirmButton = {
            Column(verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera / 2)) {
                if ((prehled as? PrehledZkousky.Znamy)?.pocet != 0) {
                    PlnaAkce(
                        stringResource(Res.string.zk_end_save),
                        onClick = {
                            viewModel.zpet()
                            onUlozitSeznam()
                        },
                    )
                }
                SekundarniAkce(stringResource(Res.string.zk_end_confirm), viewModel::ukoncit)
                SekundarniAkce(stringResource(Res.string.common_back), viewModel::zpet)
            }
        },
    )
}

@Composable
private fun TextKonce(prehled: PrehledZkousky) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(PokladnaTheme.rozmery.mezera),
    ) {
        when (prehled) {
            PrehledZkousky.Nacitam -> Unit

            PrehledZkousky.Neznamy -> Text(stringResource(Res.string.zk_end_unknown))

            is PrehledZkousky.Znamy -> if (prehled.pocet == 0) {
                Text(stringResource(Res.string.zk_end_none))
                return@Column
            } else {
                Text(stringResource(Res.string.zk_end_summary, prehled.pocet, formatKc(prehled.celkem)))
                if (prehled.prvni != null && prehled.posledni != null) {
                    Text(stringResource(Res.string.zk_end_period, okamzik(prehled.prvni), okamzik(prehled.posledni)))
                }
            }
        }
        Text(stringResource(Res.string.zk_end_money))
    }
}

private fun okamzik(s: Long) = formatDatum(s) + " " + formatCas(s)
