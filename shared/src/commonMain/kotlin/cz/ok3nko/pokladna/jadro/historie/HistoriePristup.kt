package cz.ok3nko.pokladna.jadro.historie

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

/**
 * Výřez `core` pro Historii, Detail a zařazení odmítnutých zpět (docs/36 kap. 2.3, 4.3; docs/38). Po merge C2 je
 * adaptér tenký: `seznam`, `detail`, `zmeny` = `PokladnaCore.historie`; `znovuZaradit`, `znovuZaraditVse`,
 * `uvolnitBlokaci` = `PokladnaCore.fronta`. Žádná logika, žádné SQL v `shared`.
 *
 * Předpoklady (docs/38): `zmeny` vydá hodnotu hned a pak při každé změně tržby, pokusu nebo auditu (UI po ní
 * znovu načte); `limit` 1–200; `znovuZaraditVse` nečeká na odeslání, `Ok` = zásah zapsán.
 */
interface HistoriePristup {
    val zmeny: Flow<Unit>

    suspend fun seznam(filtr: FiltrHistorie, kurzor: KurzorHistorie?, limit: Int): HistorieVysledek<StrankaHistorie>

    suspend fun detail(id: TrzbaId): HistorieVysledek<DetailTrzby>

    /** `ODMITNUTA` → `CEKA` + `RUCNE`; `Ok` = zásah zapsaný, ne odesláno. */
    suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek

    /** REQ 19; opakované odmítnutí (kód 2, 3, 7) může spustit blokaci `SYSTEMOVA`. */
    suspend fun znovuZaraditVse(): HromadnyZasah

    /** Globální zásah (v Historii jen `SYSTEMOVA` po hromadném zařazení). */
    suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek
}

/**
 * Dočasná implementace do napojení C2 (TODO C2): zásah `znovuZaradit` a `uvolnitBlokaci` jsou skutečné
 * (`EetFronta`), čtení historie vrací [HistorieVysledek.Nenapojeno], hromadné zařazení `Chyba`.
 */
class HistorieCoreDocasna(private val fronta: EetFronta) : HistoriePristup {
    override val zmeny: Flow<Unit> = emptyFlow()

    override suspend fun seznam(filtr: FiltrHistorie, kurzor: KurzorHistorie?, limit: Int) = HistorieVysledek.Nenapojeno

    override suspend fun detail(id: TrzbaId) = HistorieVysledek.Nenapojeno

    override suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek = fronta.znovuZaradit(id)

    override suspend fun znovuZaraditVse() = HromadnyZasah(0, ZasahVysledek.Chyba("Nenapojeno"))

    override suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek = fronta.uvolnitBlokaci(b)
}
