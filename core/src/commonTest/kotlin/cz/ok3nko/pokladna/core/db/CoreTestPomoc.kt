package cz.ok3nko.pokladna.core.db

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.KontrolaDb
import cz.ok3nko.pokladna.core.OtevreniParametry
import cz.ok3nko.pokladna.core.OtevreniVysledek
import cz.ok3nko.pokladna.core.PokladnaCore
import cz.ok3nko.pokladna.core.UlozisteDb
import cz.ok3nko.pokladna.core.UlozisteDbImpl
import cz.ok3nko.pokladna.core.Zalozeni
import cz.ok3nko.pokladna.core.fronta.FakeEet
import cz.ok3nko.pokladna.core.fronta.NastaveniFronty
import cz.ok3nko.pokladna.core.platform.FakeHodiny
import cz.ok3nko.pokladna.core.platform.FakeTrezor
import cz.ok3nko.pokladna.core.platform.ParametryEet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.test.assertIs
import kotlin.time.Duration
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
    val trezor: FakeTrezor = FakeTrezor(produkcni = true),
    var upravy: (UpravySouboruDb) -> UpravySouboruDb = { it },
    /** Obal továrny driveru (simulace Android `onCorruption`, docs/22 kap. 6.4). */
    var tovarna: (DriverFactory) -> DriverFactory = { it },
    var logger: Logger? = null,
    /** Fronta EET (docs/28): výchozí fake a pasivní fronta pro testy, které ji netestují. */
    var eet: ParametryEet = FakeEet().parametry,
    var fronta: NastaveniFronty = NastaveniFronty(pasivni = true),
    /** Brána B-2 pro prodej v PRODUKCI (REQ U10-1): testy prodeje ji mají otevřenou, test brány `false`. */
    var branaProdejeOtevrena: Boolean = true,
    /** Obal čtení jen pro čtení (porucha kontroly po příznaku). */
    var cteni: ((NazevSouboru) -> CteciSpojeni) -> (NazevSouboru) -> CteciSpojeni = { it },
    /** `false` = zkouška (účtenky bez vlastního vzhledu, docs/51 kap. 9). */
    var cistVzhled: Boolean = true,
    /** Podvržené `dbVZalozeTelefonu` (docs/54 R-Z2); `null` = podle platformy. */
    var dbVZaloze: Boolean? = null,
) {
    /** Počet zpevněných otevření odložených DB (docs/24 kap. 5.3; `otevri` je nesmí otevřít). */
    var neduveryhodnych = 0

    /** Obal zpevněného čtení (porucha, souběh). */
    var neduveryhodne: (
        (NazevSouboru, Boolean, Long) -> CteciSpojeni,
    ) -> (NazevSouboru, Boolean, Long) -> CteciSpojeni =
        { it }

    fun uloziste(): UlozisteDb {
        val u = platforma.uloziste(adresar, upravy)
        val zpevnene = neduveryhodne(u::otevriNeduveryhodnou)
        return UlozisteDbImpl(
            u.klic,
            tovarna(u.tovarna),
            u.upravy,
            cteni(u::otevriJenProCteni),
            u.jeIos,
            u.baleni,
            neduveryhodneZapis = u::otevriNeduveryhodnouZapis,
            vZalozeTelefonu = { dbVZaloze ?: u.dbVZalozeTelefonu() },
        ) { n, i, r ->
            neduveryhodnych++
            zpevnene(n, i, r)
        }
    }

    suspend fun otevri(
        prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
        rezim: RezimDb = RezimDb.PLNY,
        zalozeni: Zalozeni = Zalozeni.ZALOZIT,
        kontrola: KontrolaDb = KontrolaDb.PODLE_PRAVIDEL,
        haky: HakyOtevreni = HakyOtevreni(),
        chranena: Boolean? = true,
    ): OtevreniVysledek = PokladnaCore.otevri(
        OtevreniParametry(
            prostredi, rezim, uloziste(), trezor, hodiny, zalozeni, eet, kontrola, { chranena }, logger,
            cistVzhled = cistVzhled,
        ),
        // kopie háků: cizí instanci neměníme; výslovné `prodejBezBranyB2` v hácích má přednost (test brány B-2);
        // `branaProdejeOtevrena = false` = produkční chování; vypínač QR má vlastní háček `haky.qrVProdukci`
        HakyOtevreni(
            haky.verze,
            haky.migrace,
            haky.priOtevirani,
            haky.kontrolaNaPozadi,
            haky.predKrokem7,
            haky.poKroku7,
            fronta,
            haky.prodejBezBranyB2 || branaProdejeOtevrena,
            haky.otisky,
            haky.qrVProdukci,
        ),
    )

    suspend fun ok(
        prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
        rezim: RezimDb = RezimDb.PLNY,
        haky: HakyOtevreni = HakyOtevreni(),
    ) = assertIs<OtevreniVysledek.Ok>(otevri(prostredi, rezim, haky = haky)).core

    /** Klíč registru jako v produkci (adresář + název souboru ze `SouborDb`). */
    fun klicRegistru(prostredi: EetEnvironment = EetEnvironment.PLAYGROUND) =
        platforma.uloziste(adresar).klic + "/" + SouborDb(prostredi).nazev
}

/**
 * Čekání v **reálném** čase (runTest má virtuální čas; korutiny DB běží na `Dispatchers.IO`, op N7):
 * [blok] s timeoutem na `Dispatchers.Default`; timeout = selhání testu.
 */
internal suspend fun <T> realne(timeout: Duration = 10.seconds, blok: suspend () -> T): T =
    withContext(Dispatchers.Default) { withTimeout(timeout) { blok() } }

/** Jako [realne], ale timeout = `null` (ověření, že něco **ne**skončilo). */
internal suspend fun <T> realneNeboNull(timeout: Duration, blok: suspend () -> T): T? =
    withContext(Dispatchers.Default) { withTimeoutOrNull(timeout) { blok() } }

/** Počká v reálném čase, až [podminka] platí (nejvýš [timeout]). */
internal suspend fun cekejNa(timeout: Duration = 10.seconds, podminka: suspend () -> Boolean) =
    realne(timeout) { while (!podminka()) delay(10) }

/** DB prostředí připravená přímo (bez registru) a zavřená; [blok] dostane TestDb. */
internal fun pripravDb(
    adresar: String,
    prostredi: EetEnvironment = EetEnvironment.PLAYGROUND,
    rezim: RezimDb = RezimDb.PLNY,
    blok: (TestDb) -> Unit = {},
) {
    otevriDb(platforma.tovarna(adresar), parametry(prostredi, rezim)).pouzij { blok(TestDb(it, prostredi)) }
}
