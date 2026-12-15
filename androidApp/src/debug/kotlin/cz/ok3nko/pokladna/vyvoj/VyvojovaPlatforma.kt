package cz.ok3nko.pokladna.vyvoj

import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.PlanovacOdesilani
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.prostredi.OvereneProstredi
import org.koin.core.module.Module
import org.koin.dsl.module

/**
 * DEBUG: vývojové náhrady platformních služeb, dokud je nedodá PR 7 (docs/32 kap. 8a.2). Přidává je jen start
 * grafu `Povoleno`. Release sada má stejnou funkci a vrací `emptyList()`.
 */
fun vyvojoveModuly(): List<Module> = listOf(
    module {
        single<ZarizeniTrezor> { VyvojovyTrezor(get<OvereneProstredi>()) }
        single<Hodiny> { VyvojoveHodiny() }
        single<PlanovacOdesilani> { VyvojovyPlanovac() }
    },
)
