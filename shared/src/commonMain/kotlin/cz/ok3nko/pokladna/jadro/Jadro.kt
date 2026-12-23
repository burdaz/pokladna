package cz.ok3nko.pokladna.jadro

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.KonfiguracePokladny
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.RozhodnutiZarizeni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.export.Export
import cz.ok3nko.pokladna.core.fronta.EetFronta
import cz.ok3nko.pokladna.core.konfigurace.SpravaCertifikatu
import cz.ok3nko.pokladna.core.konfigurace.StavKlice
import cz.ok3nko.pokladna.core.model.Doplnek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import cz.ok3nko.pokladna.core.model.ZpusobVraceni
import cz.ok3nko.pokladna.core.nastaveni.NastaveniPokladny
import cz.ok3nko.pokladna.core.overeni.OvereniSpojeni
import cz.ok3nko.pokladna.core.platform.SpravaKlicu
import cz.ok3nko.pokladna.core.prodej.NovaTrzba
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.core.prodej.RezervaceQr
import cz.ok3nko.pokladna.core.prodej.TokenPotvrzeni
import cz.ok3nko.pokladna.core.prodej.VarovaniProdeje
import cz.ok3nko.pokladna.core.qr.VysledekQrPlatby
import cz.ok3nko.pokladna.core.uctenka.UctenkyService
import cz.ok3nko.pokladna.core.uctenka.VzhledUctenkyService
import cz.ok3nko.pokladna.core.uzaverka.Uzaverky
import cz.ok3nko.pokladna.core.zaloha.Zaloha
import cz.ok3nko.pokladna.jadro.historie.HistorieCore
import cz.ok3nko.pokladna.jadro.historie.HistoriePristup
import cz.ok3nko.pokladna.pozadi.RelacePokladny
import cz.ok3nko.pokladna.pozadi.StavRelace
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Tržba vzniklá prodejem (docs/33 kap. 3.3). `NovaTrzba` z `core` má interní konstruktor, proto UI pracuje s touto
 * kopií (testy `shared` ji umí vyrobit); převod dělá jen [JadroCore].
 */
data class HotovaTrzba(
    val id: TrzbaId,
    val poradCis: String,
    val datTrzby: Long,
    val varovani: List<VarovaniProdeje> = emptyList(),
    /** `celk_trzba` z `core` (REQ 6, u storna záporné); `null` jen u ručně vyrobené tržby v testech. */
    val celkem: Halere? = null,
    val typ: TypTrzby = TypTrzby.PRODEJ,
)

/**
 * Otevřená QR rezervace (docs/36 kap. 5). `RezervaceQr` z `core` má interní konstruktor, proto UI pracuje s touto
 * kopií; [castkaQr] = částka v QR, [celkem] = celá tržba, [pridelen] = čas přidělení čísla (epoch s).
 */
data class QrRezervace(val poradCis: String, val castkaQr: Halere, val celkem: Halere, val pridelen: Long) {
    /** Hotovostní část kombinované platby (docs/50); u čisté QR 0. */
    val castHotove: Halere get() = Halere(celkem.hodnota - castkaQr.hodnota)
}

