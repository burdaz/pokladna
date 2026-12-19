package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.ZdraviDb

/**
 * Záloha dat pokladny (docs/41, Z1): úplný snímek DB v ZIPu s manifestem. Vytvoření nic nemění v DB ani ve
 * frontě EET; obnova (Z2) v tomto rozhraní **není**. ZIP **není šifrovaný** a neobsahuje klíč certifikátu.
 * `JEN_OVERENI` → [ZalohaVysledek.JenOvereni], iOS → [ZalohaVysledek.Nepodporovano] (balení zatím chybí).
 */
interface Zaloha {
    /** Poslední záloha (podle `nastaveni.zaloha.posledni`), počet tržeb od ní a počet odložených poškozených DB. */
    suspend fun posledni(): ZalohaVysledek<PrehledZalohy>

    /** Vytvoří zálohu: [InfoZalohy] + bajty ZIPu (nejvýš 64 MiB). Jedna naráz (zámek zálohy). */
    suspend fun vytvor(): ZalohaVysledek<VytvorenaZaloha>

    /**
     * Cesta „Uložit“: [bajty] jsou obsah souboru přečtený zpět z úložiště; shoda SHA-256 s [InfoZalohy.otisk] zapíše
     * poslední zálohu jako zkontrolovanou, jinak [ZalohaVysledek.Neshoda].
     */
    suspend fun zkontrolujUlozenou(info: InfoZalohy, bajty: ByteArray): ZalohaVysledek<Unit>

    /** Cesta „Sdílet“: zapíše poslední zálohu jako předanou ke sdílení (o cíli aplikace nic neví). */
    suspend fun potvrdSdilenou(info: InfoZalohy): ZalohaVysledek<Unit>

    /** Smaže zbytek dočasného snímku po pádu; pod zámkem zálohy (nikdy nesmaže rozdělaný snímek), volat při startu. */
    suspend fun uklid()
}

/**
 * Popis vytvořené zálohy. [otisk] = SHA-256 celého ZIPu (hex), [trzbaMax] = největší `trzba.id` ve snímku,
 * [vytvoreno] = epoch s okamžiku snímku. Neobsahuje nic z obsahu DB.
 */
class InfoZalohy(val nazevSouboru: String, val vytvoreno: Long, val otisk: String, val trzbaMax: Long)

/**
 * Záznamy s časem pozdějším než záloha (+ 5 min) a `dat_prij` víc než 24 h po pokusu: starý telefon měl nejspíš špatně
 * nastavené hodiny. **Jen varování** (docs/43 kap. 2.7); [pocet] záznamů, [nejpozdeji] = nejpozdější čas (epoch s).
 */
class VarovaniCasuZalohy(val pocet: Long, val nejpozdeji: Long) {
    override fun toString(): String = "VarovaniCasuZalohy($pocet)"
}

/**
 * Varování při vytvoření zálohy (kontrola obnovitelnosti, docs/43 kap. 2.7): validátor obnovy nad snímkem. Nikdy
 * nezastaví zálohu. [odmitnuti] = kód pravidla, kterým by obnova zálohu odmítla („Záloha se vytvořila, ale při
 * obnově by mohla být odmítnuta“); [casy] = varování časů.
 */
class VarovaniZalohy(val odmitnuti: String?, val casy: VarovaniCasuZalohy?) {
    override fun toString(): String = "VarovaniZalohy(${odmitnuti ?: "-"})"
}

/**
 * Vytvořená záloha: popis a bajty ZIPu (do logu nikdy). [varovani] `null` = bez varování nebo kontrola obnovitelnosti
 * neproběhla (chyba nebo vypršený rozpočet, jen log).
 */
class VytvorenaZaloha(val info: InfoZalohy, val bajty: ByteArray, val varovani: VarovaniZalohy? = null) {
    override fun toString(): String = "VytvorenaZaloha(${bajty.size} B)"
}

/** Jak byla poslední záloha potvrzena (kap. 4.3). */
enum class PotvrzeniZalohy { ZKONTROLOVANO, SDILENO }

/** Poslední záloha podle `nastaveni.zaloha.posledni`. */
class PosledniZaloha(val vytvoreno: Long, val otisk: String, val trzbaMax: Long, val potvrzeni: PotvrzeniZalohy)

/** [posledni] `null` = žádná platná záloha; [odlozeneDb] `-1` = nezjištěno. */
class PrehledZalohy(val posledni: PosledniZaloha?, val trzebOdPosledni: Long, val odlozeneDb: Int)

/** Výsledek služby [Zaloha]; texty UI podle docs/41 kap. 6.3. */
sealed interface ZalohaVysledek<out T> {
    class Ok<T>(val hodnota: T) : ZalohaVysledek<T>

    data object JenOvereni : ZalohaVysledek<Nothing>

    data object Nepodporovano : ZalohaVysledek<Nothing>

    /** Volné místo nestačí; [potrebaBajtu] = kolik je potřeba uvolnit alespoň (pro text „{n} MB“). */
    class MaloMista(val potrebaBajtu: Long) : ZalohaVysledek<Nothing>

    /** Překročen limit formátu (manifest 8 KiB, DB 512 MiB, ZIP 64 MiB). */
    data object PrilisVelka : ZalohaVysledek<Nothing>

    /** Kontrola snímku nebo ZIPu selhala; důvod jen v logu. */
    data object KontrolaSelhala : ZalohaVysledek<Nothing>

    /** Úložiště vrátilo jiný obsah, než se zapsalo. */
    data object Neshoda : ZalohaVysledek<Nothing>

    class DbNedostupna(val zdravi: ZdraviDb) : ZalohaVysledek<Nothing>

    /** Neočekávaná chyba; [typ] = `simpleName` výjimky (zpráva může nést cestu). */
    class Chyba(val typ: String) : ZalohaVysledek<Nothing>
}
