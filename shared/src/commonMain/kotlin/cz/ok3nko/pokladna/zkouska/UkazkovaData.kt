package cz.ok3nko.pokladna.zkouska

import co.touchlab.kermit.Logger
import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.KonfiguracePokladny
import cz.ok3nko.pokladna.core.OdpovediOnboardingu
import cz.ok3nko.pokladna.core.RucniVylouceni
import cz.ok3nko.pokladna.core.UdajePokladny
import cz.ok3nko.pokladna.core.VarovaniUdaju
import cz.ok3nko.pokladna.core.ZmenaZVysledek
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.nastaveni.NastaveniPokladny
import cz.ok3nko.pokladna.core.nastaveni.UdajeProdejce
import cz.ok3nko.pokladna.core.nastaveni.VysledekProdejce
import cz.ok3nko.pokladna.core.predvolby.NovaPredvolba
import cz.ok3nko.pokladna.core.predvolby.Predvolby
import cz.ok3nko.pokladna.core.predvolby.PredvolbyVysledek
import cz.ok3nko.pokladna.core.prodej.ProdejVysledek
import cz.ok3nko.pokladna.prostredi.Provoz
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

// Ukázková data zkušebního režimu (docs/45 kap. 3.5): vznikají uvnitř otevření DB ještě před vrácením `Ok`, jinak by
// Start odskočil do prvního nastavení. Jen přes veřejné rozhraní `core`, žádný vlastní zápis do DB.

/** Údaje pokladny `UKAZKA`: EIČ je jen technická hodnota (nikde se v UI neukazuje), nikdy se s ním nic neodešle. */
internal const val UKAZKA_EIC = "CZ00000019"
internal const val UKAZKA_ID_POKL = "UKAZKA"
internal const val UKAZKA_ID_JEDNOTKY = 11
internal const val UKAZKA_MEZNI_DOBA_MS = 3_000L
internal const val UKAZKA_PRODEJCE = "UKÁZKA – zkušební stánek"
internal const val UKAZKA_ADRESA = "Ukázková 1, Praha"

/**
 * Vzorové číslo z převodní tabulky ČNB; může patřit skutečnému cizímu účtu. Do SPAYD se nikdy nedostane: zkušební graf
 * sestavuje QR jen přes `QrPlatba::ukazka` (hlídá `GrafyProvozuTest`).
 */
internal const val UKAZKA_UCET = "19-2000145399/0800"

/** Tři ukázkové předvolby (název, cena v haléřích). */
internal val UKAZKA_PREDVOLBY: List<NovaPredvolba> = listOf(
    NovaPredvolba("Káva", Halere(4_000)),
    NovaPredvolba("Koláč", Halere(3_500)),
    NovaPredvolba("Limonáda", Halere(3_000)),
)

/** Kroky založení ukázkových dat; skutečná implementace nad `core` ([ZdrojeUkazkovychDatCore]), v testech náhrada. */
internal interface ZdrojeUkazkovychDat {
    /** `true` = pokladna už je založená, `false` = není, `null` = chyba čtení. */
    suspend fun pokladnaExistuje(): Boolean?

    suspend fun ulozProdejce(): Boolean

    /** Názvy existujících předvoleb (i archivovaných), `null` = chyba čtení. */
    suspend fun nazvyPredvoleb(): Set<String>?

    suspend fun pridejPredvolbu(p: NovaPredvolba): Boolean

    suspend fun zalozPokladnu(): Boolean
}

/**
 * Dokončí ukázková data; `true` = hotovo (nebo už hotovo), `false` = některý krok selhal (volající otevření odmítne,
 * Start ukáže kartu „Evidence neběží“). Opakovatelné po přerušení po kterémkoli kroku: pokladna se zakládá **jako
 * poslední** a její existence znamená „vše hotovo“, prodejce se jen přepisuje a předvolby se doplňují jen chybějící
 * (podle názvu), takže se nic nezdvojí.
 */
@Suppress("ReturnCount") // stráž prostředí a čtení, pak kroky zápisu
internal suspend fun zalozUkazkovaData(
    prostredi: EetEnvironment,
    z: ZdrojeUkazkovychDat,
    logger: Logger? = null,
): Boolean {
    // pojistka přímo v založení: cokoli jiného než PLAYGROUND se odmítne dřív, než se cokoli přečte nebo zapíše
    if (prostredi != EetEnvironment.PLAYGROUND) return false
    val existuje = krok("pokladna-cteni", logger) { z.pokladnaExistuje() } ?: return false
    if (existuje) return true
    return krok("prodejce", logger) { z.ulozProdejce().takeIf { it } } == true &&
        krok("predvolby", logger) { doplnPredvolby(z).takeIf { it } } == true &&
        krok("pokladna", logger) { z.zalozPokladnu().takeIf { it } } == true
}

