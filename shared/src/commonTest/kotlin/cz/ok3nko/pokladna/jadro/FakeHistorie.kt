@file:OptIn(JenProTesty::class)

package cz.ok3nko.pokladna.jadro

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.HromadnyZasah
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.historie.DetailTrzby
import cz.ok3nko.pokladna.core.historie.FiltrHistorie
import cz.ok3nko.pokladna.core.historie.FiltrStavu
import cz.ok3nko.pokladna.core.historie.HistorieVysledek
import cz.ok3nko.pokladna.core.historie.KurzorHistorie
import cz.ok3nko.pokladna.core.historie.RadekHistorie
import cz.ok3nko.pokladna.core.historie.StrankaHistorie
import cz.ok3nko.pokladna.core.historie.ZpusobPlatby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.testovani.JenProTesty
import cz.ok3nko.pokladna.core.testovani.TestovaciTovarny
import cz.ok3nko.pokladna.jadro.historie.HistoriePristup
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch

fun radek(
    id: Long,
    cas: Long = 1_800_000_000L + id,
    celkem: Long = 10_000,
    typ: TypTrzby = TypTrzby.PRODEJ,
    stav: StavEet = StavEet.POTVRZENA,
    lhuta: Lhuta? = null,
) = RadekHistorie(
    id = TrzbaId(id),
    poradCis = "26100" + id.toString().padStart(5, '0'),
    cas = cas,
    celkem = Halere(if (typ == TypTrzby.STORNO) -celkem else celkem),
    typ = typ,
    hotove = Halere(celkem),
    bezhotovostne = Halere(0),
    zpusob = ZpusobPlatby.HOTOVE,
    stavEet = stav,
    bezVazby = false,
    lhuta = lhuta,
    vBudoucnosti = false,
)

fun detail(
    r: RadekHistorie,
    eet: StavEetTrzby = StavEetTrzby.Odmitnuta(7, null, Lhuta.OK),
    zbytek: Halere? = r.celkem,
) = DetailTrzby(
    radek = r,
    prostredi = EetEnvironment.PLAYGROUND,
    polozky = emptyList(),
    zbytekKStornu = zbytek,
    storna = emptyList(),
    puvodni = null,
    duvodBezVazby = null,
    puvodniPoradCis = null,
    stavEet = eet,
    pokusy = emptyList(),
)

/** Historie v paměti: řazení `(cas, id)` DESC, filtry, keyset kurzor; výsledky jdou přepsat. */
class FakeHistorie(private val fronta: FakeFronta = FakeFronta()) : HistoriePristup {
    val radky = mutableListOf<RadekHistorie>()
    val detaily = HashMap<Long, DetailTrzby>()

    /** Vynucený výsledek (chyba čtení); `null` = čte z [radky]. */
    var vynucenySeznam: HistorieVysledek<StrankaHistorie>? = null
    var vynucenyDetail: HistorieVysledek<DetailTrzby>? = null
    val seznamVolani = mutableListOf<Triple<FiltrHistorie, KurzorHistorie?, Int>>()
    var pocetDetailu = 0

    /** Brána podle filtru: `seznam` s tímto filtrem po zaznamenání volání čeká (test: výsledek patří starému čipu). */
    val branySeznamu = HashMap<FiltrHistorie, CompletableDeferred<Unit>>()

    val zmenyFlow = MutableSharedFlow<Unit>(replay = 0, extraBufferCapacity = 8)
    private val zmenyKonec = CompletableDeferred<Unit>()

    /** Tok [zmeny] skončí jako po zavření DB v `core` (`ZdraviDb.ZAVRENA`). */
    fun zavriZmeny() {
        zmenyKonec.complete(Unit)
    }

    /** Jako `core`: první hodnota hned, pak při každé změně; po [zavriZmeny] skončí. */
    override val zmeny: Flow<Unit> = channelFlow {
        send(Unit)
        val sber = launch { zmenyFlow.collect { send(it) } }
        zmenyKonec.await()
        sber.cancel()
    }

    /** Kurzory vydané fake (`KurzorHistorie` je v `core` neprůhledný): `(cas, id)` posledního řádku stránky. */
    private val kurzory = HashMap<KurzorHistorie, Pair<Long, Long>>()

    override suspend fun seznam(
        filtr: FiltrHistorie,
        kurzor: KurzorHistorie?,
        limit: Int,
    ): HistorieVysledek<StrankaHistorie> {
        seznamVolani += Triple(filtr, kurzor, limit)
        branySeznamu[filtr]?.await()
        vynucenySeznam?.let { return it }
        val pozice = kurzor?.let { kurzory[it] }
        val serazene = radky
            .filter { shoduje(filtr, it) }
            .sortedWith(compareByDescending<RadekHistorie> { it.cas }.thenByDescending { it.id.hodnota })
            .filter {
                pozice == null || it.cas < pozice.first || (it.cas == pozice.first && it.id.hodnota < pozice.second)
            }
        val stranka = serazene.take(limit)
        val dalsi = if (serazene.size > limit) {
            stranka.last().let { r ->
                TestovaciTovarny.kurzorHistorie(r.cas, r.id.hodnota).also { kurzory[it] = r.cas to r.id.hodnota }
            }
        } else {
            null
        }
        return HistorieVysledek.Ok(StrankaHistorie(stranka, dalsi))
    }

    private fun shoduje(f: FiltrHistorie, r: RadekHistorie): Boolean {
        val stav = when (f.stav) {
            FiltrStavu.VSE -> true
            FiltrStavu.CEKA -> r.stavEet == StavEet.CEKA
            FiltrStavu.ODMITNUTO -> r.stavEet == StavEet.ODMITNUTA
            FiltrStavu.PRIJATO -> r.stavEet == StavEet.POTVRZENA
        }
        return stav && (f.typ == null || f.typ == r.typ)
    }

    override suspend fun detail(id: TrzbaId): HistorieVysledek<DetailTrzby> {
        pocetDetailu++
        vynucenyDetail?.let { return it }
        return detaily[id.hodnota]?.let { HistorieVysledek.Ok(it) } ?: HistorieVysledek.NeniTrzba
    }

    override suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek = fronta.znovuZaradit(id)

    /** Výsledek hromadného zařazení; [poVse] simuluje následek (např. blokaci `SYSTEMOVA` ve frontě). */
    var vseVysledek = HromadnyZasah(0, ZasahVysledek.NeniCo)
    var poVse: (() -> Unit)? = null
    var pocetVse = 0

    /** Je-li nastaveno, `znovuZaraditVse` čeká na dokončení (test dvojího ťuku). */
    var branaVse: CompletableDeferred<Unit>? = null

    override suspend fun znovuZaraditVse(): HromadnyZasah {
        pocetVse++
        branaVse?.await()
        poVse?.invoke()
        return vseVysledek
    }

    override suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek = fronta.uvolnitBlokaci(b)
}
