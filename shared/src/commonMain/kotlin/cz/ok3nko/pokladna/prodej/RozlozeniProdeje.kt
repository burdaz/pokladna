package cz.ok3nko.pokladna.prodej

import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import cz.ok3nko.pokladna.ui.theme.PokladnaRozmery
import cz.ok3nko.pokladna.ui.theme.PokladnaTypografie
import kotlin.math.ceil

// Rozměry a pravidlo rozložení Prodeje (docs/57): berou je composable i výpočet. Výšky jsou v dp.

/** Vlastní mezera Prodeje; `rozmery.mezera` (12 dp) sdílejí ostatní obrazovky. */
internal val MEZERA_PRODEJE = 8.dp
internal val K_ZAPLACENI_MIN = 44.dp
internal val K_ZAPLACENI_ODSAZENI = 3.dp
internal val VYSKA_ZADANI = 56.dp
internal val SIRKA_SMAZAT = 80.dp
internal val MEZERA_KLAVES = 6.dp
internal val OKRAJ_DOLE = 12.dp
internal val LISTA_NAHORE = 6.dp

/** Nad tímto písmem má lišta dva řádky (název a pod ním chip). */
internal const val FONT_JEDNORADKOVA_LISTA = 1.15f

/** Nad tímto písmem jsou předvolby vždy pod tlačítkem v liště. */
internal const val FONT_PREDVOLBY_V_RADE = 1.3f

internal val ODSAZENI_PLATBY_SVISLE = 4.dp

/** Řádkování dvouřádkového popisku „QR + Hotově“ jako násobek písma: drží i po samočinném zmenšení. */
internal const val RADKOVANI_POPISKU_PLATBY = 1.2f

private const val VYSKA_PREDVOLBY_MIN = 56f
private const val ODSAZENI_PREDVOLBY = 14f
private const val RADKY_KLAVES = 4

private val TextStyle.radek get() = lineHeight.value.toInt()

private val ROZMERY = PokladnaRozmery()

/**
 * Výška všech tří platebních tlačítek: dotykové minimum, nebo dva řádky popisku „QR + Hotově“ s odsazením. [sp]
 * převádí sp na dp (i nelineárně); řádek se zaokrouhluje nahoru, jinak by se popisek zbytečně zmenšil.
 */
internal fun vyskaPlateb(sp: (Int) -> Float): Float {
    val radek = ceil(RADKOVANI_POPISKU_PLATBY * sp(PokladnaTypografie.labelMedium.fontSize.value.toInt()))
    return maxOf(ROZMERY.dotykMin.value, 2 * radek + 2 * ODSAZENI_PLATBY_SVISLE.value)
}

internal fun vyskaPredvolby(sp: (Int) -> Float): Float = maxOf(
    VYSKA_PREDVOLBY_MIN,
    sp(PokladnaTypografie.labelMedium.radek) + sp(PokladnaTypografie.labelSmall.radek) + ODSAZENI_PREDVOLBY,
)

/**
 * Výšky bloků včetně mezer pod nimi. [spodek] = „K zaplacení“ se dvěma řádky až spodní okraj (klidová poloha
 * posuvného rozložení).
 */
internal data class VyskyProdeje(
    val lista: Float,
    val predvolby: Float,
    val zaplaceni: Float,
    val platby: Float,
    val zadani: Float,
    val klavesnice: Float,
    val radekKosiku: Float,
    val spodek: Float,
)

/** Lišta na jeden řádek i s okrajem a mezerou pod ní. */
internal val VYSKA_LISTY_JEDNORADKOVE = LISTA_NAHORE.value + ROZMERY.dotykMin.value + MEZERA_PRODEJE.value

internal fun vyskyProdeje(pismo: Float, sp: (Int) -> Float): VyskyProdeje {
    val mezera = MEZERA_PRODEJE.value
    val dotyk = ROZMERY.dotykMin.value
    val platby = vyskaPlateb(sp)
    val klavesy = RADKY_KLAVES * dotyk + (RADKY_KLAVES - 1) * MEZERA_KLAVES.value + OKRAJ_DOLE.value
    val zaplaceni = { radky: Float -> maxOf(K_ZAPLACENI_MIN.value, radky + 2 * K_ZAPLACENI_ODSAZENI.value) }
    // od plateb k ⌫ jsou dvě mezery (16 dp)
    val zadani = VYSKA_ZADANI.value + mezera
    val typ = PokladnaTypografie
    val dvaRadky = zaplaceni(sp(typ.titleSmall.radek) + sp(typ.labelSmall.radek))
    return VyskyProdeje(
        lista = VYSKA_LISTY_JEDNORADKOVE + if (pismo <= FONT_JEDNORADKOVA_LISTA) 0f else dotyk,
        predvolby = vyskaPredvolby(sp) + mezera,
        zaplaceni = zaplaceni(sp(typ.headlineMedium.radek)) + mezera,
        platby = platby + 2 * mezera,
        zadani = zadani,
        // včetně mezery pod košíkem
        klavesnice = klavesy + mezera,
        radekKosiku = maxOf(dotyk, sp(typ.bodyLarge.radek) + sp(typ.bodyMedium.radek)),
        spodek = dvaRadky + mezera + platby + 2 * mezera + zadani + klavesy,
    )
}

internal enum class Rozlozeni {
    /** Předvolby v řadě nad „K zaplacení“. */
    PLNE,

    /** Předvolby pod tlačítkem v liště. */
    SETRNE,

    /** Vše pod lištou se posouvá. */
    POSUVNE,
}

/** [vyska] = výška obrazovky bez systémových lišt a pruhu; nad košík se musí vejít aspoň jeden řádek. */
internal fun rozlozeniProdeje(vyska: Float, vysky: VyskyProdeje, pismo: Float): Rozlozeni {
    val zbyva = vyska - vysky.lista - vysky.zaplaceni - vysky.platby - vysky.zadani - vysky.klavesnice
    return when {
        pismo <= FONT_PREDVOLBY_V_RADE && zbyva - vysky.predvolby >= vysky.radekKosiku -> Rozlozeni.PLNE
        zbyva >= vysky.radekKosiku -> Rozlozeni.SETRNE
        else -> Rozlozeni.POSUVNE
    }
}

/**
 * Klidová poloha posuvného rozložení, měřená od spodku: „K zaplacení“ a platby zůstanou vidět, i když se spodek celý
 * do [vyrez]u nevejde (klávesnice se vytáhne posunem).
 */
internal fun klidovyPosun(vyrez: Float, spodek: Float): Float = maxOf(0f, spodek - vyrez)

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
