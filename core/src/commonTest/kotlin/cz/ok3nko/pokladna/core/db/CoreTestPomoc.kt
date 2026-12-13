package cz.ok3nko.pokladna.core.db

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.KontrolaDb
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.assertIs
import kotlin.time.Duration.Companion.seconds

/** Test nad čerstvým adresářem s registrem: po testu se zavřou všechny instance (R10). */
internal fun sCore(blok: suspend TestScope.(String) -> Unit): TestResult = runTest(timeout = 60.seconds) {
    val adresar = platforma.novyAdresar()
    try {
        blok(adresar)
    } finally {
        RegistrDb.vycistiProTesty()
        platforma.smaz(adresar)
    }
}

internal class Otevirac(
    val adresar: String,
    val hodiny: FakeHodiny = FakeHodiny(),
    val trezor: FakeTrezor = FakeTrezor(),
    var upravy: (UpravySouboruDb) -> UpravySouboruDb = { it },
) {
    suspend fun otevri(
        prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
        rezim: RezimDb = RezimDb.PLNY,
        zalozeni: Zalozeni = Zalozeni.ZALOZIT,
        kontrola: KontrolaDb = KontrolaDb.PODLE_PRAVIDEL,
        haky: HakyOtevreni = HakyOtevreni(),
        chranena: Boolean? = true,
    ): OtevreniVysledek = PokladnaCore.otevri(
        OtevreniParametry(prostredi, rezim, platforma.uloziste(adresar, upravy), trezor, hodiny, zalozeni, kontrola, {
            chranena
        }),
        haky,
    )

    suspend fun ok(
        prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
        rezim: RezimDb = RezimDb.PLNY,
        haky: HakyOtevreni = HakyOtevreni(),
    ) = assertIs<OtevreniVysledek.Ok>(otevri(prostredi, rezim, haky = haky)).core
}

/** DB prostředí připravená přímo (bez registru) a zavřená; [blok] dostane TestDb. */
internal fun pripravDb(
    adresar: String,
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    rezim: RezimDb = RezimDb.PLNY,
    blok: (TestDb) -> Unit = {},
) {
    otevriDb(platforma.tovarna(adresar), parametry(prostredi, rezim)).pouzij { blok(TestDb(it, prostredi)) }
}