/** Výřez `ProdejService`, který UI používá (docs/33 kap. 3.1, docs/36 kap. 5, REQ 21). */
@Suppress("TooManyFunctions") // 1:1 výřez `ProdejService` (prodej, QR, storno, čas)
interface ProdejPristup {
    /**
     * T1: [celkem] = přijatá hotovost, tedy součet položek na celé Kč (`zaokrouhlenaHotovost`); rozdíl doplní `core`
     * jako položku „Zaokrouhlení“ (docs/25 kap. 5.1).
     */
    suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere): ProdejVysledek<HotovaTrzba>

    suspend fun posledniTrzba(): ProdejVysledek<HotovaTrzba?>

    /** T2: přidělí číslo (= VS v QR) a rezervuje. */
    suspend fun rezervujQr(
        polozky: List<NovaPolozka>,
        celkem: Halere,
        castHotove: Halere = Halere(0),
    ): ProdejVysledek<QrRezervace>

    /** T2a: ruční „Zaplaceno“. */
    suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<HotovaTrzba>

    suspend fun zrusQr(poradCis: String): ProdejVysledek<Unit>

    /** Platba propadlé QR po restartu řady potvrzena obsluhou (před voláním povinné varování, docs/36 kap. 5.4). */
    suspend fun zaevidujPropadlouQr(poradCis: String, celkem: Halere, castHotove: Halere): ProdejVysledek<HotovaTrzba>

    suspend fun odmitniPropadlouQr(poradCis: String): ProdejVysledek<Unit>

    /** QR nepřišla, hotovost je převzatá: zrušit QR a prodat hotovostní část (docs/50 kap. 2). */
    suspend fun zrusQrProdejHotove(poradCis: String): ProdejVysledek<HotovaTrzba>

    /** Totéž pro QR propadlou po restartu řady (odmítnutí + prodej hotovostní části). */
    suspend fun odmitniPropadlouQrProdejHotove(poradCis: String): ProdejVysledek<HotovaTrzba>

    /** „Platba přišla“: nové číslo, tržba s časem stisku ze starého telefonu (`ProdejService.zaevidujQrPoObnove`). */
    suspend fun zaevidujQrPoObnove(poradCis: String): ProdejVysledek<HotovaTrzba>

    /** „Platba nepřišla“: odebere platbu ze seznamu (`ProdejService.odmitniQrPoObnove`). */
    suspend fun odmitniQrPoObnove(poradCis: String): ProdejVysledek<Unit>

    suspend fun otevrenaRezervace(): ProdejVysledek<QrRezervace?>

    /**
     * T3 (REQ 21): storno jako samostatná záporná tržba (`celkem = −castka`). UI v U4 posílá jen částku, **bez položek
     * a bez doplňku** (docs/36 kap. 4.2 bod 3): u [ZpusobVraceni.HOTOVE] celé Kč, haléřový zbytek jen `PREVOD`.
     */
    suspend fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni): ProdejVysledek<HotovaTrzba>

    /**
     * C3-REQ23: vratka bez vazby na prodej v této DB (`celkem = −castka`), jen částkou (bez položek a doplňku, jako
     * storno). [puvodniPoradCis] je už oříznuté UI (nebo `null`); formát podle [duvod] hlídá `core`.
     */
    suspend fun vratkaBezVazby(
        castka: Halere,
        zpusob: ZpusobVraceni,
        duvod: DuvodBezVazby,
        puvodniPoradCis: String?,
    ): ProdejVysledek<HotovaTrzba>

    /** Ověří čas bez vzniku tržby (docs/36 REQ 1): `NeverohodnyCas` nese token a hodnoty karty času, jinak `Ok`. */
    suspend fun overCas(): ProdejVysledek<Unit>

    /** Potvrzení hodin telefonu (token z `overCas` nebo z prodeje); `Ok` = potvrzeno, nebo čas už věrohodný. */
    suspend fun potvrdCasTelefonu(token: TokenPotvrzeni): ProdejVysledek<Unit>

    /**
     * Sestaví QR platbu pro otevřenou rezervaci [rezervace] (`QrPlatba.sestav`, prostředí z DB, nikdy z typu
     * buildu). `RezervaceNeplatna` = rezervace už není otevřená.
     */
    suspend fun sestavQr(
        rezervace: QrRezervace,
        iban: String?,
        zprava: String?,
        okamzita: Boolean,
    ): ProdejVysledek<VysledekQrPlatby>
}

/**
 * Tenká fasáda nad `PokladnaCore` (docs/33 kap. 3.1): jen to, co UI čte, a kvůli testům ViewModelů se dá nahradit
 * fake. Žádná logika.
 */
interface Jadro {
    val prodej: ProdejPristup
    val predvolby: PredvolbyPristup
    val konfigurace: KonfiguracePokladny
    val fronta: EetFronta
    val cas: StateFlow<StavCasu>
    val zdravi: StateFlow<ZdraviDb>
    val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?>
    val upozorneni: StateFlow<List<UpozorneniPriOtevreni>>
    val certifikaty: SpravaCertifikatu

    /** Prostředí otevřené DB (ne typ buildu): rozhoduje o PRODUKČNÍM chování UI. */
    val prostredi: EetEnvironment

