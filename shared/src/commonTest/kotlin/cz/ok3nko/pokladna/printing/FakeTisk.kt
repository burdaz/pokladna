package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.testUctenka
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Deník volání fake portů: pořadí kroků úlohy. */
class DenikTisku {
    val udalosti = mutableListOf<String>()

    fun pridej(u: String) {
        udalosti += u
    }
}

/** Fake spojení: všechny zapsané bloky; [priZapisu] řídí selhání nebo zdržení podle pořadí bloku. */
class FakeSpojeni(private val denik: DenikTisku = DenikTisku()) : PripojeniTisku {
    val bloky = mutableListOf<ByteArray>()
    var priZapisu: suspend (poradi: Int, blok: ByteArray) -> Unit = { _, _ -> }
    var vyjimkaZavri: Throwable? = null
    var zavreno = 0

    /** `null` = transport nečte (BLE); [FakePrijem] simuluje tiskárnu přes SPP. */
    override var prijem: PrijemTisku? = null

    /** Dotaz `DLE EOT 1` už byl zapsán. */
    val dotazZapsan: Boolean get() = pocetDotazu > 0

    /** Kolikrát byl dotaz zapsán (jednou na úlohu). */
    val pocetDotazu: Int get() = bloky.count { it.contentEquals(EscPos.dotazStavu()) }

    /** Všechny zapsané bajty za sebou. */
    val data: ByteArray get() = bloky.fold(ByteArray(0)) { a, b -> a + b }

    override suspend fun zapis(blok: ByteArray) {
        priZapisu(bloky.size, blok)
        bloky += blok
    }

    override suspend fun zavri() {
        zavreno++
        denik.pridej("zavri")
        vyjimkaZavri?.let { throw it }
    }
}

/**
 * Tiskárna na druhé straně SPP. Odpověď ([odpoved], výchozí platný stavový bajt) přijde až po zápisu dotazu
 * `DLE EOT 1` a po [zpozdeniMs] (zpracování v pořadí); `null` = neodpoví nikdy. [samovolne] je k dispozici hned po
 * připojení (před dotazem), [zahlcovat] vrací pořád cizí bajty. Zaznamenává největší vyžádanou velikost.
 */
class FakePrijem(private val spojeni: FakeSpojeni, private val cas: TimeSource) : PrijemTisku {
    var odpoved: Int? = 0x12
    var zpozdeniMs = 0L
    var samovolne = ByteArray(0)
    var zahlcovat = false

    /** Cizí bajty (neplatné jako odpověď) se začnou sypat až po zápisu dotazu. */
    var zahlcovatPoDotazu = false
    var chyba: Exception? = null
    var volani = 0
    var nejvetsiCil = 0
    var prijatoBajtu = 0
    private var znacka: TimeMark = cas.markNow()
    private var znackaPro = 0
    private var odpovedi = 0
    private var samovolnePredano = false

    override suspend fun precti(cil: ByteArray): Int {
        chyba?.let { throw it }
        volani++
        nejvetsiCil = maxOf(nejvetsiCil, cil.size)
        val n = vydej(cil)
        prijatoBajtu += n
        return n
    }

    @Suppress("ReturnCount") // zahlcení, samovolné bajty, žádná odpověď a odpověď
    private fun vydej(cil: ByteArray): Int {
        if (zahlcovat || (zahlcovatPoDotazu && spojeni.dotazZapsan)) {
            cil.fill(0x11)
            return cil.size
        }
        if (!samovolnePredano && samovolne.isNotEmpty()) {
            samovolnePredano = true
            samovolne.copyInto(cil, endIndex = minOf(samovolne.size, cil.size))
            return minOf(samovolne.size, cil.size)
        }
        val bajt = odpoved
        val dotazu = spojeni.pocetDotazu
        if (dotazu == 0 || bajt == null || dotazu <= odpovedi) return 0
        if (znackaPro != dotazu) {
            znacka = cas.markNow()
            znackaPro = dotazu
        }
        if (znacka.elapsedNow().inWholeMilliseconds < zpozdeniMs) return 0
        odpovedi = dotazu
        cil[0] = bajt.toByte()
        return 1
    }
}

/** Spojení čtoucí od tiskárny jako SPP. */
fun FakeSpojeni.sPrijmem(cas: TimeSource): FakePrijem = FakePrijem(this, cas).also { prijem = it }

class FakeTransport(
    override val druh: DruhPripojeni = DruhPripojeni.SPP,
    private val denik: DenikTisku = DenikTisku(),
    val spojeni: FakeSpojeni = FakeSpojeni(denik),
) : TransportTisku {
    var maxZapisB = 512
    var zjistenyBle: BleCil? = null
    var priPripojeni: suspend (ProfilTiskarny) -> VysledekPripojeni = {
        VysledekPripojeni.Ok(spojeni, zjistenyBle, maxZapisB, zabezpecene = true)
    }

    override fun kandidati(trvaniMs: Long): Flow<List<KandidatTiskarny>> = emptyFlow()

    override suspend fun pripoj(p: ProfilTiskarny): VysledekPripojeni {
        denik.pridej("pripoj")
        return priPripojeni(p)
    }
}

