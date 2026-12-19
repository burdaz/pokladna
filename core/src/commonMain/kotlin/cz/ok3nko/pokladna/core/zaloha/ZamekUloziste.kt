@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.db.SouborDb
import kotlinx.coroutines.sync.Mutex
import kotlin.concurrent.atomics.AtomicReference
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Zámek „dočasných souborů zálohy a obnovy“ jednoho úložiště a prostředí (docs/41 kap. 3.3, docs/43 kap. 2.3).
 * Sdílí ho **všechny** instance [ZalohaDb] (a obnovy) nad týmž adresářem a prostředím (i dvě instance
 * `PokladnaCore` po zavření a znovuotevření), protože pracují nad týmiž soubory `….zaloha.tmp` a `….obnova.tmp`.
 * Nikdy se neuvolňuje (pár položek na proces).
 */
internal class ZamekUloziste {
    /** Jedna záloha nebo obnova naráz; úklid dočasných souborů smí jen pod ním. */
    val zamek = Mutex()

    /** Poslední ověřená dočasná kopie DB ze zálohy pro Z3b (jedna na úložiště a prostředí); mění se jen pod [zamek]. */
    @kotlin.concurrent.Volatile
    var overena: OverenaZaloha? = null

    companion object {
        private val registr = AtomicReference<Map<String, ZamekUloziste>>(emptyMap())

        /** Zámek pro úložiště [u] a prostředí [p] (klíč jako v registru DB: adresář + název souboru). */
        fun pro(u: UlozisteDb, p: EetEnvironment): ZamekUloziste {
            val klic = u.klic + "/" + SouborDb(p).nazev
            while (true) {
                val stav = registr.load()
                stav[klic]?.let { return it }
                val novy = ZamekUloziste()
                if (registr.compareAndSet(stav, stav + (klic to novy))) return novy
            }
        }
    }
}