    /** Volba Z, klon a potvrzení původního telefonu (U10a, docs/36 kap. 2.5). */
    val zarizeni: ZarizeniPristup

    /** Test spojení ověřovací zprávou (U10b); v PRODUKCI do fáze 5 `Zavreno`. */
    val overeni: OvereniSpojeni

    /** Údaje prodejce a účet pro QR (docs/34 kap. 3.2). */
    val nastaveni: NastaveniPokladny

    /** Historie tržeb a zařazení odmítnutých zpět (U3, docs/36 kap. 2.3). */
    val historie: HistoriePristup

    /** Uzávěrka a přehledy (docs/40, docs/35 kap. 6); rozhraní `core` se používá přímo. */
    val uzaverky: Uzaverky

    /** Export CSV a roční připomenutí (docs/40 kap. 6.1, docs/35 kap. 7, 9); rozhraní `core` se používá přímo. */
    val export: Export

    /** Roční mazání tržeb (docs/48); ve zkoušce [MazaniVypnute]. */
    val mazani: MazaniPristup

    /** Záloha dat pokladny (docs/41 kap. 6.4); rozhraní `core` se používá přímo. */
    val zaloha: Zaloha

    /** Účtenka na žádost (docs/34 kap. 9.1); rozhraní `core` se používá přímo. */
    val uctenky: UctenkyService

    /** Vlastní text na konci účtenky (docs/51 kap. 8); rozhraní `core` se používá přímo. */
    val vzhledUctenky: VzhledUctenkyService

    /** Přečte uloženou pokladnu (`konfigurace.pokladna()`). */
    suspend fun pokladna(): CtenaPokladna

    /** Je klíč aktivního certifikátu v tomto telefonu (jen čtení trezoru; chyba = `NEZJISTENO`). */
    suspend fun stavKlice(): StavKlice

    fun prepocitejCas()

    fun potvrd(u: UpozorneniPriOtevreni)
}

/**
 * Sestavovač obsahu QR; **povinný parametr bez výchozí hodnoty** u [JadroCore] i [ZdrojJadraRelace], aby zapomenuté
 * přepojení neprošlo překladem. Vybírá ho graf podle provozu: skutečný SPAYD (`QrPlatba::sestav`), nebo
 * ukázka bez platebních údajů ve zkoušce (`QrPlatba::ukazka`, docs/45 kap. 3.6).
 */
fun interface SestavovacQr {
    fun sestav(
        ibanText: String?,
        rezervace: RezervaceQr,
        zprava: String?,
        prostredi: EetEnvironment,
        okamzita: Boolean,
    ): VysledekQrPlatby
}

/**
 * [Jadro] nad skutečným `PokladnaCore`. [zkusebni] (povinný, bez výchozí hodnoty) = zkušební proces: UI čte frontu
 * z [ZkusebniFronta] (nic nečeká ani neblokuje), skutečná fronta `core` se k UI nedostane (docs/45 kap. 3.3).
 */
