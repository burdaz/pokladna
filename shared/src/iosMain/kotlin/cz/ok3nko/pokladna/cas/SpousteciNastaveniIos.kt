package cz.ok3nko.pokladna.cas

import org.koin.core.module.Module
import org.koin.dsl.module

/** iOS nemá veřejné URL na „Datum a čas“ (docs/36 kap. 2.1): jen textový návod, bez tlačítka. */
internal class SpousteciNastaveniIos : SpousteciNastaveni {
    override val lzeOtevrit: Boolean = false
    override val navod: NavodCasu = NavodCasu.IOS

    override fun otevriNastaveniCasu(kontext: Any?): Boolean = false
}

/** Platformní modul iOS: jen vazba [SpousteciNastaveni] (přidává se do grafu `Povoleno` jako dodatečný modul). */
internal fun modulNastaveniCasu(): Module = module {
    single<SpousteciNastaveni> { SpousteciNastaveniIos() }
}
