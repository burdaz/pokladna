package cz.ok3nko.pokladna.core.testovani

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.RezervaceQr
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje

/**
 * Označení API **jen pro testy** (docs/36 REQ 13): použití vyžaduje `@OptIn(JenProTesty::class)` (chyba překladu bez
 * něj), takže ho produkční kód nepoužije omylem.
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
 * Tokeny z [tokenPotvrzeni] jsou označené jako testovací: `potvrdCasTelefonu` skutečného `core` je **vždy odmítne**
 * (vrátí nový verdikt, nic nezapíše), takže jimi nejde potvrdit čas ani omylem; token lze tedy jen předat fake
 * službě. Ostatní továrny nemají vazbu na DB (nic se neověřuje proti stavu `core`).
 */
@JenProTesty
object TestovaciTovarny {
    /** Testovací token potvrzení času; `potvrdCasTelefonu` skutečného `core` ho vždy odmítne. */
    fun tokenPotvrzeni(
        duvod: DuvodNeverohodnehoCasu = DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
        prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
        ted: Long = 0L,
    ): TokenPotvrzeni = TokenPotvrzeni(ted, duvod, prostredi, testovaci = true)

    /** Výsledek `NeverohodnyCas`; [potvrditLze] = vloží testovací token (viz [tokenPotvrzeni]). */
    fun neverohodnyCas(
        duvod: DuvodNeverohodnehoCasu = DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
        potvrditLze: Boolean = true,
        mez: Long = 0L,
        aktualniCas: Long = 0L,
        ocekavanyCas: Long? = null,
        kryje: Set<DuvodNeverohodnehoCasu> = emptySet(),
    ): ProdejVysledek.NeverohodnyCas = ProdejVysledek.NeverohodnyCas(
        duvod,
        if (potvrditLze) tokenPotvrzeni(duvod, ted = aktualniCas) else null,
        ocekavanyCas,
        kryje,
        mez,
        aktualniCas,
    )

    fun novaTrzba(
        id: Long = 1,
        poradCis: String = "2710000001",
        datTrzby: Long = CAS_TESTU,
        varovani: List<VarovaniProdeje> = emptyList(),
    ): NovaTrzba = NovaTrzba(TrzbaId(id), poradCis, datTrzby, varovani)

    fun rezervaceQr(
        poradCis: String = "2710000001",
        castkaQr: Halere = Halere(CASTKA_TESTU),
        celkem: Halere = castkaQr,
        pridelen: Long = CAS_TESTU,
    ): RezervaceQr = RezervaceQr(poradCis, castkaQr, celkem, pridelen)

    private const val CAS_TESTU = 1_800_000_000L
    private const val CASTKA_TESTU = 10_000L
}
