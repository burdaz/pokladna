package cz.ok3nko.pokladna.jadro

import cz.ok3nko.eet.certifikat.VarovaniCertifikatu
import cz.ok3nko.eet.crypto.NactenyP12
import cz.ok3nko.pokladna.core.KonfiguracePokladny
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.konfigurace.ImportVysledek
import cz.ok3nko.pokladna.core.konfigurace.InfoCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.SpravaCertifikatu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.core.prodej.NazvyDoplnku
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.predvolby.Predvolba
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

fun hotova(id: Long = 1, poradCis: String = "2710000001") = HotovaTrzba(TrzbaId(id), poradCis, 1_800_000_000L)

fun polozka(kc: Long = 100) = NovaPolozka("Zboží", 1_000, Halere(kc * 100), Halere(kc * 100))

class FakeProdej : ProdejPristup {
    var posledni: ProdejVysledek<HotovaTrzba?> = ProdejVysledek.Ok(null)
    var prodej: ProdejVysledek<HotovaTrzba> = ProdejVysledek.Ok(hotova(1))
    var pocetProdeju = 0
    var pocetCteni = 0
    var soucasne = 0
    var maxSoucasne = 0

    /** Je-li nastaveno, `prodejHotove` čeká na dokončení. */
    var brana: CompletableDeferred<Unit>? = null

    /** Změna `posledni` po prodeji (simulace commitu před výjimkou/chybou). */
    var posledniPoProdeji: ProdejVysledek<HotovaTrzba?>? = null
    var vyjimkaPriCteni: Exception? = null
    var vyjimkaPriProdeji: Throwable? = null

    /** Položky posledního volání `prodejHotove`. */
    var poslednePolozky: List<NovaPolozka> = emptyList()

    override suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere): ProdejVysledek<HotovaTrzba> {
        poslednePolozky = polozky
        pocetProdeju++
        soucasne++
        maxSoucasne = maxOf(maxSoucasne, soucasne)
        try {
            brana?.await()
            vyjimkaPriProdeji?.let { throw it }
            posledniPoProdeji?.let { posledni = it }
            return prodej
        } finally {
            soucasne--
        }
    }

    override suspend fun posledniTrzba(): ProdejVysledek<HotovaTrzba?> {
        pocetCteni++
        vyjimkaPriCteni?.let { throw it }
        return posledni
    }
}

class FakeFronta(pocatek: StavFronty = StavFronty.POCATECNI) : EetFronta {
    val stavFlow = MutableStateFlow(pocatek)
    override val stav: StateFlow<StavFronty> = stavFlow.asStateFlow()
    val trzby = HashMap<Long, MutableStateFlow<StavEetTrzby>>()
    val zpracuj = mutableListOf<Spoustec>()
    val uvolnene = mutableListOf<Blokace>()
    var vysledekDavky: VysledekDavky = VysledekDavky.Hotovo
    var vysledekZasahu: ZasahVysledek = ZasahVysledek.Ok

    fun trzba(id: Long): MutableStateFlow<StavEetTrzby> = trzby.getOrPut(id) {
        MutableStateFlow(StavEetTrzby.Neexistuje)
    }

    val vlastni = HashMap<Long, Flow<StavEetTrzby>>()

    override fun stavTrzby(id: TrzbaId): Flow<StavEetTrzby> = vlastni[id.hodnota] ?: trzba(id.hodnota).map { it }

    override suspend fun zpracuj(spoustec: Spoustec, limit: kotlin.time.Duration?): VysledekDavky {
        zpracuj += spoustec
        return vysledekDavky
    }

    override suspend fun znovuZaradit(id: TrzbaId): ZasahVysledek = ZasahVysledek.NeniCo

    override suspend fun uvolnitBlokaci(b: Blokace): ZasahVysledek {
        uvolnene += b
        return vysledekZasahu
    }
}

class FakeKonfigurace : KonfiguracePokladny {
    var zalozVysledek: ZmenaZVysledek = ZmenaZVysledek.Zmeneno(true)
    var upravVysledek: ZmenaZVysledek = ZmenaZVysledek.Zmeneno(true)
    val zalozeno = mutableListOf<Pair<UdajePokladny, Set<VarovaniUdaju>>>()
    val upraveno = mutableListOf<Pair<UdajePokladny, Set<VarovaniUdaju>>>()

    override suspend fun pokladna() = ProdejVysledek.Ok(null)

    override suspend fun zalozPokladnu(
        volba: VolbaZVysledek.Volba?,
        udaje: UdajePokladny,
        z: Int,
        onboarding: OdpovediOnboardingu,
        potvrzenaVarovani: Set<VarovaniUdaju>,
    ): ZmenaZVysledek {
        zalozeno += udaje to potvrzenaVarovani
        return zalozVysledek
    }

