package cz.ok3nko.pokladna.prodej

import cz.ok3nko.pokladna.core.model.Halere

/**
 * Karta „Nedokončená QR“ (docs/36 kap. 5.4): odvozená z `otevrenaRezervace()` (i z téhož běhu), při selhání čtení
 * z upozornění `NedokoncenaQr`, jehož částky mohou být `null` („Částka nezjištěna“).
 */
data class NedokoncenaQrKarta(
    val poradCis: String,
    /** Čas přidělení čísla (epoch s). */
    val pridelen: Long,
    val castkaQr: Halere?,
    val celkem: Halere?,
) {
    /** Hotovostní část (u čisté QR 0); `null` = částky neznáme. */
    val castHotove: Halere? get() = if (celkem != null && castkaQr != null) {
        Halere(celkem.hodnota - castkaQr.hodnota)
    } else {
        null
    }

    /** Rozpad kombinované platby; `null` = čistá QR nebo neznámé částky. */
    val rozpad: RozpadKarty? get() {
        val qr = castkaQr ?: return null
        val cele = celkem ?: return null
        return RozpadKarty(qr, Halere(cele.hodnota - qr.hodnota), cele).takeIf { it.hotove.hodnota > 0 }
    }
}

data class RozpadKarty(val qr: Halere, val hotove: Halere, val celkem: Halere)

/** Karta „Propadlá QR po restartu“ (upozornění `PropadlaQrPoRestartu`): platbu je třeba zkontrolovat v bance. */
data class PropadlaQrKarta(val poradCis: String, val pridelen: Long, val castkaQr: Halere, val celkem: Halere) {
    val castHotove: Halere get() = Halere(celkem.hodnota - castkaQr.hodnota)
}

/** Hláška k tlačítku QR v Prodeji (text z Compose resources). */
sealed interface HlaskaQr {
    /** Prodejce nemá účet: hláška s odkazem do Nastavení › Prodejce. */
    data object BezUctu : HlaskaQr

    /** Uložený účet neprojde kontrolou (poškozená data). */
    data object UcetNeplatny : HlaskaQr

    data object CastkaMimoRozsah : HlaskaQr

    /** QR nejde sestavit; rezervace se zrušila. */
    data object SestaveniSelhalo : HlaskaQr

    /** QR nejde sestavit a `zrusQr` selhal: rezervace zůstala otevřená, zrušit ji lze na kartě „Nedokončená QR“. */
    data object SestaveniSelhaloOtevrena : HlaskaQr

    /** Rezervace QR už existuje (karta „Nedokončená QR“). */
    data object RezervaceExistuje : HlaskaQr

    /** Jiná operace běží nebo čeká na ověření. */
    data object Obsazeno : HlaskaQr

    /** `rezervujQr` → `ProstrediNepovoleno`: vypnutý `PolitikaProstredi.QR_V_PRODUKCI` (od 19. 12. 2026 zapnuto). */
    data object NedostupnaVProdukci : HlaskaQr

    /** `zrusQr` skončil chybou a rezervace zůstala otevřená; [plneUloziste] = v telefonu došlo místo. */
    data class ZruseniSelhalo(val plneUloziste: Boolean) : HlaskaQr

    /** „Platba nepřišla“ se neuložilo, v telefonu došlo místo; karta propadlé QR zůstává. */
    data object OdmitnutiPlneUloziste : HlaskaQr

    data class Chyba(val chyba: ChybaProdeje) : HlaskaQr
}

/** Neúspěšné odmítnutí propadlé QR: obecné „tržba nevznikla“ by tu bylo zavádějící, tržba vzniknout neměla. */
internal fun ChybaProdeje.naHlaskuOdmitnuti(): HlaskaQr =
    if (this == ChybaProdeje.PLNE_ULOZISTE) HlaskaQr.OdmitnutiPlneUloziste else HlaskaQr.Chyba(this)

/** Neúspěšné zrušení QR: chyba jádra má vlastní text, odmítnutí s významem (např. platba před restartem) zůstávají. */
internal fun ChybaProdeje.naHlaskuZruseni(): HlaskaQr = when (this) {
    ChybaProdeje.PLNE_ULOZISTE -> HlaskaQr.ZruseniSelhalo(plneUloziste = true)
    ChybaProdeje.CHYBA, ChybaProdeje.DB_NEDOSTUPNA -> HlaskaQr.ZruseniSelhalo(plneUloziste = false)
    else -> HlaskaQr.Chyba(this)
}
