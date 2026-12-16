package cz.ok3nko.pokladna.pozadi

import cz.ok3nko.eet.api.EetEnvironment

/** Rozhodnutí okna obnovení sítě. */
internal sealed interface RozhodnutiOkna {
    /** Spustit hned. */
    data object Hned : RozhodnutiOkna

    /** Odložit na konec okna za [ms]; po uplynutí zavolat [OknoSite.odlozeneSpusteno]. */
    data class Odlozit(val ms: Long) : RozhodnutiOkna

    /** V okně už jedno obnovení čeká. */
    data object Zahodit : RozhodnutiOkna
}

/**
 * Okno 30 s na prostředí pro reakci na obnovení sítě (docs/32 kap. 7.5): nejvýš jedna akce za [oknoMs]; obnovení
 * uvnitř okna se odloží na jeho konec (jedno čekající). Čas dodává [ted] (monotonní ms), proto čistě testovatelné.
 */
internal class OknoSite(private val ted: () -> Long, private val oknoMs: Long = OKNO_SITE_MS) {
    private val posledni = HashMap<EetEnvironment, Long>()
    private val ceka = HashSet<EetEnvironment>()

    @Synchronized
    fun zadost(p: EetEnvironment): RozhodnutiOkna {
        val t = ted()
        val last = posledni[p]
        if (last == null || t < last || t - last >= oknoMs) {
            posledni[p] = t
            return RozhodnutiOkna.Hned
        }
        return if (ceka.add(p)) RozhodnutiOkna.Odlozit(last + oknoMs - t) else RozhodnutiOkna.Zahodit
    }

    /** Odložená akce se spouští: nové okno začíná teď. */
    @Synchronized
    fun odlozeneSpusteno(p: EetEnvironment) {
        posledni[p] = ted()
        ceka.remove(p)
    }
}

internal const val OKNO_SITE_MS = 30_000L

/**
 * Sleduje výchozí síť a hlásí **obnovení** = přechod nedostupná → dostupná. Dostupná = `INTERNET ∧ VALIDATED` a
 * neblokovaná (docs/32 kap. 7.5). [dostupnaPriRegistraci]: byla-li síť validovaná už při registraci, první callback
 * obnovením není; při startu offline je první validace obnovením [OP-11].
 */
internal class SledovaniSite(dostupnaPriRegistraci: Boolean) {
    private var internet = dostupnaPriRegistraci
    private var validovana = dostupnaPriRegistraci
    private var blokovana = false
    private var dostupna = dostupnaPriRegistraci

    /** `onCapabilitiesChanged`. Vrací `true`, pokud síť právě obnovena. */
    @Synchronized
    fun kapacity(maInternet: Boolean, jeValidovana: Boolean): Boolean {
        internet = maInternet
        validovana = jeValidovana
        return prepocti()
    }

    /** `onBlockedStatusChanged`. */
    @Synchronized
    fun blokovano(jeBlokovana: Boolean): Boolean {
        blokovana = jeBlokovana
        return prepocti()
    }

    /** `onLost`: síť zmizela; příští validace je obnovení. */
    @Synchronized
    fun ztrata() {
        internet = false
        validovana = false
        dostupna = false
    }

    private fun prepocti(): Boolean {
        val nyni = internet && validovana && !blokovana
        val obnovena = nyni && !dostupna
        dostupna = nyni
        return obnovena
    }
}
