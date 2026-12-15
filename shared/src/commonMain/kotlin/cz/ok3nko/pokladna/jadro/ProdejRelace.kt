package cz.ok3nko.pokladna.jadro

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.NovaPolozka
import cz.ok3nko.pokladna.core.model.TrzbaId
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.cancellation.CancellationException

/** Stav prodeje nezávislý na obrazovce (docs/33 kap. 3.3). */
sealed interface StavProdeje {
    data object Volny : StavProdeje

    data object Probiha : StavProdeje

    /**
     * [dohledana]: tržba se našla až dodatečným čtením (po `Chyba`/`DbNedostupna`), varování nejsou k dispozici.
     * [celkem]: částka prodeje (`null` u dohledané; `core` ji v `NovaTrzba` zatím nevrací, [REQ 6]).
     */
    data class Hotovo(val trzba: HotovaTrzba, val dohledana: Boolean, val celkem: Halere? = null) : StavProdeje

    /** Tržba nevznikla; košík zůstává. */
    data class Selhal(val vysledek: ProdejVysledek<Any?>) : StavProdeje

    /** Nejde ověřit, zda se prodej uložil; nový prodej je zakázán, nabízí se [ProdejRelace.overZnovu]. */
    data object Nejasny : StavProdeje
}

/**
 * Prodej v aplikačním scope (zavření obrazovky ho nezruší). Každá operace s tržbou jde přes [vykonej] s jedním
 * `Mutex`; instance jádra se bere při každém volání z aktuálního stavu (docs/33 kap. 3.3).
 */
class ProdejRelace(private val zdroj: ZdrojJadra, private val scope: CoroutineScope) {
    private val mutex = Mutex()
    private val _stav = MutableStateFlow<StavProdeje>(StavProdeje.Volny)
    val stav: StateFlow<StavProdeje> = _stav.asStateFlow()

    /** Poslední tržba před pokusem (jen při [StavProdeje.Nejasny]); obal rozlišuje „žádná tržba“ od „neznámo“. */
    private var zaklad: Zaklad = Zaklad(null)

    /** Poslední tržba přečtená před právě běžícím prodejem; `null` = prodej ještě nezačal. */
    private var rozpracovany: Zaklad? = null

    /** Spustí prodej hotově; z jiného stavu než Volny/Selhal se ignoruje (dvojitý tap = jeden prodej). */
    fun prodejHotove(polozky: List<NovaPolozka>, celkem: Halere) {
        if (!zahaj()) return
        rozpracovany = null
        scope.launch {
            val konec = try {
                vykonej { p -> provedProdej(p, polozky, celkem) }
            } catch (e: CancellationException) {
                // zrušení celého scope (konec procesu) se propustí; zrušení jen operace (scope žije) = nejistý výsledek
                if (!isActive) throw e
                nejistyNeboSelhal()
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                // nečekaná výjimka: po přečtení základu nevíme, zda se prodej uložil → ověří obsluha
                nejistyNeboSelhal()
            }
            pouzij(konec)
        }
    }

    /** Znovu přečte poslední tržbu a rozhodne (jen po [StavProdeje.Nejasny]). */
    fun overZnovu() {
        if (!_stav.compareAndSet(StavProdeje.Nejasny, StavProdeje.Probiha)) return
        val z = zaklad
        scope.launch {
            val konec = try {
                vykonej { p -> overeni(p, z, ProdejVysledek.Chyba("Neulozeno")) }
            } catch (e: CancellationException) {
                if (!isActive) throw e
                Konec.Nejasny(z)
            } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
                Konec.Nejasny(z)
            }
            pouzij(konec)
        }
    }

    /** Po přečtení základu je výsledek nejistý, před ním se nic nezačalo (prodej nevznikl). */
    private fun nejistyNeboSelhal(): Konec =
        rozpracovany?.let { Konec.Nejasny(it) } ?: Konec.Selhal(ProdejVysledek.Chyba("Vyjimka"))

    /** Po potvrzení tržby (nebo zahození chyby) zpět do výchozího stavu; z Probiha a Nejasny se ignoruje. */
    fun novy() {
        while (true) {
            val s = _stav.value
            if (s is StavProdeje.Probiha || s is StavProdeje.Nejasny) return
            if (_stav.compareAndSet(s, StavProdeje.Volny)) return
        }
    }

    /** Poslední tržba (karta po restartu, Potvrzení po restartu); `null` i při chybě čtení. */
    suspend fun nactiPosledni(): HotovaTrzba? = try {
        (vykonej { it.posledniTrzba() } as? ProdejVysledek.Ok)?.hodnota
    } catch (e: CancellationException) {
        throw e
    } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
        null
    }

    /**
     * Jediný vstup operací s tržbou – jeden [Mutex] pro všechny (dnes prodej, později QR, storno). Jádro se bere
     * z aktuálního [ZdrojJadra]; není-li otevřené, vznikne `IllegalStateException`.
     */
    internal suspend fun <T> vykonej(op: suspend (ProdejPristup) -> T): T = mutex.withLock {
        val j = (zdroj.stav.value as? StavJadra.Otevreno)?.jadro ?: error("Jádro není otevřené")
        op(j.prodej)
    }

    private fun zahaj(): Boolean {
        while (true) {
            val s = _stav.value
            if (s !is StavProdeje.Volny && s !is StavProdeje.Selhal) return false
            if (_stav.compareAndSet(s, StavProdeje.Probiha)) return true
        }
    }

    private fun pouzij(k: Konec) {
        _stav.value = when (k) {
            is Konec.Hotovo -> StavProdeje.Hotovo(k.trzba, k.dohledana, k.celkem)

            is Konec.Selhal -> StavProdeje.Selhal(k.vysledek)

            is Konec.Nejasny -> {
                zaklad = k.zaklad
                StavProdeje.Nejasny
            }
        }
    }

    private suspend fun provedProdej(p: ProdejPristup, polozky: List<NovaPolozka>, celkem: Halere): Konec {
        // poslední tržba před prodejem; nejde-li přečíst, prodej se nezačne
        val pred = p.posledniTrzba()
        if (pred !is ProdejVysledek.Ok) return Konec.Selhal(pred)
        val z = Zaklad(pred.hodnota?.id)
        rozpracovany = z
        return when (val v = p.prodejHotove(polozky, celkem)) {
            is ProdejVysledek.Ok -> Konec.Hotovo(v.hodnota, false, celkem)

            // rollback transakce → tržba nevznikla, přesto konzervativně ověřit
            is ProdejVysledek.Chyba, is ProdejVysledek.DbNedostupna -> overeni(p, z, v)

            else -> Konec.Selhal(v)
        }
    }

    private suspend fun overeni(p: ProdejPristup, z: Zaklad, puvodni: ProdejVysledek<Any?>): Konec =
        when (val d = p.posledniTrzba()) {
            is ProdejVysledek.Ok -> {
                val t = d.hodnota
                if (t != null && t.id != z.id) {
                    Konec.Hotovo(t.copy(varovani = emptyList()), true, null)
                } else {
                    Konec.Selhal(puvodni)
                }
            }

            else -> Konec.Nejasny(z)
        }

    private class Zaklad(val id: TrzbaId?)

    private sealed interface Konec {
        class Hotovo(val trzba: HotovaTrzba, val dohledana: Boolean, val celkem: Halere?) : Konec

        class Selhal(val vysledek: ProdejVysledek<Any?>) : Konec

        class Nejasny(val zaklad: Zaklad) : Konec
    }
}
