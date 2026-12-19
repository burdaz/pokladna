package cz.ok3nko.pokladna.obnova

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/** Co je třeba po obnově udělat s certifikátem (druhý krok po volbě čísla zařízení). */
enum class KrokCertifikatu {
    /** Nic: krok nenastal, ještě čeká volba Z, nebo je v telefonu použitelný klíč. */
    ZADNY,

    /** Ukáže se výzva „Importujte certifikát“ ([Importovat certifikát] / [Později]). */
    VYZVA,
}

/**
 * Druhý krok po obnově (docs/43 kap. 2.3 krok 9): výzva k importu `.p12` se ukáže až po volbě čísla zařízení
 * (`rozhodnutiZarizeni == null`) a jen když fronta hlásí nepoužitelný certifikát; je-li v telefonu použitelný klíč,
 * krok se tiše ukončí. Nic se neotvírá automaticky.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CertifikatPoObnoveViewModel(zdroj: ZdrojJadra, private val spravce: SpravceObnovy) : ViewModel() {
    private val podklady: Flow<KrokCertifikatu> = zdroj.stav.flatMapLatest { s ->
        val j = (s as? StavJadra.Otevreno)?.jadro
        if (j == null) {
            flowOf(KrokCertifikatu.ZADNY)
        } else {
            combine(spravce.certifikatKrok, j.rozhodnutiZarizeni, j.fronta.stav) { cekaKrok, rozhodnuti, fronta ->
                when {
                    !cekaKrok || rozhodnuti != null || !fronta.prepocteno -> KrokCertifikatu.ZADNY
                    Blokace.CERT_NEPOUZITELNY in fronta.blokace -> KrokCertifikatu.VYZVA
                    else -> KrokCertifikatu.ZADNY.also { spravce.zavritCertifikatKrok() }
                }
            }
        }
    }

    val krok: StateFlow<KrokCertifikatu> =
        podklady.stateIn(viewModelScope, SharingStarted.Eagerly, KrokCertifikatu.ZADNY)

    /** [Později] i po [Importovat certifikát]: výzva se už neukáže. */
    fun zavrit() = spravce.zavritCertifikatKrok()
}
