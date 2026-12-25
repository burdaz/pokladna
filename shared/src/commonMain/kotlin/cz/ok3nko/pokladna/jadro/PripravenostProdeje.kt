package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.UpozorneniPriOtevreni
import cz.ok3nko.pokladna.core.ZdraviDb
import cz.ok3nko.pokladna.core.cas.PasmoCasu
import cz.ok3nko.pokladna.core.cas.StavCasu
import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.KonecCertifikatu
import cz.ok3nko.pokladna.core.fronta.PasmoCertifikatu
import cz.ok3nko.pokladna.core.fronta.StavFronty

/** Karta, která nahradí číselník a zakáže prodej (docs/33 kap. 2.2, řádky 1–6; první shoda shora rozhoduje). */
enum class KartaProdeje {
    DB_NEDOSTUPNA,
    ZARIZENI_CEKA,
    TREZOR,

    /** Značka zařízení se nezapsala (blokující `ZnackaNezapsana`): karta s „Zkusit zapsat značku“. */
    ZNACKA,
    ONBOARDING,
    CAS_BLOKUJE,
    PROSTREDI_NEPOVOLENO,
}

/** Pruh nad prodejem (řádky 7–9); prodej nechává povolený. */
sealed interface PruhProdeje {
    /** Blokace fronty a/nebo odmitnuté tržby, tržby čekající přes 24 h, opakovaný kód 8. */
    data class Fronta(
        val blokace: Blokace?,
        val odmitnute: Int,
        /** Jen čekající (bez [odmitnute]): text pruhu tvrdí, že se odesílají dál. */
        val po24h: Int,
        val po48h: Int,
        val opakovana8: Int,
        val podpisAutomatPo: Long? = null,
        /** Tržby s časem v budoucnosti (hodiny byly napřed); v [po24h] už nejsou (viz [cekajiciPres24h]). */
        val vBudoucnosti: Int = 0,
        /** Blokace (i nezobrazená v pruhu) nebo vypnutá fronta: text 48 h nesmí tvrdit „odesílá se dál“. */
        val odesilaniStoji: Boolean = blokace != null,
        /** Jen [PasmoCertifikatu.NEPOUZITELNY]: přesnější text blokace certifikátu (docs/49 kap. 2.2). */
        val konecCertifikatu: KonecCertifikatu? = null,
    ) : PruhProdeje {
        val maDuvod: Boolean get() = blokace != null || odmitnute + po24h + po48h + opakovana8 + vBudoucnosti > 0
    }

    /** Aplikace neumí ověřit podpis FS, pomůže jen aktualizace; hned po pruhu fronty (docs/49 kap. 13). */
    data object Aktualizace : PruhProdeje

    /** Konec certifikátu se blíží (`BRZY`, `VELMI_BRZY`); po pruzích fronty a času (docs/49). */
    data class Certifikat(val konec: KonecCertifikatu) : PruhProdeje

    data class CasVarovani(val odchylkaS: Long?, val napoveda: NapovedaCasu) : PruhProdeje

    /** `KRITICKE ∧ ¬zivy`: jen poslední měření (hodiny se spánkem až po pilotu, PR 7). */
    data class CasPosledniMereni(val odchylkaS: Long?, val napoveda: NapovedaCasu) : PruhProdeje

    /** `KRITICKE`, živá kotva, neblokuje (pojistka; v tabulce není). */
    data class CasKriticke(val odchylkaS: Long?, val napoveda: NapovedaCasu) : PruhProdeje

    data object CasPotvrzen : PruhProdeje

    data class Upozorneni(val upozorneni: UpozorneniPriOtevreni) : PruhProdeje
}

/** Vstupy [pripravenostProdeje] – jen to, co `core` zveřejňuje ve `StateFlow`. */
data class VstupPripravenosti(
    val zdravi: ZdraviDb,
    val rozhodnutiZarizeniCeka: Boolean,
    val upozorneni: List<UpozorneniPriOtevreni>,
    val cas: StavCasu,
    val fronta: StavFronty,
    /** `null` = ještě nepřečteno (pak se onboarding neposuzuje). */
    val pokladnaExistuje: Boolean?,
    /** Prostředí otevřené DB je PRODUKCE (ne typ buildu). */
    val produkce: Boolean = false,
)