    override suspend fun upravPokladnu(udaje: UdajePokladny, potvrzenaVarovani: Set<VarovaniUdaju>): ZmenaZVysledek {
        upraveno += udaje to potvrzenaVarovani
        return upravVysledek
    }
}

class FakeCertifikaty : SpravaCertifikatu {
    var aktivniInfo: InfoCertifikatu? = null
    var vysledky = ArrayDeque<ImportVysledek>()
    val importy = mutableListOf<Set<VarovaniCertifikatu>>()

    override suspend fun importuj(p12: NactenyP12, potvrzena: Set<VarovaniCertifikatu>): ImportVysledek {
        importy += potvrzena
        return vysledky.removeFirstOrNull()
            ?: ImportVysledek.Aktivovan(1, cz.ok3nko.pokladna.core.konfigurace.ZmenaCertifikatu.NOVY, emptySet())
    }

    override suspend fun aktivni(): ProdejVysledek<InfoCertifikatu?> = ProdejVysledek.Ok(aktivniInfo)
}

/**
 * Fake předvoleb v paměti, sladěný s `PredvolbyDb`: limit 200 aktivních (`PrilisMnoho` při přidání i obnovení
 * archivované), název ořezaný 1–100 znaků bez řídicích znaků a bez vyhrazených názvů doplňku, cena 1 až 9 999 999 999
 * haléřů, `obnov` aktivní předvolby ji nechá na místě, archivovaná jde na konec aktivních.
 */
@Suppress("ReturnCount") // fake: předčasné návraty = vynucený výsledek, neplatný vstup, neexistuje
class FakePredvolby(vararg pocatek: PredvolbaRadek) : PredvolbyPristup {
    private val radky = MutableStateFlow(pocatek.toList())
    private var dalsiId = (pocatek.maxOfOrNull { it.id } ?: 0L) + 1

    /** Je-li nastaveno, každá operace (i čtení `vsechny`) vrátí tento výsledek a nic nezmění. */
    var vynucenyVysledek: PredvolbyVysledek<Nothing>? = null
    val volaniSerad = mutableListOf<List<Long>>()
    var pocetCteni = 0

    /** Je-li nastaveno, `serad` / `vsechny` před provedením suspenduje, dokud se nedokončí (test souběhu). */
    var branaSerad: CompletableDeferred<Unit>? = null
    var branaCteni: CompletableDeferred<Unit>? = null

    /** Totéž pro `pridej` a `uprav`. */
    var branaZapis: CompletableDeferred<Unit>? = null

    /** Je-li `true`, další změna seznamu shodí tok `aktivni` výjimkou (selhání čtení). */
    var chybaCteniAktivnich = false

    override val aktivni: Flow<List<Predvolba>> = radky.map { r ->
        check(!chybaCteniAktivnich) { "čtení selhalo" }
        r.filter { it.aktivni }.map { Predvolba(it.id, it.nazev, it.cena) }
    }

    private fun serazene() = radky.value.filter { it.aktivni } + radky.value.filter { !it.aktivni }

    override suspend fun vsechny(): PredvolbyVysledek<List<PredvolbaRadek>> {
        pocetCteni++
        branaCteni?.await()
        vynucenyVysledek?.let { return it }
        return PredvolbyVysledek.Ok(serazene())
    }

    private fun nazevOk(nazev: String): Boolean {
        val t = nazev.trim()
        return t.length in 1..MAX_NAZEV && t.none { it.isISOControl() } && !NazvyDoplnku.jeDoplnek(t)
    }

    private fun neplatne(nazev: String, cena: Halere): PredvolbyVysledek.NeplatnyVstup? {
        val pole = buildList {
            if (!nazevOk(nazev)) add("nazev")
            if (cena.hodnota !in 1..MAX_CENA) add("cena")
        }
        return if (pole.isEmpty()) null else PredvolbyVysledek.NeplatnyVstup(pole)
    }

    private fun pocetAktivnich() = radky.value.count { it.aktivni }

    override suspend fun pridej(nazev: String, cena: Halere): PredvolbyVysledek<Unit> {
        branaZapis?.await()
        vynucenyVysledek?.let { return it }
        neplatne(nazev, cena)?.let { return it }
        if (pocetAktivnich() >= LIMIT_AKTIVNICH) return PredvolbyVysledek.PrilisMnoho
        radky.value = radky.value + PredvolbaRadek(dalsiId++, nazev.trim(), cena, true)
        return PredvolbyVysledek.Ok(Unit)
    }

