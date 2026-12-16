package cz.ok3nko.pokladna.core.nastaveni

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.konfigurace.ChybaUctu
import cz.ok3nko.pokladna.core.konfigurace.VarovaniUctu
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
     * [ProdejVysledek.Chyba], nikdy `null`.
     */
    suspend fun prodejce(): ProdejVysledek<UdajeProdejce?>

    /**
     * Ověří, normalizuje a uloží údaje prodejce jako **úplnou náhradu** (upsert celého řádku): volitelné pole `null`
     * nebo prázdné = smazat (prázdný [UdajeProdejce.iban] zruší účet pro QR). UI proto posílá vždy všechna pole
     * načtená z [prodejce]. Neplatné údaje se nezapíšou, chyby jsou po polích.
     */
    suspend fun ulozProdejce(udaje: UdajeProdejce): VysledekProdejce

    /** Okamžitá platba v QR (`PT:IP`); výchozí `true`, i při chybě čtení. */
    suspend fun qrOkamzita(): Boolean

    /** Nastaví okamžitou platbu v QR. */
    suspend fun nastavQrOkamzita(zapnuto: Boolean): ProdejVysledek<Unit>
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

    data class Ucet(val chyba: ChybaUctu) : ChybaPoleProdejce
}
