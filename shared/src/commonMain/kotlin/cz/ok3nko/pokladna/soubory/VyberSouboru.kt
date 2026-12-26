package cz.ok3nko.pokladna.soubory

import androidx.compose.runtime.Composable
import io.github.vinceglb.filekit.PlatformFile

/**
 * Systémový výběr jednoho souboru (bez filtru přípon: Android je převádí na MIME typy a `.p12`/`.pfx`/`.zip` by
 * mohly být z některých zdrojů nevybratelné). Vrací spouštěč; zrušení doručí `onVysledek(null)`, selhání otevření
 * výběru `onError`.
 *
 * - Android: FileKit (`rememberFilePickerLauncher`), chování beze změny.
 * - iOS: vlastní `UIDocumentPickerViewController` s jednorázovým delegátem (FileKit 0.15 při dvojím volání delegáta
 *   dvakrát obnoví tutéž coroutine a aplikace spadne, docs/53 kap. 2.1).
 *
 * [druh] je jen filtr systémového výběru, obsah se vždy ověřuje podle bajtů. Výběr loga
 * ([cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyRoute], [DruhSouboru.OBRAZEK_LOGA]): Android Photo Picker
 * (`FileKitType.Image`), iOS Soubory jen s PNG a JPEG (stejný vlastní výběr jako u ostatních souborů).
 * [druh] se za běhu nemění (launcher se vytvoří jednou).
 */
@Composable
internal expect fun rememberVyberSouboru(
    onError: (Throwable) -> Unit = {},
    druh: DruhSouboru = DruhSouboru.LIBOVOLNY,
    onVysledek: (PlatformFile?) -> Unit,
): () -> Unit

/** Filtr systémového výběru souboru; obsah se vždy ověřuje podle bajtů, ne podle filtru. */
internal enum class DruhSouboru { LIBOVOLNY, OBRAZEK_LOGA }

/**
 * Systémový výběr místa pro uložení (název bez přípony, přípona bez tečky nebo `null`); stejné chování a výsledky
 * jako [rememberVyberSouboru]. Vrací zvolený cíl bez obsahu: na iOS se po výběru
 * smaže prázdný soubor, který picker v cíli vytvořil
 * (zástupný soubor z `tmp/` se při uložení přesune, po zrušení zůstává a uklízí ho `SouboryExportuIos`).
 */
@Composable
internal expect fun rememberUlozeniSouboru(
    onError: (Throwable) -> Unit = {},
    onVysledek: (PlatformFile?) -> Unit,
): (nazev: String, pripona: String?) -> Unit
