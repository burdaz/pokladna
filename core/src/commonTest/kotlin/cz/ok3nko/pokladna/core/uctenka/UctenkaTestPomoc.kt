package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.prodej.NazvyDoplnku

/** Pevné popisky (shodné s `strings_uctenka.xml`), ať snímky nezávisí na platformě. */
internal val TEXTY = TextyUctenky(
    testovaciProstredi = "NEPLATNÝ DOKLAD – TESTOVACÍ PROSTŘEDÍ",
    kopie = "KOPIE",
    ico = "IČO",
    neplatceDph = "Neplátce DPH",
    stornoDokladu = "STORNO dokladu č.",
    stornoVraceni = "STORNO – vrácení",
    doklad = "Doklad č.",
    celkem = "CELKEM",
    zaplacenoHotove = "Zaplaceno hotově",
    zaplacenoQr = "Zaplaceno převodem (QR)",
    vracenoHotove = "Vráceno hotově",
    vracenoQr = "Vráceno převodem (QR)",
    platbaQrVs = "Platba QR, VS",
    eetPok = "EET POK",
    eetCeka = "EET: čeká na potvrzení",
    ej = "EJ",
    pokladna = "pokladna",
    vraceniKDokladu = "Vrácení k dokladu č.",
    vraceni = "Vrácení",
    zbozi = "Zboží",
    mena = "Kč",
    pdfNazev = "Účtenka",
    pdfNazevTest = "Účtenka TEST",
)

/** POK platného tvaru (39 znaků, docs/01 kap. 5.1). */
internal const val POK_UKAZKA = "987a6be5-6af5-44f3-b4fc-987654321000-02"

internal fun polozka(nazev: String, mnozstviTisicin: Long, cenaJednotkova: Long, cenaCelkem: Long) =
    PolozkaUctenky(nazev, mnozstviTisicin, Halere(cenaJednotkova), Halere(cenaCelkem))

internal val MED = polozka("Med květový 500 g", 2000, 18_000, 36_000)

internal fun doklad(
    typ: TypTrzby = TypTrzby.PRODEJ,
    prostredi: EetEnvironment = EetEnvironment.PRODUKCE,
    celkem: Long = 36_000,
    hotove: Long = celkem,
    qr: Long = 0,
    stavEet: StavEet = StavEet.CEKA,
    pok: String? = null,
    puvodni: String? = null,
    vs: String? = null,
    poradCis: String = "2710000123",
    datTrzby: Long = 1_799_332_320, // 2027-01-07 15:32 SEČ
) = DokladUctenky(
    trzbaId = TrzbaId(1),
    typ = typ,
    prostredi = prostredi,
    poradCis = poradCis,
    datTrzby = datTrzby,
    celkem = Halere(celkem),
    hotove = Halere(hotove),
    qr = Halere(qr),
    eicPopl = "CZ12345678",
    idJednotky = 181,
    idPokl = "MOBIL-K7M3",
    stavEet = stavEet,
    pok = pok,
    puvodniPoradCis = puvodni,
    vsPlatby = vs,
)

internal val PRODEJCE = ProdejceUctenky(
    jmeno = "Včelařství Novák",
    ico = "12345678",
    adresa = "Medová 1, 602 00 Brno",
    provozovna = null,
    paticka = null,
)

internal fun vydani(
    doklad: DokladUctenky = doklad(),
    polozky: List<PolozkaUctenky> = listOf(MED),
    prodejce: ProdejceUctenky = PRODEJCE,
    jeKopie: Boolean = false,
    popis: String? = null,
    poradi: Int = 1,
    vzhled: VzhledUctenky = VzhledUctenky.ZADNY,
) = Vydani(poradi, jeKopie, doklad, polozky, prodejce, popis, vzhled)

internal fun doplnek(nazev: String, castka: Long) = polozka(nazev, 1000, castka, castka)

internal val ZAOKROUHLENI = NazvyDoplnku.ZAOKROUHLENI
internal val SPROPITNE = NazvyDoplnku.SPROPITNE
