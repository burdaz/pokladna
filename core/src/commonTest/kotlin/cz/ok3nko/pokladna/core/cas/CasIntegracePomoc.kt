package cz.ok3nko.pokladna.core.cas

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.db.Otevirac
import cz.ok3nko.pokladna.core.db.dotazLong
import cz.ok3nko.pokladna.core.db.prodejni
import cz.ok3nko.pokladna.core.db.udalosti
import cz.ok3nko.pokladna.core.fronta.AuditFronty
import kotlinx.coroutines.withContext

// Pomůcky integračních testů hlídání času nad skutečnou `PokladnaCore` (docs/29 kap. 13): měření se předává jako
// z T5 fronty (`kontext` → `vyhodnot` → zápis událostí v transakci → `poZapisu`), čas ovládají `FakeHodiny`.

/** Hodiny, které počítají spánek (po kontraktním testu PR 7; bez toho `core` z kotvy neextrapoluje). */
internal fun Otevirac.zivyCas(): Otevirac = also { hodiny.monotonicVcetneSpanku = true }

/** Otevře prodejní DB (PG nebo PRODUKCE) se živým časem. */
internal suspend fun Otevirac.core(prostredi: EetEnvironment = EetEnvironment.PLAYGROUND): PokladnaCore {
    zivyCas()
    return prodejni(prostredi)
}

/**
 * Předá hlídání času přijetí jako T5: v jedné zápisové transakci `kontext` + `vyhodnot` + zápis událostí, po commitu
 * `poZapisu`. [napredS] > 0 = hodiny zařízení napřed za FS (FS vrátil `dat_prij = ted − napredS`).
 */
@Suppress("LongParameterList") // test builder
internal suspend fun Otevirac.mereni(
    c: PokladnaCore,
    napredS: Long,
    prostredi: EetEnvironment = c.prostredi,
    trvaniMs: Long = 0,
    prvni: Boolean = true,
    podpis: Boolean? = true,
    datTrzby: Long = hodiny.cas,
    pokusId: Long = 1,
    trzbaId: Long = 1,
    varovani: Set<Int> = emptySet(),
    datPrij: Long = hodiny.cas - napredS,
): ZaverCasu {
    val p = prijeti(
        prostredi = prostredi,
        datPrij = datPrij,
        tedOdeslani = hodiny.cas,
        monoOdeslani = hodiny.monotonic,
        trvaniMs = trvaniMs,
        datTrzby = datTrzby,
        prvni = prvni,
        podpis = podpis,
        varovani = varovani,
        pokusId = pokusId,
        trzbaId = trzbaId,
    )
    hodiny.monotonic += trvaniMs
    hodiny.cas += trvaniMs / 1000
    return c.prijmiT5(p)
}

/** T5 hlídání času pro hotové [p] (jako fronta v `RepozitarFronty.zapisVysledek`). */
internal suspend fun PokladnaCore.prijmiT5(p: PrijetiFs): ZaverCasu {
    val h = hlidaniCasu
    val z = withContext(zapis.dispatcher) {
        zapis.zapisovaTransakce {
            val zz = h.vyhodnot(p, h.kontext(this))
            zz.udalosti.forEach { AuditFronty.cas(this, ted(), it) }
            zz
        }
    }
    h.poZapisu(p, z)
    return z
}

/** Události `typ|detail` daného typu. */
internal fun PokladnaCore.auditTypu(typ: String): List<String> =
    udalosti().filter { it.startsWith("$typ|") }.map { it.substringAfter('|') }

internal fun PokladnaCore.pocetUdalosti(): Long = driver.dotazLong("SELECT count(*) FROM udalost")!!
