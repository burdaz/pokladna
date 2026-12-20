package cz.ok3nko.pokladna.core.historie

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.VarovaniFs
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby
import kotlinx.coroutines.flow.Flow

/** Výchozí velikost stránky [Historie.seznam]. */
const val VYCHOZI_LIMIT = 50

/** Nejvyšší velikost stránky [Historie.seznam]; větší [limit][Historie.seznam] se ořízne (1–[MAX_LIMIT]). */
const val MAX_LIMIT = 200

/**
 * Historie tržeb (docs/38 kap. 2, docs/36 REQ 17): stránkovaný seznam od nejnovější, detail tržby a signál změn.
 * Jen čtení – nic se nezapisuje; zásahy (`znovuZaradit`, `znovuZaraditVse`, `uvolnitBlokaci`) jsou na `EetFronta`.
 * Chyba čtení není „žádné tržby“: každá operace vrací typovaný [HistorieVysledek].
 */
interface Historie {
    /**
     * Signál změny (první hodnota hned) tabulek `trzba`, `pokus_odeslani` a `udalost`: nová tržba/storno, každý
     * pokus a jeho výsledek, potvrzení, odmítnutí, `znovuZaradit`/`znovuZaraditVse` i `uvolnitBlokaci` (zapisuje
     * jen audit do `udalost`). UI po něm znovu načte seznam; hodnoty jsou sloučené (conflate).
     * Po zavření nebo výměně DB (`ZdraviDb.ZAVRENA`) flow skončí; UI se pak přihlásí k nové instanci core.
     */
    val zmeny: Flow<Unit>

    /**
     * Stránka tržeb podle [filtr] od nejnovější `(dat_trzby, id)` sestupně. [kurzor] = [StrankaHistorie.dalsi]
     * předchozí stránky (`null` = první). [limit] se ořízne na 1–[MAX_LIMIT].
     */
    suspend fun seznam(
        filtr: FiltrHistorie = FiltrHistorie(),
        kurzor: KurzorHistorie? = null,
        limit: Int = VYCHOZI_LIMIT,
    ): HistorieVysledek<StrankaHistorie>

    /** Detail tržby [id]; neexistující id = [HistorieVysledek.NeniTrzba]. */
    suspend fun detail(id: TrzbaId): HistorieVysledek<DetailTrzby>
}

/** Filtr seznamu; období podle `dat_trzby` v `[od, doExkl)` (s od epochy), `null` = bez meze. */
data class FiltrHistorie(
    val stav: FiltrStavu = FiltrStavu.VSE,
    val typ: TypTrzby? = null,
    val od: Long? = null,
    val doExkl: Long? = null,
)

/** Filtr stavu EET: `ODMITNUTO` = `stav_eet` `ODMITNUTA`, `PRIJATO` = `POTVRZENA`. */
enum class FiltrStavu { VSE, CEKA, ODMITNUTO, PRIJATO }

/** Neprůhledný kurzor stránkování (poslední řádek stránky); rovnost podle hodnot, ať jsou stránky srovnatelné. */
class KurzorHistorie internal constructor(internal val datTrzby: Long, internal val id: Long) {
    override fun equals(other: Any?): Boolean = other is KurzorHistorie && other.datTrzby == datTrzby && other.id == id

    override fun hashCode(): Int = datTrzby.hashCode() * HASH + id.hashCode()

    override fun toString(): String = "KurzorHistorie($datTrzby, $id)"

    private companion object {
        const val HASH = 31
    }
}

/** Stránka seznamu; [dalsi] = `null`, když další tržby nejsou. */
data class StrankaHistorie(val polozky: List<RadekHistorie>, val dalsi: KurzorHistorie?)

