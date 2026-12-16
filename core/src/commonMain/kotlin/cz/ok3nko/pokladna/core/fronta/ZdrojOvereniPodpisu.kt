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
    fun overeno(k: OdpovedKOvereni): Boolean?

    companion object {
        val VYCHOZI = ZdrojOvereniPodpisu { null }

        /**
         * Věrohodnost podepsaného `dat_prij` (docs/37 kap. 8.2, bz N1, op 10): ověřené `dat_prij` nesmí ležet víc než
         * 24 h před `dat_trzby`. Účel: odpověď zpětně datovaná do platnosti **prošlého** certifikátu GFŘ (jeho klíč
         * už nemusí být chráněný; platnost certifikátu se měří k `dat_prij`, kap. 6.3) neprojde, pokud certifikát
         * vypršel víc než 24 h před prodejem.
         *
         * Proč `dat_trzby` a jen dolní mez (odchylka od návrhu `dat_odesl ± 300 s`):
         * - FS nemůže tržbu přijmout dřív, než vznikla – platí i pro opakování, kdy FS možná vrátí původní `dat_prij`
         *   prvního doručení (docs/29 kap. 3, chování FS neznáme); `dat_odesl` opakování by takovou odpověď odmítlo
         *   a tržba by v PRODUKCI čekala navždy.
         * - Horní mez (`dat_prij` „v budoucnosti“) by při hodinách zařízení pozadu odmítla každé poctivé potvrzení
         *   a hlídání času (docs/29) by ztratilo jediný ověřený zdroj času FS, ze kterého posun hodin pozná.
         * - Tolerance 24 h místo 300 s: hodiny zařízení napřed obsluha smí potvrdit (2a, docs/29 kap. 4) a běžná
         *   chyba časového pásma je 1–2 h; s 300 s by se v PRODUKCI nepotvrdila žádná tržba a hlídání času by posun
         *   neodhalilo (měří jen z ověřeného `Prijato`).
         */
        const val MAX_ZPETNE_DATOVANI_S = 86_400L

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
 * z podepsaných bajtů souhlasí se všemi čtyřmi hodnotami [EetResult.Prijato] (see what is signed, bz D1, op 6),
 * `uuid_zpravy` je uvedené (`null` nikdy shoda) a `dat_prij` je věrohodné
 * ([ZdrojOvereniPodpisu.MAX_ZPETNE_DATOVANI_S]).
 * Jiný podpis (`JineProstredi`, `Neoveren`) → `false`; jiný výsledek než `Prijato` → `null`.
 */
private val Z_EET = ZdrojOvereniPodpisu { k ->
    val r = k.vysledek.result as? EetResult.Prijato ?: return@ZdrojOvereniPodpisu null
    val p = r.podpis
    p is PodpisOdpovedi.Overen && r.uuidZpravy != null && p.uuidZpravy == r.uuidZpravy && p.pok == r.pok &&
        p.datPrij == r.datPrij && p.test == r.test &&
        p.datPrij >= k.datTrzby - ZdrojOvereniPodpisu.MAX_ZPETNE_DATOVANI_S
}

/**
 * Vstup zdroje ověření (docs/37 kap. 8.2, rozšíření kontextu minimálně, bez DDL): výsledek odeslání a [datTrzby]
 * odesílané tržby (s od epochy, hodiny zařízení při prodeji) – dolní mez věrohodnosti podepsaného `dat_prij`
 * ([ZdrojOvereniPodpisu.MAX_ZPETNE_DATOVANI_S]). Nese odpověď FS – `toString` bez hodnot (bz 11).
 */
internal class OdpovedKOvereni(val vysledek: OdeslaniVysledek, val datTrzby: Long) {
    override fun toString(): String = "OdpovedKOvereni"
}

/** Prvních 16 znaků otisku certifikátu v logu (jako `eet`). */
private const val OTISK_V_LOGU = 16

/**
 * Log W k ověření podpisu odpovědi (docs/37 kap. 8.3): `Neoveren` (důvod, očištěný detail), `Overen`, které zdroj
 * nepřijal (nesouhlas hodnot nebo `dat_prij`), `Overen` s neznámým CN a `JineProstredi`. Jen důvod, detail a prvních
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
                overeno != true -> log.w { "Podpis odpovědi FS ověřen, ale hodnoty nebo dat_prij nesouhlasí ($otisk)" }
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
