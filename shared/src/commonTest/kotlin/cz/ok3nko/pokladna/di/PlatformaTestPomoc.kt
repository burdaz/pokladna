package cz.ok3nko.pokladna.di

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.platform.Hodiny
import cz.ok3nko.pokladna.core.platform.StavRady
import cz.ok3nko.pokladna.core.platform.Trezor
import cz.ok3nko.pokladna.core.platform.ZarizeniTrezor
import cz.ok3nko.pokladna.pozadi.PlanovacPozadiLog
import cz.ok3nko.pokladna.pozadi.Popredi
import cz.ok3nko.pokladna.pozadi.StavPopredi
import cz.ok3nko.pokladna.zkouska.PrepinacNedostupny
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Falešný trezor bez I/O (jen pro testy grafu). */
internal object FalesnyTrezor : ZarizeniTrezor {
    override fun znackaInstalace(prostredi: EetEnvironment) = Trezor.Chybi
    override fun ulozZnackuInstalace(prostredi: EetEnvironment, uuid: String) = false
    override val podporujeStavRady = false
    override fun stavyRady(prostredi: EetEnvironment) = Trezor.Nalezeno(emptyList<StavRady>())
    override fun ulozStavRady(prostredi: EetEnvironment, stav: StavRady) = false
    override fun casFs(prostredi: EetEnvironment) = Trezor.Chybi
    override fun ulozCasFs(prostredi: EetEnvironment, cas: Long) = false
    override fun existujeAlias(alias: String, instalace: String) = Trezor.Nalezeno(false)
}

internal object FalesneHodiny : Hodiny {
    override fun ted(): Long = 0L
    override fun monotonicMs(): Long = 0L
}

internal object FalesnyStavPopredi : StavPopredi {
    override val stav: StateFlow<Popredi> = MutableStateFlow(Popredi(viditelne = false, odemceno = false))
}

/** Platforma s lambdami bez I/O (`error` při zavolání) – graf se z ní složí, ale nic se neotevře. */
internal fun falesnaPlatforma(
    produkcePovolena: Boolean = true,
    stavPopredi: StavPopredi = FalesnyStavPopredi,
): PlatformaPozadi = PlatformaPozadi(
    ulozisteDb = { error("bez I/O") },
    trezor = { FalesnyTrezor },
    hodiny = FalesneHodiny,
    stavPopredi = stavPopredi,
    pozadi = PlanovacPozadiLog(null),
    verzeAplikace = { error("bez I/O") },
    produkcePovolena = produkcePovolena,
    prepinacZkousky = PrepinacNedostupny,
)
