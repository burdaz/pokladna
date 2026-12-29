package cz.ok3nko.pokladna.prodej

import androidx.compose.ui.unit.dp

// Rozměry spodní části Prodeje (docs/57): berou je composable i výpočet rozložení.

/** Vlastní mezera Prodeje; `rozmery.mezera` (12 dp) sdílejí ostatní obrazovky. */
internal val MEZERA_PRODEJE = 8.dp
internal val K_ZAPLACENI_MIN = 44.dp
internal val VYSKA_PLATEB_MIN = 64.dp

/** Výška řádku popisku platby v sp (`labelMedium`); tlačítko pojme dva. */
internal const val RADEK_PLATBY_SP = 22
internal val VYSKA_ZADANI = 56.dp
internal val SIRKA_SMAZAT = 80.dp
internal val MEZERA_KLAVES = 6.dp
internal val OKRAJ_DOLE = 12.dp

/** Šířky platebních tlačítek zleva. */
internal data class SirkyPlateb(val kombi: Float, val qr: Float, val hotove: Float)

/**
 * Poměr „QR + Hotově“ : QR : Hotově je 1 : 2 : 2. Nevejde-li se popisek levého tlačítka ([min] včetně odsazení) do
 * pětiny, roste na úkor QR nejvýš do třetiny; Hotově má vždy dvě pětiny. [w] = šířka řádku bez dvou mezer.
 */
internal fun sirkyPlateb(w: Float, min: Float): SirkyPlateb {
    val hotove = w * 2 / 5
    val kombi = min.coerceIn(w / 5, w / 3)
    return SirkyPlateb(kombi, w - hotove - kombi, hotove)
}
