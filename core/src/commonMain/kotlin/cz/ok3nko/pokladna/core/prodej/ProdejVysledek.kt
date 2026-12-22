package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.format.PragueTime
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.DuvodPropadnuti
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.rada.KontrolaHodin

// Výsledky prodeje (docs/25 kap. 2.1). Typy s tokenem nejsou `data class` (copy(), bezpecak).

/** Otevřená QR rezervace (T2): [castkaQr] = částka v QR, [celkem] = celá tržba, [pridelen] = čas přidělení. */
class RezervaceQr internal constructor(
    val poradCis: String,
    val castkaQr: Halere,
    val celkem: Halere,
    val pridelen: Long,
) {
    override fun toString() = "RezervaceQr($poradCis, qr=${castkaQr.hodnota}, celkem=${celkem.hodnota})"
}

/**
 * Vzniklá tržba (stav `CEKA`, první pokus PR 6). [celkem] = `celk_trzba` (u storna záporné), [typ] = `trzba.typ`.
 */
class NovaTrzba internal constructor(
    val id: TrzbaId,
    val poradCis: String,
    val datTrzby: Long,
    val varovani: List<VarovaniProdeje>,
    val celkem: Halere,
    val typ: TypTrzby,
) {
    override fun toString() = "NovaTrzba(${id.hodnota}, $poradCis, $datTrzby, $varovani, ${celkem.hodnota}, $typ)"
}

/** Varování, která prodej nezastaví (UI je ukáže). */
sealed interface VarovaniProdeje {
    /** Trezor nese položku řady v roce za aktuálním rokem, který nic nepotvrzuje (`ODCHYLKA_CASU`, kap. 4.3). */
    data class OdlehlyRokVTrezoru(val rok: Int) : VarovaniProdeje

    /** `dat_trzby` před minimálním datem prostředí (docs/02 1.1; FS vrátí varování 5). */
    data object PredMinimalnimDatem : VarovaniProdeje

    /** QR dokončena víc než 1 h po přidělení čísla (kontrolor 5). */
    data class DokoncenoPozde(val pridelen: Long) : VarovaniProdeje

    /** P3 A: storno tržby, kterou FS odmítl – UI varuje a vede k nápravě původní tržby. */
    data object PuvodniOdmitnuta : VarovaniProdeje

    /**
     * Hodiny telefonu se od času FS liší o víc než 2 min (docs/29 kap. 4.2, jen při živé kotvě); [odchylkaS] > 0 =
     * hodiny napřed.
     */
    data class OdchylkaCasu(val odchylkaS: Long) : VarovaniProdeje
}

/**
 * Propadlé číslo (mezera v řadě, docs/25 kap. 7). [poRestartu] = propadlo při volbě Z po `RESTART_RADY`;
 * [zaevidovanoJako] = nové číslo, pod kterým je zaplacená QR zaevidovaná (Q4 A), jinak `null`.
 */
data class PropadleCislo(
    val poradCis: String,
    val duvod: DuvodPropadnuti,
    val pridelen: Long,
    val uzavren: Long,
    val castkaQr: Halere?,
    val celkem: Halere?,
    val poRestartu: Boolean = false,
    val zaevidovanoJako: String? = null,
)

/**
 * Token potvrzení času (P2 A, P1 A): vzniká jen v `core`, nese čas, důvod verdiktu a prostředí (bezpecak 5:
 * token z playgroundu neplatí v PRODUKCI). Ne data class.
 */
