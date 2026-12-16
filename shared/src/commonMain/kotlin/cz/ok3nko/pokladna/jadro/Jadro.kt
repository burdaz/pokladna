package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.KonfiguracePokladny
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.konfigurace.SpravaCertifikatu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavRelace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Tržba vzniklá prodejem (docs/33 kap. 3.3). `NovaTrzba` z `core` má interní konstruktor, proto UI pracuje s touto
 * kopií (testy `shared` ji umí vyrobit); převod dělá jen [JadroCore].
 */
data class HotovaTrzba(
    val id: TrzbaId,
    val poradCis: String,
    val datTrzby: Long,
    val varovani: List<VarovaniProdeje> = emptyList(),
)

/** Výřez `ProdejService`, který UI v 4c-1 používá (docs/33 kap. 3.1). */
interface ProdejPristup {
    suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere): ProdejVysledek<HotovaTrzba>

    suspend fun posledniTrzba(): ProdejVysledek<HotovaTrzba?>
}

/**
 * Tenká fasáda nad `PokladnaCore` (docs/33 kap. 3.1): jen to, co UI čte, a kvůli testům ViewModelů se dá nahradit
 * fake. Žádná logika.
 */
interface Jadro {
    val prodej: ProdejPristup
    val predvolby: PredvolbyPristup
    val konfigurace: KonfiguracePokladny
    val fronta: EetFronta
    val cas: StateFlow<StavCasu>
    val zdravi: StateFlow<ZdraviDb>
    val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>
    val upozorneni: StateFlow<List<UpozorneniPriOtevreni>>
    val certifikaty: SpravaCertifikatu

    /** Přečte uloženou pokladnu (`konfigurace.pokladna()`). */
    suspend fun pokladna(): CtenaPokladna

    fun prepocitejCas()

    fun potvrd(u: UpozorneniPriOtevreni)
}

/** [Jadro] nad skutečným `PokladnaCore`. */
class JadroCore(private val core: PokladnaCore, klice: SpravaKlicu) : Jadro {
    override val prodej: ProdejPristup = object : ProdejPristup {
        override suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere) =
            core.prodej.prodejHotove(polozky, celkem).mapuj { it.naHotovou() }

        override suspend fun posledniTrzba() = core.prodej.posledniTrzba().mapuj { it?.naHotovou() }
    }
    override val predvolby: PredvolbyPristup = PredvolbyPristupCore(core.predvolby)
    override val konfigurace: KonfiguracePokladny get() = core.konfigurace
    override val fronta: EetFronta get() = core.fronta
    override val cas: StateFlow<StavCasu> get() = core.cas
    override val zdravi: StateFlow<ZdraviDb> get() = core.zdravi
    override val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?> get() = core.rozhodnutiZarizeni
    override val upozorneni: StateFlow<List<UpozorneniPriOtevreni>> get() = core.upozorneni
    override val certifikaty: SpravaCertifikatu = core.spravaCertifikatu(klice)

    override suspend fun pokladna(): CtenaPokladna = when (val p = core.konfigurace.pokladna()) {
        is ProdejVysledek.Ok -> p.hodnota?.let {
            CtenaPokladna.Existuje(UdajePokladny(it.eicPopl, it.idJednotky, it.idPokl, it.mezniDobaMs))
        } ?: CtenaPokladna.Zadna

        else -> CtenaPokladna.Nedostupna
    }

    override fun prepocitejCas() = core.prepocitejCas()

    override fun potvrd(u: UpozorneniPriOtevreni) = core.potvrd(u)
}

private fun NovaTrzba.naHotovou() = HotovaTrzba(id, poradCis, datTrzby, varovani)

@Suppress("UNCHECKED_CAST") // každá jiná větev než Ok je ProdejVysledek<Nothing>
private inline fun <T, R> ProdejVysledek<T>.mapuj(f: (T) -> R): ProdejVysledek<R> = when (this) {
    is ProdejVysledek.Ok -> ProdejVysledek.Ok(f(hodnota))
    else -> this as ProdejVysledek<R>
}

/** Stav evidence z pohledu UI; obdoba `StavRelace` s [Jadro] místo `PokladnaCore` (testovatelné). */
sealed interface StavJadra {
    data object Neotevreno : StavJadra

    data object Otevira : StavJadra

    class Otevreno(val jadro: Jadro) : StavJadra

    class Chyba(val vysledek: OtevreniVysledek) : StavJadra
}

/** Jediný zdroj stavu evidence pro ViewModely; instanci [Jadro] je třeba brát vždy z aktuálního stavu. */
interface ZdrojJadra {
    val stav: StateFlow<StavJadra>
}

/** [ZdrojJadra] nad [RelacePokladny] (docs/33 kap. 3.1); [Jadro] se pro stejné `PokladnaCore` znovupoužije. */
class ZdrojJadraRelace(relace: RelacePokladny, private val klice: SpravaKlicu, scope: CoroutineScope) : ZdrojJadra {
    private var posledni: JadroCore? = null
    private var posledniCore: PokladnaCore? = null

    override val stav: StateFlow<StavJadra> =
        relace.stav.map { mapuj(it) }.stateIn(scope, SharingStarted.Eagerly, mapuj(relace.stav.value))

    private fun mapuj(s: StavRelace): StavJadra = when (s) {
        StavRelace.Neotevreno -> StavJadra.Neotevreno

        StavRelace.Otevira -> StavJadra.Otevira

        is StavRelace.Chyba -> StavJadra.Chyba(s.vysledek)

        is StavRelace.Otevreno -> StavJadra.Otevreno(
            posledni.takeIf { posledniCore === s.core } ?: JadroCore(s.core, klice).also {
                posledni = it
                posledniCore = s.core
            },
        )
    }
}

/** Přečtená konfigurace pokladny (`Pokladna` z `core` má interní konstruktor, UI pracuje s [UdajePokladny]). */
sealed interface CtenaPokladna {
    data object Zadna : CtenaPokladna

    data class Existuje(val udaje: UdajePokladny) : CtenaPokladna

    /** Chyba čtení (`DbNedostupna`, `Chyba`, …) ≠ prázdná DB. */
    data object Nedostupna : CtenaPokladna
}
