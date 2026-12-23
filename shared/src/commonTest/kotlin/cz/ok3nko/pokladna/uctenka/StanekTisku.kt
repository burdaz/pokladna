package cz.ok3nko.pokladna.uctenka

import androidx.lifecycle.ViewModelStore
import co.touchlab.kermit.LogWriter
import co.touchlab.kermit.Logger
import co.touchlab.kermit.Severity
import co.touchlab.kermit.StaticConfig
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.uctenka.DokladUctenky
import cz.ok3nko.pokladna.core.uctenka.EvidenceUctenek
import cz.ok3nko.pokladna.core.uctenka.KanalUctenky
import cz.ok3nko.pokladna.core.uctenka.PolozkaUctenky
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.UctenkyService
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.FakeJadro
import cz.ok3nko.pokladna.jadro.FakePdfUctenky
import cz.ok3nko.pokladna.jadro.FakeZdroj
import cz.ok3nko.pokladna.jadro.Jadro
import cz.ok3nko.pokladna.jadro.detail
import cz.ok3nko.pokladna.jadro.radek
import cz.ok3nko.pokladna.jadro.testTextyUctenky
import cz.ok3nko.pokladna.printing.CitelnyKreslic
import cz.ok3nko.pokladna.printing.DruhPripojeni
import cz.ok3nko.pokladna.printing.EscPos
import cz.ok3nko.pokladna.printing.FakePodminky
import cz.ok3nko.pokladna.printing.FakeSpojeni
import cz.ok3nko.pokladna.printing.FakeTransport
import cz.ok3nko.pokladna.printing.FakeUloziste
import cz.ok3nko.pokladna.printing.FakeZamek
import cz.ok3nko.pokladna.printing.ProfilTiskarny
import cz.ok3nko.pokladna.printing.RezimTisku
import cz.ok3nko.pokladna.printing.TEST_BLE_CIL
import cz.ok3nko.pokladna.printing.TiskPlatformy
import cz.ok3nko.pokladna.printing.TiskovaSluzba
import cz.ok3nko.pokladna.printing.VydavatelTiskuJadro
import cz.ok3nko.pokladna.printing.VysledekPripojeni
import cz.ok3nko.pokladna.printing.jakoBle
import cz.ok3nko.pokladna.printing.testProfilBle
import cz.ok3nko.pokladna.printing.testTextyStranky
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.testTimeSource

/**
 * Evidence vydání v paměti. Nad ní běží skutečný `UctenkyService`, takže KOPII, nouzové vydání i obsah účtenky
 * určuje `core`, ne test.
 */
