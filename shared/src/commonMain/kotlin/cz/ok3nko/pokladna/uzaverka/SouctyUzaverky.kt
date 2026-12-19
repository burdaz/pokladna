package cz.ok3nko.pokladna.uzaverka

import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.TrzbaKratce

// Součty pro zobrazení (docs/40 kap. 3.2). Počítá se jen z hodnot `core`; ocekavanaHotovost zůstává v `core`.

/** Hotově po stornech (storno je záporné); hotovost zahrnuje zaokrouhlení a spropitné. */
fun SouhrnTrzeb.celkemHotove(): Halere = Halere(prodejHotove.hodnota + stornoHotove.hodnota)

/** QR (převod) po stornech převodem; QR se nikdy nepočítá do očekávané hotovosti. */
fun SouhrnTrzeb.celkemQr(): Halere = Halere(prodejQr.hodnota + stornoPrevod.hodnota)

/** Součet čtyř částek: hotově + QR. */
fun SouhrnTrzeb.celkem(): Halere = Halere(celkemHotove().hodnota + celkemQr().hodnota)

/** Prázdná uzávěrka (docs/40 kap. 3.7): žádný prodej ani storno. */
fun SouhrnTrzeb.jePrazdny(): Boolean = pocetProdeju + pocetStoren == 0

/** Tržby, které FS nepotvrdila: čekají nebo jsou nezaevidované (`ODMITNUTA`). */
fun SouhrnTrzeb.nepotvrzeno(): Int = eetCeka + eetOdmitnuto

/** Stav nepotvrzené tržby v UI: `ODMITNUTA` je vždy „nezaevidováno“ (docs/35 ke D-7), nikdy „odmítnuto“. */
enum class StavNepotvrzene { CEKA, NEZAEVIDOVANO }

fun TrzbaKratce.stavNepotvrzene(): StavNepotvrzene =
    if (stav == StavEet.ODMITNUTA) StavNepotvrzene.NEZAEVIDOVANO else StavNepotvrzene.CEKA

/** `core` vrací nejvýš 50 nepotvrzených; je-li jich podle součtů víc, zbytek je v Historii („a další“). */
fun NavrhUzaverky.maDalsiNepotvrzene(): Boolean = souhrn.nepotvrzeno() > nepotvrzene.size

/** Proč zadaná hotovost neprošla. */
enum class ChybaHotovosti { NEPLATNA, MIMO_ROZSAH }

/** Výsledek parsování pole hotovosti (celé Kč, bez `Double`). */
sealed interface Hotovost {
    data object Prazdna : Hotovost

    data class Ok(val halere: Halere) : Hotovost

    data class Chyba(val duvod: ChybaHotovosti) : Hotovost
}

private const val MAX_CIFER = 8
private const val HALERU_NA_KC = 100L

/** „2000“, „2 000“ → haléře; prázdné → [Hotovost.Prazdna]; haléře, znaménko, písmena a nad 99 999 999 Kč odmítnuty. */
fun parsujHotovost(text: String): Hotovost {
    val t = text.filterNot { it == ' ' || it == NBSP }
    return when {
        t.isEmpty() -> Hotovost.Prazdna

        !t.all { it in '0'..'9' } -> Hotovost.Chyba(ChybaHotovosti.NEPLATNA)

        else -> {
            val kc = t.trimStart('0')
            if (kc.length > MAX_CIFER) {
                Hotovost.Chyba(ChybaHotovosti.MIMO_ROZSAH)
            } else {
                Hotovost.Ok(Halere((kc.ifEmpty { "0" }.toLong()) * HALERU_NA_KC))
            }
        }
    }
}

private const val NBSP = '\u00A0'
