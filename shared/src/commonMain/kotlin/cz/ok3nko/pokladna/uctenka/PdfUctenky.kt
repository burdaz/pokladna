package cz.ok3nko.pokladna.uctenka

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.uctenka.RadekVystupu
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.TextyUctenky
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import cz.ok3nko.pokladna.printing.RozmeryVystupu
import cz.ok3nko.pokladna.printing.StranaVystupu

/** Výsledek vytvoření PDF účtenky. Bez citlivých údajů: cesta nese jen číslo dokladu. */
sealed interface VysledekPdf {
    /** Soubor je zapsaný; [cesta] je v cache adresáři `uctenky/`. */
    class Ok(val cesta: String) : VysledekPdf {
        override fun toString() = "VysledekPdf.Ok"
    }

    /** Účtenka se nevejde na jednu stránku (docs/34 U15). */
    data object PrilisDlouha : VysledekPdf

    /** Jiná chyba; [typ] je jen název typu chyby. */
    data class Chyba(val typ: String) : VysledekPdf
}

/**
 * PDF účtenky (docs/34 kap. 8): proužek 80 mm, jedna stránka, soubor v cache `uctenky/` (úklid po 24 h), sdílení přes
 * [sdilejUctenku]. Název souboru sestaví implementace z typovaných hodnot ([NazvyPdf]).
 */
interface PdfUctenky {
    /**
     * @param jeKopie kopie (podle [cz.ok3nko.pokladna.core.uctenka.Vydani.jeKopie], nouzové vydání je vždy kopie):
     * soubor má „-kopie“ v názvu
     * @param poradi pořadí vydání pro název kopie (`null` = nouzové vydání bez záznamu)
     * @param texty z nich je název dokumentu v metadatech (v PLAYGROUNDU „Účtenka TEST …“)
     */
    suspend fun vytvor(
        u: Uctenka,
        poradCis: String,
        prostredi: EetEnvironment,
        jeKopie: Boolean,
        poradi: Int?,
        texty: TextyUctenky,
    ): VysledekPdf

    /** Smaže účtenky a rozepsané soubory starší 24 h; volá se i při startu (docs/34 kap. 8). Best-effort. */
    fun uklid()
}

/** Název souboru PDF a kontrola jeho tvaru (docs/34 kap. 8; cesta se nikdy neskládá z textu mimo tento tvar). */
internal object NazvyPdf {
    const val ADRESAR = "uctenky"
    const val PRIPONA = ".pdf"
    const val PRIPONA_TMP = ".tmp"
    const val MAX_STARI_S = 24L * 3600
    const val MAX_PORADI = 9_999
    private const val CIFER_CISLA = 10
    private val vzor = Regex("^uctenka(-test)?-[0-9]{10}(-kopie(-[0-9]{1,4})?)?\\.pdf$")
    private val vzorCisla = Regex("^[0-9]{$CIFER_CISLA}$")

    /**
     * Originál `uctenka[-test]-<číslo>.pdf`, kopie `…-kopie-<pořadí>.pdf`, nouzové vydání (kopie bez pořadí)
     * `…-kopie.pdf`.
     * Přípona závisí na [jeKopie], ne na pořadí (dřívější vydání na displeji kopii nezakládá, U3).
     * `null` = vstup neodpovídá (číslo není 10 číslic, pořadí mimo 1–9999).
     */
    fun nazev(poradCis: String, prostredi: EetEnvironment, jeKopie: Boolean, poradi: Int?): String? {
        if (!vzorCisla.matches(poradCis) || (poradi != null && poradi !in 1..MAX_PORADI)) return null
        val test = if (prostredi == EetEnvironment.PLAYGROUND) "-test" else ""
        val kopie = when {
            !jeKopie -> ""
            poradi == null -> "-kopie"
            else -> "-kopie-$poradi"
        }
        return "uctenka$test-$poradCis$kopie$PRIPONA".takeIf(::jeNazevUctenky)
    }

    fun jeNazevUctenky(nazev: String): Boolean = vzor.matches(nazev)

    /** Rozepsaný soubor (`<název>.tmp`), který po pádu zůstal; maže ho úklid. */
    fun jeRozepsany(nazev: String): Boolean =
        nazev.endsWith(PRIPONA_TMP) && jeNazevUctenky(nazev.removeSuffix(PRIPONA_TMP))

    /** Název dokumentu v metadatech PDF. */
    fun titulek(poradCis: String, prostredi: EetEnvironment, texty: TextyUctenky): String =
        (if (prostredi == EetEnvironment.PLAYGROUND) texty.pdfNazevTest else texty.pdfNazev) + " " + poradCis
}

/**
 * Rozměry PDF v bodech (1 b = 1/72 palce) a přepočet na prvky stránky; společné pro Android a iOS
 * (testy v `commonTest`). Výpočet je v [RozmeryVystupu].
 */
internal object RozmeryPdf {
    /** 80 mm = 226,8 b. */
    const val SIRKA = 227
    const val OKRAJ = 8
    const val MAX_VYSKA = 14_400
    const val PISMO = 9f
    const val PISMO_NADPIS = 12f
    const val PISMO_MALE = 7.5f
    const val SIRKA_OBSAHU = SIRKA - 2 * OKRAJ
    const val SIRKA_CARY = 0.6f
    private const val ODSAZENI_RADKU = 1.3f
    private const val VYSKA_CARY = 8f
    private const val MEZERA_DVOJITE = 2f
    private const val POSUN_DVOJITE = 1f

    /** 1 bod loga = 1 bod tiskárny 203 dpi = 72/203 b: logo 384 bodů je 48 mm (docs/51 kap. 6.1). */
    const val MERITKO_LOGA = 72f / 203f

    private val rozmery = RozmeryVystupu(
        sirka = SIRKA,
        okraj = OKRAJ,
        pismo = PISMO,
        pismoNadpis = PISMO_NADPIS,
        pismoMaly = PISMO_MALE,
        radkovani = ODSAZENI_RADKU,
        vyskaCary = VYSKA_CARY,
        tloustkaCary = SIRKA_CARY,
        mezeraDvojite = MEZERA_DVOJITE,
        posunDvojite = POSUN_DVOJITE,
        meritkoObrazku = MERITKO_LOGA,
    )

    fun pismo(styl: StylRadku): Float = rozmery.pismo(styl)

    /** Přepočet rozvržení na prvky stránky; [meridlo] měří text písmem platformy. */
    fun sestav(radky: List<RadekVystupu>, meridlo: (String, StylRadku) -> Float): StranaVystupu =
        rozmery.sestav(radky, meridlo)
}