    override suspend fun uprav(id: Long, nazev: String, cena: Halere): PredvolbyVysledek<Unit> {
        branaZapis?.await()
        vynucenyVysledek?.let { return it }
        neplatne(nazev, cena)?.let { return it }
        if (radky.value.none { it.id == id && it.aktivni }) return PredvolbyVysledek.Neexistuje
        radky.value = radky.value.map { if (it.id == id) it.copy(nazev = nazev.trim(), cena = cena) else it }
        return PredvolbyVysledek.Ok(Unit)
    }

    override suspend fun archivuj(id: Long): PredvolbyVysledek<Unit> {
        vynucenyVysledek?.let { return it }
        if (radky.value.none { it.id == id }) return PredvolbyVysledek.Neexistuje
        radky.value = radky.value.map { if (it.id == id) it.copy(aktivni = false) else it }
        return PredvolbyVysledek.Ok(Unit)
    }

    override suspend fun obnov(id: Long): PredvolbyVysledek<Unit> {
        vynucenyVysledek?.let { return it }
        val r = radky.value.firstOrNull { it.id == id } ?: return PredvolbyVysledek.Neexistuje
        if (r.aktivni) return PredvolbyVysledek.Ok(Unit)
        if (pocetAktivnich() >= LIMIT_AKTIVNICH) return PredvolbyVysledek.PrilisMnoho
        // obnovená jde na konec aktivních
        val ostatni = radky.value.filter { it.id != id }
        radky.value = ostatni.filter { it.aktivni } + r.copy(aktivni = true) + ostatni.filter { !it.aktivni }
        return PredvolbyVysledek.Ok(Unit)
    }

    override suspend fun serad(poradi: List<Long>): PredvolbyVysledek<Unit> {
        volaniSerad += poradi
        branaSerad?.await()
        vynucenyVysledek?.let { return it }
        val aktivni = radky.value.filter { it.aktivni }
        if (poradi.toSet().size != poradi.size || poradi.any { id -> aktivni.none { it.id == id } }) {
            return PredvolbyVysledek.NeplatnyVstup(listOf("poradi"))
        }
        val nove = poradi.map { id -> aktivni.first { it.id == id } } + aktivni.filter { it.id !in poradi }
        radky.value = nove + radky.value.filter { !it.aktivni }
        return PredvolbyVysledek.Ok(Unit)
    }

    private companion object {
        const val LIMIT_AKTIVNICH = 200
        const val MAX_NAZEV = 100
        const val MAX_CENA = 9_999_999_999L
    }
}

class FakeJadro(
    override val prodej: FakeProdej = FakeProdej(),
    override val predvolby: FakePredvolby = FakePredvolby(),
    override val konfigurace: FakeKonfigurace = FakeKonfigurace(),
    override val fronta: FakeFronta = FakeFronta(),
    override val certifikaty: FakeCertifikaty = FakeCertifikaty(),
) : Jadro {
    val casFlow = MutableStateFlow(StavCasu.NEOVERENO)
    val zdraviFlow = MutableStateFlow(ZdraviDb.OK)
    val rozhodnutiFlow = MutableStateFlow<RozhodnutiZarizeni?>(null)
    val upozorneniFlow = MutableStateFlow<List<UpozorneniPriOtevreni>>(emptyList())
    var cteniPokladny: CtenaPokladna = CtenaPokladna.Existuje(UdajePokladny("CZ12345678", 1, "MOBIL-ABCD", 2_000))
    var pocetPrepoctuCasu = 0
    val potvrzena = mutableListOf<UpozorneniPriOtevreni>()

    override val cas: StateFlow<StavCasu> = casFlow.asStateFlow()
    override val zdravi: StateFlow<ZdraviDb> = zdraviFlow.asStateFlow()
    override val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?> = rozhodnutiFlow.asStateFlow()
    override val upozorneni: StateFlow<List<UpozorneniPriOtevreni>> = upozorneniFlow.asStateFlow()

    override suspend fun pokladna(): CtenaPokladna = cteniPokladny

    override fun prepocitejCas() {
        pocetPrepoctuCasu++
    }

    override fun potvrd(u: UpozorneniPriOtevreni) {
        potvrzena += u
    }
}

class FakeZdroj(pocatek: StavJadra = StavJadra.Neotevreno) : ZdrojJadra {
    val stavFlow = MutableStateFlow(pocatek)
    override val stav: StateFlow<StavJadra> = stavFlow.asStateFlow()

    constructor(jadro: Jadro) : this(StavJadra.Otevreno(jadro))
}
