package cz.ok3nko.pokladna.core.nastaveni

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.konfigurace.ChybaUctu
import cz.ok3nko.pokladna.core.konfigurace.VarovaniUctu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek

// Nastavení pro UI (docs/34 kap. 3.2): údaje prodejce vč. účtu pro QR platbu a přepínač okamžité platby. Bez PINu a
// bez auditu (do `udalost` se nezapisuje).

/**
 * Nastavení pokladny pro UI. Zápisy jsou jedna zápisová transakce; v režimu jen pro ověření (playground, R22) se
 * nic nemění.
 */
interface NastaveniPokladny {
    /**
     * Uložené údaje prodejce; `Ok(null)` = nenastaven. Chyba čtení je [ProdejVysledek.DbNedostupna] nebo
     * [ProdejVysledek.Chyba], nikdy `null`. Uložený vyhrazený výchozí popis (starší verze, obnovená záloha) se vrací
     * jako `null`.
     */
    suspend fun prodejce(): ProdejVysledek<UdajeProdejce?>

    /**
     * Ověří, normalizuje a uloží údaje prodejce jako **úplnou náhradu** (upsert celého řádku): volitelné pole `null`
     * nebo prázdné = smazat (prázdný [UdajeProdejce.iban] zruší účet pro QR). UI proto posílá vždy všechna pole
     * načtená z [prodejce]. Neplatné údaje se nezapíšou, chyby jsou po polích.
     *
     * [ponechatPaticku] = `true`: [UdajeProdejce.textPaticka] se ignoruje a zachová se hodnota `text_paticka`, která je
     * v DB v okamžiku zápisu (čtení i zápis v jedné transakci). Formulář prodejce nemá pole patičky; patička je od
     * docs/51 text na konci účtenky (`VzhledUctenkyService.ulozTexty`) a starý formulář by ji jinak mohl vrátit.
     */
    suspend fun ulozProdejce(udaje: UdajeProdejce, ponechatPaticku: Boolean = false): VysledekProdejce

    /** Okamžitá platba v QR (`PT:IP`); výchozí `true`, i při chybě čtení. */
    suspend fun qrOkamzita(): Boolean

    /** Nastaví okamžitou platbu v QR. */
    suspend fun nastavQrOkamzita(zapnuto: Boolean): ProdejVysledek<Unit>

    /**
     * Měkký limit vratky bez dokladu (docs/36 kap. 4.2 bod 7): nad ním UI žádá zvláštní potvrzení. Výchozí
     * [NastaveniVratky.VYCHOZI]; chyba čtení i neplatná uložená hodnota dávají výchozí (R10), nikdy výjimku.
     */
    suspend fun limitVratkyBezDokladu(): Halere

    /**
     * Uloží [limit]: celé Kč v rozsahu [NastaveniVratky.MIN] až [NastaveniVratky.MAX], jinak
     * [ProdejVysledek.NeplatnyVstup] s `CastkaMimoRozsah` (i pro haléře); v režimu jen pro ověření
     * [ProdejVysledek.JenOvereni].
     */
    suspend fun nastavLimitVratkyBezDokladu(limit: Halere): ProdejVysledek<Unit>

    /**
     * Volba iPhonu „Nezhasínat displej, dokud čekají tržby“ (docs/52 kap. 4.6a, Q22 A); výchozí `false`, i při chybě
     * čtení. Jen volba: kdy se displej skutečně nezhasíná, rozhoduje platforma. Výchozí implementace pro náhrady.
     */
    suspend fun nezhasinatDisplej(): Boolean = false

    /** Nastaví volbu [nezhasinatDisplej]; výchozí implementace nic neukládá ([ProdejVysledek.JenOvereni]). */
    suspend fun nastavNezhasinatDisplej(zapnuto: Boolean): ProdejVysledek<Unit> = ProdejVysledek.JenOvereni
}

/** Klíč tabulky `nastaveni` pro volbu „Nezhasínat displej“ (docs/52 kap. 4.6a); zapnuto jen `"1"`. */
object NastaveniDispleje {
    const val KLIC = "displej.nezhasinat"

    /** Výchozí je **vypnuto**: `null`, `"0"` i jakákoli jiná hodnota než `"1"` dávají `false`. */
    fun zapnuto(hodnota: String?): Boolean = hodnota == "1"

    /** Hodnota pro zápis klíče [KLIC] (`"1"` / `"0"`). */
    fun hodnota(zapnuto: Boolean): String = if (zapnuto) "1" else "0"
}

/** Klíč tabulky `nastaveni` pro limit vratky bez dokladu a jeho vyhodnocení (čtení z DB dělá volající). */
object NastaveniVratky {
    /** Hodnota = částka v haléřích jako desetinné číslo (`"100000"`). */
    const val KLIC_LIMIT = "vratka.limit_bez_dokladu"

