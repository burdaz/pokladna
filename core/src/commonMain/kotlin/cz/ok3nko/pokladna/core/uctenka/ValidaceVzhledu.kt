package cz.ok3nko.pokladna.core.uctenka

/**
 * Kde na účtence je vlastní text a jeho limity (docs/51 kap. 8.1). Zatím jen konec účtenky (Q4 A: bez textu pod
 * hlavičkou); další místo se přidá jako další hodnota s vlastními limity.
 */
enum class MistoTextu(val maxOdstavcu: Int, val maxZnaku: Int, val maxRadku: Int) {
    KONEC(maxOdstavcu = 8, maxZnaku = 500, maxRadku = 16),
}

/** Chyba vlastního textu účtenky. Pozice a čísla odstavců jsou od 0; text se v chybě nikdy nenese. */
sealed interface ChybaVzhledu {
    /** Znak mimo [ZnakyUctenky] na UTF-16 pozici [pozice] v odstavci [odstavec] (po převodu konců řádků na LF). */
    data class ZnakMimoSadu(val odstavec: Int, val pozice: Int) : ChybaVzhledu

    /** Kombinující znak (rozložená diakritika): UI napíše „napište písmeno s diakritikou přímo“. */
    data class KombinujiciZnak(val odstavec: Int, val pozice: Int) : ChybaVzhledu

    /** Odstavec je po ořezu delší než [MAX_ODSTAVEC] znaků. */
    data class OdstavecDlouhy(val odstavec: Int) : ChybaVzhledu

    /** Víc odstavců, než [MistoTextu.maxOdstavcu]. */
    data class PrilisOdstavcu(val max: Int) : ChybaVzhledu

    /** Víc znaků celkem, než [MistoTextu.maxZnaku]. */
    data class PrilisZnaku(val max: Int) : ChybaVzhledu

    /** Víc výstupních řádků po zalomení na 58 mm, než [MistoTextu.maxRadku]; [radku] je skutečný počet. */
    data class PrilisRadku(val radku: Int, val max: Int) : ChybaVzhledu

    companion object {
        const val MAX_ODSTAVEC = 200
    }
}

/** Výsledek [ValidaceVzhledu.odstavce]: [odstavce] jsou normalizované a jen když nejsou [chyby]. */
class VysledekValidaceVzhledu(val odstavce: List<OdstavecTextu>?, val chyby: List<ChybaVzhledu>) {
    override fun toString() = "VysledekValidaceVzhledu(odstavcu=${odstavce?.size}, chyb=${chyby.size})"
}

/**
 * Ověření a normalizace vlastního textu účtenky (docs/51 kap. 6.2, 8.1). Společné pro editor, uložení i kodek.
 *
 * Normalizace: CRLF a CR → LF, ořez okrajů odstavce (mezery a LF) a mezer na koncích řádků, prázdné odstavce se
 * vypustí. Limity: [MistoTextu] a 1–[ChybaVzhledu.MAX_ODSTAVEC] znaků na odstavec. Řádky se počítají po zalomení na
 * 58 mm (konzervativní odhad: S 40, M 32, L 22 znaků) stejným algoritmem jako [Rozvrzeni].
 */
object ValidaceVzhledu {
    /** Nejvýš tolik chyb v jednom výsledku, když se k nim přidávají chyby znaků (další znaky se nehledají). */
    const val MAX_CHYB_ZNAKU = 20
    private const val SIRKA_S = 40f
    private const val SIRKA_M = 32f
    private const val SIRKA_L = 22f

    private val meridlo = MeridloTextu { text, _ -> kodoveBody(text).size.toFloat() }

