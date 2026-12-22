package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.qr.Spayd

/** Zadaný rozpad kombinované platby (docs/50 kap. 3). */
sealed interface Rozpad {
    data class Platny(val hotove: Halere, val qr: Halere) : Rozpad

    /** Nic nebo nula. */
    data object Prazdny : Rozpad

    /** Hotová část není menší než celek. */
    data object HotoveNeniMensi : Rozpad

    /** Zbytek na QR je nad limitem SPAYD. */
    data object QrNadLimit : Rozpad
}

/** [vstup] jsou číslice hotové části v celých Kč; haléře celku nese QR část. */
fun overRozpad(vstup: String, celkem: Halere): Rozpad {
    val hotove = (vstup.toLongOrNull() ?: 0L) * HALERU_V_KC
    val qr = celkem.hodnota - hotove
    return when {
        hotove <= 0 -> Rozpad.Prazdny
        qr <= 0 -> Rozpad.HotoveNeniMensi
        qr > Spayd.MAX_CASTKA_HAL -> Rozpad.QrNadLimit
        else -> Rozpad.Platny(Halere(hotove), Halere(qr))
    }
}

/** „Část hotově“: jako tlačítko QR a jen při celku nad 1 Kč (menší nejde rozdělit na celé Kč a zbytek). */
val ProdejUiState.lzeCastHotove: Boolean get() = lzeQr && celkem.hodnota > HALERU_V_KC

internal const val HALERU_V_KC = 100L
