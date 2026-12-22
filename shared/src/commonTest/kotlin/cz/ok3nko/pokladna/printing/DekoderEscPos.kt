package cz.ok3nko.pokladna.printing

/**
 * Simulátor tiskárny ESC/POS jen pro testy, psaný podle popisu příkazů, ne podle `EscPos`: bajty → vytištěné řádky
 * bodů. Bajt mimo příkaz: 0x20–0x7E text, `LF` tiskne buffer, NUL se ignoruje, jiný řídicí bajt je neznámý příkaz.
 *
 * @param sirka šířka papíru v bodech
 */
class DekoderEscPos(private val sirka: Int) {
    /** Vytištěné řádky bodů; každý má [sirka] prvků, `true` = černá. */
    val radky = mutableListOf<BooleanArray>()

    /** Řádky textu ukončené `LF`. */
    val texty = mutableListOf<String>()

    /** Jména provedených příkazů v pořadí. */
    val prikazy = mutableListOf<String>()

    /** Počet vytištěných řádků bodů a textů v okamžiku každého `ESC @`. */
    val resety = mutableListOf<Pair<Int, Int>>()

    /** Porušení protokolu: neznámý příkaz, rastr při neprázdném bufferu, přetečení šířky. */
    val chyby = mutableListOf<String>()

    /** Data skončila uprostřed příkazu. */
    var utrzeno = false
        private set

    val textVBufferu: String get() = text.toString()

    private val text = StringBuilder()
    private var pruh: Array<BooleanArray>? = null
    private var radkovani = VYCHOZI_RADKOVANI

    private lateinit var data: ByteArray
    private var i = 0

    private class Konec : Exception()

    private fun bajt(): Int {
        if (i >= data.size) throw Konec()
        return data[i++].toInt() and 0xFF
    }

    private fun slovo(): Int = bajt() + 256 * bajt()

    fun dekoduj(vstup: ByteArray): DekoderEscPos {
        data = vstup
        i = 0
        try {
            while (i < data.size) krok()
        } catch (@Suppress("SwallowedException") e: Konec) {
            utrzeno = true
        }
        return this
    }

    private fun krok() {
        when (val b = bajt()) {
            0x00 -> Unit

            0x0A -> tiskniBuffer(radkovani)

            0x1B -> esc(bajt())

            0x1D -> gs(bajt())

            in 0x20..0x7E -> {
                if (pruh != null) chyby += "text v bufferu s obrazem"
                text.append(b.toChar())
            }

            else -> chyby += "bajt $b"
        }
    }

    private fun esc(b: Int) {
        val znak = b.toChar()
        prikazy += "ESC $znak"
        when (znak) {
            '@' -> {
                text.clear()
                pruh = null
                radkovani = VYCHOZI_RADKOVANI
                resety += radky.size to texty.size
            }

            '2' -> radkovani = VYCHOZI_RADKOVANI

            '3' -> radkovani = bajt()

            'J' -> tiskniBuffer(bajt())

            'd' -> {
                val n = bajt()
                tiskniBuffer(n * radkovani)
            }

            '*' -> sloupce(bajt())

            else -> chyby += "ESC $b"
        }
    }

    private fun sloupce(mode: Int) {
        val bajtu = when (mode) {
            0, 1 -> 1
            32, 33 -> 3
            else -> 0.also { chyby += "ESC * $mode" }
        }
        val n = slovo()
        if (n > sirka) chyby += "ESC * šířka $n"
        // 8bodové režimy mají svisle třetinovou hustotu: jeden bod je vysoký tři body hlavy
        val vyskaBodu = if (bajtu == 1) 3 else 1
        val obraz = Array(8 * bajtu * vyskaBodu) { BooleanArray(sirka) }
        for (x in 0 until n) {
            for (k in 0 until bajtu) {
                val b = bajt()
                for (bit in 0 until 8) {
                    val cerny = (b shr (7 - bit)) and 1 == 1
                    if (x < sirka) repeat(vyskaBodu) { obraz[(8 * k + bit) * vyskaBodu + it][x] = cerny }
                }
            }
        }
        if (text.isNotEmpty() || pruh != null) chyby += "ESC * při neprázdném bufferu"
        pruh = obraz
    }

    private fun gs(b: Int) {
        if (b != 'v'.code) {
            chyby += "GS $b"
            return
        }
        if (bajt() != '0'.code) chyby += "GS v bez 0"
        prikazy += "GS v 0"
        if (bajt() != 0) chyby += "GS v 0 mode"
        val naRadek = slovo()
        val vyska = slovo()
        // podle popisu příkazu se rastr tiskne jen s prázdným bufferem
        if (text.isNotEmpty() || pruh != null) chyby += "GS v 0 při neprázdném bufferu"
        if (naRadek * 8 > sirka) chyby += "GS v 0 šířka $naRadek"
        repeat(vyska) {
            val radek = BooleanArray(sirka)
            for (x in 0 until naRadek) {
                val d = bajt()
                for (bit in 0 until 8) if (8 * x + bit < sirka) radek[8 * x + bit] = (d shr (7 - bit)) and 1 == 1
            }
            radky += radek
        }
    }

    /** Vytiskne buffer a posune papír o [posuv] bodů, nejméně o výšku obrazu. */
    private fun tiskniBuffer(posuv: Int) {
        val obraz = pruh
        if (obraz != null) {
            radky += obraz
            repeat(posuv - obraz.size) { radky += BooleanArray(sirka) }
        } else if (text.isNotEmpty()) {
            texty += text.toString()
        } else {
            repeat(posuv) { radky += BooleanArray(sirka) }
        }
        text.clear()
        pruh = null
    }

    private companion object {
        const val VYCHOZI_RADKOVANI = 30
    }
}

/** Řádky jako text (`#` = černá) pro čitelné porovnání. */
fun List<BooleanArray>.obraz(): List<String> = map { r -> r.joinToString("") { if (it) "#" else "." } }

/** Nárůst pole po blocích bez kvadratického kopírování; [zapisu] = počet zápisů. */
class SberBajtu : PripojeniTisku {
    private var pole = ByteArray(1024)
    var delka = 0
        private set
    var zapisu = 0
        private set
    val data: ByteArray get() = pole.copyOf(delka)

    override suspend fun zapis(blok: ByteArray) {
        if (delka + blok.size > pole.size) pole = pole.copyOf(2 * (delka + blok.size))
        blok.copyInto(pole, delka)
        delka += blok.size
        zapisu++
    }

    override suspend fun zavri() = Unit
}
