package cz.ok3nko.pokladna.ui.navigation

import androidx.compose.animation.AnimatedContentScope
import androidx.compose.runtime.Composable
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import cz.ok3nko.pokladna.historie.ChipHistorie
import cz.ok3nko.pokladna.oaplikaci.DruhDokumentu
import cz.ok3nko.pokladna.onboarding.KrokOnboardingu
import kotlinx.serialization.Serializable
import kotlin.reflect.KClass

// Typové trasy Navigation Compose. Do argumentů tras nikdy tajemství (hesla, klíče, .p12) – ukládají se do stavu.

/** Rozcestník podle stavu evidence (docs/33 kap. 1.2). */
@Serializable
data object Start

@Serializable
data class Onboarding(
    val krok: KrokOnboardingu,
    /** Krok otevřený z výsledku testu spojení: po uložení se vrátit zpět, ne pokračovat dalšími kroky. */
    val zpetPoDokonceni: Boolean = false,
)

@Serializable
data object Prodej

@Serializable
data class Potvrzeni(
    val trzbaId: Long,
    /** Storno: id původní tržby (odkaz z varování „Původní tržba nebyla zaevidovaná“); jinak `null`. */
    val puvodniId: Long? = null,
)

/** Vratka bez dokladu z Historie (C3-REQ23, docs/36 kap. 4.2 bod 7). */
@Serializable
data object Vratka

/** Storno z Detailu tržby (U4, docs/36 kap. 4.2); argument je id původní tržby, žádné tajemství. */
@Serializable
data class Storno(val trzbaId: Long)

@Serializable
data object StavEet

@Serializable
data object Nastaveni

/** Nastavení › Certifikát a „Importovat certifikát“ mimo onboarding (docs/44 kap. 2). */
@Serializable
data object Certifikat

/** Nastavení › O aplikaci. */
@Serializable
data object OAplikaci

/** Přibalený text z O aplikaci: zásady soukromí nebo licence. */
@Serializable
data class Dokument(val druh: DruhDokumentu)

/** Nastavení › Předvolby (docs/36 kap. 2.2). */
@Serializable
data object Predvolby

/** Nastavení › Prodejce a účet pro QR (docs/36 kap. 1). */
@Serializable
data object Prodejce

/** Nastavení › Účtenka: vlastní text na konci účtenky a náhled VZOR (docs/51 kap. 8.2); ve zkoušce trasa není. */
@Serializable
data object NastaveniUctenky

/** QR platba nad otevřenou rezervací; argument je číslo dokladu (= VS), žádné tajemství (docs/36 kap. 5.3). */
@Serializable
data class QrPlatba(val poradCis: String)

/** Historie tržeb (docs/36 kap. 2.3); [chip] = počáteční filtr (Stav EET → Odmítnuto). */
@Serializable
data class Historie(val chip: ChipHistorie = ChipHistorie.VSE)

/** Detail tržby z Historie nebo z „Poslední tržba“ v Prodeji; argument je id tržby, žádné tajemství. */
@Serializable
data class HistorieDetail(val trzbaId: Long)

/**
 * Účtenka na žádost (U5, docs/34 kap. 9) z Potvrzení nebo z Detailu tržby; argument je jen id tržby, žádné údaje
 * ani částky.
 */
@Serializable
data class Uctenka(val trzbaId: Long)

/** Uzávěrka směny a přehled dne (docs/40 kap. 3). */
@Serializable
data object Uzaverka

/** Seznam uzávěrek (docs/40 kap. 3.5). */
@Serializable
data object Uzaverky

/**
 * Detail uzávěrky podle id; [nova] = právě uložená (pruh „Uzávěrka uložena“, Zpět vede na Prodej). V argumentech
 * jen id a příznak, nikdy částky ani URI.
 */
@Serializable
data class DetailUzaverky(val id: Long, val nova: Boolean = false)

/** Export dat (docs/40 kap. 4); [rok] = rok ke zvýraznění (odkaz z připomenutí). V argumentech jen rok, nikdy URI. */
@Serializable
data class Export(val rok: Int? = null)

/** Smazání roku z aplikace (docs/48 kap. 11.1); vstup z karty roku v Exportu, ve zkoušce trasa není. */
@Serializable
data class SmazatRok(val rok: Int)

/** Povinná otázka „Máte zálohu z předchozího telefonu?“ před onboardingem (docs/43 kap. 2.2); jen Android. */
@Serializable
data object ObnovaOtazka

/**
 * Obnova ze zálohy (docs/43 kap. 2.3); náhled drží `SpravceObnovy` v paměti procesu, v argumentech je jen příznak
 * [zKarty] (otevřeno z karty Záloha, tedy na telefonu s pokladnou; jinak z onboardingu).
 */
@Serializable
data class Obnova(val zKarty: Boolean = false)

/** Nastavení › Tiskárna (docs/47); v grafu jen na platformě, která tisk umí (`TiskPlatformy` v Koinu). */
@Serializable
data object Tiskarna

/** Jen v ladicím buildu – v release se trasa do grafu vůbec nepřidá (R22). */
@Serializable
data object Diagnostika

/** Vstup do zkoušky (docs/45 kap. 3.5): z rozcestníku, kroku Certifikát a Nastavení ostré pokladny. */
@Serializable
data object VstupZkousky

/**
 * Trasy, které zkušební graf nemá (docs/45 kap. 3.3, 3.7): Onboarding (údaje pokladny, certifikát, test spojení),
 * správa certifikátu, obnova ze zálohy, vstup do zkoušky a údaje prodejce (na zkušebním výtisku je vždy prodejce
 * „UKÁZKA“, skutečné údaje se do zkoušky nezadávají), nastavení účtenky (zkušební DB vlastní text nemá, docs/51
 * kap. 9); diagnostika má navíc vlastní podmínku `jeLadici`. V grafu je
 * podmiňuje [trasaDostupna], navigaci na ně `naTrasu` v `PokladnaNavHost`.
 */
internal val TRASY_BEZ_ZKOUSKY: Set<KClass<*>> =
    setOf(
        Onboarding::class,
        Certifikat::class,
        Prodejce::class,
        NastaveniUctenky::class,
        Diagnostika::class,
        ObnovaOtazka::class,
        Obnova::class,
        VstupZkousky::class,
        SmazatRok::class,
    )

/** Smí být [trasa] v grafu daného provozu? Mimo zkoušku vždy (její vlastní podmínky řeší `PokladnaNavHost`). */
internal fun trasaDostupna(trasa: KClass<*>, zkusebni: Boolean): Boolean = !(zkusebni && trasa in TRASY_BEZ_ZKOUSKY)

/** Trasa do grafu jen tam, kde smí být ([trasaDostupna]); trasy z [TRASY_BEZ_ZKOUSKY] se ve zkoušce nepřidají. */
internal inline fun <reified T : Any> NavGraphBuilder.trasa(
    zkusebni: Boolean,
    noinline obsah: @Composable AnimatedContentScope.(NavBackStackEntry) -> Unit,
) {
    if (trasaDostupna(T::class, zkusebni)) composable<T>(typeMap = TYPY_TRAS, content = obsah)
}
