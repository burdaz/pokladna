package cz.ok3nko.pokladna.core.export

import cz.ok3nko.pokladna.core.ZdraviDb

/**
 * Cíl zápisu exportu (docs/35 kap. 7.7). Implementuje `shared` (systémový výběr umístění, kopie pro sdílení);
 * `core` žádné soubory nepíše. Volá se po částech v pořadí bajtů souboru **na `Dispatchers.IO`** (ne na vlákně
 * volajícího); výjimka = [ExportVysledek.ChybaZapisu].
 */
fun interface CilExportu {
    fun zapis(bajty: ByteArray, od: Int, delka: Int)
}

/** Co brání úplnému ročnímu exportu (kap. 3.6, 7.7); UI k nim ukáže, co vyřešit. */
enum class PrekazkaUplnosti {
    /** Rok ještě neskončil (v Praze). */
    ROK_NEUKONCEN,

    /** Některá tržba roku není `POTVRZENA` (čeká nebo je odmítnutá). */
    NEPOTVRZENE_TRZBY,

    /** Rok má rezervované (nedokončené) číslo. */
    OTEVRENA_REZERVACE,

    /**
     * Rok má QR zaplacenou před restartem řady, která není vyřízená (QRC, op Z2). Název se liší od `docs/35`
     * (`QR_PO_RESTARTU`): ten je název auditu, jehož literál kontrola SQL (Z17) mimo audit zakazuje.
     */
    NEVYRIZENA_QR,
}

/**
 * Úplný roční export zaznamenaný v DB (`export_dat`). [zastaraly] se odvozuje při čtení (kap. 7.6 (a)–(c)); zastaralý
 * export nelze potvrdit, ověřit ani zapsat. [otisk] = SHA-256 souboru (malá hex), `null` do prvního zápisu.
 */
class ExportInfo internal constructor(
    val id: Long,
    val rok: Int,
    val vytvoreno: Long,
    val potvrzeno: Long?,
    val overeno: Long?,
    val otisk: String?,
    val zastaraly: Boolean,
    val nazevSouboru: String,
    val pocetTrzeb: Int,
    val pocetCisel: Int,
) {
    override fun toString() = "ExportInfo(id=$id, rok=$rok, zastaraly=$zastaraly)"
}

/** Přehled roku evidence pro obrazovku exportu (kap. 7.7). */
class RokEvidence internal constructor(
    val rok: Int,
    val pocetCisel: Int,
    val pocetTrzeb: Int,
    val nepotvrzene: Int,
    val exporty: List<ExportInfo>,
    val prekazkyUplnosti: Set<PrekazkaUplnosti>,
    /** Nevyřešené odložené DB (docs/35 kap. 7.3): při > 0 UI varuje, že jejich tržby nejsou; −1 = nezjištěno. */
    val odlozeneDb: Int = 0,
) {
    override fun toString() = "RokEvidence(rok=$rok, cisel=$pocetCisel, trzeb=$pocetTrzeb)"
}

/** Výsledek operací exportu (kap. 7.7); texty chyb a hodnoty z DB se do výsledků ani do logu nedostanou. */
sealed interface ExportVysledek<out T> {
    data class Ok<T>(val hodnota: T) : ExportVysledek<T>

    /** Export s tímto id neexistuje. */
    data object Neexistuje : ExportVysledek<Nothing>

    /** Rok nelze exportovat jako úplný (kap. 3.6). */
    data class NeniUplny(val prekazky: Set<PrekazkaUplnosti>) : ExportVysledek<Nothing>

    /** Export zastaral (po obnově, smazání roku nebo novém čísle roku) – vytvořte nový. */
    data object Zastaraly : ExportVysledek<Nothing>

    /** Rok mimo rozsah nebo prázdné či převrácené období. */
    data object NeplatneObdobi : ExportVysledek<Nothing>

    /** Soubor přesáhl 64 MiB (export se drží v paměti). */
    data object PrilisVelky : ExportVysledek<Nothing>

    /** Otisk souboru se liší od uloženého (obsah se od prvního zápisu změnil) nebo export nemá otisk. */
    data object NekonzistentniExport : ExportVysledek<Nothing>

    /** Export vznikl v jiné verzi formátu, soubor už nejde vytvořit znovu (docs/48 kap. 5) – vytvořte nový export. */
    data object JinaVerzeFormatu : ExportVysledek<Nothing>

    /** Řada roku [rok] má mezeru v pořadí řady [z] mimo propadlá čísla (fail-closed, 26 D6). */
    data class NekonzistentniRada(val rok: Int, val z: Int) : ExportVysledek<Nothing>

