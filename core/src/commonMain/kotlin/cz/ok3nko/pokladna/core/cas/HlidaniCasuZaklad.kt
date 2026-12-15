package cz.ok3nko.pokladna.core.cas

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.PokladnaDb
import cz.ok3nko.pokladna.core.model.TypUdalosti
import cz.ok3nko.pokladna.core.prodej.AuditProdeje
import cz.ok3nko.pokladna.core.prodej.DuvodNeverohodnehoCasu
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.abs

/**
 * Hlídání času PR 6 (docs/28 kap. 13.4); PR 8 ji rozšíří o měření s nejistotou a `StavCasu`.
 *
 * - (a) **čas FS:** `ulozitCasFs = PRODUKCE ∧ fsNemohlVidet ∧ podpisOveren == true ∧ |dat_prij − teď| ≤ 300 s`
 *   (mez = pravidlo 4 `KontrolaHodin`, bz 3). Do fáze 5 se v PRODUKCI fakticky nezapíše (`podpisOveren` je `null`);
 * - (b) **`zdroj=POTVRZENI`:** po potvrzení času obsluhou (allowlist důvodů [DOH-8], bez `;zdroj=FS`) první
 *   přijaté první zaslání ověří hodiny; odchylka > 600 s → `ODCHYLKA_CASU("zdroj=POTVRZENI;odchylka=<s>")` jednou
 *   a trvalé upozornění ([odchylkaPoPotvrzeni]), dokud nepřijde shodné přijetí;
 * - `odchylkaPokusuS` je v PR 6 vždy `null`.
 */
internal class HlidaniCasuZaklad(
    private val zapisCasuFs: ZapisCasuFs,
    private val log: Logger?,
    /** Po zápisu události času (přepočet trvalého upozornění). */
    private val poZmeneUpozorneni: suspend () -> Unit = {},
) : HlidaniCasu {
    override fun kontext(db: PokladnaDb): KontextCasu {
        val pot = db.udalostQueries.posledniPotvrzeniCasu(PREFIXY[0], PREFIXY[1], PREFIXY[2]).executeAsOneOrNull()
            ?.let { PotvrzeniCasu(it.id, it.cas) } ?: return KontextCasu(null, uzVyhodnoceno = false)
        // kontext se čte před ukončením právě zapisovaného pokusu (T5) – žádný pokus vynechávat netřeba
        val uz = db.pokusQueries.prvniPrijatoPo(pot.cas, KROME_ZADNY).executeAsOne() ||
            db.udalostQueries.odchylkaCasuPo(pot.id, PREFIX_ODCHYLKA).executeAsOneOrNull() != null
        return KontextCasu(pot, uz)
    }

    override fun vyhodnot(p: PrijetiFs, k: KontextCasu): ZaverCasu {
        val rozdil = p.datPrijS - p.tedOdpovediS
        val overeneProdukce = p.prostredi == EetEnvironment.PRODUKCE && p.podpisOveren == true
        val ulozit = overeneProdukce && p.fsNemohlVidet && abs(rozdil) <= MEZ_CASU_FS_S
        val cekaNaOvereni = k.potvrzeni != null && !k.uzVyhodnoceno
        val udalosti = if (p.fsNemohlVidet && cekaNaOvereni && abs(rozdil) > MEZ_POTVRZENI_S) {
            listOf(UdalostCasu(TypUdalosti.ODCHYLKA_CASU, PREFIX_ODCHYLKA + "odchylka=$rozdil"))
        } else {
            emptyList()
        }
        return ZaverCasu(udalosti, ulozit, odchylkaPokusuS = null)
    }

    override suspend fun poZapisu(p: PrijetiFs, z: ZaverCasu) {
        try {
            if (z.ulozitCasFs) zapisCasuFs.poPrijeti(p.datPrijS, p.podpisOveren)
            if (z.udalosti.isNotEmpty()) poZmeneUpozorneni()
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            // poZapisu nikdy nehází (kap. 13.2): výsledek pokusu se nemění; jen typ
            log?.w { "Hlídání času po zápisu: ${e::class.simpleName}" }
        }
    }

    companion object {
        /** docs/28 kap. 13.4 (a): mez shody `dat_prij` s hodinami. */
        const val MEZ_CASU_FS_S = 300L

        /** docs/28 kap. 13.4 (b): mez odchylky po potvrzení času. */
        const val MEZ_POTVRZENI_S = 600L

        private const val KROME_ZADNY = -1L

        /** Prefix události `ODCHYLKA_CASU` z ověření potvrzeného času (Z17: jen tento soubor). */
        private const val PREFIX_ODCHYLKA = "zdroj=POTVRZENI;"

        /** [DOH-8] allowlist důvodů potvrzení; prefix z konstanty `AuditProdeje.PREFIX_POTVRZENO` (Z17). */
        private val PREFIXY = listOf(
            DuvodNeverohodnehoCasu.PRED_POSLEDNIM_ZAZNAMEM,
            DuvodNeverohodnehoCasu.ROK_PRED_POTVRZENYM,
            DuvodNeverohodnehoCasu.OVERIT_DATUM,
        ).map { AuditProdeje.PREFIX_POTVRZENO + "duvod=$it;" }

        /**
         * Trvalé upozornění `OdchylkaPoPotvrzeniCasu` [D]: poslední `ODCHYLKA_CASU(zdroj=POTVRZENI)` a od jejího zápisu
         * žádné první zaslání přijaté se shodným časem (`|dat_prij − ukonceno| ≤ 300 s`). Jen čtení.
         */
        fun odchylkaPoPotvrzeni(db: PokladnaDb): Boolean {
            val o = db.udalostQueries.posledniTypuSPrefixem(TypUdalosti.ODCHYLKA_CASU, PREFIX_ODCHYLKA)
                .executeAsOneOrNull() ?: return false
            return !db.pokusQueries.prijatoShodnePo(o.cas).executeAsOne()
        }
    }
}
