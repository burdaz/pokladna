package cz.ok3nko.pokladna.jadro.historie

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.Lhuta
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.VarovaniFs
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.model.DuvodBezVazby
import cz.ok3nko.pokladna.core.model.DuvodPokusu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.model.StavPokusu
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.model.TypTrzby

// TODO C2: nahradit typy z core.historie (docs/38). Názvy a pole jsou 1:1 podle návrhu C2; po merge C2 se tento soubor
// smaže a importy přepnou na `cz.ok3nko.pokladna.core.historie`. Doc 36/38: EET 2.0 nemá FIK ani BKP, potvrzením je POK
// (jen ve `StavEetTrzby.Potvrzena`).

/** Filtr seznamu; řazení `(dat_trzby, id) DESC`. Období [od, doExkl) podle `dat_trzby`. */
data class FiltrHistorie(
    val stav: FiltrStavu = FiltrStavu.VSE,
    val typ: TypTrzby? = null,
    val od: Long? = null,
    val doExkl: Long? = null,
)

enum class FiltrStavu { VSE, CEKA, ODMITNUTO, PRIJATO }

/** Neprůhledný kurzor (keyset); v `core` s `internal` konstruktorem, tady jen kvůli fake. */
data class KurzorHistorie(val datTrzby: Long, val id: Long)

enum class ZpusobPlatby { HOTOVE, BEZHOTOVOSTNE, KOMBINOVANA }

data class RadekHistorie(
    val id: TrzbaId,
    val poradCis: String,
    /** `dat_trzby` (s od epochy). */
    val cas: Long,
    /** U storna záporně. */
    val celkem: Halere,
    val typ: TypTrzby,
    val hotove: Halere,
    val bezhotovostne: Halere,
    val zpusob: ZpusobPlatby,
    val stavEet: StavEet,
    val bezVazby: Boolean,
    /** R7 u `CEKA` a `ODMITNUTA`, u `POTVRZENA` `null`. */
    val lhuta: Lhuta? = null,
    /** `dat_trzby` je v budoucnosti (jen nepotvrzené). */
    val vBudoucnosti: Boolean = false,
)

data class StrankaHistorie(val polozky: List<RadekHistorie>, val dalsi: KurzorHistorie?)

data class PolozkaDetailu(
    val nazev: String,
    val mnozstviTisicin: Long,
    val cenaJednotkova: Halere,
    val cenaCelkem: Halere,
)

/** [transactionId] = `X-Global-Transaction-Id` (B-3, pro podporu); [zpravaFs] je nedůvěryhodný text (prostý text). */
data class PokusDetailu(
    val id: Long,
    val datOdesl: Long,
    val ukonceno: Long?,
    val stav: StavPokusu,
    val duvod: DuvodPokusu?,
    val kod: Int?,
    val prvniZaslani: Boolean,
    val spoustec: Spoustec,
    val transactionId: String?,
    val zpravaFs: String?,
    val varovani: List<VarovaniFs>,
)

/** [pokusy] od nejnovějšího; [stavEet] je snímek, živě `fronta.stavTrzby(id)`. */
data class DetailTrzby(
    val radek: RadekHistorie,
    val prostredi: EetEnvironment,
    val polozky: List<PolozkaDetailu>,
    val zbytekKStornu: Halere?,
    val storna: List<RadekHistorie>,
    val puvodni: RadekHistorie?,
    val duvodBezVazby: DuvodBezVazby?,
    val puvodniPoradCis: String?,
    val stavEet: StavEetTrzby,
    val pokusy: List<PokusDetailu>,
)

sealed interface HistorieVysledek<out T> {
    data class Ok<T>(val hodnota: T) : HistorieVysledek<T>

    data object NeniTrzba : HistorieVysledek<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : HistorieVysledek<Nothing>

    /** DB zavřená (výměna při obnově/klonu): opakování nepomůže, UI čeká na nové otevření. */
    data object Zavreno : HistorieVysledek<Nothing>

    data class Chyba(val typ: String) : HistorieVysledek<Nothing>

    /** Jen `shared` (do napojení C2): čtení historie není napojené. Po C2 odpadne. */
    data object Nenapojeno : HistorieVysledek<Nothing>
}

/** `EetFronta.znovuZaraditVse()` (C2); `NeniCo` ⇒ `pocet = 0`. */
data class HromadnyZasah(val pocet: Int, val vysledek: ZasahVysledek)