    /** `dat_trzby` v uložených Datech tržby [trzbaId] se liší od sloupce. */
    data class NekonzistentniData(val trzbaId: Long) : ExportVysledek<Nothing>

    /** [CilExportu] selhal při zápisu. */
    data object ChybaZapisu : ExportVysledek<Nothing>

    /** DB jen pro ověření (`JEN_OVERENI`): nic se nezaznamenává ani neexportuje. */
    data object JenOvereni : ExportVysledek<Nothing>

    /** Hodiny nejsou věrohodné (kontrola hodin, docs/25 kap. 4): datum vzniku exportu by bylo nespolehlivé. */
    data object NeverohodnyCas : ExportVysledek<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : ExportVysledek<Nothing>

    data class Chyba(val typ: String) : ExportVysledek<Nothing>
}

/** Export CSV (docs/35 kap. 7). Roční úplný export má záznam a otisk v DB; neúplný roční a průběžný ne. */
interface Export {
    /** Roky s čísly dokladu (vzestupně) s exporty a překážkami úplnosti. */
    suspend fun roky(): ExportVysledek<List<RokEvidence>>

    /** Založí záznam úplného exportu roku [rok] (snímek maxim a počtů); soubor se zapíše [zapisRocni]. */
    suspend fun zalozRocni(rok: Int): ExportVysledek<ExportInfo>

    /**
     * Zapíše soubor exportu [id] do [cil]: čte po stránkách jen v mezích snímku, při prvním zápisu uloží otisk,
     * další zápis musí dát týž otisk (jinak [ExportVysledek.NekonzistentniExport]; do [cil] se pak nezapíše nic).
     * Export z jiné verze formátu znovu zapsat nejde ([ExportVysledek.JinaVerzeFormatu]).
     */
    suspend fun zapisRocni(id: Long, cil: CilExportu): ExportVysledek<ExportInfo>

    /** Obsluha potvrdila uložení souboru (vypne připomenutí); idempotentní. */
    suspend fun potvrd(id: Long): ExportVysledek<ExportInfo>

    /**
     * Zpětně přečtený soubor ze systémového výběru [bajty]: shoduje-li se SHA-256 s uloženým otiskem, zapíše `overeno`
     * (podklad mazání); jinak [ExportVysledek.NekonzistentniExport]. Volající čte nejvýš 64 MiB + 1 bajt; při
     * překročení 64 MiB je výsledek [ExportVysledek.PrilisVelky] bez dalšího výpočtu.
     */
    suspend fun overUlozeny(id: Long, bajty: ByteArray): ExportVysledek<ExportInfo>

    /** Neúplný roční export (bez záznamu a otisku, `stav=neuplny`). */
    suspend fun zapisRocniNeuplny(rok: Int, cil: CilExportu): ExportVysledek<Unit>

    /** Průběžný export čísel s `pridelen` v `[od, doExkl)` (bez záznamu a otisku, `stav=prubezny`). */
    suspend fun zapisObdobi(od: Long, doExkl: Long, cil: CilExportu): ExportVysledek<Unit>

    /**
     * Uzávěrky s `vytvoreno` v `[od, doExkl)` (`null` = bez meze) jako samostatný soubor `typ_radku = UZAVERKA`
     * (vlastní hlavička, bez záznamu a otisku; docs/35 kap. 7.1).
     */
    suspend fun zapisUzaverky(od: Long?, doExkl: Long?, cil: CilExportu): ExportVysledek<Unit>

    /**
     * Roční připomenutí exportu (kap. 9): roky skončené v Praze, které mají čísla dokladu a nemají potvrzený nebo
     * ověřený nezastaralý úplný export, mimo odložené ([odloz]). Jen PRODUKCE; v PLAYGROUNDu a `JEN_OVERENI` prázdné.
     * Čas se bere z hodin jádra (ne z UI).
     */
    suspend fun pripominky(): ExportVysledek<List<RocniExport>>

    /** Odloží připomenutí roku [rok] o 14 dní (`nastaveni` `pripominka_exportu.<rok>`). */
    suspend fun odloz(rok: Int): ExportVysledek<Unit>
}

/** Připomenutí ročního exportu: [nepotvrzene] tržby roku brání úplnému exportu (UI nabídne doslání nebo neúplný). */
class RocniExport internal constructor(val rok: Int, val nepotvrzene: Int) {
    override fun toString() = "RocniExport(rok=$rok, nepotvrzene=$nepotvrzene)"
}
