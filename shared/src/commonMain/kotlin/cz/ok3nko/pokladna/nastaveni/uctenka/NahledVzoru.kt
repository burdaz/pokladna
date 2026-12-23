package cz.ok3nko.pokladna.nastaveni.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.uctenka.DokladUctenky
import cz.ok3nko.pokladna.core.uctenka.LogoUctenky
import cz.ok3nko.pokladna.core.uctenka.OdstavecTextu
import cz.ok3nko.pokladna.core.uctenka.PolozkaUctenky
import cz.ok3nko.pokladna.core.uctenka.ProdejceUctenky
import cz.ok3nko.pokladna.core.uctenka.SestaveniUctenky
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.core.uctenka.Vydani
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenky
import cz.ok3nko.pokladna.resources.Res
import cz.ok3nko.pokladna.resources.receipt_sample_banner
import cz.ok3nko.pokladna.resources.receipt_sample_eet
import cz.ok3nko.pokladna.resources.receipt_sample_item_1
import cz.ok3nko.pokladna.resources.receipt_sample_item_2
import cz.ok3nko.pokladna.resources.receipt_sample_number
import cz.ok3nko.pokladna.resources.receipt_sample_seller_address
import cz.ok3nko.pokladna.resources.receipt_sample_seller_name
import cz.ok3nko.pokladna.uctenka.CtecRetezcu

/**
 * Texty náhledu VZOR (docs/51 kap. 8.2): popisky účtenky ze zkušebního znění (nahoře i dole „VZOR – NENÍ DOKLAD“,
 * v bloku EET „VZOR“), náhradní údaje prodejce a názvy ukázkových položek.
 */
class TextyVzoru(
    val texty: TextyUctenky,
    val prodejce: String,
    val adresa: String,
    val polozka1: String,
    val polozka2: String,
    /** Číslo dokladu a značka pokladny ve vzoru („VZOR“, nikdy ne tvar `RRZNNNNNNN`). */
    val cislo: String,
)

/**
 * Texty vzoru: popisky účtenky [zaklad] (ostrý provoz, `ZdrojTextuUctenky`) s přepsaným upozorněním a EET řádkem a
 * ukázkové údaje z Compose resources; [nacti] čte jeden řetězec (v aplikaci `getString`, v testu se nahrazuje,
 * protože resources se na hostiteli Androidu načíst nedají).
 */
suspend fun nactiTextyVzoru(zaklad: TextyUctenky, nacti: CtecRetezcu): TextyVzoru = TextyVzoru(
    texty = zaklad.copy(
        testovaciProstredi = nacti(Res.string.receipt_sample_banner),
        eetCeka = nacti(Res.string.receipt_sample_eet),
    ),
    prodejce = nacti(Res.string.receipt_sample_seller_name),
    adresa = nacti(Res.string.receipt_sample_seller_address),
    polozka1 = nacti(Res.string.receipt_sample_item_1),
    polozka2 = nacti(Res.string.receipt_sample_item_2),
    cislo = nacti(Res.string.receipt_sample_number),
)

/**
 * Vzor účtenky pro editor (docs/51 kap. 8.2): skutečný prodejce a rozpracovaný (i neuložený) text na konci, fiktivní
 * tržba. Sestavuje se **stejnou cestou jako účtenka** (`SestaveniUctenky` → `Rozvrzeni` → náhled), ale jen v paměti:
 * nic se nezapisuje do `vydana_uctenka` ani do číselné řady a číslo dokladu „VZOR“ nemá tvar `RRZNNNNNNN`. Prostředí
 * PLAYGROUND je tu jen příznak, kterým `core` přidá upozornění nahoru i dolů; jeho text je „VZOR – NENÍ DOKLAD“.
 */
internal object VzorUctenky {
    private const val CENA_A = 4_500L
    private const val CENA_B = 3_500L
    private const val KUSY_A = 2_000L
    private const val KUSY_B = 1_000L
    private const val ID_JEDNOTKY = 1

    fun sestav(
        prodejce: UdajeProdejce?,
        konec: List<OdstavecTextu>,
        t: TextyVzoru,
        cas: Long,
        logo: LogoUctenky? = null,
    ): Uctenka {
        val celkem = Halere(CENA_A * KUSY_A / KUSY_B + CENA_B)
        val doklad = DokladUctenky(
            trzbaId = TrzbaId(0),
            typ = TypTrzby.PRODEJ,
            prostredi = EetEnvironment.PLAYGROUND,
            poradCis = t.cislo,
            datTrzby = cas,
            celkem = celkem,
            hotove = celkem,
            qr = Halere(0),
            eicPopl = "",
            idJednotky = ID_JEDNOTKY,
            idPokl = t.cislo,
            stavEet = StavEet.CEKA,
            pok = null,
            puvodniPoradCis = null,
            vsPlatby = null,
        )
        val polozky = listOf(
            PolozkaUctenky(t.polozka1, KUSY_A, Halere(CENA_A), Halere(CENA_A * KUSY_A / KUSY_B)),
            PolozkaUctenky(t.polozka2, KUSY_B, Halere(CENA_B), Halere(CENA_B)),
        )
        val vydani = Vydani(
            poradi = 1,
            jeKopie = false,
            doklad = doklad,
            polozky = polozky,
            prodejce = ProdejceUctenky(
                jmeno = prodejce?.jmeno?.takeIf { it.isNotBlank() } ?: t.prodejce,
                ico = prodejce?.ico,
                adresa = prodejce?.adresa?.takeIf { it.isNotBlank() } ?: t.adresa,
                provozovna = prodejce?.provozovna,
                // záložní patička se do vzoru nikdy nedává: vzor ukazuje jen to, co je v editoru
                paticka = null,
            ),
            popisSortimentu = null,
            vzhled = VzhledUctenky(konec, logo = logo),
        )
        return SestaveniUctenky.sestav(vydani, t.texty)
    }
}
