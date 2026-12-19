@file:OptIn(ExperimentalAtomicApi::class)

package cz.ok3nko.pokladna.zkouska

import cz.ok3nko.pokladna.core.db.VysledekUklidu
import cz.ok3nko.pokladna.prostredi.Provoz
import kotlin.concurrent.atomics.AtomicBoolean
import kotlin.concurrent.atomics.ExperimentalAtomicApi

/**
 * Stav DB zkušebního procesu: `true`, jakmile se DB v procesu otevírala (nastavuje lambda `ulozisteDb` zkušebního
 * grafu). Po otevření se úklid zkoušky už nikdy nespustí (soubory může držet otevřený driver).
 */
class StavDbZkousky {
    private val otevrena = AtomicBoolean(false)

    fun oznacOtevreni() = otevrena.store(true)

    fun jeOtevrena(): Boolean = otevrena.load()
}

/**
 * Podmínky úklidu zkušebních dat před novou zkouškou (docs/45 kap. 3.5). Samotné mazání souborů dělá `core`
 * ([uklid] = `UlozisteDb.uklidZkusebniDb()` zkušebního adresáře, ostrá evidence ani značka tam nejsou). Spustí se jen
 * když: proces je zkušební, hlavní proces výslovně uvedl „nová“ a DB v procesu ještě nebyla otevřená.
 */
class UklidZkousky(private val uklid: () -> VysledekUklidu) {

    /** `null` = podmínky nesplněny, nic se nedělalo; jinak výsledek úklidu (jen `Uklizeno` dovoluje novou zkoušku). */
    fun uklid(provoz: Provoz, nova: Boolean?, dbOtevrena: Boolean): VysledekUklidu? =
        if (provoz == Provoz.ZKUSEBNI && nova == true && !dbOtevrena) uklid() else null
}
