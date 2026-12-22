package cz.ok3nko.pokladna.core.uzaverka

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.TrzbaId
import kotlin.time.Duration

/**
 * Součty tržeb rozsahu nebo období (docs/35 kap. 6.2). Hotovost zahrnuje zaokrouhlení a spropitné (docs/25 kap. 5.1);
 * [prodejQr] a [stornoPrevod] jsou částky převodem; [vratkyBezVazby] jsou storna bez vazby na prodej
 * (součet `celk_trzba`).
 * `ODMITNUTA` se v UI ukazuje jako „nezaevidováno“.
 */
class SouhrnTrzeb internal constructor(
    val pocetProdeju: Int,
    val pocetStoren: Int,
    val prodejHotove: Halere,
    val prodejQr: Halere,
    val stornoHotove: Halere,
    val stornoPrevod: Halere,
    val vratkyBezVazby: Halere,
    val pocetPropadlych: Int,
    val eetPotvrzeno: Int,
    val eetCeka: Int,
    val eetOdmitnuto: Int,
    val casOd: Long?,
    val casDo: Long?,
) {
    /** Očekávaná hotovost v pokladně: [pocatek] + prodej hotově + storno hotově (storno je záporné). */
    fun ocekavanaHotovost(pocatek: Halere): Halere =
        Halere(pocatek.hodnota + prodejHotove.hodnota + stornoHotove.hodnota)
}

/** Nepotvrzená tržba rozsahu uzávěrky (stav `ODMITNUTA` = „nezaevidováno“). */
class TrzbaKratce internal constructor(
    val id: TrzbaId,
    val poradCis: String,
    val stav: StavEet,
    val celkem: Halere,
    val datTrzby: Long,
)

/**
 * Návrh uzávěrky pro obrazovku: součty, nepotvrzené tržby (nejvýš 50) a stav fronty po pokusu o doslání. Rozsah
 * ([trzbaPo], [trzbaDo]) je jen podklad kontroly aktuálnosti; [uzavri][Uzaverky.uzavri] vše přepočítá z DB.
 * [navrhPocatku] = hotovost v pokladně na konci předchozí uzávěrky.
 */
class NavrhUzaverky internal constructor(
    internal val trzbaPo: Long,
    internal val trzbaDo: Long,
    /** Id poslední uzávěrky při návrhu (0 = žádná): druhé uzavření téhož návrhu, i prázdného, je `Neaktualni`. */
    internal val posledniId: Long,
    val souhrn: SouhrnTrzeb,
    val nepotvrzene: List<TrzbaKratce>,
    val fronta: StavFronty,
    val navrhPocatku: Halere?,
)

/** Neměnná uzávěrka (snímek při uzavření; nic se po ní nepřepočítává). */
class Uzaverka internal constructor(
    val id: Long,
    val vytvoreno: Long,
    val souhrn: SouhrnTrzeb,
    val frontaCeka: Int,
    val frontaOdmitnuto: Int,
    val frontaPo24h: Int,
    val frontaPo48h: Int,
    val blokace: Set<Blokace>,
    val hotovostPocatek: Halere?,
    val hotovostKonec: Halere?,
) {
    /**
     * Skutečný konec minus očekávaný ([SouhrnTrzeb.ocekavanaHotovost]); `null`, když chybí počátek nebo konec.
     * Počítá se, neukládá se.
     */
    val rozdilHotovosti: Halere?
        get() {
            val p = hotovostPocatek ?: return null
            val k = hotovostKonec ?: return null
            return Halere(k.hodnota - souhrn.ocekavanaHotovost(p).hodnota)
        }

    override fun toString() = "Uzaverka(id=$id)"
}

/** Výsledek operací uzávěrky (docs/35 kap. 6.4). */
sealed interface UzaverkaVysledek<out T> {
    data class Ok<T>(val hodnota: T) : UzaverkaVysledek<T>

    /** Existuje otevřená QR rezervace [poradCis]: číslo by jinak propadlo mimo uzávěrku. */
    data class OtevrenaRezervace(val poradCis: String) : UzaverkaVysledek<Nothing>

    /** Od návrhu přibyla tržba nebo uzávěrka, nebo se změnily součty (roční mazání): načtěte návrh znovu. */
    data object Neaktualni : UzaverkaVysledek<Nothing>

    data class NeplatnyVstup(val pole: List<String>) : UzaverkaVysledek<Nothing>

    data object JenOvereni : UzaverkaVysledek<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : UzaverkaVysledek<Nothing>

    data class Chyba(val typ: String) : UzaverkaVysledek<Nothing>
}

/** Uzávěrka a přehledy (docs/35 kap. 6): směnová, podle `trzba.id`, bez PIN, prázdná povolena. */
interface Uzaverky {
    /** Přehled [od, doExkl) podle `dat_trzby`; nic se nezapisuje. */
    suspend fun prehled(od: Long, doExkl: Long): UzaverkaVysledek<SouhrnTrzeb>

    /** Přehled kalendářního dne (Europe/Prague) okamžiku [ted]. */
    suspend fun prehledDne(ted: Long): UzaverkaVysledek<SouhrnTrzeb>

    /**
     * Návrh uzávěrky od poslední uzávěrky do teď; předtím se pokusí doslat tržby (nejvýš [limitDoslani]). Fronta
     * pokus nezačne, když limit nestačí na timeout opakování (`max(mezní doba, 10 s)`, nejvýš 20 s) + rezervu fronty
     * 2 s. `null` (výchozí) = dopočte se z konfigurace fronty: timeout opakování + rezerva fronty + 3 s, tedy 15 s
     * při výchozí mezní době a až 25 s při mezní době 20 s.
     */
    suspend fun navrh(limitDoslani: Duration? = null): UzaverkaVysledek<NavrhUzaverky>

    /**
     * Uzavře směnu: v jedné zápisové transakci přepočítá rozsah a součty a uloží je. Jiný rozsah, počty
     * nebo částky než v [navrh] = [UzaverkaVysledek.Neaktualni] (stavy EET se měnit smí). Hotovost v pokladně
     * ([hotovostPocatek], [hotovostKonec]) je nepovinná.
     */
    suspend fun uzavri(
        navrh: NavrhUzaverky,
        hotovostPocatek: Halere?,
        hotovostKonec: Halere?,
    ): UzaverkaVysledek<Uzaverka>

    /** Uzávěrky od nejnovější; [predId] = pokračování před touto uzávěrkou. */
    suspend fun seznam(predId: Long? = null, limit: Int = 50): UzaverkaVysledek<List<Uzaverka>>

    /** Uzávěrka podle [id]; `Ok(null)` = neexistuje (docs/40 REQ-UE 1). */
    suspend fun podleId(id: Long): UzaverkaVysledek<Uzaverka?>
}
