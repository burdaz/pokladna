package cz.ok3nko.pokladna.core.platform

import kotlin.test.AfterTest

/**
 * Smlouva [ZarizeniTrezor] (docs/24 kap. 2.2) nad skutečným [AndroidZarizeniTrezor] na zařízení – **podmínka merge
 * PR 7a** (docs/32 kap. 11.1). [novy] smaže všechny `eet-instalace-*` aliasy testovacího balíčku i adresář trezoru.
 */
internal class AndroidTrezorKontraktTest : ZarizeniTrezorKontrakt() {
    override val ocekavaneProdukcni = true

    private val adresar = TrezorTestPomoc.novyAdresar()

    override fun novy(): ZarizeniTrezor {
        TrezorTestPomoc.smazZnacky()
        adresar.deleteRecursively()
        return TrezorTestPomoc.novyTrezor(adresar)
    }

    @AfterTest
    fun uklid() {
        TrezorTestPomoc.smazZnacky()
        adresar.deleteRecursively()
    }
}