/** Řádek seznamu (a odkaz na původní prodej/storna v detailu). */
data class RadekHistorie(
    val id: TrzbaId,
    val poradCis: String,
    /** `dat_trzby` (s od epochy), ne čas vložení. */
    val cas: Long,
    /** Celková částka, u storna záporná. */
    val celkem: Halere,
    val typ: TypTrzby,
    val hotove: Halere,
    val bezhotovostne: Halere,
    val zpusob: ZpusobPlatby,
    val stavEet: StavEet,
    /** Storno bez vazby na prodej v této DB (vratka, N11 i `JINE_ZARIZENI`). */
    val bezVazby: Boolean,
    /** Lhůta R7 [F5] u `CEKA` a `ODMITNUTA` (`tedRef` jako fronta); u potvrzené `null`. */
    val lhuta: Lhuta?,
    /** `dat_trzby > tedRef + 300 s`, jen nepotvrzené (i pak je [lhuta] = `VAROVANI_24H`). */
    val vBudoucnosti: Boolean,
)

/** Způsob platby; u storna je `BEZHOTOVOSTNE` = vráceno převodem. */
enum class ZpusobPlatby { HOTOVE, BEZHOTOVOSTNE, KOMBINOVANA }

/** Detail tržby. */
data class DetailTrzby(
    val radek: RadekHistorie,
    val prostredi: EetEnvironment,
    /** Prázdné = prodej (storno) částkou, bez položek. */
    val polozky: List<PolozkaDetailu>,
    /** Jen `PRODEJ`: celkem + součet storen (s vazbou i převedených N11), jako trigger `trzba_storno`. */
    val zbytekKStornu: Halere?,
    /** U prodeje: storna s vazbou i převedená podle N11, podle id. */
    val storna: List<RadekHistorie>,
    /** U storna s vazbou. */
    val puvodni: RadekHistorie?,
    val duvodBezVazby: DuvodBezVazby?,
    val puvodniPoradCis: String?,
    /** Snímek; živě dál `EetFronta.stavTrzby(id)`. */
    val stavEet: StavEetTrzby,
    val pokusy: List<PokusDetailu>,
)

/** Položka prodeje (snímek názvu a cen). */
data class PolozkaDetailu(
    val nazev: String,
    val mnozstviTisicin: Long,
    val cenaJednotkova: Halere,
    val cenaCelkem: Halere,
)

/**
 * Pokus o odeslání. POK zde není (je jen ve [StavEetTrzby.Potvrzena]). [zpravaFs] = text FS (nedůvěryhodný, v UI jen
 * prostý text) jen u `ODMITNUTO` a `DOCASNA_CHYBA`; u ostatních stavů je `text` lokální a do API nejde.
 */
data class PokusDetailu(
    val id: Long,
    val datOdesl: Long,
    val ukonceno: Long?,
    val stav: StavPokusu,
    val duvod: DuvodPokusu?,
    val kod: Int?,
    val prvniZaslani: Boolean,
    val spoustec: Spoustec,
    /** `X-Global-Transaction-Id` odpovědi FS: nedůvěryhodný text, v UI jen prostý text. */
    val transactionId: String?,
    val zpravaFs: String?,
    val varovani: List<VarovaniFs>,
    /** Pokus doplněný při obnově ze zálohy, neodesílaný (docs/43 kap. 2.5): UI „Doplněno při obnově, neodesláno.“ */
    val umely: Boolean = false,
)

/**
 * Výsledek čtení. [NeniTrzba] = detail neexistujícího id; [DbNedostupna] = zdraví DB ≠ OK (UI: „Zkusit znovu“);
 * [Zavreno] = DB zavřená (`PokladnaCore.zavri`, výměna DB při obnově/klonu) – opakování nepomůže, UI čeká na nové
 * otevření (nová instance core); [Chyba] = neočekávaná výjimka, jen `simpleName` (UI: „Zkusit znovu“).
 */
sealed interface HistorieVysledek<out T> {
    data class Ok<T>(val hodnota: T) : HistorieVysledek<T>

    data object NeniTrzba : HistorieVysledek<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : HistorieVysledek<Nothing>

    data object Zavreno : HistorieVysledek<Nothing>

    data class Chyba(val typ: String) : HistorieVysledek<Nothing>
}
