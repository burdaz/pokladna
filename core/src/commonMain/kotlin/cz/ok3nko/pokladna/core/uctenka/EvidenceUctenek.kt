package cz.ok3nko.pokladna.core.uctenka

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.model.KodDb
import cz.ok3nko.pokladna.core.model.TrzbaId

/**
 * Kanál vydání účtenky (`vydana_uctenka.kanal`, docs/34 kap. 9.2). „KOPIE“ určují jen dřívější vydání
 * [PDF], [TISK] a [EMAIL] (U3); [DISPLEJ] se zaznamená, ale kopii nezakládá.
 */
enum class KanalUctenky(override val kod: String) : KodDb {
    DISPLEJ("DISPLEJ"),
    PDF("PDF"),
    TISK("TISK"),
    EMAIL("EMAIL"),

    ;

    /** Dřívější vydání tímto kanálem činí další vydání kopií (U3). */
    val zakladaKopii: Boolean get() = this != DISPLEJ
}

/** Výsledek operací nad účtenkami. Bez citlivých údajů (U16). */
sealed interface VysledekUctenky<out T> {
    data class Ok<T>(val hodnota: T) : VysledekUctenky<T>

    data object TrzbaNeexistuje : VysledekUctenky<Nothing>

    data object ProdejceNenastaven : VysledekUctenky<Nothing>

    /** Tržba bez položek a bez popisu sortimentu. */
    data object ChybiPopis : VysledekUctenky<Nothing>

    /** Popis nesplňuje pravidla názvu položky. */
    data object NeplatnyPopis : VysledekUctenky<Nothing>

    /** Souběžné vydání (porušení UNIQUE nebo triggeru pořadí). */
    data object Soubeh : VysledekUctenky<Nothing>

    /** Tržba má už 9 999 vydání (`vydana_uctenka.poradi` ≤ 9999); nouzové vydání se nepoužije. */
    data object LimitVydani : VysledekUctenky<Nothing>

    data class DbNedostupna(val zdravi: ZdraviDb) : VysledekUctenky<Nothing>

    /** Jiná chyba; [typ] je jen název typu chyby, nikdy její text. */
    data class Chyba(val typ: String) : VysledekUctenky<Nothing>
}

/**
 * Port evidence vydaných účtenek (implementace nad DB: session „Schéma, uzávěrka, export“, docs/35; kontrakt:
 * `EvidenceUctenekKontrakt`). Podrobně docs/34 kap. 9.2.
 */
interface EvidenceUctenek {
    /**
     * Jedna zápisová transakce: ověří předpoklady, zapíše vydání (pořadí = max + 1) a vrátí [Vydani] pro sestavení.
     * [popis] se použije jen u prvního vydání, u dalších se vezme popis z prvního záznamu.
     */
    suspend fun zaznamenejVydani(
        trzba: TrzbaId,
        kanal: KanalUctenky,
        cas: Long,
        popis: String?,
    ): VysledekUctenky<Vydani>

    /** Jen čtení (náhled a nouzové vydání): `poradi` = počet záznamů + 1, `jeKopie` jako u zápisu. */
    suspend fun nacti(trzba: TrzbaId): VysledekUctenky<Vydani>
}