class TokenPotvrzeni internal constructor(
    internal val ted: Long,
    internal val duvod: DuvodNeverohodnehoCasu,
    internal val prostredi: EetEnvironment,
    /** `ODCHYLKA_OD_FS`: potvrzovaná odchylka v ms (potvrzení platí jen pro tutéž, ±120 s). */
    internal val odchylkaMs: Long? = null,
    /** `ODCHYLKA_OD_FS`: pravidla 3 a 5, která potvrzení kryje (musí se shodovat při potvrzení). */
    internal val kryje: Set<DuvodNeverohodnehoCasu> = emptySet(),
    /** Token z `TestovaciTovarny`: `potvrdCasTelefonu` ho vždy odmítne (nikdy nic nezapíše). */
    internal val testovaci: Boolean = false,
) {
    override fun toString() = "TokenPotvrzeni($duvod)"
}

/** Výsledek operace prodeje. Ven propadá jen `CancellationException` před vstupem do transakce (kap. 3.2). */
sealed interface ProdejVysledek<out T> {
    data class Ok<T>(val hodnota: T) : ProdejVysledek<T>

    data class ZarizeniNeovereno(val duvod: DuvodBlokaceProdeje) : ProdejVysledek<Nothing>

    /**
     * [potvrzeni] ≠ `null` = obsluha smí čas potvrdit (`potvrdCasTelefonu`, za PINem). [ocekavanyCas] = odhad času FS
     * (epoch s, jen pro informaci u `ODCHYLKA_OD_FS`; UI vede k zapnutí automatického času, ne k opsání). [kryje] =
     * potvrditelná pravidla 3 a 5, která potvrzení odchylky kryje (UI ukáže jejich údaje).
     *
     * Hodnoty pro text karty času (docs/36 REQ 9) jsou typované vlastnosti [casPoslednihoZaznamu], [casFs], [rok] a
     * [aktualniRok]; u `ODCHYLKA_OD_FS` jsou vyplněné i pro pravidla z [kryje]. [aktualniCas] = čas telefonu
     * (epoch s), s nímž se kontrola vyhodnotila.
     */
    class NeverohodnyCas(
        val duvod: DuvodNeverohodnehoCasu,
        val potvrzeni: TokenPotvrzeni?,
        val ocekavanyCas: Long? = null,
        val kryje: Set<DuvodNeverohodnehoCasu> = emptySet(),
        /** Surová mez verdiktu (význam podle důvodu: čas − tolerance, nebo rok); navenek jen typované vlastnosti. */
        internal val mez: Long = 0L,
        val aktualniCas: Long = 0L,
        /** `ODCHYLKA_OD_FS`: meze pravidel z [kryje]. */
        internal val mezeKryje: Map<DuvodNeverohodnehoCasu, Long> = emptyMap(),
    ) : ProdejVysledek<Nothing> {
        private fun mezPravidla(d: DuvodNeverohodnehoCasu): Long? = if (duvod == d) mez else mezeKryje[d]

        /** Čas posledního vlastního záznamu (epoch s): pravidlo 3 samo, nebo kryté 2a; jinak `null`. */
        val casPoslednihoZaznamu: Long?
            get() = mezPravidla(DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM)?.let { it + KontrolaHodin.TOLERANCE_S }

        /** Nejvyšší známý čas FS (epoch s) u `PRED_CASEM_FS`, jinak `null`. */
        val casFs: Long?
            get() = mez.takeIf { duvod == DuvodNeverohodnehoCasu.PRED_CASEM_FS }?.let { it + KontrolaHodin.TOLERANCE_S }

        /**
         * Rok, který hodiny nesplnily: `ROK_PRED_POTVRZENYM` (potvrzený rok; i kryté 2a) nebo `ROK_MIMO_ROZSAH` (rok
         * z hodin); jinak `null`.
         */
        val rok: Int?
            get() = (
                mezPravidla(DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM)
                    ?: mez.takeIf { duvod == DuvodNeverohodnehoCasu.ROK_MIMO_ROZSAH }
                )?.toInt()

        /** Rok podle hodin telefonu v [aktualniCas] (Praha), `null` když čas nebyl předán (0). */
        val aktualniRok: Int? get() = aktualniCas.takeIf { it != 0L }?.let { PragueTime.rok(it) }

        override fun toString() = "NeverohodnyCas($duvod, potvrditLze=${potvrzeni != null})"
    }

