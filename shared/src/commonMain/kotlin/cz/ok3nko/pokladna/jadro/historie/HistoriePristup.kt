package cz.ok3nko.pokladna.jadro.historie

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.fronta.HromadnyZasah
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.FiltrHistorie
import cz.ok3nko.pokladna.core.historie.Historie
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.historie.KurzorHistorie
import cz.ok3nko.pokladna.core.historie.StrankaHistorie
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.flow.Flow

/**
 * Výřez `core` pro Historii, Detail a zařazení odmítnutých zpět (docs/36 kap. 2.3, 4.3; docs/38): `seznam`, `detail` a
 * `zmeny` jsou `PokladnaCore.historie`; `znovuZaradit`, `znovuZaraditVse` a `uvolnitBlokaci` jsou
 * `PokladnaCore.fronta`.
 * Žádná logika, žádné SQL v `shared`.
 *
 * [zmeny] vydá hodnotu hned a pak při každé změně tržby, pokusu nebo auditu (UI po ní znovu načte); po zavření DB
 * **skončí** – ViewModely se po znovuotevření přihlásí k toku nové instance [cz.ok3nko.pokladna.jadro.Jadro].
 */
interface HistoriePristup {
    val zmeny: Flow<Unit>

    suspend fun seznam(filtr: FiltrHistorie, kurzor: KurzorHistorie?, limit: Int): HistorieVysledek<StrankaHistorie>

    suspend fun detail(id: TrzbaId): HistorieVysledek<DetailTrzby>

    /** `ODMITNUTA` → `CEKA` + `RUCNE`; `Ok` = zásah zapsaný, ne odesláno. */
    suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek

    /** REQ 19; opakované odmítnutí (kód 2, 3, 7) může spustit blokaci `SYSTEMOVA`. `pocet` je skutečný i po `Chyba`. */
    suspend fun znovuZaraditVse(): HromadnyZasah

    /** Globální zásah (v Historii jen `SYSTEMOVA` po hromadném zařazení). */
    suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek
}

/** [HistoriePristup] nad `core`: jen předává volání (čtení do [Historie], zásahy do [EetFronta]). */
class HistorieCore(private val historie: Historie, private val fronta: EetFronta) : HistoriePristup {
    override val zmeny: Flow<Unit> get() = historie.zmeny

    override suspend fun seznam(filtr: FiltrHistorie, kurzor: KurzorHistorie?, limit: Int) =
        historie.seznam(filtr, kurzor, limit)

    override suspend fun detail(id: TrzbaId) = historie.detail(id)

    override suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek = fronta.znovuZaradit(id)

    override suspend fun znovuZaraditVse(): HromadnyZasah = fronta.znovuZaraditVse()

    override suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek = fronta.uvolnitBlokaci(b)
}
