package cz.ok3nko.pokladna.core.zaloha

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.platform.Hodiny

/**
 * Obnova ze zálohy, část „Vstup“ (docs/43 kap. 2.3 kroky 1–2, Z3a): přečte soubor zálohy, ověří ho a připraví data
 * náhledu. **Nic nezapisuje do evidence, nemění ani nezavírá otevřenou DB**; jediný zápis je dočasná kopie
 * `pokladna-<p>.db.obnova.tmp` v privátním úložišti, kterou smaže [uklid]. Náhled, příprava `.tmp` a výměna souboru
 * (kroky 3–6) přidá Z3b jako další metody tohoto rozhraní; zavření instance a zámek registru patří tam.
 *
 * Instance patří jednomu úložišti a prostředí; všechny metody jsou serializované jedním zámkem.
 */
interface ObnovaZalohy {
    /**
     * Vstup: [zip] je celý soubor zálohy (nejvýš 64 MiB; čte ho `SouboryExportu.precti`). Rozbalí DB do dočasné kopie,
     * ověří formát, schéma a obsah a vrátí náhled. Po [ObnovaVysledek.Ok] zůstane ověřená kopie na disku pro Z3b;
     * při jakémkoli jiném výsledku už neexistuje.
     */
    suspend fun nacti(zip: ByteArray): ObnovaVysledek<NahledObnovy>

    /** Smaže dočasnou kopii a její pomocné soubory (jen pod zámkem; nikdy nemaže DB ani odložené soubory). */
    suspend fun uklid()

    companion object {
        /** Obnova pro [prostredi] nad [uloziste]; [verzeAplikace] = `versionCode` (`0` = neznámá). */
        fun vytvor(
            uloziste: UlozisteDb,
            prostredi: EetEnvironment,
            hodiny: Hodiny,
            verzeAplikace: Int = 0,
            logger: Logger? = null,
        ): ObnovaZalohy = ObnovaZalohyDb(uloziste, prostredi, hodiny, verzeAplikace, logger)
    }
}

/** Výsledek obnovy; texty UI podle docs/43 kap. 2.8 a 4 doplní Z3c. */
sealed interface ObnovaVysledek<out T> {
    class Ok<T>(val hodnota: T) : ObnovaVysledek<T>

    /** Platforma bez balení (iOS zatím). */
    data object Nepodporovano : ObnovaVysledek<Nothing>

    /** Volné místo nestačí (2 × velikost DB + 10 MiB); [chybiBajtu] = kolik uvolnit. */
    class MaloMista(val chybiBajtu: Long) : ObnovaVysledek<Nothing>

    /** Překročen limit formátu (manifest 8 KiB, DB 512 MiB, ZIP 64 MiB), počítáno ze skutečných bajtů. */
    data object PrilisVelka : ObnovaVysledek<Nothing>

    /** ZIP nebo manifest nesedí (počet a názvy položek, CRC, SHA-256, velikost); [kontrola] jen kód. */
    class NeplatnyFormat(val kontrola: String) : ObnovaVysledek<Nothing>

    /** Schéma DB nebo aplikace v manifestu je novější než tato aplikace („nejdřív ji aktualizujte“). */
    data object NovejsiVerze : ObnovaVysledek<Nothing>

    /** Starší schéma (rozpoznáno; migraci a ověření dělá Z3b); [verze] = `user_version` zálohy. */
    class StarsiSchema(val verze: Long) : ObnovaVysledek<Nothing>

    /** Záloha je z jiného prostředí (PLAYGROUND × PRODUKCE) nebo v jiném režimu. */
    data object JineProstredi : ObnovaVysledek<Nothing>

    /** Kontrola obsahu selhala; [kontrola] = kód (`schema`, `integrity`, `fk`, `validator_<pravidlo>` …). */
    class KontrolaSelhala(val kontrola: String) : ObnovaVysledek<Nothing>

    /** Čtení cizího souboru vyčerpalo časový rozpočet. */
    data object CasovyLimit : ObnovaVysledek<Nothing>

    /** Neočekávaná chyba; [typ] = `simpleName` výjimky. */
    class Chyba(val typ: String) : ObnovaVysledek<Nothing>
}

/** Co nahoře upozorní náhled (docs/43 kap. 2.8); texty doplní Z3c. */
enum class VarovaniNahledu {
    /** Prodeje po čase zálohy v ní nejsou; neodeslané starý telefon už neodešle. */
    PRODEJE_PO_ZALOZE,

    /** Na starém telefonu je nutné přestat prodávat. */
    STARY_TELEFON,

    /** Otevřená QR platba ze zálohy propadne ([NahledObnovy.qr]). */
    QR_PROPADNE,
}

/** Údaje prodejce ze zálohy. **Celé IBAN a údaje jsou jen zde**; [toString] je nevypíše. */
class NahledProdejce(val jmeno: String, val ico: String?, val adresa: String, val iban: String?) {
    override fun toString(): String = "NahledProdejce"
}

/** Pokladna ze zálohy ([eic] celé, jen pro náhled); [toString] ho nevypíše. */
class NahledPokladny(val eic: String, val idJednotky: String, val idPokl: String, val z: Int) {
    override fun toString(): String = "NahledPokladny"
}

/** Otevřená QR platba ze zálohy: [poradCis] propadne při obnově. */
class NahledQr(val poradCis: String, val castkaQr: Long, val celkem: Long) {
    override fun toString(): String = "NahledQr"
}

/**
 * Data náhledu „Ze zálohy“ (docs/43 kap. 2.8): jen model a výpočet, žádné texty. Část „Nahradí se v tomto telefonu“
 * (údaje prodejce a pokladny, předvolby, nastavení, záznam certifikátu v tomto telefonu) doplní Z3b, protože čte
 * otevřenou DB. [toString] nevypíše IBAN, EIČ, jméno ani adresu.
 *
 * @param idZalohy `id` z manifestu (rozpozná opakovanou obnovu)
 * @param vytvoreno čas zálohy, epoch s; [stariS] = stáří vůči času telefonu (nezáporné)
 * @param vyloucenaZ čísla zařízení Z, která zálohovaný telefon letos použil (`trezor=` z manifestu a Z pokladny v DB):
 *   Z3b je vyloučí z volby nového Z; [trezorNedostupny] = trezor při záloze nebyl dostupný, vyloučení je neúplné
 * @param varovani varování náhledu; vždy [VarovaniNahledu.PRODEJE_PO_ZALOZE] a [VarovaniNahledu.STARY_TELEFON]
 */
class NahledObnovy(
    val idZalohy: String,
    val prostredi: EetEnvironment,
    val vytvoreno: Long,
    val stariS: Long,
    val schema: Long,
    val verzeAplikace: Int,
    val prodejce: NahledProdejce?,
    val pokladna: NahledPokladny?,
    val pocetTrzeb: Long,
    val posledniCislo: String?,
    val posledniCas: Long?,
    val ceka: Long,
    val odmitnuto: Long,
    val qr: NahledQr?,
    val pocetPredvoleb: Long,
    val pocetNastaveni: Long,
    val pocetCertifikatu: Long,
    val vyloucenaZ: List<Int>,
    val trezorNedostupny: Boolean,
    val varovani: Set<VarovaniNahledu>,
) {
    override fun toString(): String = "NahledObnovy(trzeb=$pocetTrzeb)"
}
