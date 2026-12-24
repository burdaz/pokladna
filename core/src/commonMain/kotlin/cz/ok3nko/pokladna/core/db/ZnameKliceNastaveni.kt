package cz.ok3nko.pokladna.core.db

import cz.ok3nko.pokladna.core.export.ExportDb
import cz.ok3nko.pokladna.core.nastaveni.NastaveniDispleje
import cz.ok3nko.pokladna.core.nastaveni.NastaveniVratky
import cz.ok3nko.pokladna.core.qr.NastaveniQr
import cz.ok3nko.pokladna.core.uctenka.KodekVzhledu
import cz.ok3nko.pokladna.core.uctenka.MistoTextu
import cz.ok3nko.pokladna.core.vydani.VzhledUctenkyDb

/**
 * Klíče tabulky `nastaveni`, které `core` zná (docs/43 kap. 2.4, řádek 1): **jediné místo**. Při obnově ze zálohy se
 * ostatní klíče zahodí (a spočítají), `doslani.*` projde jen platným tvarem. Nový klíč v `core` se musí přidat sem;
 * `ZnameKliceNastaveniTest` hlídá, že klíče používané v `core` v seznamu jsou.
 */
internal object ZnameKliceNastaveni {
    /** Přesné klíče. */
    val PRESNE: Set<String> = setOf(
        NastaveniQr.KLIC_OKAMZITA,
        NastaveniVratky.KLIC_LIMIT,
        NastaveniDispleje.KLIC,
        ZalozeniDb.KONTROLA_PO_MIGRACI,
    )

    /** Klíče s příponou (rok exportu). */
    val PREDPONY: List<String> = listOf(ExportDb.KLIC_PRIPOMINKY)

    /** Klíče vzhledu účtenky (docs/51): jejich hodnota se při obnově ověřuje ([platnaHodnota]). */
    val VZHLED: Set<String> = setOf(VzhledUctenkyDb.KLIC_KONEC, VzhledUctenkyDb.KLIC_LOGO)

    /**
     * Klíč z cizí zálohy projde, jen když je znám. `doslani.*` se ze zálohy zahodí **úplně**, dokud ho Z2 neumí
     * ověřit (hodnota se nedá bezpečně ověřit proti ničemu v cizí DB). Hodnotu ověřuje zvlášť [platnaHodnota].
     */
    fun znamyKlic(klic: String): Boolean = klic in PRESNE || klic in VZHLED || PREDPONY.any { klic.startsWith(it) }

    /**
     * Je [hodnota] známého klíče [klic] použitelná? Jen klíče vzhledu se ověřují (totální kodek, docs/51 kap. 4.2),
     * ostatní známé klíče se čtou tolerantně už v `core`, takže jejich hodnota obnovu nezastaví.
     */
    fun platnaHodnota(klic: String, hodnota: String): Boolean = when (klic) {
        VzhledUctenkyDb.KLIC_KONEC -> KodekVzhledu.dekodujText(hodnota, MistoTextu.KONEC) != null
        VzhledUctenkyDb.KLIC_LOGO -> KodekVzhledu.dekodujLogo(hodnota) != null
        else -> true
    }
}