    /** `rozhodnutiZarizeni` = `RESTART_RADY` (vznikl právě teď nebo trvá). */
    data object RestartRady : ProdejVysledek<Nothing>

    data object Nenakonfigurovano : ProdejVysledek<Nothing>

    /** R22: DB jen pro ověřovací zprávy – žádný prodej. */
    data object JenOvereni : ProdejVysledek<Nothing>

    data class NeplatnyVstup(val chyba: ChybaVstupu) : ProdejVysledek<Nothing>

    data class RezervaceExistuje(val poradCis: String) : ProdejVysledek<Nothing>

    data object RezervaceNeplatna : ProdejVysledek<Nothing>

    /**
     * V PRODUKCI nesmí vzniknout tržba ani rezervace čísla; nic se nezapíše, číslo se nespotřebuje. PLAYGROUND se
     * netýká. Dva důvody:
     * - brána B-2 (docs/28 F6, docs/36 kap. 1 bod 9), dokud `PolitikaProstredi` nepovolí ostrý provoz (od fáze 5
     *   povolen). Jediná výjimka je stisk „Zaplaceno“ při trvajícím `RESTART_RADY` (`zaplacenoQr` vrátí `RestartRady`
     *   a zapíše jen záznam stisku; onboarding U10a); `zaevidujPropadlouQr` pak vrátí toto, `odmitniPropadlouQr`
     *   projde;
     * - vypínač QR v PRODUKCI (`PolitikaProstredi.QR_V_PRODUKCI`, od 19. 12. 2026 zapnuto): při vypnutí jen
     *   `rezervujQr` vrátí toto před transakcí; existující rezervaci jde dál zaplatit, zaevidovat, zrušit i odmítnout.
     */
    data object ProstrediNepovoleno : ProdejVysledek<Nothing>

    /**
     * `zrusQr`: u rezervace je zapsaný stisk „Zaplaceno“ před restartem řady (`QR_PO_RESTARTU zaplaceno;…`) – platba
     * mohla přijít, rezervace se nezruší (docs/36 REQ 22). Řešení je až po vyřešení `RESTART_RADY` (`zvolZ`: číslo pak
     * propadne a vyřídí se `zaevidujPropadlouQr` / `odmitniPropadlouQr`). Trvá-li restart, UI vede k volbě Z; netrvá-li
     * (rezervace zůstala `REZERVOVANO` se stiskem), UI znovu pošle `zaplacenoQr` (dokončí tržbu, nebo vyvolá restart).
     */
    data object ZaplacenoPredRestartem : ProdejVysledek<Nothing>

    /**
     * Propadlá QR po restartu je už vyřízená (Q1, Q4 A): [zaevidovanoJako] = nové číslo, pod kterým je zaevidovaná;
     * `null` = platba odmítnuta.
     */
    data class UzVyrizeno(val zaevidovanoJako: String?) : ProdejVysledek<Nothing>

    data object NesouladCastky : ProdejVysledek<Nothing>

    /**
     * Storno nebo vratku nelze. [prodej] jen u [DuvodStorna.PRODEJ_V_POKLADNE]: tržba prodeje k otevření Detailu
     * (storno s vazbou) – u QR zaevidované po restartu řady tržba pod novým číslem, ne zadané propadlé číslo.
     */
    data class StornoNelze(val duvod: DuvodStorna, val prodej: TrzbaId? = null) : ProdejVysledek<Nothing>

    /** `n > 9 999 999` v řadě (rok, Z). */
    data object RadaVycerpana : ProdejVysledek<Nothing>

    /** Data tržby neprošla kontrolou (`EetPriprava.kontrolaDat`, limit 512 B); číslo se nespotřebovalo. */
    data object NeplatnaData : ProdejVysledek<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : ProdejVysledek<Nothing>

