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

    /**
     * Před použitím ověřené kopie (Z3b): znovu spočítá SHA-256 a velikost `….obnova.tmp` a porovná je s manifestem;
     * [token] musí být z posledního úspěšného [nacti] (jiný nebo zastaralý = [ObnovaVysledek.NeplatnyFormat]
     * `("token")`). Při neshodě se kopie zahodí. Volá se těsně před přípravou a výměnou, ne dřív.
     */
    suspend fun overitKopii(token: TokenObnovy): ObnovaVysledek<Unit>

    /**
     * Obsluha odpověděla kladně na „Je čas tohoto telefonu správný?“ ([NahledObnovy.casTelefonuDoUvahy]). Platí jen pro
     * [token] z posledního [nacti]; jiný = [ObnovaVysledek.NeplatnyFormat]`("token")`. Bez ní [overitKopii] u takového
     * náhledu vrátí [ObnovaVysledek.NeplatnyFormat]`("cas")` a Z3b nesmí pokračovat (stav je v tokenu, ne v textu).
     */
    suspend fun potvrdCasTelefonu(token: TokenObnovy): ObnovaVysledek<Unit>

    /**
     * Kroky 4–6 (docs/43 kap. 2.3): pod jedním držením zámku úložiště a zámku záznamu registru znovu ověří kopii
     * (SHA-256, velikost, potvrzený čas), zkontroluje příznaky a prázdnou evidenci, **zavře otevřenou instanci
     * `PokladnaCore`**, připraví `.tmp` jednou transakcí (kap. 2.4, 2.5) a vymění soubor (kap. 2.6). Po
     * [ObnovaVysledek.Ok] volající otevře DB běžným `PokladnaCore.otevri`: najde `obnova.ceka_volba`, prodej stojí do
     * volby nového Z (`PokladnaCore.nactiVolbuZ`/`zvolZ`). Selhání nebo pád v kterémkoli kroku nechá evidenci buď ve
     * starém (prázdném) stavu, nebo v obnoveném; mezi odsunem a přejmenováním může chvíli chybět DB (pak aplikace
     * nabídne onboarding a obnovu znovu). **Po každém výsledku od kroku 4 (i po [ObnovaVysledek.NelzeObnovit] s
     * `instanceZavrena`, chybě i zrušení) je instance `PokladnaCore` zavřená:** volající musí znovu zavolat
     * `PokladnaCore.otevri`. [token] je po výsledku jednorázový. Úklid `.tmp` a `pred-obnovou` jen z
     * [uklidPriStartu]: jednou za proces při startu, nikdy z `Activity`.
     */
    suspend fun obnov(token: TokenObnovy): ObnovaVysledek<VysledekObnovy>

    /**
     * Úklid při startu aplikace (před i po otevření DB): smaže dočasnou kopii; [dbOtevrena] = běžné otevření DB právě
     * uspělo, teprve pak se smažou odsunuté prázdné DB `pred-obnovou` (kap. 2.6 e).
     */
    suspend fun uklidPriStartu(dbOtevrena: Boolean)

    /**
     * Smaže dočasnou kopii a její pomocné soubory (jen pod zámkem; nikdy nemaže DB ani odložené soubory). **Volá
     * ho `shared`:** při startu aplikace (zbytek po pádu), při [Zrušit] na náhledu, při opuštění obrazovky obnovy bez
     * dokončení a po dokončení nebo selhání obnovy. Kopie obsahuje nešifrovaná data, nesmí zůstat ležet.
     */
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

/** Proč obnova nejde spustit (docs/43 kap. 2.2). */
enum class DuvodNelzeObnovit {
    /** V telefonu už jsou tržby nebo číselná řada: obnova by je nahradila (Z2 doslání). */
    EVIDENCE_NENI_PRAZDNA,

    /** Existuje příznak poškození nebo odkládání: nejdřív se musí dokončit běžné otevření. */
    PRIZNAK_POSKOZENI,
}