/** Krok s logem jen s názvem a `simpleName` výjimky (žádné hodnoty); neúspěch nebo výjimka kroku = `null`. */
private suspend fun krok(nazev: String, logger: Logger?, blok: suspend () -> Boolean?): Boolean? = try {
    blok().also { if (it == null) logger?.w { "ukazkova data: krok=$nazev selhal" } }
} catch (e: CancellationException) {
    throw e
} catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
    logger?.w { "ukazkova data: krok=$nazev vyjimka=${e::class.simpleName}" }
    null
}

private suspend fun doplnPredvolby(z: ZdrojeUkazkovychDat): Boolean {
    val mame = z.nazvyPredvoleb() ?: return false
    return UKAZKA_PREDVOLBY.filter { it.nazev !in mame }.all { z.pridejPredvolbu(it) }
}

/**
 * Ukázková data po otevření DB (docs/45 kap. 3.5). Vrací `true` = výsledek otevření platí beze změny, `false` = jádro
 * je zavřené a volající vrátí chybu otevření („Evidence neběží“). Mimo zkoušku ([provoz] jiný než `ZKUSEBNI`) a u
 * neúspěšného otevření ([otevreno] = `false`) se **nevolá nic**. V každém neúspěchu (výsledek, výjimka, zrušení) se
 * jádro zavře právě jednou, i při zrušení (`NonCancellable`).
 */
@Suppress("LongParameterList")
internal suspend fun dokonciUkazkovaData(
    provoz: Provoz,
    prostredi: EetEnvironment,
    otevreno: Boolean,
    zdroje: () -> ZdrojeUkazkovychDat,
    zavri: suspend () -> Unit,
    logger: Logger? = null,
): Boolean {
    if (provoz != Provoz.ZKUSEBNI || !otevreno) return true
    val hotovo = try {
        zalozUkazkovaData(prostredi, zdroje(), logger)
    } catch (e: CancellationException) {
        withContext(NonCancellable) { zavri() }
        throw e
    } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
        logger?.w { "ukazkova data: vyjimka=${e::class.simpleName}" }
        false
    }
    if (!hotovo) withContext(NonCancellable) { zavri() }
    return hotovo
}

/** Skutečné kroky nad veřejným rozhraním `core`. */
internal class ZdrojeUkazkovychDatCore(
    private val konfigurace: KonfiguracePokladny,
    private val nastaveni: NastaveniPokladny,
    private val predvolby: Predvolby,
) : ZdrojeUkazkovychDat {
    override suspend fun pokladnaExistuje(): Boolean? =
        (konfigurace.pokladna() as? ProdejVysledek.Ok)?.let { it.hodnota != null }

    override suspend fun ulozProdejce(): Boolean = nastaveni.ulozProdejce(
        UdajeProdejce(
            jmeno = UKAZKA_PRODEJCE,
            ico = null,
            adresa = UKAZKA_ADRESA,
            provozovna = null,
            textPaticka = null,
            vychoziPopis = null,
            iban = UKAZKA_UCET,
            qrZprava = null,
        ),
    ) is VysledekProdejce.Ulozeno

    override suspend fun nazvyPredvoleb(): Set<String>? =
        (predvolby.vsechny() as? PredvolbyVysledek.Ok)?.hodnota?.map { it.nazev }?.toSet()

    override suspend fun pridejPredvolbu(p: NovaPredvolba): Boolean = predvolby.pridej(p) is PredvolbyVysledek.Ok

    override suspend fun zalozPokladnu(): Boolean = konfigurace.zalozPokladnu(
        volba = null,
        udaje = UdajePokladny(UKAZKA_EIC, UKAZKA_ID_JEDNOTKY, UKAZKA_ID_POKL, UKAZKA_MEZNI_DOBA_MS),
        z = 0,
        onboarding = OdpovediOnboardingu(drivePouzivano = false, rucne = RucniVylouceni()),
        // ukázková data nikdy nečekají na potvrzení obsluhy (kontrolní součet EIČ ap. nejsou ve zkoušce důležité)
        potvrzenaVarovani = VarovaniUdaju.entries.toSet(),
    ) is ZmenaZVysledek.Zmeneno
}
