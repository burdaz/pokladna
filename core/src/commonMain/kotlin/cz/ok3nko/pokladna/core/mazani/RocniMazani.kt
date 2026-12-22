package cz.ok3nko.pokladna.core.mazani

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.Halere

/** Co brání smazání roku (docs/48 kap. 2); každou překážku nezávisle ověřuje i trigger `udalost_rocni_mazani`. */
enum class PrekazkaMazani {
    /** Rok ještě neskončil (v Praze); jiné překážky se u něj nezjišťují. */
    ROK_NEUKONCEN,

    /** V pokladně je starší rok (nebo tento rok už v evidenci není). */
    NENI_NEJSTARSI,

    /** Starší rok smazat nejde: drží ho odmítnutá tržba nebo storno prodeje z pozdějšího roku. */
    STARSI_ROK_NEJDE,

    /** Poslední číslo, tržba nebo pokus patří tomuto roku, FS nepřijala pozdější tržbu, nebo by se změnila blokace. */
    CEKA_NA_DALSI_PRODEJ,

    CEKAJICI_TRZBY,
    ODMITNUTE_TRZBY,

    /** Zákazník právě platí QR, i letošní. */
    OTEVRENA_REZERVACE,

    /** QR zaplacená před restartem řady (i propadlá obnovou), o které obsluha nerozhodla. */
    NEVYRIZENA_QR,

    /** QR s číslem tohoto roku zaplacená až v běžícím roce. */
    TRZBA_V_BEZICIM_ROCE,

    BEZ_OVERENEHO_EXPORTU,
    STORNO_K_POZDEJSIMU_PRODEJI,
}

/**
 * Podklad obrazovky mazání roku [rok]; nic neopravňuje. [prevedeStoren] = storna z pozdějších let, která ztratí vazbu
 * na prodej; [mimoUzaverku] = tržby roku v žádné uzávěrce; [odlozeneDb] = počet odložených DB (`-1` = nezjištěno);
 * [poObnove] = pokladna byla obnovena ze zálohy; [castka] = součet `celk_trzba` mazaných tržeb (rok podle čísla
 * dokladu, storna záporně).
 */
class PrehledMazani(
    val rok: Int,
    val prekazky: Set<PrekazkaMazani>,
    val odmitnute: Int,
    val pocetTrzeb: Int,
    val pocetCisel: Int,
    val prevedeStoren: Int,
    val mimoUzaverku: Int,
    val odlozeneDb: Int,
    val poObnove: Boolean,
    val castka: Halere,
) {
    override fun toString() = "PrehledMazani(rok=$rok, prekazky=$prekazky)"
}

/**
 * Návrh smazání po shodě čerstvě uložené kopie s exportem; platí 30 minut a jen v této otevřené pokladně.
 * [kontrolovano] = čas kontroly souboru [nazevSouboru].
 */
class NavrhMazani internal constructor(
    val prehled: PrehledMazani,
    val kontrolovano: Long,
    val nazevSouboru: String,
    internal val exportId: Long,
    internal val vydal: RocniMazani,
) {
    override fun toString() = "NavrhMazani(rok=${prehled.rok})"
}

/** Smazaný rok a jeho doklad: soubor úplného exportu [nazevSouboru] a začátek jeho otisku [otisk8]. */
class SmazanyRok(
    val rok: Int,
    val pocetTrzeb: Int,
    val pocetCisel: Int,
    val cas: Long,
    val nazevSouboru: String,
    val otisk8: String,
) {
    override fun toString() = "SmazanyRok(rok=$rok, pocetTrzeb=$pocetTrzeb)"
}

/** Výsledek [RocniMazani]; cokoli jiného než [Ok] znamená, že se nic nesmazalo. */
sealed interface MazaniVysledek<out T> {
    data class Ok<T>(val hodnota: T) : MazaniVysledek<T>

    data class Odmitnuto(val prekazky: Set<PrekazkaMazani>) : MazaniVysledek<Nothing>

    /** Opsaný rok nesouhlasí s mazaným. */
    data object RokNeopsan : MazaniVysledek<Nothing>

    /** Od kontroly souboru uplynulo víc než 30 minut (nebo se posunuly hodiny), uložte kopii znovu. */
    data object NavrhVyprsel : MazaniVysledek<Nothing>

    /** Přečtený soubor není celý právě tento export. */
    data object SouborNesouhlasi : MazaniVysledek<Nothing>

    /** Export vznikl v jiné verzi formátu, vytvořte nový. */
    data object JinaVerzeFormatu : MazaniVysledek<Nothing>

    data object NeverohodnyCas : MazaniVysledek<Nothing>

    data class MaloMista(val chybiBajtu: Long) : MazaniVysledek<Nothing>

    /** DB jen pro ověření (`JEN_OVERENI`): mazání v ní není. */
    data object JenOvereni : MazaniVysledek<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : MazaniVysledek<Nothing>

    data class Chyba(val typ: String) : MazaniVysledek<Nothing>
}

/**
 * Roční mazání tržeb (docs/48): celý nejstarší ukončený rok jedinou transakcí. Postup: `Export.zapisRocni` (čerstvá
 * kopie) → zpětné přečtení → [navrh] → opsání roku → [smaz].
 */
interface RocniMazani {
    /** Překážky a čísla roku [rok] pro UI; nic neopravňuje. */
    suspend fun prehled(rok: Int): MazaniVysledek<PrehledMazani>

    /**
     * Ověří [ulozenaKopie] = bajty zpětně přečtené z právě uloženého souboru exportu [exportId] (a zapíše `overeno`,
     * pokud ještě není) a vydá návrh, brání-li mazání něco, vrátí [MazaniVysledek.Odmitnuto].
     */
    suspend fun navrh(exportId: Long, ulozenaKopie: ByteArray): MazaniVysledek<NavrhMazani>

    /**
     * Smaže rok návrhu; [opsanyRok] je text, který obsluha opsala. Rozběhnuté mazání zrušení volajícího nepřeruší,
     * výsledek pak ukáže [smazane].
     */
    suspend fun smaz(navrh: NavrhMazani, opsanyRok: String): MazaniVysledek<SmazanyRok>

    /** Smazané roky vzestupně. */
    suspend fun smazane(): MazaniVysledek<List<SmazanyRok>>
}