class EvidenceVPameti(
    private val prostredi: EetEnvironment = EetEnvironment.PRODUKCE,
    private val prodejce: ProdejceUctenky = ProdejceUctenky("Stánek U Včely", null, "Medová 1", null, null),
    private val polozky: List<PolozkaUctenky> = listOf(
        PolozkaUctenky("Langoš", 1_000, Halere(CASTKA), Halere(CASTKA)),
    ),
    private val storno: Boolean = false,
) : EvidenceUctenek {
    private val zaznamy = mutableMapOf<Long, MutableList<KanalUctenky>>()
    private val popisy = mutableMapOf<Long, String?>()

    /** Další zápisy selžou (U17: nouzové vydání). */
    var zapisSelze = false

    /** Po úspěšném zápisu, než se výsledek vrátí. */
    var poZapisu: suspend (KanalUctenky) -> Unit = {}

    /** Po načtení, než se (už možná zastaralý) výsledek vrátí. */
    var poCteni: suspend () -> Unit = {}

    fun zaznamy(trzba: Long = 1): List<KanalUctenky> = zaznamy[trzba].orEmpty().toList()

    fun pocet(kanal: KanalUctenky, trzba: Long = 1) = zaznamy(trzba).count { it == kanal }

    @Suppress("ReturnCount") // selhání zápisu, chybějící popis, záznam
    override suspend fun zaznamenejVydani(
        trzba: TrzbaId,
        kanal: KanalUctenky,
        cas: Long,
        popis: String?,
    ): VysledekUctenky<Vydani> {
        if (zapisSelze) return VysledekUctenky.Chyba("DbChyba")
        val seznam = zaznamy.getOrPut(trzba.hodnota) { mutableListOf() }
        if (seznam.isEmpty()) {
            if (polozky.isEmpty() && popis == null) return VysledekUctenky.ChybiPopis
            popisy[trzba.hodnota] = popis.takeIf { polozky.isEmpty() }
        }
        val v = vydani(trzba)
        seznam += kanal
        poZapisu(kanal)
        return VysledekUctenky.Ok(v)
    }

    override suspend fun nacti(trzba: TrzbaId): VysledekUctenky<Vydani> {
        val v = vydani(trzba)
        poCteni()
        return VysledekUctenky.Ok(v)
    }

    private fun vydani(trzba: TrzbaId): Vydani {
        val castka = Halere(if (storno) -CASTKA else CASTKA)
        return Vydani(
            poradi = zaznamy(trzba.hodnota).size + 1,
            jeKopie = zaznamy(trzba.hodnota).any { it.zakladaKopii },
            doklad = DokladUctenky(
                trzbaId = trzba,
                typ = if (storno) TypTrzby.STORNO else TypTrzby.PRODEJ,
                prostredi = prostredi,
                poradCis = "271000000" + trzba.hodnota,
                datTrzby = 1_799_332_320,
                celkem = castka,
                hotove = castka,
                qr = Halere(0),
                eicPopl = EIC,
                idJednotky = 11,
                idPokl = "MOBIL-K7M3",
                stavEet = if (prostredi == EetEnvironment.PRODUKCE) StavEet.POTVRZENA else StavEet.CEKA,
                pok = POK.takeIf { prostredi == EetEnvironment.PRODUKCE },
                puvodniPoradCis = "2710000099".takeIf { storno },
                vsPlatby = null,
            ),
            polozky = if (storno) polozky.map { it.copy(cenaJednotkova = castka, cenaCelkem = castka) } else polozky,
            prodejce = prodejce,
            popisSortimentu = popisy[trzba.hodnota],
        )
    }

    companion object {
        const val EIC = "CZ8801011234"
        const val POK = "7a91c3d2-11ee-4b0a"
        private const val CASTKA = 8_950L
    }
}

/** Jádro se skutečným `UctenkyService`; zapisuje, na co kdo sáhl a jaké vydání si vyžádal. */
class HlidaneJadro(private val j: FakeJadro, evidence: EvidenceUctenek, logger: Logger?) : Jadro by j {
    val pristupy = mutableListOf<String>()

    private fun <T> pristup(nazev: String, hodnota: T): T {
        pristupy += nazev
        return hodnota
    }

    private val sluzba = UctenkyService.vytvor(evidence, { 1_799_332_400 }, logger)

    override val uctenky = object : UctenkyService {
        override suspend fun pripravit(trzba: TrzbaId, texty: TextyUctenky) =
            pristup("pripravit", sluzba).pripravit(trzba, texty)

        override suspend fun vydej(
            trzba: TrzbaId,
            kanal: KanalUctenky,
            popisSortimentu: String?,
            texty: TextyUctenky,
        ) = pristup("vydej ${trzba.hodnota} $kanal", sluzba).vydej(trzba, kanal, popisSortimentu, texty)
    }

    override val prodej get() = pristup("prodej", j.prodej)
    override val predvolby get() = pristup("predvolby", j.predvolby)
    override val konfigurace get() = pristup("konfigurace", j.konfigurace)
    override val fronta get() = pristup("fronta", j.fronta)
    override val certifikaty get() = pristup("certifikaty", j.certifikaty)
    override val zarizeni get() = pristup("zarizeni", j.zarizeni)
    override val overeni get() = pristup("overeni", j.overeni)
    override val nastaveni get() = pristup("nastaveni", j.nastaveni)
    override val historie get() = pristup("historie", j.historie)
    override val uzaverky get() = pristup("uzaverky", j.uzaverky)
    override val export get() = pristup("export", j.export)
    override val zaloha get() = pristup("zaloha", j.zaloha)