    /** Normalizuje a ověří [odstavce]; vždy vrátí výsledek, nikdy nehází. */
    fun odstavce(odstavce: List<OdstavecTextu>, misto: MistoTextu = MistoTextu.KONEC): VysledekValidaceVzhledu {
        val chyby = mutableListOf<ChybaVzhledu>()
        val normalizovane = mutableListOf<OdstavecTextu>()
        for ((i, o) in odstavce.withIndex()) {
            val text = o.text.replace("\r\n", "\n").replace('\r', '\n')
            chybyZnaku(text, i, chyby)
            val upraveny = normalizujText(text)
            if (upraveny.isEmpty()) continue
            if (upraveny.length > ChybaVzhledu.MAX_ODSTAVEC) chyby += ChybaVzhledu.OdstavecDlouhy(i)
            normalizovane += o.copy(text = upraveny)
        }
        chyby += chybyLimitu(normalizovane, misto)
        return VysledekValidaceVzhledu(if (chyby.isEmpty()) normalizovane else null, chyby)
    }

    /**
     * Limity počtu odstavců, znaků a výstupních řádků bez normalizace a bez kontroly znaků; kodek ji používá po
     * rozebrání uložené hodnoty.
     */
    internal fun limityOk(odstavce: List<OdstavecTextu>, misto: MistoTextu): Boolean =
        odstavce.all { it.text.length in 1..ChybaVzhledu.MAX_ODSTAVEC } && chybyLimitu(odstavce, misto).isEmpty()

    /** Počet výstupních řádků po zalomení na 58 mm („řádků X / 16“ v editoru); text se normalizuje jako při uložení. */
    fun radku(odstavce: List<OdstavecTextu>): Int =
        odstavce.sumOf { radkuOdstavce(it.copy(text = normalizujText(it.text))) }

    private fun chybyLimitu(odstavce: List<OdstavecTextu>, misto: MistoTextu): List<ChybaVzhledu> {
        val chyby = mutableListOf<ChybaVzhledu>()
        if (odstavce.size > misto.maxOdstavcu) chyby += ChybaVzhledu.PrilisOdstavcu(misto.maxOdstavcu)
        if (odstavce.sumOf { it.text.length } > misto.maxZnaku) chyby += ChybaVzhledu.PrilisZnaku(misto.maxZnaku)
        val radku = odstavce.sumOf(::radkuOdstavce)
        if (radku > misto.maxRadku) chyby += ChybaVzhledu.PrilisRadku(radku, misto.maxRadku)
        return chyby
    }

    private fun radkuOdstavce(o: OdstavecTextu): Int {
        val sirka = when (o.velikost) {
            VelikostTextu.S -> SIRKA_S
            VelikostTextu.M -> SIRKA_M
            VelikostTextu.L -> SIRKA_L
        }
        val u = Uctenka(listOf(Radek.Text(o.text, o.zarovnani, o.tucne, o.velikost)))
        return Rozvrzeni.rozvrhni(u, sirka, meridlo).size
    }

    private fun chybyZnaku(text: String, odstavec: Int, chyby: MutableList<ChybaVzhledu>) {
        var i = 0
        // počet nahlášených chyb znaků je omezený (vstup je malý, ale výsledek se předává UI)
        while (i < text.length && chyby.size < MAX_CHYB_ZNAKU) {
            val bod = ZnakyUctenky.kodovyBodNa(text, i)
            if (!ZnakyUctenky.povolen(bod)) {
                chyby += if (ZnakyUctenky.jeKombinujici(bod)) {
                    ChybaVzhledu.KombinujiciZnak(odstavec, i)
                } else {
                    ChybaVzhledu.ZnakMimoSadu(odstavec, i)
                }
            }
            i += if (bod > Char.MAX_VALUE.code) 2 else 1
        }
    }

    /** Ořez okrajů (mezery a LF) a mezer na koncích řádků; konce řádků už musí být LF. */
    internal fun normalizujText(text: String): String =
        text.replace("\r\n", "\n").replace('\r', '\n').split('\n').joinToString("\n") { it.trimEnd(' ') }
            .trim { it == ' ' || it == '\n' }
}
