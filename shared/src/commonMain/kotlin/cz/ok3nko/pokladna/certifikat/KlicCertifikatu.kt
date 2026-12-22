package cz.ok3nko.pokladna.certifikat

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.key_strip_action
import cz.ok3nko.pokladna.resources.key_strip_missing
import cz.ok3nko.pokladna.resources.key_strip_no_certificate
import cz.ok3nko.pokladna.resources.key_strip_unknown
import cz.ok3nko.pokladna.ui.components.StavovyPruh
import cz.ok3nko.pokladna.ui.components.UrovenStavu
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.viewmodel.koinViewModel

/** Trvalý pruh o klíči aktivního certifikátu v tomto telefonu (Prodej, Stav EET). */
enum class PruhKlice {
    /** Klíč je, nebo ho řeší jiný pruh. */
    SKRYTO,

    /** Záznam certifikátu je, klíč v telefonu ne (běžné po obnově ze zálohy): tržby se uloží, ale nebudou evidovány. */
    KLIC_CHYBI,

    /** Žádný certifikát: totéž, ale jiné znění. */
    BEZ_CERTIFIKATU,

    /** Stav klíče se nepodařilo ověřit: jen varování. */
    NEZJISTENO,
}

/**
 * Který pruh se ukáže: chybějící klíč nebo certifikát trvale (prodej se neblokuje), nezjištěný stav jen varováním.
 * Existující pruh „Bez certifikátu“ z fronty (`CERT_NEPOUZITELNY`) se u [StavKlice.BEZ_CERTIFIKATU] nezdvojuje.
 */
fun pruhKlice(klic: StavKlice, blokace: Set<Blokace>): PruhKlice = when (klic) {
    StavKlice.POUZITELNY, StavKlice.NEPODPOROVANO -> PruhKlice.SKRYTO

    StavKlice.CHYBI -> PruhKlice.KLIC_CHYBI

    StavKlice.BEZ_CERTIFIKATU ->
        if (Blokace.CERT_NEPOUZITELNY in blokace) PruhKlice.SKRYTO else PruhKlice.BEZ_CERTIFIKATU

    StavKlice.NEZJISTENO -> PruhKlice.NEZJISTENO
}

/**
 * Stav klíče se čte (jen `Jadro.stavKlice`, nic se nepodepisuje ani nezapisuje) při otevření DB, při změně blokací
 * fronty a po každém [obnov] (návrat do popředí, návrat z importu certifikátu: pruh zmizí bez restartu).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class KlicCertifikatuViewModel(zdroj: ZdrojJadra) : ViewModel() {
    private val obnoveni = MutableStateFlow(0)

    val pruh: StateFlow<PruhKlice> = zdroj.stav.flatMapLatest { s -> pruhy(s) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, PruhKlice.SKRYTO)

    private fun pruhy(s: StavJadra): Flow<PruhKlice> {
        val j = (s as? StavJadra.Otevreno)?.jadro ?: return flowOf(PruhKlice.SKRYTO)
        val blokace = j.fronta.stav.map { it.blokace }.distinctUntilChanged()
        return combine(obnoveni, blokace) { _, b -> b }.mapLatest { b -> pruhKlice(j.stavKlice(), b) }
    }

    /** Znovu přečíst stav klíče (ON_RESUME). */
    fun obnov() = obnoveni.update { it + 1 }
}

/** Pruh o klíči certifikátu s akcí [onImportovat]; nic, je-li klíč v pořádku. Čte se znovu při každém ON_RESUME. */
@Composable
fun PruhKlicCertifikatu(onImportovat: () -> Unit, viewModel: KlicCertifikatuViewModel = koinViewModel()) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.obnov() }
    val pruh by viewModel.pruh.collectAsStateWithLifecycle()
    PruhKlicObsah(pruh, onImportovat)
}

/** Bezstavový obsah pruhu (testy, ukázky). */
@Composable
fun PruhKlicObsah(pruh: PruhKlice, onImportovat: () -> Unit) {
    // bez pruhu nic nevykreslit: i prázdný uzel by v Prodeji přidal mezeru a ubral místo nad částkou
    if (pruh == PruhKlice.SKRYTO) return
    val akce = stringResource(Res.string.key_strip_action)
    Column {
        when (pruh) {
            PruhKlice.SKRYTO -> Unit

            PruhKlice.KLIC_CHYBI -> StavovyPruh(
                UrovenStavu.CHYBA,
                stringResource(Res.string.key_strip_missing),
                akce = akce,
                onAkce = onImportovat,
            )

            PruhKlice.BEZ_CERTIFIKATU -> StavovyPruh(
                UrovenStavu.CHYBA,
                stringResource(Res.string.key_strip_no_certificate),
                akce = akce,
                onAkce = onImportovat,
            )

            PruhKlice.NEZJISTENO -> StavovyPruh(UrovenStavu.VAROVANI, stringResource(Res.string.key_strip_unknown))
        }
    }
}
