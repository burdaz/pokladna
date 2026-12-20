package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.export.ExportDb
import cz.ok3nko.pokladna.core.nastaveni.NastaveniVratky
import cz.ok3nko.pokladna.core.qr.NastaveniQr
import cz.ok3nko.pokladna.core.vydani.EvidenceUctenekDb

/**
 * Klíče tabulky `nastaveni`, které `core` zná (docs/43 kap. 2.4, řádek 1): **jediné místo**. Při obnově ze zálohy se
 * ostatní klíče zahodí (a spočítají), `doslani.*` projde jen platným tvarem. Nový klíč v `core` se musí přidat sem;
 * `ZnameKliceNastaveniTest` hlídá, že klíče používané v `core` v seznamu jsou.
 */
internal object ZnameKliceNastaveni {
    /** Přesné klíče. */
    val PRESNE: Set<String> = setOf(
        EvidenceUctenekDb.KLIC_EIC,
        NastaveniQr.KLIC_OKAMZITA,
        NastaveniVratky.KLIC_LIMIT,
        ZalozeniDb.KONTROLA_PO_MIGRACI,
    )

    /** Klíče s příponou (rok exportu). */
    val PREDPONY: List<String> = listOf(ExportDb.KLIC_PRIPOMINKY)

    /**
     * Klíč z cizí zálohy projde, jen když je znám. `doslani.*` se ze zálohy zahodí **úplně**, dokud ho Z2 neumí
     * ověřit (hodnota se nedá bezpečně ověřit proti ničemu v cizí DB); [hodnota] je zatím nevyužitá.
     */
    @Suppress("UNUSED_PARAMETER")
    fun znamy(klic: String, hodnota: String): Boolean = klic in PRESNE || PREDPONY.any { klic.startsWith(it) }
}