data class Pripravenost(val karta: KartaProdeje?, val pruhy: List<PruhProdeje>) {
    val prodejPovolen: Boolean get() = karta == null
}

/**
 * Čistá funkce: UI nerozhoduje o doméně, jen třídí to, co `core` zveřejňuje (docs/33 kap. 2.2). `core` je autorita
 * (každý prodej stejně projde jeho kontrolami); tohle jen předem zobrazí, proč prodej nepůjde.
 */
fun pripravenostProdeje(v: VstupPripravenosti): Pripravenost = Pripravenost(karta(v), pruhy(v))

private fun karta(v: VstupPripravenosti): KartaProdeje? = when {
    v.zdravi != ZdraviDb.OK -> KartaProdeje.DB_NEDOSTUPNA

    v.rozhodnutiZarizeniCeka -> KartaProdeje.ZARIZENI_CEKA

    v.upozorneni.any { it is UpozorneniPriOtevreni.TrezorNedostupny && it.blokuje } -> KartaProdeje.TREZOR

    v.upozorneni.any { it is UpozorneniPriOtevreni.ZnackaNezapsana && it.blokuje } -> KartaProdeje.ZNACKA

    v.pokladnaExistuje == false -> KartaProdeje.ONBOARDING

    v.cas.blokujeProdej -> KartaProdeje.CAS_BLOKUJE

    Blokace.PROSTREDI_NEPOVOLENO in v.fronta.blokace -> KartaProdeje.PROSTREDI_NEPOVOLENO

    // fail-closed: v PRODUKCI do prvního přepočtu fronty (blokace ještě neznámé) se neprodává; PG beze změny
    v.produkce && !v.fronta.prepocteno -> KartaProdeje.PROSTREDI_NEPOVOLENO

    else -> null
}

private fun UpozorneniPriOtevreni.blokujeTrezor() = (this is UpozorneniPriOtevreni.TrezorNedostupny && blokuje) ||
    (this is UpozorneniPriOtevreni.ZnackaNezapsana && blokuje)

private fun pruhy(v: VstupPripravenosti): List<PruhProdeje> = buildList {
    val f = v.fronta
    val blokace = f.hlavniBlokace?.takeIf { it != Blokace.PROSTREDI_NEPOVOLENO }
    val opakovana8 = f.opakovana8KZobrazeni()
    val po24h = f.cekajiciPres24h()
    val pruh = PruhProdeje.Fronta(
        blokace,
        f.odmitnute,
        // tytéž tržby jako u opakované 8: stačí jeden pruh (docs/49 kap. 3.2); pruh 48 h zůstává vždy
        if (opakovana8 > 0 && opakovana8 >= po24h) 0 else po24h,
        f.cekajiciPres48h(),
        opakovana8,
        f.podpisAutomatPo,
        f.vBudoucnosti,
        odesilaniStoji = f.odesilaniStoji(),
        konecCertifikatu = f.konecCertifikatu?.takeIf { it.pasmo == PasmoCertifikatu.NEPOUZITELNY },
    )
    if (pruh.maDuvod) add(pruh)
    if (f.vyzvaAktualizace) add(PruhProdeje.Aktualizace)
    pruhCasu(v.cas)?.let { add(it) }
    f.blizkyKonecCertifikatu()?.let { add(PruhProdeje.Certifikat(it)) }
    v.upozorneni.filterNot { it.blokujeTrezor() }.forEach { add(PruhProdeje.Upozorneni(it)) }
}

private fun pruhCasu(c: StavCasu): PruhProdeje? {
    val napoveda = NapovedaCasu.z(c.odchylkaS, c.nejistotaS)
    return when {
        c.blokujeProdej -> null

        // karta
        c.pasmo == PasmoCasu.VAROVANI -> PruhProdeje.CasVarovani(c.odchylkaS, napoveda)

        c.pasmo == PasmoCasu.KRITICKE && c.potvrzeno -> PruhProdeje.CasPotvrzen

        c.pasmo == PasmoCasu.KRITICKE && !c.zivy -> PruhProdeje.CasPosledniMereni(c.odchylkaS, napoveda)

        c.pasmo == PasmoCasu.KRITICKE -> PruhProdeje.CasKriticke(c.odchylkaS, napoveda)

        else -> null
    }
}
