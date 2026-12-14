package cz.ok3nko.pokladna.core.prodej

import cz.ok3nko.pokladna.core.model.TrzbaId

/**
 * Háček po vzniku tržby (docs/25 kap. 0.4): PR 6 spustí první pokus o odeslání ve scope core (UI nečeká);
 * v PR 5 nic. Volá se po commitu na zápisovém dispečeru a nesmí blokovat.
 */
internal fun interface PoVznikuTrzby {
    fun poVzniku(id: TrzbaId)
}