    /**
     * Chyba programu nebo zápisu; [typ] = jen název třídy výjimky. [plneUloziste] = v telefonu došlo místo
     * (SQLITE_FULL), nic se nezapsalo a po uvolnění místa jde operaci zopakovat.
     */
    data class Chyba(val typ: String, val plneUloziste: Boolean = false) : ProdejVysledek<Nothing>
}

/** Proč prodej v PRODUKCI stojí (`overZarizeniProProdej`, docs/25 kap. 3.3, 3.4). */
enum class DuvodBlokaceProdeje {
    ROZHODNUTI_ZARIZENI,
    ZNACKA_NEZAPSANA,
    TREZOR_DLOUHODOBE,
    ZNACKA_DLOUHODOBE,

    /** Trezor nepodporuje stav řady (fail-closed, bezpecak V2). */
    TREZOR_BEZ_PODPORY,
}

/** Důvod nevěrohodného času (docs/25 kap. 4.2). */
enum class DuvodNeverohodnehoCasu {
    ROK_MIMO_ROZSAH,
    PRED_VERZI_APLIKACE,
    PRED_POSLEDNIM_ZAZNAMEM,
    PRED_CASEM_FS,
    ROK_PRED_POTVRZENYM,
    OVERIT_DATUM,

    /** Pravidlo 2a (docs/29): živá kotva ukazuje odchylku nad 10 min od času FS; potvrditelné za PINem. */
    ODCHYLKA_OD_FS,
}

/** Neplatný vstup prodeje (docs/25 kap. 5.1). */
sealed interface ChybaVstupu {
    data object CastkaMimoRozsah : ChybaVstupu

    data object CastHotoveNeplatna : ChybaVstupu

    /** QR část (celkem − hotově) nad 9 999 999,99 Kč (limit SPAYD, docs/34 U6); číslo se nespotřebuje. */
    data object CastkaQrMimoRozsah : ChybaVstupu

    data object SoucetPolozek : ChybaVstupu

    /** Položka s indexem [index] (od 0). */
    data class Polozka(val index: Int) : ChybaVstupu

    data object PrilisPolozek : ChybaVstupu

    data object Doplnek : ChybaVstupu

    /**
     * Vratka bez vazby (docs/38 kap. 6.2): číslo původního prodeje neodpovídá důvodu – u `PRODEJ_NEDOSTUPNY` 10 číslic,
     * u `JINE_ZARIZENI` `porad_cis` podle XSD (1–25 znaků `[0-9a-zA-Z.,:;/#_ -]`); prázdný řetězec je chyba (bez čísla
     * = `null`). Také budoucí číslo vlastní řady (rok a Z pokladny, pořadí nad posledním vydaným podle DB i trezoru),
     * které tato pokladna teprve vydá. Číslo dokladu se nespotřebuje.
     */
    data object PuvodniCislo : ChybaVstupu
}

/** Proč storno nejde (docs/25 kap. 5.5; P3 A: odmítnutou tržbu stornovat lze). */
enum class DuvodStorna {
    PUVODNI_NEEXISTUJE,
    NENI_PRODEJ,
    PREVYSUJE_ZBYTEK,

    /**
     * Vratka bez vazby (docs/38 kap. 6.2): prodej je v této pokladně (číslo je tržbou typu PRODEJ v této DB, nebo
     * propadlým QR číslem zaevidovaným po restartu řady pod novým číslem) – storno z Historie (s vazbou a zbytkem);
     * tržbu nese [ProdejVysledek.StornoNelze.prodej].
     */
    PRODEJ_V_POKLADNE,

    /**
     * Vratka bez vazby (docs/38 kap. 6.2): číslo patří této pokladně, ale není to prodej (storno, vratka, propadlé nebo
     * otevřené QR, číslo bez tržby) – vratku s ním nelze.
     */
    CISLO_TETO_POKLADNY,
}
