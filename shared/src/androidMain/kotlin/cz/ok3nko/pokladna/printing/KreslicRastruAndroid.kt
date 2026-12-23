package cz.ok3nko.pokladna.printing

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import cz.ok3nko.pokladna.core.uctenka.MeridloTextu
import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import kotlin.math.round

/**
 * Účtenka do rastru tiskárny (docs/47 kap. 6.1): rozvržení je společné s PDF, kreslí se po pruzích do bitmapy jen
 * o výšce pruhu, takže paměť nezávisí na délce účtenky.
 */
internal class KreslicRastruAndroid : KreslicRastru {
    override val podporovano = true

    override fun plan(u: Uctenka, sirkaBodu: Int): PlanRastru {
        val rozmery = RozmeryVystupu.rastr(sirkaBodu)
        val pisma = StylRadku.entries.associateWith { styl -> pismo(rozmery, styl) }
        fun pro(styl: StylRadku): Paint = checkNotNull(pisma[styl])
        val radky = Rozvrzeni.rozvrhni(
            u,
            rozmery.sirkaObsahu.toFloat(),
            MeridloTextu { t, s -> pro(s).measureText(t) },
        )
        val strana = rozmery.sestav(radky) { t, s -> pro(s).measureText(t) }
        return PlanRastru(strana.vyska) { odY, vyska -> pruh(rozmery, strana, ::pro, odY, vyska) }
    }

    private fun pismo(rozmery: RozmeryVystupu, styl: StylRadku) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        typeface = if (styl.tucny) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        textSize = rozmery.pismo(styl)
    }

    private fun pruh(
        rozmery: RozmeryVystupu,
        strana: StranaVystupu,
        pismo: (StylRadku) -> Paint,
        odY: Int,
        vyska: Int,
    ): ByteArray {
        val sirka = rozmery.sirka
        val bitmapa = Bitmap.createBitmap(sirka, vyska, Bitmap.Config.ARGB_8888)
        return try {
            val platno = Canvas(bitmapa)
            platno.drawColor(Color.WHITE)
            platno.translate(0f, -odY.toFloat())
            kresli(platno, rozmery, strana, pismo)
            val pixely = IntArray(sirka * vyska)
            bitmapa.getPixels(pixely, 0, sirka, 0, 0, sirka, vyska)
            Rastr.zArgb(pixely, sirka, vyska)
        } finally {
            bitmapa.recycle()
        }
    }

    private fun kresli(platno: Canvas, rozmery: RozmeryVystupu, strana: StranaVystupu, pismo: (StylRadku) -> Paint) {
        val cara = Paint().apply {
            color = Color.BLACK
            strokeWidth = rozmery.tloustkaCary
        }
        val od = rozmery.okraj.toFloat()
        val kam = (rozmery.sirka - rozmery.okraj).toFloat()
        for (p in strana.prvky) {
            when (p) {
                is PrvekVystupu.Text -> {
                    val paint = pismo(p.styl)
                    platno.drawText(p.text, p.x, p.y - paint.fontMetrics.ascent, paint)
                }

                is PrvekVystupu.Cara -> {
                    val posun = if (p.dvojita) rozmery.posunDvojite else 0f
                    platno.drawLine(od, p.y - posun, kam, p.y - posun, cara)
                    if (p.dvojita) platno.drawLine(od, p.y + posun, kam, p.y + posun, cara)
                }

                is PrvekVystupu.Obrazek -> kresliLogo(platno, p)
            }
        }
    }

    /**
     * Logo bod na bod (docs/51 kap. 6.1): bitmapa bez filtrace a bez změny měřítka na celočíselné pozici, takže bity
     * v pruhu přesně odpovídají `logo.data()`. Bitmapa žije jen po dobu kreslení jednoho pruhu.
     */
    private fun kresliLogo(platno: Canvas, p: PrvekVystupu.Obrazek) {
        val logo = p.logo
        // pruh, který logo nezasahuje, bitmapu nevytváří
        if (platno.quickReject(p.x, p.y, p.x + p.sirka, p.y + p.vyska)) return
        val bitmapa = Bitmap.createBitmap(LogoPixely.argb(logo), logo.sirka, logo.vyska, Bitmap.Config.ARGB_8888)
        try {
            val bezFiltrace = Paint().apply {
                isAntiAlias = false
                isFilterBitmap = false
                isDither = false
            }
            // 1 : 1 (celé jednotky); jen u loga širšího než obsah se zmenší nejbližším sousedem
            val cil = RectF(p.x, p.y, p.x + round(p.sirka), p.y + round(p.vyska))
            platno.drawBitmap(bitmapa, null, cil, bezFiltrace)
        } finally {
            bitmapa.recycle()
        }
    }
}
