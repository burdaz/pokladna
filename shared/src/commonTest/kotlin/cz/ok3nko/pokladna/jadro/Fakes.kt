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
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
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

    override suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere): ProdejVysledek<HotovaTrzba> {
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

class FakeJadro(
    override val prodej: FakeProdej = FakeProdej(),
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
