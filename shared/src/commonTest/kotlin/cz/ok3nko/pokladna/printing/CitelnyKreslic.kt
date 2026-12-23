package cz.ok3nko.pokladna.printing

import cz.ok3nko.pokladna.core.uctenka.Rozvrzeni
import cz.ok3nko.pokladna.core.uctenka.StylRadku
import cz.ok3nko.pokladna.core.uctenka.Uctenka
import kotlin.math.ceil

/**
 * Kreslič jen pro testy: skutečné rozvržení (`Rozvrzeni`, [RozmeryVystupu]), ale místo písma kreslí text jako
 * strojově čitelné řádky bodů. Z bajtů odeslaných tiskárně jde text zase přečíst ([textZRastru]).
 *
 * Řádek bodů: značka (začátek nebo pokračování textu), počet znaků, znaky po 16 bitech.
 */
class CitelnyKreslic : KreslicRastru {
    override val podporovano = true

    override fun plan(u: Uctenka, sirkaBodu: Int): PlanRastru {
        val r = RozmeryVystupu.rastr(sirkaBodu)
        val meridlo = { t: String, s: StylRadku -> t.length * r.pismo(s) * 0.55f }
        val radky = Rozvrzeni.rozvrhni(u, r.sirkaObsahu.toFloat()) { t, s -> meridlo(t, s) }
        val strana = r.sestav(radky, meridlo)
        val naRadek = sirkaBodu / 8
        val obraz = ByteArray(naRadek * strana.vyska)
        var predchoziY = -1f
        for (p in strana.prvky.filterIsInstance<PrvekVystupu.Text>()) {
            // pravá část dvojice má stejné y jako levá
            var y = ceil(p.y).toInt() + if (p.y == predchoziY) ODSTUP_PRAVE else 0
            predchoziY = p.y
            p.text.chunked((naRadek - 2) / 2).forEachIndexed { i, kus ->
                val od = y++ * naRadek
                obraz[od] = if (i == 0) ZACATEK else POKRACOVANI
                obraz[od + 1] = kus.length.toByte()
                kus.forEachIndexed { k, c ->
                    obraz[od + 2 + 2 * k] = (c.code shr 8).toByte()
                    obraz[od + 3 + 2 * k] = c.code.toByte()
                }
            }
        }
        return PlanRastru(strana.vyska) { od, h -> obraz.copyOfRange(od * naRadek, (od + h) * naRadek) }
    }

    companion object {
        internal const val ZACATEK: Byte = -1 // 0xFF
        internal const val POKRACOVANI: Byte = -2 // 0xFE
        private const val ODSTUP_PRAVE = 8
    }
}

/** Texty nakreslené [CitelnyKreslic] v pořadí na papíře. */
fun List<BooleanArray>.textZRastru(): List<String> {
    val texty = mutableListOf<String>()
    for (radek in this) {
        val b = IntArray(radek.size / 8) { i ->
            (0 until 8).fold(0) { a, bit -> 2 * a + if (radek[8 * i + bit]) 1 else 0 }
        }
        val znacka = b[0].toByte()
        if (znacka != CitelnyKreslic.ZACATEK && znacka != CitelnyKreslic.POKRACOVANI) continue
        val kus = (0 until b[1]).map { (b[2 + 2 * it] * 256 + b[3 + 2 * it]).toChar() }.joinToString("")
        if (znacka == CitelnyKreslic.ZACATEK) texty += kus else texty[texty.lastIndex] += kus
    }
    return texty
}

/** Co z odeslaných bajtů vyjde na papír jako text (oba režimy); porušení protokolu ESC/POS je chyba. */
fun textNaPapire(bajty: ByteArray, p: ProfilTiskarny): List<String> {
    val d = DekoderEscPos(p.sirkaBodu).dekoduj(bajty)
    check(d.chyby.isEmpty() && !d.utrzeno) { "${d.chyby}" }
    return if (p.rezim == RezimTisku.RASTR) d.radky.textZRastru() else d.texty
}
