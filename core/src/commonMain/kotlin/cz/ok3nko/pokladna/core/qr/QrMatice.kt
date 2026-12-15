package cz.ok3nko.pokladna.core.qr

/**
 * Matice QR kódu bez tiché zóny: `true` = tmavý modul. [verze] 1–40, [maska] 0–7. Řádky odshora, sloupce zleva.
 * [toString] neukazuje obsah (U16).
 */
class QrMatice internal constructor(
    val verze: Int,
    val maska: Int,
    private val moduly: BooleanArray,
) {
    val velikost: Int = 17 + 4 * verze

    init {
        require(moduly.size == velikost * velikost) { "Neplatná velikost matice" }
    }

    operator fun get(x: Int, y: Int): Boolean {
        require(x in 0 until velikost && y in 0 until velikost) { "Mimo matici" }
        return moduly[y * velikost + x]
    }

    override fun toString() = "QrMatice(v$verze)"
}
