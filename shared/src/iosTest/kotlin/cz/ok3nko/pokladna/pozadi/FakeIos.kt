package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.RezimDb
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.fronta.HromadnyZasah
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration

internal val PG = EetEnvironment.PLAYGROUND
internal val PROD = EetEnvironment.PRODUKCE
internal val DB_PG = PovolenaDb(PG, RezimDb.PLNY)
internal val DB_PROD = PovolenaDb(PROD, RezimDb.PLNY)

/** Stav fronty po přepočtu: [cekajici] čekajících, nejstarší `dat_trzby` [nejstarsi]. */
internal fun stavFronty(cekajici: Int = 1, nejstarsi: Long? = null, blokace: Set<Blokace> = emptySet()): StavFronty =
    StavFronty.POCATECNI.copy(
        cekajici = cekajici,
        nejstarsiCeka = nejstarsi ?: if (cekajici > 0) 1_000L else null,
        blokace = blokace,
        prepocteno = true,
    )

/** Záznam volání [PlanovacUlohIos]. */
internal class ZaznamUloh : PlanovacUlohIos {
    val odeslano = mutableListOf<Pair<DruhUlohy, Long>>()
    var zruseno = 0
    var vysledek = true

    override fun odesli(druh: DruhUlohy, zaS: Long): Boolean {
        odeslano += druh to zaS
        return vysledek
    }

    override fun zrusVse() {
        zruseno++
    }
}

/** Záznam volání [OznameniEvidenceIos]. */
internal class ZaznamOznameni : OznameniEvidenceIos {
    sealed interface Volani {
        data class Naplanuj(val p: EetEnvironment, val druh: DruhOznameni, val zaS: Long) : Volani

        data class Zrus(val p: EetEnvironment, val druh: DruhOznameni) : Volani
    }

    val volani = mutableListOf<Volani>()

    /** Termíny zadaných oznámení (s od epochy) v pořadí [Volani.Naplanuj]. */
    val terminy = mutableListOf<Long>()

    /** Brána [pockejNaZadane]: dokud ji test nedokončí, oznámení „se zadávají“; `null` = hned. */
    var brana: CompletableDeferred<Unit>? = null
    var pockano = 0

    override fun naplanuj(p: EetEnvironment, druh: DruhOznameni, zaS: Long, terminS: Long) {
        volani += Volani.Naplanuj(p, druh, zaS)
        terminy += terminS
    }

    override fun zrus(p: EetEnvironment, druh: DruhOznameni) {
        volani += Volani.Zrus(p, druh)
    }

    override suspend fun pockejNaZadane() {
        brana?.await()
        pockano++
    }

    fun naplanovano(druh: DruhOznameni) = volani.filterIsInstance<Volani.Naplanuj>().filter { it.druh == druh }

    fun zrusene(druh: DruhOznameni) = volani.filterIsInstance<Volani.Zrus>().filter { it.druh == druh }
}

/** Falešný zdroj událostí aplikace: testy vyvolávají události ručně. */
internal class FakeZdrojAplikace : ZdrojStavuAplikace {
    private val posluchaci = mutableListOf<PosluchacAplikace>()

    override fun pripoj(posluchac: PosluchacAplikace): () -> Unit {
        posluchaci += posluchac
        return { posluchaci -= posluchac }
    }

    fun aktivace(chranenaData: Boolean = true) = posluchaci.toList().forEach { it.poAktivaci(chranenaData) }

    fun deaktivace() = posluchaci.toList().forEach { it.predDeaktivaci() }

    fun naPozadi() = posluchaci.toList().forEach { it.poOdchoduNaPozadi() }

    fun chranenaData() = posluchaci.toList().forEach { it.poZpristupneniChranenychDat() }

    val pocet: Int get() = posluchaci.size
}

/**
 * Falešná fronta: dávka čeká na [brana], dokud ji test nedokončí; zrušení volajícího se zaznamená. [stavPoPrepoctu]
 * = stav, který přinese až přepočet po dávce (`aktualniStav`): [stav] se do té doby nemění (asynchronní přepočet
 * v `core`, O1).
 */
internal class FakeFronta(stav: StavFronty = stavFronty()) : EetFronta {
    override val stav: MutableStateFlow<StavFronty> = MutableStateFlow(stav)
    val volani = mutableListOf<Pair<Spoustec, Duration?>>()
    var brana: CompletableDeferred<VysledekDavky>? = null
    var vysledek: VysledekDavky = VysledekDavky.Hotovo
    var vyjimka: Throwable? = null
    var zrusenaDavka = false
    var bezi = false
    var stavPoPrepoctu: StavFronty? = null
    var aktualnich = 0

    override suspend fun aktualniStav(): StavFronty {
        aktualnich++
        stavPoPrepoctu?.let { stav.value = it }
        return stav.value
    }

    /** Akce během dávky (např. plán, který zadá `core`). */
    var priZpracuj: (() -> Unit)? = null

    override suspend fun zpracuj(spoustec: Spoustec, limit: Duration?): VysledekDavky {
        volani += spoustec to limit
        priZpracuj?.invoke()
        vyjimka?.let { throw it }
        val b = brana ?: return vysledek
        bezi = true
        try {
            return b.await()
        } catch (e: CancellationException) {
            zrusenaDavka = true
            throw e
        } finally {
            bezi = false
        }
    }

    override fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby> = emptyFlow()

    override suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek = error("nepoužito")

    override suspend fun znovuZaraditVse(): HromadnyZasah = error("nepoužito")

    override suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek = error("nepoužito")
}

/** Falešný kontext úlohy: [otevreni] určuje výsledek otevření DB, [otevrena] počítá volání. */
internal class FakeKontext(
    override val planovac: PlanovacBgTask,
    private val db: PovolenaDb? = DB_PG,
    var otevreni: suspend () -> OtevreniProUlohu = { OtevreniProUlohu.Trvale },
) : KontextUlohy {
    var otevrena = 0

    override fun jedinaPlna(): PovolenaDb? = db

    override suspend fun otevri(db: PovolenaDb): OtevreniProUlohu {
        otevrena++
        return otevreni()
    }
}

/** Dokončení úlohy se záznamem hodnot `setTaskCompleted`. */
internal class FakeDokonceni {
    val konce = mutableListOf<Boolean>()
    val uloha = DokonceniUlohy { konce += it }
}
