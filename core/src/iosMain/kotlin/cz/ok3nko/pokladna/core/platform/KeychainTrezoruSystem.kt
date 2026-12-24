package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.PolozkyKeychainu

/** Most [KeychainTrezoru] na systémový Keychain přes veřejný adaptér [PolozkyKeychainu] z `eet`; jen převod typů. */
internal object KeychainTrezoruSystem : KeychainTrezoru {
    private val polozky = PolozkyKeychainu.systemove()

    private fun KeychainTrezoru.Ucet.eet() = when (this) {
        KeychainTrezoru.Ucet.ZNACKA -> PolozkyKeychainu.Ucet.ZNACKA
        KeychainTrezoru.Ucet.STAV -> PolozkyKeychainu.Ucet.STAV
    }

    override fun cti(p: EetEnvironment, ucet: KeychainTrezoru.Ucet, maxBajtu: Int): KeychainTrezoru.Cteni =
        when (val c = polozky.cti(p, ucet.eet(), maxBajtu)) {
            is PolozkyKeychainu.Cteni.Data -> KeychainTrezoru.Cteni.Data(c.bajty)
            PolozkyKeychainu.Cteni.Chybi -> KeychainTrezoru.Cteni.Chybi
            is PolozkyKeychainu.Cteni.Chyba -> KeychainTrezoru.Cteni.Chyba(c.osStatus)
        }

    override fun zapis(p: EetEnvironment, ucet: KeychainTrezoru.Ucet, data: ByteArray): Int =
        polozky.zapis(p, ucet.eet(), data)

    override fun odlozStav(p: EetEnvironment, epochS: Long): KeychainTrezoru.Odlozeni =
        when (val o = polozky.odlozStav(p, epochS)) {
            PolozkyKeychainu.Odlozeni.Ok -> KeychainTrezoru.Odlozeni.Ok
            PolozkyKeychainu.Odlozeni.VsechnaJmenaObsazena -> KeychainTrezoru.Odlozeni.VsechnaJmenaObsazena
            is PolozkyKeychainu.Odlozeni.Chyba -> KeychainTrezoru.Odlozeni.Chyba(o.osStatus)
        }
}
