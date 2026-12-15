package cz.ok3nko.pokladna.staveet

import cz.ok3nko.pokladna.core.fronta.AktivitaFronty
import cz.ok3nko.pokladna.core.fronta.StavEetTrzby
import cz.ok3nko.pokladna.core.fronta.StavFronty

/**
 * Kdy nabízet „Odeslat nyní“ (docs/33 kap. 2.5): `zpracuj(RUCNE)` ignoruje backoff, proto se nenabízí při
 * `aktivni = Bezi`, během cooldownu, u tržby s `pokusu = 0` ani při opakovaném kódu 8 (D3).
 * [trzba] = `null` ve Stavu EET (celá fronta), jinak čekající tržba na Potvrzení.
 */
@Suppress("ReturnCount") // pravidla D3 (docs/33 kap. 2.5) jako předčasné návraty
fun lzeOdeslatNyni(fronta: StavFronty, akce: StavAkci, trzba: StavEetTrzby.Ceka? = null): Boolean {
    if (fronta.aktivni is AktivitaFronty.Bezi || fronta.aktivni is AktivitaFronty.Neaktivni) return false
    if (akce.bezi || akce.cooldown || fronta.opakovana8 > 0) return false
    return if (trzba != null) trzba.pokusu > 0 && !trzba.opakovana8 else fronta.cekajici > 0
}