/** Fake kreslič: výška [vyska], pruhy ve výchozím stavu s opakovaným vzorem (nikdy bílé); [priPlanu] smí selhat. */
class FakeKreslic(var vyska: Int = 60, override var podporovano: Boolean = true) : KreslicRastru {
    val plany = mutableListOf<Uctenka>()
    var priPlanu: (Uctenka) -> Unit = {}
    var pruh: (sirkaBodu: Int, odY: Int, vyska: Int) -> ByteArray = { w, _, h -> ByteArray(w / 8 * h) { 0x55 } }

    override fun plan(u: Uctenka, sirkaBodu: Int): PlanRastru {
        plany += u
        priPlanu(u)
        return PlanRastru(vyska) { od, h -> pruh(sirkaBodu, od, h) }
    }
}

class FakeUloziste(var profil: ProfilTiskarny?) : UlozisteTiskarny {
    val ulozene = mutableListOf<ProfilTiskarny>()
    var vyjimkaUloz: Throwable? = null
    var vyjimkaNacti: Throwable? = null

    override suspend fun nacti(): ProfilTiskarny? {
        vyjimkaNacti?.let { throw it }
        return profil
    }

    override suspend fun uloz(p: ProfilTiskarny): Boolean {
        vyjimkaUloz?.let { throw it }
        profil = p
        ulozene += p
        return true
    }

    override suspend fun uprav(zmena: (ProfilTiskarny) -> ProfilTiskarny?): Boolean {
        val novy = nacti()?.let(zmena) ?: return true
        return uloz(novy)
    }

    override suspend fun zapomen() {
        profil = null
    }
}

class FakeZamek(private val denik: DenikTisku = DenikTisku()) : ZamekTisku {
    var drziJiny = false
    var vyjimka: Throwable? = null

    override suspend fun <T> pod(blok: suspend () -> T): T? {
        vyjimka?.let { throw it }
        if (drziJiny) return null
        denik.pridej("zamek")
        return try {
            blok()
        } finally {
            denik.pridej("odemceno")
        }
    }
}

class FakeVydavatel(private val denik: DenikTisku = DenikTisku()) : VydavatelTisku {
    var vysledek: suspend () -> VysledekUctenky<VydanaUctenka>? = {
        VysledekUctenky.Ok(VydanaUctenka(testUctenka(), 1, zaznamenano = true, jeKopie = false))
    }
    var volani = 0

    override suspend fun vydej(trzbaId: TrzbaId, popisSortimentu: String?): VysledekUctenky<VydanaUctenka>? {
        volani++
        denik.pridej("vydej")
        return vysledek()
    }
}

class FakePodminky : PodminkyTisku {
    var chyba: ChybaTisku? = null
    var vyjimka: Throwable? = null

    override suspend fun over(druh: DruhPripojeni): ChybaTisku? {
        vyjimka?.let { throw it }
        return chyba
    }
}

fun testProfil(druh: DruhPripojeni = DruhPripojeni.SPP, overeno: Boolean = true) = ProfilTiskarny(
    druh = druh,
    adresa = "00:11:22:33:44:55",
    nazev = "Testovací tiskárna",
    prodlevaMs = 0,
    overeno = overeno,
)

/** Cíl BLE, který fake transport hlásí jako zjištěný (viz [testProfilBle]). */
val TEST_BLE_CIL = BleCil("0000ff00-0000-1000-8000-00805f9b34fb", "0000ff02-0000-1000-8000-00805f9b34fb", true)

/**
 * Profil BLE se shodným cílem: transport nečte a úloha se chová jako před O1/O2 (výplň jen podle příznaku, žádný
 * dotaz na konec). Pro testy, které s SPP nesouvisejí.
 */
fun testProfilBle(overeno: Boolean = true) =
    testProfil(DruhPripojeni.BLE, overeno).copy(ble = TEST_BLE_CIL, paketB = 256)

/** Fake transport BLE, jehož zjištěný cíl odpovídá [testProfilBle]. */
fun FakeTransport.jakoBle(): FakeTransport = also { zjistenyBle = TEST_BLE_CIL }

fun testTextyStranky() = TextyZkusebniStranky(
    prvniRadek = "ESC/POS TEXT OK",
    nadpis = "TEST TISKÁRNY – NENÍ ÚČTENKA",
    pangram = "Příliš žluťoučký kůň úpěl ďábelské ódy",
    pripojeni = "Připojení",
    sirka = "Šířka",
    rezim = "Režim",
    rezimRastr = "rastr",
    rezimText = "text",
    blok = "Blok",
    prodleva = "Prodleva",
    prikaz = "Příkaz",
    preskakovat = "Přeskakovat",
    ano = "ano",
    ne = "ne",
    verzeAplikace = "Verze",
    verze = "0.3.0",
)

/** Zadání účtenky s náhledem [testUctenka]. */
fun testZadani(trzba: Long = 1) = ZadaniTisku.Uctenka(TrzbaId(trzba), null, testUctenka())
