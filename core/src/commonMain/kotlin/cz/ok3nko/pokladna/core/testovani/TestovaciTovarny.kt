package cz.ok3nko.pokladna.core.testovani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.DuvodRozhodnuti
import cz.ok3nko.pokladna.core.Neuplnost
import cz.ok3nko.pokladna.core.RozdilRady
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.VolbaZVysledek
import cz.ok3nko.pokladna.core.VyloucenaZ
import cz.ok3nko.pokladna.core.export.ExportInfo
import cz.ok3nko.pokladna.core.export.NazvyExportu
import cz.ok3nko.pokladna.core.export.PrekazkaUplnosti
import cz.ok3nko.pokladna.core.export.RocniExport
import cz.ok3nko.pokladna.core.export.RokEvidence
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.historie.KurzorHistorie
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.RezervaceQr
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.core.rada.KontrolaHodin
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.TrzbaKratce
import cz.ok3nko.pokladna.core.uzaverka.Uzaverka
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM as PRED_POSLEDNIM
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM as ROK_PRED

/**
 * Označení API **jen pro testy** (docs/36 REQ 13): použití vyžaduje `@OptIn(JenProTesty::class)` (chyba překladu bez
 * něj), takže ho produkční kód nepoužije omylem. Jediná výjimka mimo testy jsou Compose previews v `shared`
 * (`ui/Previews*.kt`, privátní funkce nedosažitelné z aplikace).
 */
