package cz.ok3nko.pokladna.nastaveni

import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.prodej.NastaveniProdeje

/** Stav obrazovky Nastavení. Bez hotových textů – texty řeší UI z Compose resources. */
data class NastaveniUiState(
    val diagnostikaDostupna: Boolean = false,
    /** Aktuální limit vratky bez dokladu. */
    val limitVratky: Halere = NastaveniProdeje.VYCHOZI_LIMIT_VRATKY,
    /** Rozepsaná úprava limitu; `null` = řádek se jen zobrazuje. */
    val editaceLimitu: EditaceLimitu? = null,
    val prehled: PrehledNastaveni = PrehledNastaveni(),
)

/**
 * Uložené hodnoty do řádků Údaje pokladny a Certifikát (docs/44 kap. 7); `null` = nenačteno, chyba nebo není: řádek
 * ukáže jen popis. [certifikatDo] = konec platnosti aktivního certifikátu.
 */
data class PrehledNastaveni(
    val udaje: UdajePokladny? = null,
    val certifikatDo: Long? = null,
    /** Záznam certifikátu je, klíč v tomto telefonu ne (po obnově): řádek neukazuje platnost, ale chybu. */
    val klicChybi: Boolean = false,
    /** Pásmo konce platnosti (docs/49): řádek Certifikát změní text a barvu; chybějící klíč má přednost. */
    val certifikatPasmo: PasmoCertifikatu? = null,
)

/** Úprava limitu vratky: [text] jsou celé Kč, [chyba] se ukáže pod polem. */
data class EditaceLimitu(val text: String, val chyba: ChybaLimitu? = null, val uklada: Boolean = false)

enum class ChybaLimitu {
    /** Prázdné pole nebo něco jiného než celé Kč. */
    NEPLATNE,

    /** Mimo 1 Kč – 1 000 000 Kč. */
    MIMO_ROZSAH,

    /** Uložení selhalo (databáze nedostupná apod.); nic se nezměnilo, zkusit znovu má smysl. */
    ULOZENI,

    /** Jen ověřovací režim nebo nenakonfigurovaná pokladna: limit nejde měnit, opakování nepomůže. */
    NELZE_MENIT,
}
