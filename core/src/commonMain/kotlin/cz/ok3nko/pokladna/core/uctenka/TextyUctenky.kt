package cz.ok3nko.pokladna.core.uctenka

/**
 * Popisky účtenky předané zvenku (docs/34 U8, `13` bod 9): `core` žádné texty UI nemá, `shared` je mapuje z Compose
 * resources (klíče `receipt_*`). Hodnoty se skládají s mezerou (`doklad` + číslo), částky a kódy se doplňují v `core`.
 */
data class TextyUctenky(
    val testovaciProstredi: String,
    val kopie: String,
    val ico: String,
    val neplatceDph: String,
    /** Za ním číslo původního dokladu. */
    val stornoDokladu: String,
    val stornoVraceni: String,
    /** Za ním číslo dokladu. */
    val doklad: String,
    val celkem: String,
    val zaplacenoHotove: String,
    val zaplacenoQr: String,
    val vracenoHotove: String,
    val vracenoQr: String,
    /** Za ním VS platby (U22). */
    val platbaQrVs: String,
    val eetPok: String,
    val eetCeka: String,
    val ej: String,
    val pokladna: String,
    val eic: String,
    /** Za ním číslo původního dokladu (U9). */
    val vraceniKDokladu: String,
    val vraceni: String,
    /** Záložní popis tržby bez položek a bez popisu (nemělo by nastat – hlídá port). */
    val zbozi: String,
    /** Značka měny za celkovou částkou. */
    val mena: String,
    /** Název dokumentu v metadatech PDF (za ním číslo dokladu): „Účtenka“. */
    val pdfNazev: String,
    /** Totéž v PLAYGROUNDU: „Účtenka TEST“. */
    val pdfNazevTest: String,
)
