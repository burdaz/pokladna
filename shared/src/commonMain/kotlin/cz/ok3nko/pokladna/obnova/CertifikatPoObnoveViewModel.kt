package cz.ok3nko.pokladna.obnova

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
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

/** Co je třeba po obnově udělat s certifikátem (druhý krok po volbě čísla zařízení). */
enum class KrokCertifikatu {
    /** Nic: krok nenastal, ještě čeká volba Z, nebo je v telefonu použitelný klíč. */
    ZADNY,

    /** Ukáže se výzva „Importujte certifikát“ ([Importovat certifikát] / [Později]). */
    VYZVA,

    /** Totéž, ale stav klíče se nepodařilo ověřit (chyba úložiště): výzva to řekne a nic neblokuje. */
    VYZVA_NEZJISTENO,
}

/**
 * Druhý krok po obnově (docs/43 kap. 2.3 krok 9): výzva k importu `.p12` se ukáže až po volbě čísla zařízení
 * (`rozhodnutiZarizeni == null`). Rozhoduje čtecí dotaz `core` na klíč aktivního certifikátu v tomto telefonu
 * (`Jadro.stavKlice`, jen `existujeAlias`, bez podpisu a zápisu), ne blokace fronty: záznam certifikátu bez klíče je po
 * obnově na novém telefonu běžný stav i bez čekajících tržeb. Klíč je → krok se tiše ukončí; chybí nebo není
 * certifikát → [KrokCertifikatu.VYZVA]; chyba úložiště → [KrokCertifikatu.VYZVA_NEZJISTENO]. Nic se neotvírá samo.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CertifikatPoObnoveViewModel(zdroj: ZdrojJadra, private val spravce: SpravceObnovy) : ViewModel() {
    private val podklady: Flow<KrokCertifikatu> = zdroj.stav.flatMapLatest { s ->
        val j = (s as? StavJadra.Otevreno)?.jadro
        if (j == null) {
            flowOf(KrokCertifikatu.ZADNY)
        } else {
            combine(spravce.certifikatKrok, j.rozhodnutiZarizeni) { cekaKrok, rozhodnuti ->
                cekaKrok && rozhodnuti == null
            }.mapLatest { rozhoduje -> if (rozhoduje) rozhodni(j) else KrokCertifikatu.ZADNY }
        }
    }

    val krok: StateFlow<KrokCertifikatu> =
        podklady.stateIn(viewModelScope, SharingStarted.Eagerly, KrokCertifikatu.ZADNY)

    private suspend fun rozhodni(j: Jadro): KrokCertifikatu = when (j.stavKlice()) {
        StavKlice.CHYBI, StavKlice.BEZ_CERTIFIKATU -> KrokCertifikatu.VYZVA

        StavKlice.NEZJISTENO, StavKlice.NEPODPOROVANO -> KrokCertifikatu.VYZVA_NEZJISTENO

        StavKlice.POUZITELNY -> {
            spravce.zavritCertifikatKrok()
            KrokCertifikatu.ZADNY
        }
    }

    /** [Později] i po [Importovat certifikát]: výzva se už neukáže. */
    fun zavrit() = spravce.zavritCertifikatKrok()
}