@RequiresOptIn(
    message = "Jen pro testy: objekty z továren nejsou skutečné výsledky core.",
    level = RequiresOptIn.Level.ERROR,
)
@Retention(AnnotationRetention.BINARY)
@Target(AnnotationTarget.CLASS, AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
annotation class JenProTesty

/**
 * Továrny veřejných modelů s `internal` konstruktorem pro testy `shared` (fake `Jadro` bez adaptérů, docs/36 REQ 13).
 * **Jen pro testy** ([JenProTesty]).
 *
 * Tokeny z [tokenPotvrzeni] jsou označené jako testovací: `potvrdCasTelefonu` skutečného `core` je **nikdy
 * nepřijme** – je-li čas právě nevěrohodný, vrátí nový verdikt a nic nezapíše, je-li věrohodný, vrátí `Ok` také bez
 * zápisu. Jimi tedy nejde potvrdit čas ani omylem; token lze jen předat fake službě. Továrna
 * [rozhodnutiZarizeni] vyrobí instanci, kterou `nactiVolbuZ`/`potvrdPuvodniTelefon` skutečného `core` odmítnou
 * (`Neaktualni`, neodpovídá `core.rozhodnutiZarizeni`). Ostatní továrny nemají vazbu na DB.
 */
@JenProTesty
@Suppress("TooManyFunctions") // jedna továrna na veřejný model
object TestovaciTovarny {
    /** Testovací token potvrzení času; `potvrdCasTelefonu` skutečného `core` ho vždy odmítne. */
    fun tokenPotvrzeni(
        duvod: DuvodNeverohodnehoCasu = DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
        prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
        ted: Long = 0L,
    ): TokenPotvrzeni = TokenPotvrzeni(ted, duvod, prostredi, testovaci = true)

    /**
     * Výsledek `NeverohodnyCas`; [potvrditLze] = vloží testovací token (viz [tokenPotvrzeni]). Hodnoty jsou typované
     * jako ve výsledku `core`: [casPoslednihoZaznamu] (pravidlo 3, nebo kryté u 2a), [casFs] (pravidlo 4) a [rok]
     * (pravidla 1/5, nebo kryté u 2a); povinné jsou jen ty, které [duvod] (a [kryje]) vyžadují, jinak `require`.
     */
    @Suppress("LongParameterList") // továrna: všechny hodnoty výsledku
    fun neverohodnyCas(
        duvod: DuvodNeverohodnehoCasu = DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
        potvrditLze: Boolean = true,
        aktualniCas: Long = CAS_TESTU,
        casPoslednihoZaznamu: Long? = null,
        casFs: Long? = null,
        rok: Int? = null,
        ocekavanyCas: Long? = null,
        kryje: Set<DuvodNeverohodnehoCasu> = emptySet(),
    ): ProdejVysledek.NeverohodnyCas {
        val tol = KontrolaHodin.TOLERANCE_S
        val posledni = casPoslednihoZaznamu ?: aktualniCas.takeIf { duvod == PRED_POSLEDNIM || PRED_POSLEDNIM in kryje }
        val mezi = buildMap {
            if (PRED_POSLEDNIM in kryje) put(PRED_POSLEDNIM, requireNotNull(posledni) - tol)
            if (ROK_PRED in kryje) put(ROK_PRED, requireNotNull(rok) { "rok je povinný pro kryté pravidlo 5" }.toLong())
        }
        val mez = when (duvod) {
            PRED_POSLEDNIM -> requireNotNull(posledni) - tol

            DuvodNeverohodnehoCasu.PRED_CASEM_FS -> requireNotNull(casFs) { "casFs je povinný pro pravidlo 4" } - tol

            DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM, DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH ->
                requireNotNull(rok) { "rok je povinný pro $duvod" }.toLong()

            DuvodNeverohodnehoCasu.ODCHYLKA_OD_FS -> requireNotNull(ocekavanyCas) { "ocekavanyCas je povinný pro 2a" }

            else -> 0L
        }
        return ProdejVysledek.NeverohodnyCas(
            duvod,
            if (potvrditLze) tokenPotvrzeni(duvod, ted = aktualniCas) else null,
            ocekavanyCas,
            kryje,
            mez,
            aktualniCas,
            mezi,
        )
    }

    /** Rozhodnutí o zařízení (U10); není `core.rozhodnutiZarizeni`, `core` ji odmítne jako neaktuální. */
    @Suppress("LongParameterList") // továrna: všechna pole modelu
    fun rozhodnutiZarizeni(
        duvod: DuvodRozhodnuti = DuvodRozhodnuti.NOVA_DB,
        rok: Int? = null,
        aktualniZ: Int? = null,
        rozdily: List<RozdilRady> = emptyList(),
        trezorNedostupny: Boolean = false,
        puvodniTelefonPovolen: Boolean = false,
    ): RozhodnutiZarizeni = RozhodnutiZarizeni(
        duvod,
        rok,
        aktualniZ,
        rozdily,
        trezorNedostupny,
        puvodniTelefonPovolen,
        "0123456789abcdef",
    )

    /**
     * Volba Z (U10), jak ji vrací `nactiVolbuZ`: [vyloucena] určuje [VolbaZVysledek.Volba.volnaZ] (všech 9 Z tvrdě
     * vyloučeno = `volnaZ` prázdná) a [neuplnost] [VolbaZVysledek.Volba.uplne] / `navrhZ()`. Instance nenese token:
     * `zvolZ`/`zalozPokladnu` skutečného `core` ji odmítnou jako `Neaktualni`.
     */
    fun volbaZ(
        vyloucena: List<VyloucenaZ> = emptyList(),
        neuplnost: List<Neuplnost> = emptyList(),
    ): VolbaZVysledek.Volba = VolbaZVysledek.Volba(vyloucena, neuplnost)

    /** Souhrn fronty: klidný, **přepočtený** stav (`prepocteno = true`); [zmen] upraví zbylé hodnoty. */
    fun stavFronty(zmen: (StavFronty) -> StavFronty = { it }): StavFronty =
        zmen(StavFronty.POCATECNI.copy(prepocteno = true))

    /** Kurzor stránkování historie (poslední řádek stránky: `dat_trzby` a id) pro fake `HistoriePristup` v `shared`. */
    fun kurzorHistorie(datTrzby: Long, id: Long): KurzorHistorie = KurzorHistorie(datTrzby, id)

    fun novaTrzba(
        id: Long = 1,
        poradCis: String = "2710000001",
        datTrzby: Long = CAS_TESTU,
        varovani: List<VarovaniProdeje> = emptyList(),
        celkem: Halere = Halere(CASTKA_TESTU),
        typ: TypTrzby = TypTrzby.PRODEJ,
    ): NovaTrzba = NovaTrzba(TrzbaId(id), poradCis, datTrzby, varovani, celkem, typ)

    fun rezervaceQr(
        poradCis: String = "2710000001",
        castkaQr: Halere = Halere(CASTKA_TESTU),
        celkem: Halere = castkaQr,
        pridelen: Long = CAS_TESTU,
    ): RezervaceQr = RezervaceQr(poradCis, castkaQr, celkem, pridelen)

    /** Součty uzávěrky (docs/40 REQ-UE 4); bez úprav prázdná směna. */
    @Suppress("LongParameterList") // továrna: všechna pole modelu
    fun souhrnTrzeb(
        pocetProdeju: Int = 0,
        pocetStoren: Int = 0,
        prodejHotove: Halere = Halere(0),
        prodejQr: Halere = Halere(0),
        stornoHotove: Halere = Halere(0),
        stornoPrevod: Halere = Halere(0),
        vratkyBezVazby: Halere = Halere(0),
        pocetPropadlych: Int = 0,
        eetPotvrzeno: Int = 0,
        eetCeka: Int = 0,
        eetOdmitnuto: Int = 0,
        casOd: Long? = null,
        casDo: Long? = null,
    ): SouhrnTrzeb = SouhrnTrzeb(
        pocetProdeju,
        pocetStoren,
        prodejHotove,
        prodejQr,
        stornoHotove,
        stornoPrevod,
        vratkyBezVazby,
        pocetPropadlych,
        eetPotvrzeno,
        eetCeka,
        eetOdmitnuto,
        casOd,
        casDo,
    )

    fun trzbaKratce(
        id: Long = 1,
        poradCis: String = "2710000001",
        stav: StavEet = StavEet.CEKA,
        celkem: Halere = Halere(CASTKA_TESTU),
        datTrzby: Long = CAS_TESTU,
    ): TrzbaKratce = TrzbaKratce(TrzbaId(id), poradCis, stav, celkem, datTrzby)

    /** Návrh uzávěrky; nemá rozsah z DB, proto ho `uzavri` skutečného `core` vždy odmítne jako `Neaktualni`. */
    fun navrhUzaverky(
        souhrn: SouhrnTrzeb = souhrnTrzeb(),
        nepotvrzene: List<TrzbaKratce> = emptyList(),
        fronta: StavFronty = stavFronty(),
        navrhPocatku: Halere? = null,
    ): NavrhUzaverky = NavrhUzaverky(-1, -1, -1, souhrn, nepotvrzene, fronta, navrhPocatku)

    @Suppress("LongParameterList") // továrna: všechna pole modelu
    fun uzaverka(
        id: Long = 1,
        vytvoreno: Long = CAS_TESTU,
        souhrn: SouhrnTrzeb = souhrnTrzeb(),
        frontaCeka: Int = 0,
        frontaOdmitnuto: Int = 0,
        frontaPo24h: Int = 0,
        frontaPo48h: Int = 0,
        blokace: Set<Blokace> = emptySet(),
        hotovostPocatek: Halere? = null,
        hotovostKonec: Halere? = null,
    ): Uzaverka = Uzaverka(
        id,
        vytvoreno,
        souhrn,
        frontaCeka,
        frontaOdmitnuto,
        frontaPo24h,
        frontaPo48h,
        blokace,
        hotovostPocatek,
        hotovostKonec,
    )

    @Suppress("LongParameterList") // továrna: všechna pole modelu
    fun exportInfo(
        id: Long = 1,
        rok: Int = ROK_TESTU,
        vytvoreno: Long = CAS_TESTU,
        potvrzeno: Long? = null,
        overeno: Long? = null,
        otisk: String? = null,
        zastaraly: Boolean = false,
        nazevSouboru: String = NazvyExportu.rocni(EetEnvironment.PLAYGROUND, rok, id),
        pocetTrzeb: Int = 0,
        pocetCisel: Int = 0,
    ): ExportInfo =
        ExportInfo(id, rok, vytvoreno, potvrzeno, overeno, otisk, zastaraly, nazevSouboru, pocetTrzeb, pocetCisel)

    @Suppress("LongParameterList") // továrna: všechna pole modelu
    fun rokEvidence(
        rok: Int = ROK_TESTU,
        pocetCisel: Int = 0,
        pocetTrzeb: Int = 0,
        nepotvrzene: Int = 0,
        exporty: List<ExportInfo> = emptyList(),
        prekazkyUplnosti: Set<PrekazkaUplnosti> = emptySet(),
        odlozeneDb: Int = 0,
    ): RokEvidence = RokEvidence(rok, pocetCisel, pocetTrzeb, nepotvrzene, exporty, prekazkyUplnosti, odlozeneDb)

    fun rocniExport(rok: Int = ROK_TESTU, nepotvrzene: Int = 0): RocniExport = RocniExport(rok, nepotvrzene)

    private const val CAS_TESTU = 1_800_000_000L
    private const val CASTKA_TESTU = 10_000L
    private const val ROK_TESTU = 2027
}
