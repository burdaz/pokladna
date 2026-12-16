package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.StavFronty

/** Druh chipu fronty v liště (docs/33 kap. 2.5): červená vždy přebíjí zelenou, počáteční stav je neutrální. */
sealed interface ChipFronty {
    /** Barva chipu; stav se nikdy neukazuje jen barvou (ikona + text). */
    val barva: BarvaChipu

    data object NicNeceka : ChipFronty {
        override val barva = BarvaChipu.NEUTRALNI
    }

    /** Stav fronty není znám (jádro neběží nebo se otevírá) – nic netvrdí o EET. */
    data object Neznamy : ChipFronty {
        override val barva = BarvaChipu.NEUTRALNI
    }

    data object OdesilaniVypnuto : ChipFronty {
        override val barva = BarvaChipu.CERVENA
    }

    data object ZasahNutny : ChipFronty {
        override val barva = BarvaChipu.CERVENA
    }

    data class CekaPres24h(val pocet: Int) : ChipFronty {
        override val barva = BarvaChipu.ZLUTA
    }

    data class Ceka(val pocet: Int) : ChipFronty {
        override val barva = BarvaChipu.NEUTRALNI
    }

    data object VseEvidovano : ChipFronty {
        override val barva = BarvaChipu.ZELENA
    }
}

enum class BarvaChipu { NEUTRALNI, ZELENA, ZLUTA, CERVENA }

/**
 * Zelená „Vše přijato/evidováno“ jen při úplné podmínce a `posledniPrijeti != null`; prázdná fronta bez přijetí je
 * neutrální „Nic nečeká“ ([StavFronty.POCATECNI] se od klidné prázdné fronty neliší, [REQ] příznak `prepocteno`;
 * před prvním přepočtem je to jen okamžik po otevření DB). Bez jádra (fronta neznámá) platí [ChipFronty.Neznamy].
 */
// TODO(U1, docs/36 kap. 2.1, REQ 13 a 14): chip `POCATECNI`/klid podle příznaku `prepocteno` a továrny `Jadro`
// přijdou až s C0 v `core`; do té doby se neimplementují.
fun chipFronty(f: StavFronty): ChipFronty = when {
    f.aktivni is AktivitaFronty.Neaktivni -> ChipFronty.OdesilaniVypnuto
    f.po48h > 0 || f.odmitnute > 0 || f.blokace.isNotEmpty() -> ChipFronty.ZasahNutny
    f.po24h > 0 || f.opakovana8 > 0 -> ChipFronty.CekaPres24h(maxOf(f.po24h, f.opakovana8))
    f.cekajici > 0 -> ChipFronty.Ceka(f.cekajici)
    f.posledniPrijeti != null -> ChipFronty.VseEvidovano
    else -> ChipFronty.NicNeceka
}
