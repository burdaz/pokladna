package cz.ok3nko.pokladna.vyvoj

import org.koin.core.module.Module

/**
 * DEBUG: místo pro debug-only náhrady platformních služeb (docs/32 kap. 8a.2). Dnes žádné nejsou – skutečný trezor,
 * hodiny a plánovač dodává `shared`. Pravidlo P8 a kontrola dexu platí dál; release sada vrací `emptyList()`.
 */
fun vyvojoveModuly(): List<Module> = emptyList()
