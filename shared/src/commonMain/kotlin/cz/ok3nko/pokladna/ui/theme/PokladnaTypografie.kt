package cz.ok3nko.pokladna.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private fun styl(velikost: Int, radek: Int, tloustka: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = FontFamily.Default, // systémové písmo (Roboto / San Francisco), bez vlastních fontů
    fontWeight = tloustka,
    fontSize = velikost.sp,
    lineHeight = radek.sp,
)

/** Větší základ než M3 výchozí (čitelnost venku); sp škáluje se systémovým písmem. */
internal val PokladnaTypografie = Typography(
    displayLarge = styl(57, 64),
    displayMedium = styl(45, 52),
    displaySmall = styl(36, 44),
    headlineLarge = styl(34, 42, FontWeight.SemiBold),
    headlineMedium = styl(30, 38, FontWeight.SemiBold),
    headlineSmall = styl(26, 34, FontWeight.SemiBold),
    titleLarge = styl(24, 32, FontWeight.SemiBold),
    titleMedium = styl(20, 28, FontWeight.Medium),
    titleSmall = styl(18, 26, FontWeight.Medium),
    bodyLarge = styl(18, 26),
    bodyMedium = styl(16, 24),
    bodySmall = styl(14, 20),
    labelLarge = styl(20, 28, FontWeight.Medium),
    labelMedium = styl(16, 22, FontWeight.Medium),
    labelSmall = styl(14, 20, FontWeight.Medium),
)
