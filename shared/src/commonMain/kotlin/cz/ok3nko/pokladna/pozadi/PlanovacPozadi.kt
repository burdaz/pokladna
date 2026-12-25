package cz.ok3nko.pokladna.pozadi

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.prostredi.PovolenaDb
import kotlin.time.Duration

/** Plánování práce mimo popředí (docs/32 kap. 7.1). Android: WorkManager (7d2); iOS zatím no-op. */
internal interface PlanovacPozadi {
    /** Jeden slot na prostředí, sémantika REPLACE. */
    fun naplanuj(p: EetEnvironment, nejdrive: Duration)

    /** Stejný čas → nic (kap. 7.8). */
    fun naplanujUpozorneni(p: EetEnvironment, casS: Long)

    /** Zruší plán i zobrazenou notifikaci. */
    fun zrusUpozorneni(p: EetEnvironment)

    /** Zobrazí ([plati]) nebo zruší notifikaci „aktualizujte aplikaci“ (docs/49 kap. 13). */
    fun vyzvaAktualizace(p: EetEnvironment, plati: Boolean)

    /** Plán KEEP + periodická pojistka KEEP. */
    fun poStartu(povolene: Set<PovolenaDb>)

    /** Android expedited SIT; iOS no-op. */
    fun poObnoveSite(p: EetEnvironment)
}

/** No-op plánovač s logem úrovně D (bez citlivých dat); do příchodu WorkManageru (7d2) a na iOS. */
internal class PlanovacPozadiLog(private val logger: Logger? = Logger) : PlanovacPozadi {
    override fun naplanuj(p: EetEnvironment, nejdrive: Duration) {
        logger?.d(tag = TAG_POZADI) { "pozadi.naplanuj ${p.name} za ${nejdrive.inWholeSeconds} s" }
    }

    override fun naplanujUpozorneni(p: EetEnvironment, casS: Long) {
        logger?.d(tag = TAG_POZADI) { "pozadi.naplanujUpozorneni ${p.name}" }
    }

    override fun zrusUpozorneni(p: EetEnvironment) {
        logger?.d(tag = TAG_POZADI) { "pozadi.zrusUpozorneni ${p.name}" }
    }

    override fun vyzvaAktualizace(p: EetEnvironment, plati: Boolean) {
        logger?.d(tag = TAG_POZADI) { "pozadi.vyzvaAktualizace ${p.name} $plati" }
    }

    override fun poStartu(povolene: Set<PovolenaDb>) {
        logger?.d(tag = TAG_POZADI) { "pozadi.poStartu ${povolene.size}" }
    }

    override fun poObnoveSite(p: EetEnvironment) {
        logger?.d(tag = TAG_POZADI) { "pozadi.poObnoveSite ${p.name}" }
    }
}

internal const val TAG_POZADI = "Pozadi"
