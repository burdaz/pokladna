package cz.ok3nko.pokladna.start

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.jadro.CtenaPokladna
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import cz.ok3nko.pokladna.pozadi.NEPOVOLENA_DB
import cz.ok3nko.pokladna.zkouska.SouboryProdukce
import cz.ok3nko.pokladna.zkouska.ostryProvozNeni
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

    /** DB prostředí tohoto sestavení není povolená (PRODUKCE v iOS release). */
    OSTRY_PROVOZ_NEDOSTUPNY,
}

/** Kam Start vede (docs/33 kap. 1.2). */
sealed interface StartStav {
    data object Nacitam : StartStav

    /** PG: prázdná DB; PRODUKCE: DB ještě není (založí ji onboarding po potvrzení odpovědnosti, U10a). */
    data object Onboarding : StartStav

    data object Prodej : StartStav

    /** Chyba čtení pokladny (`DbNedostupna`/`Chyba`) není prázdná DB → žádný onboarding. */
    data object BlokaceDb : StartStav

    /**
     * Tato verze ostrý provoz nemá a v telefonu po něm nic není (iPhone, docs/56 kap. 6.1): jen vyzkoušet. Zbylé
     * produkční soubory jsou dál [Evidence], mohou v nich být neodeslané tržby.
     */
    data object JenZkouska : StartStav

    /** [kod] = číselný kód nebo jen typ chyby (bez cest); [odlozeniDokonceno] jen u `POSKOZENA`. */
    data class Evidence(val druh: DruhChybyEvidence, val kod: String?) : StartStav
}

/** ViewModel Startu: z `StavJadra` rozhodne, kam dál; `core` je autorita, UI jen směruje. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class StartViewModel(private val zdroj: ZdrojJadra, private val soubory: SouboryProdukce) : ViewModel() {
    val stav: StateFlow<StartStav> = zdroj.stav.mapLatest { s ->
        when (s) {
            StavJadra.Neotevreno -> StartStav.Nacitam

            StavJadra.Otevira -> StartStav.Nacitam

            // vzniká jen v PRODUKCI (`RelaceDb`: `NEZAKLADAT` → `Chybi`); v PG je `Chybi` karta Evidence neběží
            is StavJadra.ZadnaDb -> StartStav.Onboarding

            is StavJadra.Otevreno -> when (s.jadro.pokladna()) {
                CtenaPokladna.Zadna -> StartStav.Onboarding
                is CtenaPokladna.Existuje -> StartStav.Prodej
                CtenaPokladna.Nedostupna -> StartStav.BlokaceDb
            }

            is StavJadra.Chyba -> if (s.ostryProvozNeni(soubory)) StartStav.JenZkouska else chyba(s.vysledek)
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, StartStav.Nacitam)

    /**
     * Čerstvé čtení, jestli pokladna už existuje: [stav] se přepočítá jen při změně DB, ne když pokladnu založí
     * nastavení na obrazovkách nad tou, která si ViewModel drží.
     */
    suspend fun pokladnaExistuje(): Boolean =
        (zdroj.stav.value as? StavJadra.Otevreno)?.jadro?.pokladna() is CtenaPokladna.Existuje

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

        // prostředí buildu není povolené (např. PRODUKCE v iOS release): trvalá karta, ne věčné „Načítám…“
        is OtevreniVysledek.NeocekavanaChyba ->
            if (v.typ == NEPOVOLENA_DB) {
                StartStav.Evidence(DruhChybyEvidence.OSTRY_PROVOZ_NEDOSTUPNY, null)
            } else {
                StartStav.Evidence(DruhChybyEvidence.OBECNA, v.typ)
            }
    }
}
