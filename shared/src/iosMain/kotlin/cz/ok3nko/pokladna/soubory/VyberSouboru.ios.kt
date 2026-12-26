@file:OptIn(ExperimentalForeignApi::class)

package cz.ok3nko.pokladna.soubory

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import cz.ok3nko.pokladna.export.kopieProVyber
import io.github.vinceglb.filekit.PlatformFile
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.channels.Channel
import platform.UIKit.UIApplication
import platform.UIKit.UIDocumentPickerViewController
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindowScene
import platform.UniformTypeIdentifiers.UTType
import platform.UniformTypeIdentifiers.UTTypeImage
import platform.UniformTypeIdentifiers.UTTypeItem
import platform.UniformTypeIdentifiers.UTTypeJPEG
import platform.UniformTypeIdentifiers.UTTypePNG

@Composable
internal actual fun rememberVyberSouboru(
    onError: (Throwable) -> Unit,
    druh: DruhSouboru,
    onVysledek: (PlatformFile?) -> Unit,
): () -> Unit {
    val kanal = rememberKanalVyberu(onError, onVysledek)
    val odkaz = rememberOdkaz()
    val spoustec = remember(kanal) { SpoustecVyberu(doruc = { odkaz.predej(kanal, it) }, pickerVisi = odkaz::visi) }
    return remember(spoustec, druh) {
        {
            spoustec.spust { predstavOtevreni(it, odkaz, typyObsahu(druh)) }
            Unit
        }
    }
}

@Composable
internal actual fun rememberUlozeniSouboru(
    onError: (Throwable) -> Unit,
    onVysledek: (PlatformFile?) -> Unit,
): (nazev: String, pripona: String?) -> Unit {
    val kanal = rememberKanalVyberu(onError, onVysledek)
    val odkaz = rememberOdkaz()
    val spoustec = remember(kanal) {
        SpoustecVyberu(
            doruc = { odkaz.predej(kanal, it) },
            pickerVisi = odkaz::visi,
        )
    }
    return remember(spoustec) {
        { nazev, pripona ->
            spoustec.spust { predstavUlozeni(it, odkaz, nazev, pripona) }
            Unit
        }
    }
}

/**
 * Výsledky z delegáta se předávají přes kanál (`trySend` nehází), volající je dostane v Compose, ne uvnitř bloku
 * Objective-C. Zahozený výsledek po opuštění obrazovky je stejné chování jako u launcheru FileKitu.
 */
@Composable
private fun rememberKanalVyberu(
    onError: (Throwable) -> Unit,
    onVysledek: (PlatformFile?) -> Unit,
): Channel<VysledekVyberu> {
    val kanal = remember { Channel<VysledekVyberu>(Channel.UNLIMITED) }
    val chyba: State<(Throwable) -> Unit> = rememberUpdatedState(onError)
    val vysledek: State<(PlatformFile?) -> Unit> = rememberUpdatedState(onVysledek)
    LaunchedEffect(kanal) {
        for (v in kanal) {
            val e = v.chyba
            if (e != null) chyba.value(e) else vysledek.value(v.urls?.firstOrNull()?.let(::PlatformFile))
        }
    }
    return kanal
}

/** Konec výběru: uvolní picker a předá výsledek do Compose (`trySend` nehází). */
private fun OdkazNaPicker.predej(kanal: Channel<VysledekVyberu>, vysledek: VysledekVyberu) {
    uvolni()
    kanal.trySend(vysledek)
}

/**
 * Typy obsahu pro systémový výběr; nikdy prázdný seznam (picker bez typů). Loga: jen PNG a JPEG, jinak (typ se
 * v SDK nenašel) `UTTypeImage`.
 */
internal fun typyObsahu(druh: DruhSouboru): List<UTType> = when (druh) {
    DruhSouboru.LIBOVOLNY -> listOfNotNull(UTTypeItem)
    DruhSouboru.OBRAZEK_LOGA -> listOfNotNull(UTTypePNG, UTTypeJPEG).ifEmpty { listOfNotNull(UTTypeImage) }
}

private fun predstavOtevreni(delegat: DelegatVyberu, odkaz: OdkazNaPicker, typy: List<UTType>): Boolean {
    val presenter = nejvyssiViewController() ?: return false
    val picker = UIDocumentPickerViewController(forOpeningContentTypes = typy)
    picker.allowsMultipleSelection = false
    return prezentuj(presenter, picker, odkaz, delegat)
}

/**
 * Uložení hotové kopie (docs/53 Q14 B, rozhodnutí autora 26. 12. 2026): `forExportingURLs` s `asCopy = true` nad
 * kopií z `SouboryExportu.pripravUlozeni` ([kopieProVyber]). Do cíle ji zapíše systém nebo poskytovatel svou cestou
 * („Nahradit“ až hotovým souborem); aplikace mimo kontejner nic nezapisuje ani nemaže. Kopii smaže tok po výsledku.
 */
private fun predstavUlozeni(delegat: DelegatVyberu, odkaz: OdkazNaPicker, nazev: String, pripona: String?): Boolean {
    val presenter = nejvyssiViewController()?.takeIf(::jeVolny) ?: return false
    val kopie = kopieProVyber(nazevZastupce(nazev, pripona))
    val picker = kopie?.let { UIDocumentPickerViewController(forExportingURLs = listOf(it), asCopy = true) }
    return picker != null && prezentuj(presenter, picker, odkaz, delegat)
}

/** Odkaz vázaný na obrazovku: po jejím opuštění se otevřený (i načítající se) picker zavře. */
@Composable
private fun rememberOdkaz(): OdkazNaPicker {
    val odkaz = remember { OdkazNaPicker() }
    DisposableEffect(odkaz) { onDispose { odkaz.opust() } }
    return odkaz
}

/**
 * Název souboru pro výběr (jako ve FileKitu): `/` se nahradí `:` (v Souborech se zobrazí jako `/`; i v příponě),
 * přípona se ořízne o mezery a úvodní tečky a prázdná se vynechá.
 */
internal fun nazevZastupce(nazev: String, pripona: String?): String {
    val bezLomitka = nazev.replace("/", ":")
    val p = pripona?.trim()?.trimStart('.')?.replace("/", ":")?.takeIf { it.isNotBlank() }
    return if (p == null) bezLomitka else "$bezLomitka.$p"
}

private fun nejvyssiViewController(): UIViewController? {
    val okno = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
        .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }
        ?.keyWindow
    var vrchol = okno?.rootViewController
    while (true) {
        val dalsi = vrchol?.presentedViewController?.takeUnless { it.isBeingDismissed() } ?: break
        vrchol = dalsi
    }
    return vrchol
}