    /** Výchozí limit 1 000 Kč. */
    val VYCHOZI = Halere(100_000L)

    /** Nejmenší povolený limit 1 Kč. */
    val MIN = Halere(100L)

    /** Největší povolený limit 1 000 000 Kč. */
    val MAX = Halere(100_000_000L)

    private const val HALERU_NA_KC = 100L

    /** Je [limit] celé Kč v povoleném rozsahu? */
    fun platny(limit: Halere): Boolean = limit.hodnota in MIN.hodnota..MAX.hodnota && limit.hodnota % HALERU_NA_KC == 0L

    /** Vyhodnotí uloženou hodnotu; `null`, nečíselná i mimo rozsah dávají [VYCHOZI]. */
    fun limit(hodnota: String?): Halere = hodnota?.toLongOrNull()?.let(::Halere)?.takeIf(::platny) ?: VYCHOZI

    /** Hodnota pro zápis klíče [KLIC_LIMIT]. */
    fun hodnota(limit: Halere): String = limit.hodnota.toString()
}

/**
 * Údaje prodejce. [iban] smí být IBAN i české číslo účtu (`19-2000145399/0800`); [ico] i další volitelná pole prázdná
 * = `null`. `toString` neuvádí hodnoty, jen názvy vyplněných polí.
 */
data class UdajeProdejce(
    val jmeno: String,
    val ico: String?,
    val adresa: String,
    val provozovna: String?,
    val textPaticka: String?,
    val vychoziPopis: String?,
    val iban: String?,
    val qrZprava: String?,
) {
    override fun toString(): String {
        val vyplneno = listOfNotNull(
            "jmeno".takeIf { jmeno.isNotEmpty() },
            "ico".takeIf { ico != null },
            "adresa".takeIf { adresa.isNotEmpty() },
            "provozovna".takeIf { provozovna != null },
            "textPaticka".takeIf { textPaticka != null },
            "vychoziPopis".takeIf { vychoziPopis != null },
            "iban".takeIf { iban != null },
            "qrZprava".takeIf { qrZprava != null },
        )
        return "UdajeProdejce(vyplneno=$vyplneno)"
    }
}

/** Výsledek uložení údajů prodejce. */
sealed interface VysledekProdejce {
    /** [udaje] = normalizované hodnoty, jak jsou v DB ([UdajeProdejce.iban] = CZ IBAN). */
    class Ulozeno(val udaje: UdajeProdejce, val varovaniUctu: Set<VarovaniUctu>) : VysledekProdejce {
        override fun toString() = "VysledekProdejce.Ulozeno(varovaniUctu=$varovaniUctu)"
    }

    /** Nic se nezapsalo; chyby všech neplatných polí. */
    data class NeplatneUdaje(val chyby: Map<PoleProdejce, ChybaPoleProdejce>) : VysledekProdejce

    /** Databáze jen pro ověření (playground, R22): konfigurace se nemění. */
    data object JenOvereni : VysledekProdejce

    data class DbNedostupna(val zdravi: ZdraviDb) : VysledekProdejce

    /** Jen název typu chyby, nikdy její text. */
    data class Chyba(val typ: String) : VysledekProdejce
}

enum class PoleProdejce { JMENO, ICO, ADRESA, PROVOZOVNA, TEXT_PATICKA, VYCHOZI_POPIS, IBAN }

sealed interface ChybaPoleProdejce {
    /** Povinné pole (jméno, adresa) je po ořezu prázdné. */
    data object Povinne : ChybaPoleProdejce

    /**
     * Pole je po ořezu delší než [max] znaků: kódových bodů (jako SQLite `length()`), u výchozího popisu jednotek
     * UTF-16 (jako název položky, emoji = 2).
     */
    data class Delka(val max: Int) : ChybaPoleProdejce

    /** Řídicí znak, Unicode Cf, oddělovač řádku či odstavce nebo osamocený náhradní znak. */
    data object ZakazaneZnaky : ChybaPoleProdejce

    /** IČO nemá 8 číslic. */
    data object Format : ChybaPoleProdejce

    /**
     * Vyplněné IČO má 8 číslic, ale neprojde kontrolní číslicí (mod 11). Prázdné IČO `core` přijímá; povinnost
     * hlídá jen formulář (docs/51 kap. 2), ukázková data zkoušky ho nemají.
     */
    data object KontrolniCislice : ChybaPoleProdejce

    data class Ucet(val chyba: ChybaUctu) : ChybaPoleProdejce

    /**
     * Výchozí popis je název vyhrazený pro doplněk prodeje (`NazvyDoplnku`): `ValidaceProdeje` by naťukanou částku
     * s ním odmítla.
     */
    data object VyhrazenyNazev : ChybaPoleProdejce
}
