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
 * Výběr loga ([cz.ok3nko.pokladna.nastaveni.uctenka.UctenkaTextyRoute], `FileKitType.Image`) zůstává na FileKitu:
 * na iOS je nedosažitelný (dekodér loga `podporovano = false`, tlačítko „Vybrat“ se nezobrazí, docs/51); vrátí se
 * do B3.
 */
@Composable
internal expect fun rememberVyberSouboru(
    onError: (Throwable) -> Unit = {},
    onVysledek: (PlatformFile?) -> Unit,
): () -> Unit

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