    override suspend fun pokladna() = pristup("pokladna", j).pokladna()

    override suspend fun stavKlice() = pristup("stavKlice", j).stavKlice()

    override fun prepocitejCas() = pristup("prepocitejCas", j).prepocitejCas()
}

/** Zprávy i předané výjimky: obojí by skončilo v souboru logu. */
class ZaznamLogu : LogWriter() {
    val zpravy = mutableListOf<String>()
    val vyjimky = mutableListOf<Throwable>()

    override fun log(severity: Severity, message: String, tag: String, throwable: Throwable?) {
        zpravy += "$tag $message"
        throwable?.let { vyjimky += it }
    }
}

/**
 * Obrazovka Účtenka, skutečná `TiskovaSluzba` a skutečný `UctenkyService`; fake jsou jen porty (transport, úložiště,
 * evidence, PDF). Každé připojení má vlastní [FakeSpojeni], aby šly jednotlivé výtisky rozlišit.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class StanekTisku(
    test: TestScope,
    val evidence: EvidenceVPameti = EvidenceVPameti(),
    val profil: ProfilTiskarny = testProfilBle().copy(rezim = RezimTisku.TEXT_BEZ_DIAKRITIKY),
    private val texty: suspend () -> TextyUctenky = { testTextyUctenky() },
) {
    val log = ZaznamLogu()
    private val logger = Logger(StaticConfig(logWriterList = listOf(log)), "Test")
    private val fakeJadro = FakeJadro()
    val jadro = HlidaneJadro(fakeJadro, evidence, logger)
    val zdroj = FakeZdroj(jadro)
    val pdf = FakePdfUctenky()
    val uloziste = FakeUloziste(profil)
    val podminky = FakePodminky()
    val zamek = FakeZamek()

    /** Všechna otevřená spojení v pořadí. */
    val spojeni = mutableListOf<FakeSpojeni>()

    /** Výsledek připojení místo nového spojení; smí i čekat nebo vyhodit výjimku. */
    var priPripojeni: suspend () -> VysledekPripojeni? = { null }
    var priZapisu: suspend (poradi: Int, blok: ByteArray) -> Unit = { _, _ -> }
    var sdilej: suspend (String) -> Unit = {}

    private val transport = FakeTransport(DruhPripojeni.BLE).jakoBle().also { t ->
        t.priPripojeni = {
            priPripojeni() ?: FakeSpojeni().let { s ->
                s.priZapisu = { i, b -> priZapisu(i, b) }
                spojeni += s
                VysledekPripojeni.Ok(s, TEST_BLE_CIL, 512, zabezpecene = true)
            }
        }
    }
    val sluzba = TiskovaSluzba(
        transporty = listOf(transport),
        uloziste = uloziste,
        zamek = zamek,
        kreslic = CitelnyKreslic(),
        vydavatel = VydavatelTiskuJadro(zdroj, texty),
        podminky = podminky,
        textyStranky = { testTextyStranky() },
        scope = test,
        cas = test.testTimeSource,
        logger = logger,
    )
    private val tisk = TiskPlatformy(sluzba, uloziste, listOf(transport))

    init {
        for (id in 1L..3L) fakeJadro.historie.detaily[id] = detail(radek(id))
    }

    fun vm(trzba: Long = 1, nactiPdf: (suspend (String) -> ByteArray)? = null) = UctenkaViewModel(
        trzbaId = trzba,
        zdroj = zdroj,
        pdf = pdf,
        texty = texty,
        sdilej = { sdilej(it) },
        logger = logger,
        tisk = tisk,
        nactiPdf = nactiPdf,
    )

    /** Výtisky, u kterých po `ESC @` odešla aspoň část účtenky. */
    val vytisky: List<ByteArray>
        get() = spojeni.filter { s -> s.bloky.dropWhile { !it.contentEquals(EscPos.init().bajty) }.size > 1 }
            .map { it.data }
}

/** Skutečný odchod z obrazovky: `onCleared` i zrušení `viewModelScope`. */
fun UctenkaViewModel.odejdi() = ViewModelStore().let {
    it.put("uctenka", this)
    it.clear()
}
