package cz.ok3nko.pokladna.core.uctenka

/**
 * Převod obrázku v odstínech šedi na 1bitové logo účtenky (docs/51 kap. 7.3). Čistá funkce bez platformního kódu:
 * platforma dodá už zmenšený 8bitový jas ([cilovaVelikost] dá rozměry), tady se jen určí práh (Otsu posunutý o
 * „Tmavost“) a bity se zabalí. Bez rozptylování (Q6 A): jen práh.
 */
object PrevodLoga {
    const val MIN_TMAVOST = -50
    const val MAX_TMAVOST = 50

    /** Podíl černých bodů, nad nímž editor varuje „logo je téměř celé černé“ (uložit ale jde). */
    const val PRAH_PRILIS_CERNE = 0.9

    private const val BAJT = 0xFF
    private const val UROVNI = 256
    private const val STRED_JASU = 128

    /** Rozpětí jasu (max − min) pod ním se obrázek bere jako jednobarevný. */
    private const val MIN_ROZPETI = 32
    private const val POLOVINA = 2
    private const val BITU = 8

    /**
     * Rozměry loga po zmenšení (nebo zvětšení) obrázku [sirka] × [vyska] do rámečku
     * [LogoUctenky.MAX_SIRKA] × [LogoUctenky.MAX_VYSKA] se zachováním poměru stran, každá strana nejméně
     * [LogoUctenky.MIN]. Vrací (šířka, výška).
     */
    fun cilovaVelikost(sirka: Int, vyska: Int): Pair<Int, Int> {
        require(sirka > 0 && vyska > 0) { "Rozměry obrázku musí být kladné" }
        val s = sirka.toLong()
        val v = vyska.toLong()
        val cilSirka: Long
        val cilVyska: Long
        if (s * LogoUctenky.MAX_VYSKA >= v * LogoUctenky.MAX_SIRKA) {
            // omezuje šířka
            cilSirka = LogoUctenky.MAX_SIRKA.toLong()
            cilVyska = (v * LogoUctenky.MAX_SIRKA + s / POLOVINA) / s
        } else {
            cilVyska = LogoUctenky.MAX_VYSKA.toLong()
            cilSirka = (s * LogoUctenky.MAX_VYSKA + v / POLOVINA) / v
        }
        return cilSirka.coerceIn(LogoUctenky.MIN.toLong(), LogoUctenky.MAX_SIRKA.toLong()).toInt() to
            cilVyska.coerceIn(LogoUctenky.MIN.toLong(), LogoUctenky.MAX_VYSKA.toLong()).toInt()
    }

    /**
     * Logo z [jas] ([sirka] × [vyska], řádek po řádku, 0 = černá, 255 = bílá), už zmenšeného na cíl. Bod je černý, když
     * jeho jas ≤ prahu; práh je Otsu (střed plochy se stejnou odchylkou mezi třídami) posunutý o [tmavost]
     * (−50..+50, mimo rozsah se ořízne; kladná = tmavší = víc černé). Jednobarevný obrázek se posunem neovlivní:
     * jas pod 128 je celé černé, jinak celé prázdné.
     *
     * @throws IllegalArgumentException rozměry mimo meze loga nebo [jas] s jinou délkou než `sirka × vyska`
     */
    fun preved(jas: ByteArray, sirka: Int, vyska: Int, tmavost: Int = 0): LogoUctenky {
        require(sirka in LogoUctenky.MIN..LogoUctenky.MAX_SIRKA && vyska in LogoUctenky.MIN..LogoUctenky.MAX_VYSKA) {
            "Rozměry loga mimo meze"
        }
        require(jas.size == sirka * vyska) { "Délka jasu neodpovídá rozměrům" }
        val prah = prah(jas, tmavost.coerceIn(MIN_TMAVOST, MAX_TMAVOST))
        val naRadek = LogoUctenky.bajtuNaRadek(sirka)
        val bity = ByteArray(naRadek * vyska)
        for (y in 0 until vyska) {
            for (x in 0 until sirka) {
                if ((jas[y * sirka + x].toInt() and BAJT) <= prah) {
                    val i = y * naRadek + x / BITU
                    bity[i] = (bity[i].toInt() or (1 shl (BITU - 1 - x % BITU))).toByte()
                }
            }
        }
        return requireNotNull(LogoUctenky.z(sirka, vyska, bity)) { "Převod dal neplatné logo" }
    }

    /** Podíl černých bodů 0.0–1.0. */
    fun podilCerne(logo: LogoUctenky): Double {
        val cerne = logo.data().sumOf { (it.toInt() and BAJT).countOneBits() }
        return cerne.toDouble() / (logo.sirka.toLong() * logo.vyska)
    }

    /** Logo bez jediného černého bodu (prázdný nebo celý světlý obrázek). */
    fun jePrazdne(logo: LogoUctenky): Boolean = logo.data().all { it.toInt() == 0 }

    /** Logo je z více než [PRAH_PRILIS_CERNE] černé. */
    fun jePrilisCerne(logo: LogoUctenky): Boolean = podilCerne(logo) > PRAH_PRILIS_CERNE

    /** Největší jas, který se ještě kreslí černě. Může být mimo 0–255 (nic, resp. vše černé). */
    private fun prah(jas: ByteArray, tmavost: Int): Int {
        val histogram = LongArray(UROVNI)
        for (b in jas) histogram[b.toInt() and BAJT]++
        val nejtmavsi = histogram.indexOfFirst { it > 0 }
        val nejsvetlejsi = histogram.indexOfLast { it > 0 }
        if (nejsvetlejsi - nejtmavsi < MIN_ROZPETI) {
            // jednobarevný nebo téměř (šum 250–255): Otsu by šum rozdělil na tečky, posun by z prázdného udělal černé
            return if ((nejtmavsi + nejsvetlejsi) / POLOVINA < STRED_JASU) UROVNI else -1
        }
        return otsu(histogram, jas.size.toLong()) + tmavost
    }

    /** Otsu: práh s největší rozptylem mezi třídami; při shodě (mezera v histogramu) střed plochy. */
    private fun otsu(histogram: LongArray, celkem: Long): Int {
        var soucet = 0.0
        for (i in 0 until UROVNI) soucet += i * histogram[i].toDouble()
        var vahaTmave = 0L
        var soucetTmave = 0.0
        var nejlepsi = -1.0
        var prvni = 0
        var posledni = 0
        for (t in 0 until UROVNI) {
            vahaTmave += histogram[t]
            soucetTmave += t * histogram[t].toDouble()
            val vahaSvetle = celkem - vahaTmave
            if (vahaTmave == 0L || vahaSvetle == 0L) continue
            val rozdil = soucetTmave / vahaTmave - (soucet - soucetTmave) / vahaSvetle
            val mezi = vahaTmave.toDouble() * vahaSvetle * rozdil * rozdil
            if (mezi > nejlepsi) {
                nejlepsi = mezi
                prvni = t
                posledni = t
            } else if (mezi == nejlepsi) {
                posledni = t
            }
        }
        return (prvni + posledni) / POLOVINA
    }
}
