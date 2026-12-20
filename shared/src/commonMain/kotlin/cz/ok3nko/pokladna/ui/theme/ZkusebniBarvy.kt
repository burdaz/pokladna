package cz.ok3nko.pokladna.ui.theme

import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Paleta zkušebního režimu (docs/45 kap. 3.4): výrazné oranžové pozadí celé aplikace, jediná paleta pro světlý i
// tmavý režim systému (tmavý režim se neliší), aby zkoušku nikdo nepřehlédl ani venku na slunci. Kontrast textu
// proti pozadí ≥ 4,5:1 i u tlačítek (primary), chyb a textu stavů (KontrastZkusebniTest); ovládací prvky (outline)
// ≥ 3:1. Výjimka: vypnuté prvky Material 3 (38 % obsahu) mají
// kontrast ~2,5:1 v každém tématu, tady se nemění (komponenty zůstávají standardní).

internal val ZkusebniSvetleBarvy = lightColorScheme(
    primary = Color(0xFF6B2F00),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFFE0B2),
    onPrimaryContainer = Color(0xFF3A1B00),
    secondary = Color(0xFF5B3A00),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFFFEBCC),
    onSecondaryContainer = Color(0xFF2B1A00),
    tertiary = Color(0xFF5B3A00),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFEBCC),
    onTertiaryContainer = Color(0xFF2B1A00),
    error = Color(0xFF8C0010),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD9),
    onErrorContainer = Color(0xFF5C0010),
    background = Color(0xFFFFA726),
    onBackground = Color(0xFF1F1000),
    surface = Color(0xFFFFA726),
    onSurface = Color(0xFF1F1000),
    surfaceVariant = Color(0xFFFFD08A),
    onSurfaceVariant = Color(0xFF2B1700),
    outline = Color(0xFF5A3600),
    outlineVariant = Color(0xFF8A5200),
    inverseSurface = Color(0xFF2A1700),
    inverseOnSurface = Color(0xFFFFF1DE),
    inversePrimary = Color(0xFFFFB74D),
    scrim = Color(0xFF000000),
    surfaceTint = Color(0xFF6B2F00),
    surfaceDim = Color(0xFFE08A00),
    surfaceBright = Color(0xFFFFB74D),
    surfaceContainerLowest = Color(0xFFFFEFD6),
    surfaceContainerLow = Color(0xFFFFE0B2),
    surfaceContainer = Color(0xFFFFD28A),
    surfaceContainerHigh = Color(0xFFFFC266),
    surfaceContainerHighest = Color(0xFFFFB74D),
)