/** QR zaplacená před restartem řady starého telefonu: „zaplaceno, zaevidujte“ (číslo propadlo, položky zůstaly). */
class ZaplacenaQr(val poradCis: String, val castka: Long, val cas: Long) {
    override fun toString(): String = "ZaplacenaQr"

    internal companion object {
        /** `nastaveni.klic`: dosud nezaevidované platby, `číslo|částka|čas` oddělené čárkou. */
        const val KLIC = "obnova.zaplacene_qr"

        private val TVAR = Regex("^[0-9]{10}\\|[0-9]{1,15}\\|[0-9]{1,12}$")

        fun parsuj(h: String?): List<ZaplacenaQr> = h.orEmpty().split(',').filter { TVAR.matches(it) }.map {
            val p = it.split('|')
            ZaplacenaQr(p[0], p[1].toLong(), p[2].toLong())
        }

        fun format(l: List<ZaplacenaQr>): String = l.joinToString(",") { "${it.poradCis}|${it.castka}|${it.cas}" }
    }
}

/** Co obnova udělala ([ObnovaZalohy.obnov]); pro Z3c (výsledek, počty v textu po obnově). */
class VysledekObnovy(
    val idZalohy: String,
    val prerusenychPokusu: Int,
    val umelychPokusu: Int,
    val propadlychQr: Int,
    /** Počet neznámých klíčů `nastaveni` zahozených z cizí zálohy. */
    val zahozenychKlicu: Int = 0,
    /** QR s už zapsaným stiskem „Zaplaceno“; vyřídí je `ProdejService.zaevidujQrPoObnove`, nebo `odmitniQrPoObnove`. */
    val zaplaceneQr: List<ZaplacenaQr> = emptyList(),
    /**
     * Počet klíčů vzhledu účtenky s neplatnou hodnotou, které obnova smazala (docs/51 kap. 10); nepatří mezi
     * [zahozenychKlicu]. UI ukáže „Vzhled účtenky ze zálohy nejde použít, po obnově ho nastavte znovu“.
     */
    val zahozenyVzhled: Int = 0,
) {
    /** Po úspěšné obnově je instance `PokladnaCore` vždy zavřená (volající ji znovu otevře). */
    val instanceZavrena: Boolean get() = true

    override fun toString(): String = "VysledekObnovy"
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

    /** Záloha je z jiného prostředí (PLAYGROUND × PRODUKCE) nebo v jiném režimu. */
    data object JineProstredi : ObnovaVysledek<Nothing>

    /** Kontrola obsahu selhala; [kontrola] = kód (`schema`, `integrity`, `fk`, `validator_<pravidlo>` …). */
    class KontrolaSelhala(val kontrola: String) : ObnovaVysledek<Nothing>

    /** Záloha je z telefonu bez nakonfigurované pokladny: není v ní evidence, obnova nemá smysl. */
    data object BezPokladny : ObnovaVysledek<Nothing>

    /**
     * Obnova teď nejde spustit ([duvod]); evidence se nezměnila. [instanceZavrena] = `PokladnaCore` už byl zavřený
     * (výsledek vznikl až po kroku 4): volající ho musí znovu otevřít. Kopie zůstává pro další pokus.
     */
    class NelzeObnovit(val duvod: DuvodNelzeObnovit, val instanceZavrena: Boolean = false) : ObnovaVysledek<Nothing>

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

/**
 * Token ověřené kopie DB ze zálohy (vydává [ObnovaZalohy.nacti] v [NahledObnovy.token]); předává se zpět do
 * [ObnovaZalohy.overitKopii]. Neprůhledný, `toString` nic nevypíše.
 */
class TokenObnovy internal constructor(internal val overena: OverenaZaloha) {
    /** Obsluha potvrdila, že čas tohoto telefonu je správný (nebo to nebylo třeba). */
    val casPotvrzen: Boolean get() = overena.casPotvrzen

    override fun toString(): String = "TokenObnovy"
}

/** Dvojice `(rok, Z)`: číslo zařízení Z, které zálohovaný telefon v daném roce použil (nesmí se použít znovu). */
class PouzitaZ(val rok: Int, val z: Int) {
    override fun toString(): String = "PouzitaZ($rok, $z)"
}

/** Údaje prodejce ze zálohy. **Celé IBAN a údaje jsou jen zde**; [toString] je nevypíše. */
class NahledProdejce(val jmeno: String, val ico: String?, val adresa: String, val iban: String?) {
    override fun toString(): String = "NahledProdejce"
}

/** Pokladna ze zálohy ([eic] celé, jen pro náhled); [toString] ho nevypíše. */
class NahledPokladny(val eic: String, val idJednotky: String, val idPokl: String, val z: Int) {
    override fun toString(): String = "NahledPokladny"
}

/** Otevřená QR platba ze zálohy: [poradCis] propadne při obnově; částky jsou `null`, chybí-li záznam rezervace. */
class NahledQr(val poradCis: String, val castkaQr: Long?, val celkem: Long?) {
    override fun toString(): String = "NahledQr"
}

/**
 * Čekající tržby ze zálohy, které po obnově sama odešle fronta: součet kladných ([kladne]) a záporných ([zaporne],
 * nejvýš 0) částek v haléřích, čas první ([od]) a poslední ([doo]) tržby, epoch s. [toString] částky nevypíše.
 */
class NahledCekajici(val kladne: Long, val zaporne: Long, val od: Long, val doo: Long) {
    override fun toString(): String = "NahledCekajici"
}

/**
 * Data náhledu „Ze zálohy“ (docs/43 kap. 2.8): jen model a výpočet, žádné texty. Část „Nahradí se v tomto telefonu“
 * (údaje prodejce a pokladny, předvolby, nastavení, záznam certifikátu v tomto telefonu) doplní Z3b, protože čte
 * otevřenou DB. [toString] nevypíše IBAN, EIČ, jméno ani adresu.
 *
 * @param idZalohy `id` z manifestu (rozpozná opakovanou obnovu)
 * @param vytvoreno čas zálohy, epoch s; [stariS] = stáří vůči času telefonu (nezáporné)
 * @param vyloucenaZ dvojice `(rok, Z)` z trezoru zálohy (`trezor=`) i z `ciselna_rada` zálohy (Z > 0). Z3b z nich
 *   při volbě nového Z vyloučí ty z **letošního** roku (u PRODUKCE i Z pokladny zálohy); [trezorNedostupny] = trezor
 *   při záloze nebyl dostupný, vyloučení je neúplné
 * @param token ověřená kopie pro [ObnovaZalohy.overitKopii]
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
    /** Co fronta po obnově odešle; `null` právě když [ceka] = 0. */
    val cekajici: NahledCekajici?,
    val qr: NahledQr?,
    val pocetPredvoleb: Long,
    val pocetNastaveni: Long,
    val pocetCertifikatu: Long,
    val vyloucenaZ: List<PouzitaZ>,
    val trezorNedostupny: Boolean,
    val varovani: Set<VarovaniNahledu>,
    val token: TokenObnovy,
    /** Záznamy s časem pozdější než záloha (jen varování; starý telefon měl nejspíš špatné hodiny). */
    val varovaniCasu: VarovaniCasuZalohy? = null,
    /** Čas tohoto telefonu při načtení, epoch s (spolu s [vytvoreno] podklad otázky o správném času). */
    val casTelefonu: Long = 0,
    /**
     * Čas telefonu je víc než 5 min před [vytvoreno]: UI musí zobrazit oba časy a povinnou otázku „Je čas tohoto
     * telefonu správný?“; bez [ObnovaZalohy.potvrdCasTelefonu] [ObnovaZalohy.overitKopii] neprojde (19. 12. 2026).
     */
    val casTelefonuDoUvahy: Boolean = false,
) {
    override fun toString(): String = "NahledObnovy(trzeb=$pocetTrzeb)"
}
