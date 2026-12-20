package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.DuvodNeaktivity
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.fronta.HromadnyZasah
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.time.Duration

/**
 * Fronta zkušebního režimu (docs/45 kap. 3.3): **nic nečeká, nic se neodesílá, nic neblokuje**. UI ji bere místo
 * `core.fronta`, takže ve zkoušce nikdy neukáže „čeká“, „odesílá se“ ani lhůty R7; skutečná fronta `core` s tržbami
 * `CEKA` bez pokusu zůstává jen v DB (a bez certifikátu nikdy nic neodešle). Nemá žádný stav, jen konstanty.
 */
internal class ZkusebniFronta : EetFronta {
    /** Přepočtená prázdná fronta bez blokace (`prepocteno = true`, jinak by chip ukazoval „Zjišťuji stav…“). */
    override val stav: StateFlow<StavFronty> = MutableStateFlow(PRAZDNA)

    /** Nikdy nekončí (UI by po konci toku ukázalo „Načítám…“); stav tržby ve zkoušce nemá žádný význam. */
    override fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby> = MutableStateFlow(StavEetTrzby.Neexistuje)

    override suspend fun zpracuj(spoustec: Spoustec, limit: Duration?): VysledekDavky =
        VysledekDavky.Neaktivni(DuvodNeaktivity.JEN_OVERENI)

    override suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek = ZasahVysledek.NeniCo

    override suspend fun znovuZaraditVse(): HromadnyZasah = HromadnyZasah(0, ZasahVysledek.NeniCo)

    override suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek = ZasahVysledek.NeniCo

    companion object {
        val PRAZDNA = StavFronty(
            aktivni = AktivitaFronty.Necinna,
            cekajici = 0,
            odmitnute = 0,
            po24h = 0,
            po48h = 0,
            vBudoucnosti = 0,
            opakovana8 = 0,
            nejstarsiBezPok = null,
            blokace = emptySet(),
            podpisAutomatPo = null,
            posledniPrijeti = null,
            backoffDoMs = null,
            prepocteno = true,
        )
    }
}
