@file:Suppress("TooManyFunctions") // drobné čisté funkce součtů a textů uzávěrky

package cz.ok3nko.pokladna.uzaverka

import cz.ok3nko.pokladna.core.fronta.Blokace
import cz.ok3nko.pokladna.core.fronta.StavFronty
import cz.ok3nko.pokladna.core.model.Halere
import cz.ok3nko.pokladna.core.model.StavEet
import cz.ok3nko.pokladna.core.uzaverka.NavrhUzaverky
import cz.ok3nko.pokladna.core.uzaverka.SouhrnTrzeb
import cz.ok3nko.pokladna.core.uzaverka.TrzbaKratce
import cz.ok3nko.pokladna.jadro.ChipFronty
import cz.ok3nko.pokladna.jadro.chipFronty
import cz.ok3nko.pokladna.ui.formaty.formatCas
import cz.ok3nko.pokladna.ui.formaty.formatDatum

// Součty a texty pro zobrazení (docs/40 kap. 3.2). Počítá se jen z hodnot `core`; ocekavanaHotovost zůstává v `core`.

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

/** „15. 12. 18:05“ (bez roku) z epoch sekund. */
internal fun formatDatumCas(epochSekundy: Long): String {
    val datum = formatDatum(epochSekundy).substringBeforeLast(' ')
    return datum + " " + formatCas(epochSekundy)
}

/** Okraje rozsahu tržeb: jen čas, když jsou oba ze dne [den] (dnešek, v detailu den uzávěrky), jinak s datem. */
internal fun okrajeRozsahu(od: Long, doCasu: Long, den: Long): Pair<String, String> {
    val vDen = formatDatum(od) == formatDatum(den) && formatDatum(doCasu) == formatDatum(den)
    return if (vDen) formatCas(od) to formatCas(doCasu) else formatDatumCas(od) to formatDatumCas(doCasu)
}

/** Čas nepotvrzené tržby: s datem, když není z dneška (pražského dne [ted]). */
internal fun casNepotvrzene(datTrzby: Long, ted: Long): String =
    if (formatDatum(datTrzby) == formatDatum(ted)) formatCas(datTrzby) else formatDatumCas(datTrzby)

/**
 * Blok fronty ve Směně (docs/40 kap. 3.2), odvozený z [chipFronty]: neaktivní nebo nepřepočtená fronta není tichá.
 * Tržba je jen v jednom řádku lhůty: [pres24] jsou nepotvrzené přes 24 h bez těch přes 48 h ([pres48]).
 */
internal class RadkyFronty(
    val chip: ChipFronty,
    val cekajici: Int,
    val nezaevidovano: Int,
    val pres24: Int,
    val pres48: Int,
    val blokace: Blokace?,
) {
    val stavOdesilani: Boolean get() = chip == ChipFronty.OdesilaniVypnuto || chip == ChipFronty.ZasahNutny ||
        chip == ChipFronty.Zjistuji

    /** „Čekající se odesílají dál“ jen když nějaká čeká, bez blokace a s aktivní frontou (odmítnuté se neodesílají). */
    val odesilaSeDal: Boolean get() = cekajici > 0 && blokace == null && chip != ChipFronty.OdesilaniVypnuto &&
        chip != ChipFronty.Zjistuji && (pres24 > 0 || pres48 > 0)

    val zobrazit: Boolean get() = stavOdesilani || cekajici > 0 || nezaevidovano > 0 || pres24 > 0 ||
        pres48 > 0 || blokace != null
}

internal fun radkyFronty(f: StavFronty): RadkyFronty = RadkyFronty(
    chip = chipFronty(f),
    cekajici = f.cekajici,
    nezaevidovano = f.odmitnute,
    // „Bez potvrzení FS“ zahrnuje i odmítnuté (R7), proto `po24h`, ne jen čekající; bez tržeb s časem v budoucnosti
    pres24 = (f.po24h - f.vBudoucnosti - f.po48h).coerceAtLeast(0),
    pres48 = f.po48h,
    blokace = f.hlavniBlokace,
)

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
