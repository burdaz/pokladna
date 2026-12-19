package cz.ok3nko.pokladna.obnova

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlin.coroutines.cancellation.CancellationException

/** Co je třeba po obnově udělat s certifikátem (druhý krok po volbě čísla zařízení). */
enum class KrokCertifikatu {
    /** Nic: krok nenastal, ještě čeká volba Z, nebo je v telefonu použitelný klíč. */
    ZADNY,

    /** Ukáže se výzva „Importujte certifikát“ ([Importovat certifikát] / [Později]). */
    VYZVA,
}

/**
 * Druhý krok po obnově (docs/43 kap. 2.3 krok 9): výzva k importu `.p12` se ukáže až po volbě čísla zařízení
 * (`rozhodnutiZarizeni == null`) a po prvním přepočtu fronty, jen když v telefonu **není použitelný certifikát**:
 * žádný aktivní certifikát (stav, který čte Nastavení › Certifikát), nebo fronta hlásí `CERT_NEPOUZITELNY`, nebo
 * `PODPIS` (po obnově chybí klíč, záznam certifikátu ze zálohy ho nenahrazuje). Jinak se krok tiše ukončí. Nic se
 * neotvírá automaticky. `core` zatím nemá přímý dotaz „klíč je v tomto telefonu“; bez čekajících tržeb fronta
 * `PODPIS` nenastaví, takže u záznamu certifikátu bez klíče a bez čekajících tržeb výzva nevznikne (import je v
 * Nastavení).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CertifikatPoObnoveViewModel(zdroj: ZdrojJadra, private val spravce: SpravceObnovy) : ViewModel() {
    private val podklady: Flow<KrokCertifikatu> = zdroj.stav.flatMapLatest { s ->
        val j = (s as? StavJadra.Otevreno)?.jadro
        if (j == null) {
            flowOf(KrokCertifikatu.ZADNY)
        } else {
            combine(spravce.certifikatKrok, j.rozhodnutiZarizeni, j.fronta.stav, ::Podklad).mapLatest { p ->
                rozhodni(j, p)
            }
        }
    }

    val krok: StateFlow<KrokCertifikatu> =
        podklady.stateIn(viewModelScope, SharingStarted.Eagerly, KrokCertifikatu.ZADNY)

    private class Podklad(val cekaKrok: Boolean, val rozhodnuti: Any?, val fronta: StavFronty)

    private suspend fun rozhodni(j: Jadro, p: Podklad): KrokCertifikatu = when {
        !p.cekaKrok || p.rozhodnuti != null || !p.fronta.prepocteno -> KrokCertifikatu.ZADNY

        potrebaCertifikat(j, p.fronta) -> KrokCertifikatu.VYZVA

        else -> {
            spravce.zavritCertifikatKrok()
            KrokCertifikatu.ZADNY
        }
    }

    private suspend fun potrebaCertifikat(j: Jadro, fronta: StavFronty): Boolean {
        val aktivni = try {
            (j.certifikaty.aktivni() as? ProdejVysledek.Ok)?.hodnota
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            null
        }
        val blokace = fronta.blokace
        return aktivni == null || Blokace.CERT_NEPOUZITELNY in blokace || Blokace.PODPIS in blokace
    }

    /** [Později] i po [Importovat certifikát]: výzva se už neukáže. */
    fun zavrit() = spravce.zavritCertifikatKrok()
}
