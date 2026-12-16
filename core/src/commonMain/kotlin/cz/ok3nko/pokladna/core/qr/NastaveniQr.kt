package cz.ok3nko.pokladna.core.qr

/** Klíče tabulky `nastaveni` pro QR platbu a jejich vyhodnocení (čtení z DB dělá volající). */
object NastaveniQr {
    /** Okamžitá platba (`PT:IP` ve SPAYD): `"1"` zapnuto, `"0"` vypnuto. */
    const val KLIC_OKAMZITA = "qr.okamzita"

    /**
     * Vyhodnotí hodnotu klíče [KLIC_OKAMZITA]. Výchozí chování je **zapnuto**: `null` (nenastaveno), `"1"`
     * i jakákoli jiná hodnota než `"0"` dávají `true`; jen `"0"` dává `false`.
     */
    fun okamzita(hodnota: String?): Boolean = hodnota != "0"

    /** Hodnota pro zápis klíče [KLIC_OKAMZITA]; jediný povolený tvar zápisu (`"1"` / `"0"`). */
    fun hodnota(zapnuto: Boolean): String = if (zapnuto) "1" else "0"
}