class JadroCore(
    private val core: PokladnaCore,
    klice: SpravaKlicu,
    private val sestavQr: SestavovacQr,
    zkusebni: Boolean,
) : Jadro {
    private val frontaUi: EetFronta = frontaProUi(zkusebni, core.fronta)

    @Suppress("TooManyFunctions") // tenký adaptér 1:1 nad `ProdejService`
    override val prodej: ProdejPristup = object : ProdejPristup {
        override suspend fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere) =
            core.prodej.prodejHotove(polozky, celkem, Doplnek.Zaokrouhleni).mapuj { it.naHotovou() }

        override suspend fun posledniTrzba() = core.prodej.posledniTrzba().mapuj { it?.naHotovou() }

        override suspend fun rezervujQr(polozky: List<NovaPolozka>, celkem: Halere, castHotove: Halere) =
            core.prodej.rezervujQr(polozky, celkem, castHotove).mapuj { it.naKopii() }

        override suspend fun zaplacenoQr(poradCis: String, celkem: Halere, castHotove: Halere) =
            core.prodej.zaplacenoQr(poradCis, celkem, castHotove).mapuj { it.naHotovou() }

        override suspend fun zrusQr(poradCis: String) = core.prodej.zrusQr(poradCis)

        override suspend fun zaevidujPropadlouQr(poradCis: String, celkem: Halere, castHotove: Halere) =
            core.prodej.zaevidujPropadlouQr(poradCis, celkem, castHotove).mapuj { it.naHotovou() }

        override suspend fun odmitniPropadlouQr(poradCis: String) = core.prodej.odmitniPropadlouQr(poradCis)

        override suspend fun zrusQrProdejHotove(poradCis: String) =
            core.prodej.zrusQrProdejHotove(poradCis).mapuj { it.naHotovou() }

        override suspend fun odmitniPropadlouQrProdejHotove(poradCis: String) =
            core.prodej.odmitniPropadlouQrProdejHotove(poradCis).mapuj { it.naHotovou() }

        override suspend fun zaevidujQrPoObnove(poradCis: String) =
            core.prodej.zaevidujQrPoObnove(poradCis).mapuj { it.naHotovou() }

        override suspend fun odmitniQrPoObnove(poradCis: String) = core.prodej.odmitniQrPoObnove(poradCis)

        override suspend fun otevrenaRezervace() = core.prodej.otevrenaRezervace().mapuj { it?.naKopii() }

        override suspend fun storno(puvodni: TrzbaId, castka: Halere, zpusob: ZpusobVraceni) =
            core.prodej.storno(puvodni, castka, zpusob).mapuj { it.naHotovou() }

        override suspend fun vratkaBezVazby(
            castka: Halere,
            zpusob: ZpusobVraceni,
            duvod: DuvodBezVazby,
            puvodniPoradCis: String?,
        ) = core.prodej.vratkaBezVazby(castka, zpusob, duvod, puvodniPoradCis).mapuj { it.naHotovou() }

        override suspend fun overCas() = core.prodej.overCas()

        override suspend fun potvrdCasTelefonu(token: TokenPotvrzeni) = core.prodej.potvrdCasTelefonu(token)

        override suspend fun sestavQr(
            rezervace: QrRezervace,
            iban: String?,
            zprava: String?,
            okamzita: Boolean,
        ): ProdejVysledek<VysledekQrPlatby> {
            // `RezervaceQr` jde vyrobit jen v `core`: znovu se přečte otevřená rezervace a ověří se shoda čísla
            return when (val o = core.prodej.otevrenaRezervace()) {
                is ProdejVysledek.Ok -> {
                    val r = o.hodnota
                    if (r == null || r.poradCis != rezervace.poradCis) {
                        ProdejVysledek.RezervaceNeplatna
                    } else {
                        ProdejVysledek.Ok(sestavQr.sestav(iban, r, zprava, core.prostredi, okamzita))
                    }
                }

                else -> o.mapuj { error("jen Ok se mapuje") }
            }
        }
    }
    override val predvolby: PredvolbyPristup = PredvolbyPristupCore(core.predvolby)
    override val konfigurace: KonfiguracePokladny get() = core.konfigurace
    override val fronta: EetFronta get() = frontaUi
    override val cas: StateFlow<StavCasu> get() = core.cas
    override val zdravi: StateFlow<ZdraviDb> get() = core.zdravi
    override val rozhodnutiZarizeni: StateFlow<RozhodnutiZarizeni?> get() = core.rozhodnutiZarizeni
    override val upozorneni: StateFlow<List<UpozorneniPriOtevreni>> get() = core.upozorneni
    override val certifikaty: SpravaCertifikatu = core.spravaCertifikatu(klice)
    override val prostredi: EetEnvironment get() = core.prostredi
    override val zarizeni: ZarizeniPristup = ZarizeniCore(core)
    override val overeni: OvereniSpojeni get() = core.overeni
    override val nastaveni: NastaveniPokladny get() = core.nastaveni
    override val historie: HistoriePristup = HistorieCore(core.historie, frontaUi)
    override val uzaverky: Uzaverky get() = core.uzaverky
    override val export: Export get() = core.export
    override val mazani: MazaniPristup = mazaniProUi(zkusebni, core.mazani)
    override val zaloha: Zaloha = zalohaProUi(zkusebni, core.zaloha)
    override val uctenky: UctenkyService get() = core.uctenky
    override val vzhledUctenky: VzhledUctenkyService get() = core.vzhledUctenky

    override suspend fun pokladna(): CtenaPokladna = when (val p = core.konfigurace.pokladna()) {
        is ProdejVysledek.Ok -> p.hodnota?.let {
            CtenaPokladna.Existuje(UdajePokladny(it.eicPopl, it.idJednotky, it.idPokl, it.mezniDobaMs))
        } ?: CtenaPokladna.Zadna

        else -> CtenaPokladna.Nedostupna
    }

    override suspend fun stavKlice(): StavKlice = core.stavKliceCertifikatu()

    override fun prepocitejCas() = core.prepocitejCas()

    override fun potvrd(u: UpozorneniPriOtevreni) = core.potvrd(u)
}

