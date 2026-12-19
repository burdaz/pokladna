package cz.ok3nko.pokladna.obnova

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.zaloha.NahledPokladny
import cz.ok3nko.pokladna.core.zaloha.NahledProdejce
import cz.ok3nko.pokladna.core.zaloha.NahledQr
import cz.ok3nko.pokladna.core.zaloha.ObnovaVysledek
import cz.ok3nko.pokladna.core.zaloha.VarovaniNahledu
import cz.ok3nko.pokladna.core.zaloha.VysledekObnovy
import cz.ok3nko.pokladna.export.VybraneUmisteni
import cz.ok3nko.pokladna.pozadi.ObnovaRelace
import kotlinx.coroutines.CompletableDeferred

/** Nový [VybraneUmisteni] bez FileKitu (`PlatformFile` se v testech nesmí objevit). */
fun umisteni(): VybraneUmisteni = object : VybraneUmisteni {}

/** Náhled se smyšlenými údaji; IBAN a EIČ jsou záměrně celé, aby test ověřil, že se nedostanou do `toString`. */
fun nahled(
    casDoUvahy: Boolean = false,
    qr: NahledQr? = NahledQr("2810000007", 12_300, 12_300),
    prostredi: EetEnvironment = EetEnvironment.PRODUKCE,
) = NahledUi(
    idZalohy = "id-1",
    prostredi = prostredi,
    vytvoreno = 1_800_000_000L,
    stariS = 3 * 86_400L,
    casTelefonu = 1_800_000_000L - 3_600L,
    casTelefonuDoUvahy = casDoUvahy,
    prodejce = NahledProdejce("Jan Novák", "12345678", "Ulice 1, Praha", "CZ6508000000192000145399"),
    pokladna = NahledPokladny("CZ12345678", "1", "MOBIL-ABCD", 3),
    pocetTrzeb = 25,
    posledniCislo = "2710000025",
    posledniCas = 1_799_999_000L,
    ceka = 2,
    odmitnuto = 1,
    qr = qr,
    pocetPredvoleb = 6,
    pocetNastaveni = 4,
    pocetCertifikatu = 1,
    varovani = setOf(VarovaniNahledu.PRODEJE_PO_ZALOZE, VarovaniNahledu.STARY_TELEFON, VarovaniNahledu.QR_PROPADNE),
    varovaniCasu = null,
)

fun vysledekObnovy() = VysledekObnovy(idZalohy = "id-1", prerusenychPokusu = 1, umelychPokusu = 2, propadlychQr = 1)

/** Falešná [ObnovaPristup]: výsledky a brány řídí test, volání se počítají. */
class FakeObnovaPristup : ObnovaPristup {
    var nactiVysledek: ObnovaVysledek<NahledUi> = ObnovaVysledek.Ok(nahled())
    var casVysledek: ObnovaVysledek<Unit> = ObnovaVysledek.Ok(Unit)
    var obnovVysledek: ObnovaVysledek<VysledekObnovy> = ObnovaVysledek.Ok(vysledekObnovy())
    var obnovVyjimka: Throwable? = null
    var nactiVyjimka: Throwable? = null

    /** Je-li nastaveno, `nacti` / `obnov` čeká na dokončení. */
    var branaNacti: CompletableDeferred<Unit>? = null
    var branaObnov: CompletableDeferred<Unit>? = null

    val predaneZipy = mutableListOf<ByteArray>()

    /** Kopie předaných bajtů v okamžiku předání (originál se po `nacti` vynuluje). */
    val kopieZipu = mutableListOf<ByteArray>()
    var pocetNacti = 0
    var pocetCas = 0
    var pocetObnov = 0
    var pocetUklid = 0
    val startovni = mutableListOf<Boolean>()

    override suspend fun nacti(zip: ByteArray): ObnovaVysledek<NahledUi> {
        pocetNacti++
        predaneZipy += zip
        kopieZipu += zip.copyOf()
        nactiVyjimka?.let { throw it }
        branaNacti?.await()
        return nactiVysledek
    }

    override suspend fun potvrdCasTelefonu(): ObnovaVysledek<Unit> {
        pocetCas++
        return casVysledek
    }

    override suspend fun obnov(): ObnovaVysledek<VysledekObnovy> {
        pocetObnov++
        branaObnov?.await()
        obnovVyjimka?.let { throw it }
        return obnovVysledek
    }

    override suspend fun uklid() {
        pocetUklid++
    }

    override suspend fun uklidPriStartu(dbOtevrena: Boolean) {
        startovni += dbOtevrena
    }
}

/** Falešná relace: jen počítá volání a spouští akci (otevření DB ověřuje `RelaceDbObnovaTest`). */
class FakeObnovaRelace : ObnovaRelace {
    var pocet = 0

    override suspend fun <T> sObnovou(akce: suspend () -> T): T {
        pocet++
        return akce()
    }
}
