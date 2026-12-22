package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.VydanaUctenka
import cz.ok3nko.pokladna.core.uctenka.VysledekUctenky
import cz.ok3nko.pokladna.jadro.testUctenka
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow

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

/** Fake kreslič: výška [vyska], pruhy s opakovaným vzorem (nikdy bílé). */
class FakeKreslic(var vyska: Int = 60, override var podporovano: Boolean = true) : KreslicRastru {
    val plany = mutableListOf<Uctenka>()

    override fun plan(u: Uctenka, sirkaBodu: Int): PlanRastru {
        plany += u
        return PlanRastru(vyska) { _, h -> ByteArray(sirkaBodu / 8 * h) { 0x55 } }
    }
}

class FakeUloziste(var profil: ProfilTiskarny?) : UlozisteTiskarny {
    val ulozene = mutableListOf<ProfilTiskarny>()
    var vyjimkaUloz: Exception? = null

    override suspend fun nacti() = profil

    override suspend fun uloz(p: ProfilTiskarny): Boolean {
        vyjimkaUloz?.let { throw it }
        profil = p
        ulozene += p
        return true
    }

    override suspend fun zapomen() {
        profil = null
    }
}

class FakeZamek(private val denik: DenikTisku = DenikTisku()) : ZamekTisku {
    var drziJiny = false

    override suspend fun <T> pod(blok: suspend () -> T): T? {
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

    override suspend fun over(druh: DruhPripojeni) = chyba
}

fun testProfil(druh: DruhPripojeni = DruhPripojeni.SPP, overeno: Boolean = true) = ProfilTiskarny(
    druh = druh,
    adresa = "00:11:22:33:44:55",
    nazev = "Testovací tiskárna",
    prodlevaMs = 0,
    overeno = overeno,
)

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
