package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.RadekVystupu
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Zarovnani
import kotlin.math.ceil

/** Prvek výstupu (stránka PDF nebo rastr tiskárny) v jednotkách rozměrů, počátek vlevo nahoře. */
internal sealed interface PrvekVystupu {
    /** [y] = horní okraj řádku. */
    class Text(val x: Float, val y: Float, val text: String, val styl: StylRadku) : PrvekVystupu {
        override fun toString() = "PrvekVystupu.Text"
    }

    /** Vodorovná čára přes celou šířku obsahu ([dvojita] = dvě čáry). */
    class Cara(val y: Float, val dvojita: Boolean) : PrvekVystupu {
        override fun toString() = "PrvekVystupu.Cara"
    }
}

/** Tučné styly (`MALY_TUCNY`, `TUCNY`, `NADPIS`); `VELKY` je velikost L bez tučného. */
internal val StylRadku.tucny: Boolean
    get() = this == StylRadku.MALY_TUCNY || this == StylRadku.TUCNY || this == StylRadku.NADPIS

/** Jeden výstup: [vyska] celé jednotky (zaokrouhleno nahoru) a prvky k vykreslení. */
internal class StranaVystupu(val vyska: Int, val prvky: List<PrvekVystupu>)

/**
 * Rozměry výstupu účtenky a přepočet rozvržení (`core` `Rozvrzeni`) na prvky k vykreslení (docs/47 kap. 6.1).
 * Stejný princip pro PDF (body 1/72 palce) i rastr tiskárny (obrazové body); platforma jen kreslí.
 *
 * @property vyskaCary výška místa pro čáru, čára je uprostřed
 * @property mezeraDvojite místo navíc pro dvojitou čáru
 * @property posunDvojite posun obou čar dvojité čáry od středu (nahoru a dolů)
 */
internal class RozmeryVystupu(
    val sirka: Int,
    val okraj: Int,
    val pismo: Float,
    val pismoNadpis: Float,
    val pismoMaly: Float,
    val radkovani: Float,
    val vyskaCary: Float,
    val tloustkaCary: Float,
    val mezeraDvojite: Float,
    val posunDvojite: Float,
) {
    val sirkaObsahu: Int = sirka - 2 * okraj

    /** Velikost písma stylu: S = [pismoMaly], M = [pismo], L a nadpis = [pismoNadpis] (docs/51 kap. 6.1). */
    fun pismo(styl: StylRadku): Float = when (styl) {
        StylRadku.MALY, StylRadku.MALY_TUCNY -> pismoMaly
        StylRadku.NORMAL, StylRadku.TUCNY -> pismo
        StylRadku.VELKY, StylRadku.NADPIS -> pismoNadpis
    }

    /** Přepočet rozvržení na prvky; [meridlo] měří text písmem platformy. */
    fun sestav(radky: List<RadekVystupu>, meridlo: (String, StylRadku) -> Float): StranaVystupu {
        val prvky = mutableListOf<PrvekVystupu>()
        var y = okraj.toFloat()
        val pravy = (sirka - okraj).toFloat()
        for (r in radky) {
            when (r) {
                is RadekVystupu.Text -> {
                    val sirkaTextu = meridlo(r.text, r.styl)
                    val x = when (r.zarovnani) {
                        Zarovnani.VLEVO -> okraj.toFloat()
                        Zarovnani.STRED -> okraj + (sirkaObsahu - sirkaTextu) / 2
                        Zarovnani.VPRAVO -> pravy - sirkaTextu
                    }
                    prvky += PrvekVystupu.Text(x, y, r.text, r.styl)
                    y += pismo(r.styl) * radkovani
                }

                is RadekVystupu.Dvojice -> {
                    prvky += PrvekVystupu.Text(okraj.toFloat(), y, r.vlevo, r.styl)
                    prvky += PrvekVystupu.Text(pravy - meridlo(r.vpravo, r.styl), y, r.vpravo, r.styl)
                    y += pismo(r.styl) * radkovani
                }

                is RadekVystupu.Cara -> {
                    prvky += PrvekVystupu.Cara(y + vyskaCary / 2, r.dvojita)
                    y += vyskaCary + if (r.dvojita) mezeraDvojite else 0f
                }
            }
        }
        return StranaVystupu(ceil(y + okraj).toInt(), prvky)
    }

    companion object {
        /** Rastr tiskárny (docs/47 kap. 6.1): stejná velikost písma pro 384 i 576 bodů. */
        fun rastr(sirkaBodu: Int) = RozmeryVystupu(
            sirka = sirkaBodu,
            okraj = 4,
            pismo = 22f,
            pismoNadpis = 30f,
            pismoMaly = 18f,
            radkovani = 1.15f,
            vyskaCary = 16f,
            tloustkaCary = 2f,
            mezeraDvojite = 4f,
            posunDvojite = 3f,
        )
    }
}
