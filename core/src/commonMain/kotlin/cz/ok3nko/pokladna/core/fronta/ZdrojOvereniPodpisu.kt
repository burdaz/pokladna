package cz.ok3nko.pokladna.core.fronta

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.api.EetResult
import cz.ok3nko.eet.api.PodpisOdpovedi
import cz.ok3nko.eet.odesilani.OdeslaniVysledek

/**
 * Zdroj ověření podpisu odpovědi FS (docs/28 kap. 10.3, bz 1): jediný zdroj hodnoty `podpisOveren` (Z18).
 * Fáze 5 (docs/37 kap. 8.2): [zdrojOvereniPro] vrací pro obě prostředí stabilní instanci [Z_EET], která vezme
 * výsledek ověření z `eet` ([PodpisOdpovedi]). [VYCHOZI] (vždy `null`, fail-closed) zůstává pro testy a tripwire (a).
 */
internal fun interface ZdrojOvereniPodpisu {
    /** `true` = podpis odpovědi ověřen; `false`/`null` = neověřeno. */
    fun overeno(o: OdeslaniVysledek): Boolean?

    companion object {
        val VYCHOZI = ZdrojOvereniPodpisu { null }

        /**
         * v3.1 (bz): jediné místo výběru zdroje; `PokladnaCore` ho volá povinně. Pro každé prostředí **stabilní
         * instance** (test `otevriPredaZdrojOvereniProVProdukci` porovnává identitu) a jiná než [VYCHOZI] (tripwire
         * (b) `BranaB2VazbaTest`). Obě prostředí sdílí [Z_EET]: rozdíl PG × PRODUKCE (docs/37 kap. 8.3) dělá
         * klasifikace, ne zdroj.
         */
        internal fun zdrojOvereniPro(@Suppress("UNUSED_PARAMETER") prostredi: EetEnvironment): ZdrojOvereniPodpisu =
            Z_EET
    }
}

/**
 * Zdroj nad výsledkem ověření v `eet` (docs/37 kap. 8.2): `true` jen pro [PodpisOdpovedi.Overen], jehož hodnoty
 * z podepsaných bajtů souhlasí se všemi čtyřmi hodnotami [EetResult.Prijato] (see what is signed, bz D1, op 6)
 * a `uuid_zpravy` je uvedené (`null` nikdy shoda). Čas (`dat_prij`) dál hlídá jen hlídání času (docs/29).
 * Jiný podpis (`JineProstredi`, `Neoveren`) → `false`; jiný výsledek než `Prijato` → `null`.
 */
private val Z_EET = ZdrojOvereniPodpisu { o ->
    val r = o.result as? EetResult.Prijato ?: return@ZdrojOvereniPodpisu null
    val p = r.podpis
    p is PodpisOdpovedi.Overen && r.uuidZpravy != null && p.uuidZpravy == r.uuidZpravy && p.pok == r.pok &&
        p.datPrij == r.datPrij && p.test == r.test
}

/** Prvních 16 znaků otisku certifikátu v logu (jako `eet`). */
private const val OTISK_V_LOGU = 16

/**
 * Log W k ověření podpisu odpovědi (docs/37 kap. 8.3): `Neoveren` (důvod, očištěný detail), `Overen`, které zdroj
 * nepřijal (nesouhlas hodnot s `Prijato`), `Overen` s neznámým CN a `JineProstredi`. Jen důvod, detail a prvních
 * 16 znaků otisku – nikdy POK, EIČ ani data zprávy.
 */
internal fun logPodpisuOdpovedi(log: Logger?, o: OdeslaniVysledek, overeno: Boolean?) {
    if (log == null) return
    when (val p = (o.result as? EetResult.Prijato)?.podpis) {
        is PodpisOdpovedi.Neoveren -> log.w {
            "Podpis odpovědi FS neověřen: ${p.duvod}${p.detail?.let { " $it" }.orEmpty()}"
        }

        is PodpisOdpovedi.Overen -> {
            val otisk = p.otiskCertifikatu.take(OTISK_V_LOGU)
            when {
                overeno != true -> log.w { "Podpis odpovědi FS ověřen, ale hodnoty nesouhlasí ($otisk)" }
                !p.cnZnamy -> log.w { "Podpis odpovědi FS: neznámé CN certifikátu ($otisk)" }
                else -> Unit
            }
        }

        is PodpisOdpovedi.JineProstredi -> log.w {
            "Podpis odpovědi FS: certifikát prostředí ${p.prostrediCertifikatu}"
        }

        null -> Unit
    }
}