private fun NovaTrzba.naHotovou() = HotovaTrzba(id, poradCis, datTrzby, varovani, celkem, typ)

private fun RezervaceQr.naKopii() = QrRezervace(poradCis, castkaQr, celkem, pridelen)

@Suppress("UNCHECKED_CAST") // každá jiná větev než Ok je ProdejVysledek<Nothing>
private inline fun <T, R> ProdejVysledek<T>.mapuj(f: (T) -> R): ProdejVysledek<R> = when (this) {
    is ProdejVysledek.Ok -> ProdejVysledek.Ok(f(hodnota))
    else -> this as ProdejVysledek<R>
}

/** Stav evidence z pohledu UI; obdoba `StavRelace` s [Jadro] místo `PokladnaCore` (testovatelné). */
sealed interface StavJadra {
    data object Neotevreno : StavJadra

    data object Otevira : StavJadra

    /** PRODUKCE: DB ještě neexistuje → onboarding ji založí po potvrzení odpovědnosti (U10a). */
    data class ZadnaDb(val odlozene: Boolean = false) : StavJadra

    class Otevreno(val jadro: Jadro) : StavJadra

    class Chyba(val vysledek: OtevreniVysledek) : StavJadra
}

/** Jediný zdroj stavu evidence pro ViewModely; instanci [Jadro] je třeba brát vždy z aktuálního stavu. */
interface ZdrojJadra {
    val stav: StateFlow<StavJadra>
}

/** [ZdrojJadra] nad [RelacePokladny] (docs/33 kap. 3.1); [Jadro] se pro stejné `PokladnaCore` znovupoužije. */
class ZdrojJadraRelace(
    relace: RelacePokladny,
    private val klice: SpravaKlicu,
    scope: CoroutineScope,
    private val sestavQr: SestavovacQr,
    /** Rozhoduje o náhradě fronty a zálohy; čte ho i test grafu (v ostrém provozu nikdy `true`). */
    internal val zkusebni: Boolean,
) : ZdrojJadra {
    private var posledni: JadroCore? = null
    private var posledniCore: PokladnaCore? = null

    override val stav: StateFlow<StavJadra> =
        relace.stav.map { mapuj(it) }.stateIn(scope, SharingStarted.Eagerly, mapuj(relace.stav.value))

    private fun mapuj(s: StavRelace): StavJadra = when (s) {
        StavRelace.Neotevreno -> StavJadra.Neotevreno

        StavRelace.Otevira -> StavJadra.Otevira

        is StavRelace.ZadnaDb -> StavJadra.ZadnaDb(s.odlozene)

        is StavRelace.Chyba -> StavJadra.Chyba(s.vysledek)

        is StavRelace.Otevreno -> StavJadra.Otevreno(
            posledni.takeIf { posledniCore === s.core } ?: JadroCore(s.core, klice, sestavQr, zkusebni).also {
                posledni = it
                posledniCore = s.core
            },
        )
    }
}

/** Přečtená konfigurace pokladny (`Pokladna` z `core` má interní konstruktor, UI pracuje s [UdajePokladny]). */
sealed interface CtenaPokladna {
    data object Zadna : CtenaPokladna

    data class Existuje(val udaje: UdajePokladny) : CtenaPokladna

    /** Chyba čtení (`DbNedostupna`, `Chyba`, …) ≠ prázdná DB. */
    data object Nedostupna : CtenaPokladna
}
