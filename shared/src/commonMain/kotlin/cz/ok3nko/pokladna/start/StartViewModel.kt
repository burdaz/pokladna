package cz.ok3nko.pokladna.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.prostredi.SestaveniInfo
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

/** Druh chyby evidence (docs/33 kap. 2.1); UI skládá větu z resources. */
enum class DruhChybyEvidence {
    NEDOSTUPNA_DO_ODEMCENI,
    POSKOZENA,
    CHYBA_IO,
    NOVEJSI_SCHEMA,
    MIGRACE_SELHALA,
    OBECNA,
}

/** Kam Start vede (docs/33 kap. 1.2). */
sealed interface StartStav {
    data object Nacitam : StartStav

    /** PG: prázdná DB; PRODUKCE: DB ještě není (založí ji onboarding po potvrzení odpovědnosti, U10a). */
    data object Onboarding : StartStav

    data object Prodej : StartStav

    /** Chyba čtení pokladny (`DbNedostupna`/`Chyba`) není prázdná DB → žádný onboarding. */
    data object BlokaceDb : StartStav

    /** [kod] = číselný kód nebo jen typ chyby (bez cest); [odlozeniDokonceno] jen u `POSKOZENA`. */
    data class Evidence(val druh: DruhChybyEvidence, val kod: String?) : StartStav
}

/** ViewModel Startu: z `StavJadra` rozhodne, kam dál; `core` je autorita, UI jen směruje. */
@OptIn(ExperimentalCoroutinesApi::class)
class StartViewModel(zdroj: ZdrojJadra, sestaveni: SestaveniInfo) : ViewModel() {
    val stav: StateFlow<StartStav> = zdroj.stav.mapLatest { s ->
        when (s) {
            StavJadra.Neotevreno -> StartStav.Nacitam

            StavJadra.Otevira -> StartStav.Nacitam

            // jen PRODUKCE (`NEZAKLADAT` → `Chybi`); v PG by to byla chyba programu → fail-closed, ne onboarding
            StavJadra.ZadnaDb ->
                if (sestaveni.jeLadici) StartStav.Evidence(DruhChybyEvidence.OBECNA, "Chybi") else StartStav.Onboarding

            is StavJadra.Otevreno -> when (s.jadro.pokladna()) {
                CtenaPokladna.Zadna -> StartStav.Onboarding
                is CtenaPokladna.Existuje -> StartStav.Prodej
                CtenaPokladna.Nedostupna -> StartStav.BlokaceDb
            }

            is StavJadra.Chyba -> chyba(s.vysledek)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StartStav.Nacitam)

    private fun chyba(v: OtevreniVysledek): StartStav = when (v) {
        // `Ok` v `Chyba` nevzniká; pro úplnost obecná chyba
        is OtevreniVysledek.Ok -> StartStav.Evidence(DruhChybyEvidence.OBECNA, null)

        OtevreniVysledek.NedostupnaDoOdemceni -> StartStav.Evidence(DruhChybyEvidence.NEDOSTUPNA_DO_ODEMCENI, null)

        is OtevreniVysledek.Poskozena -> StartStav.Evidence(DruhChybyEvidence.POSKOZENA, null)

        is OtevreniVysledek.ChybaIo -> StartStav.Evidence(DruhChybyEvidence.CHYBA_IO, v.kod.toString())

        is OtevreniVysledek.NovejsiSchema -> StartStav.Evidence(DruhChybyEvidence.NOVEJSI_SCHEMA, null)

        is OtevreniVysledek.MigraceSelhala -> StartStav.Evidence(DruhChybyEvidence.MIGRACE_SELHALA, null)

        is OtevreniVysledek.Chybi -> StartStav.Evidence(DruhChybyEvidence.OBECNA, "Chybi")

        is OtevreniVysledek.NesouladProstredi -> StartStav.Evidence(DruhChybyEvidence.OBECNA, "NesouladProstredi")

        is OtevreniVysledek.NesouladRezimu -> StartStav.Evidence(DruhChybyEvidence.OBECNA, "NesouladRezimu")

        is OtevreniVysledek.NevhodnaPlatforma -> StartStav.Evidence(DruhChybyEvidence.OBECNA, "NevhodnaPlatforma")

        is OtevreniVysledek.SchemaNeodpovida -> StartStav.Evidence(DruhChybyEvidence.OBECNA, "SchemaNeodpovida")

        is OtevreniVysledek.NeocekavanaChyba -> StartStav.Evidence(DruhChybyEvidence.OBECNA, v.typ)
    }
}
