package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.KonecCertifikatu
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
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

    /** Před prvním přepočtem fronty (`prepocteno = false`): výchozí hodnoty nejsou skutečný stav (docs/36 REQ 14). */
    data object Zjistuji : ChipFronty {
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
 * Zelená „Vše přijato/evidováno“ jen při úplné podmínce a `posledniPrijeti != null`; přepočtená prázdná fronta bez
 * přijetí je neutrální „Nic nečeká“. Před prvním přepočtem (`prepocteno = false`, docs/36 REQ 14) hodnoty nejsou
 * skutečný stav, proto „Zjišťuji stav…“; přednost má vypnuté odesílání a nezdravá DB (přepočet nikdy neproběhl,
 * chip ukáže zásah místo „Zjišťuji stav…“). Bez jádra (fronta neznámá) platí
 * [ChipFronty.Neznamy].
 */
fun chipFronty(f: StavFronty, zdravi: ZdraviDb = ZdraviDb.OK): ChipFronty = when {
    f.aktivni is AktivitaFronty.Neaktivni -> ChipFronty.OdesilaniVypnuto
    !f.prepocteno && zdravi != ZdraviDb.OK -> ChipFronty.ZasahNutny
    !f.prepocteno -> ChipFronty.Zjistuji
    f.po48h > 0 || f.odmitnute > 0 || f.blokace.isNotEmpty() -> ChipFronty.ZasahNutny
    f.cekajiciPres24h() > 0 || f.opakovana8 > 0 -> ChipFronty.CekaPres24h(maxOf(f.cekajiciPres24h(), f.opakovana8))
    f.cekajici > 0 -> ChipFronty.Ceka(f.cekajici)
    f.posledniPrijeti != null -> ChipFronty.VseEvidovano
    else -> ChipFronty.NicNeceka
}

/**
 * Tržby čekající skutečně přes 24 h (R7). `core` záměrně počítá do `po24h` i tržby s časem v budoucnosti (hodiny byly
 * napřed; pojistka F5, docs/28 kap. 8.1); UI je ukazuje zvlášť ([StavFronty.vBudoucnosti]), aby varování 24 h
 * netvrdilo, že tržba čeká den. Bez odmítnutých: ty se samy neodesílají a mají vlastní pruh.
 */
fun StavFronty.cekajiciPres24h(): Int = (po24h - vBudoucnosti - odmitnutePo24h).coerceAtLeast(0)

/** Blokace nebo vypnutá fronta: text lhůty nesmí tvrdit „odesílá se dál“. */
fun StavFronty.odesilaniStoji(): Boolean = blokace.isNotEmpty() || aktivni is AktivitaFronty.Neaktivni

/**
 * Tržby s opakovaným kódem 8, u kterých se ukáže postup (docs/49 kap. 3.2); stojí-li odesílání, nic: věta „zkouší to
 * sama“ by nebyla pravda.
 */
fun StavFronty.opakovana8KZobrazeni(): Int = if (odesilaniStoji()) 0 else opakovana8

/**
 * Upozornění na blížící se konec certifikátu (`BRZY`, `VELMI_BRZY`). Blokace certifikátu mají přednost
 * (docs/49 kap. 2.2), [PasmoCertifikatu.NEPOUZITELNY] nese pruh blokace.
 */
fun StavFronty.blizkyKonecCertifikatu(): KonecCertifikatu? = konecCertifikatu?.takeIf {
    it.pasmo != PasmoCertifikatu.NEPOUZITELNY &&
        Blokace.CERT_NEPOUZITELNY !in blokace &&
        Blokace.CERTIFIKAT_ODMITNUT !in blokace
}

/** Tržby čekající přes 48 h, které se dál odesílají; bez odmítnutých ([StavFronty.po48h] je zahrnuje, R7). */
fun StavFronty.cekajiciPres48h(): Int = (po48h - odmitnutePo48h).coerceAtLeast(0)
