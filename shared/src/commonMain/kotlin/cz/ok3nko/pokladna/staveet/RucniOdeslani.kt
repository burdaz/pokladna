package cz.ok3nko.pokladna.staveet

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.VysledekDavky
import cz.ok3nko.pokladna.core.fronta.ZasahVysledek
import cz.ok3nko.pokladna.core.model.Spoustec
import cz.ok3nko.pokladna.jadro.StavJadra
import cz.ok3nko.pokladna.jadro.ZdrojJadra
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

/** Výsledek ruční akce nad frontou (zpětná vazba, text z resources). */
enum class VysledekAkce {
    HOTOVO,
    BACKOFF,
    KONEC_PO_ODMITNUTI,
    LIMIT,
    BLOKOVANO,
    NEAKTIVNI,
    CEKA_NA_ODEMCENI,
    CHYBA,
    ZASAH_OK,
    NELZE_UVOLNIT,
    NENI_CO,
}

data class StavAkci(val bezi: Boolean = false, val cooldown: Boolean = false, val vysledek: VysledekAkce? = null)

/**
 * Ruční akce nad frontou sdílené Potvrzením a Stavem EET (docs/33 kap. 2.5): „Odeslat nyní“ = `zpracuj(RUCNE)`
 * s cooldownem 30 s; zásah `uvolnitBlokaci` je globální. Pravidla, kdy tlačítko nabízet, jsou v [lzeOdeslatNyni].
 * V Koinu `single` v aplikačním scope (`named("aplikace")`): cooldown je společný pro všechny obrazovky a akce
 * přežije zavření obrazovky.
 */
class RucniOdeslani(private val zdroj: ZdrojJadra, private val scope: CoroutineScope) {
    private val _stav = MutableStateFlow(StavAkci())
    val stav: StateFlow<StavAkci> = _stav.asStateFlow()

    fun odesliNyni() {
        val s = _stav.value
        if (s.bezi || s.cooldown) return
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: return
        _stav.value = StavAkci(bezi = true, cooldown = true)
        scope.launch {
            val v = try {
                vysledekDavky(j.fronta.zpracuj(Spoustec.RUCNE))
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                VysledekAkce.CHYBA
            }
            _stav.update { it.copy(bezi = false, vysledek = v) }
            delay(COOLDOWN_MS)
            // Výsledek je jednorázová věta: po cooldownu zmizí (single žije celý proces, nesmí viset zastaralá).
            _stav.update { it.copy(cooldown = false, vysledek = if (it.vysledek == v) null else it.vysledek) }
        }
    }

    private fun vysledekDavky(d: VysledekDavky): VysledekAkce = when (d) {
        VysledekDavky.Hotovo -> VysledekAkce.HOTOVO
        is VysledekDavky.Backoff -> VysledekAkce.BACKOFF
        VysledekDavky.KonecPoOdmitnuti -> VysledekAkce.KONEC_PO_ODMITNUTI
        VysledekDavky.Limit -> VysledekAkce.LIMIT
        is VysledekDavky.Blokovano -> VysledekAkce.BLOKOVANO
        is VysledekDavky.Neaktivni -> VysledekAkce.NEAKTIVNI
        VysledekDavky.CekaNaOdemceni -> VysledekAkce.CEKA_NA_ODEMCENI
        is VysledekDavky.Chyba -> VysledekAkce.CHYBA
    }

    /** Zásah: uvolní blokaci (globálně pro všechny tržby, `docs/28` kap. 5.1). */
    fun uvolni(b: Blokace) {
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: return
        if (_stav.value.bezi) return
        _stav.update { it.copy(bezi = true) }
        scope.launch {
            val v = try {
                when (j.fronta.uvolnitBlokaci(b)) {
                    ZasahVysledek.Ok -> VysledekAkce.ZASAH_OK
                    ZasahVysledek.NeniCo -> VysledekAkce.NENI_CO
                    ZasahVysledek.NelzeUvolnit -> VysledekAkce.NELZE_UVOLNIT
                    ZasahVysledek.Zavreno, is ZasahVysledek.Chyba -> VysledekAkce.CHYBA
                }
            } catch (e: CancellationException) {
                throw e
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                VysledekAkce.CHYBA
            }
            _stav.update { it.copy(bezi = false, vysledek = v) }
            delay(ZOBRAZENI_VYSLEDKU_MS)
            _stav.update { if (it.vysledek == v) it.copy(vysledek = null) else it }
        }
    }

    private companion object {
        const val COOLDOWN_MS = 30_000L
        const val ZOBRAZENI_VYSLEDKU_MS = 30_000L
    }
}
