package cz.ok3nko.pokladna.printing

/**
 * Jeden celý příkaz nebo pruh rastru.
 *
 * @property hlavicka počet úvodních bajtů, které se při zrušení musí poslat skutečné (délky příkazu); zbytek smí jít
 * nulami, aby tiskárna příkaz dočetla
 * @property radku řádky rastru (nebo textu), které dávka tiskne; jen pro průběh
 */
class DavkaTisku(val bajty: ByteArray, val hlavicka: Int, val radku: Int) {
    override fun toString() = "DavkaTisku(bajtu=${bajty.size}, radku=$radku)"
}

/**
 * Jen standardní příkazy ESC/POS (docs/47 kap. 6.2); žádné kódové stránky ani logika pro konkrétní model.
 * Rastr se generuje líně po pruzích, celá účtenka se v paměti nedrží.
 */
object EscPos {
    /** Pruh `GS v 0` (K2: přerušení ztratí nejvýš pruh). */
    const val PRUH_GS = 24
    private const val PRUH_HVEZDICKA = 24

    /** Bod `ESC * 1` je vysoký tři body hlavy (svisle asi 60 dpi), vodorovně má plnou hustotu. */
    private const val VYSKA_BODU_8 = 3
    private const val BITU = 8
    private const val POSUV_MAX = 255
    private const val HLAVICKA_GS = 8
    private const val HLAVICKA_HVEZDICKA = 5
    private const val ESC = 0x1B
    private const val GS = 0x1D
    private const val LF = 0x0A
    private const val DLE = 0x10
    private const val EOT = 0x04
    private const val ENQ = 0x05
    private const val DC4 = 0x14
    private const val MODE_24 = 33
    private const val MODE_8 = 1
    private const val PRVNI_ASCII = 0x20
    private const val POSLEDNI_ASCII = 0x7E
    private const val RADKY_NA_KONCI = 4

    private fun prikaz(vararg b: Int) = ByteArray(b.size) { b[it].toByte() }

    private fun cely(bajty: ByteArray, radku: Int = 0) = DavkaTisku(bajty, bajty.size, radku)

    /** `ESC @` – reset tiskárny. */
    fun init(): DavkaTisku = cely(prikaz(ESC, '@'.code))

    /**
     * Nulová výplň po přerušeném rastru (NUL mimo rastr tiskárna ignoruje). Vždy pro nejširší pruh, protože šířka
     * v profilu se od přerušení mohla změnit; bajt navíc je pro `yH`, když se spojení utrhlo těsně před ním.
     */
    fun vypln(): DavkaTisku =
        DavkaTisku(ByteArray(PRUH_GS * ProfilTiskarny.SIRKA_MAX / BITU + 1), hlavicka = 0, radku = 0)

    /**
     * `DLE EOT 1` – stavový dotaz na konci úlohy (docs/47 kap. 13.4). Zapisuje ho jen `CekaniNaKonec`, ne `Odesilac`
     * a ne data rastru: ta jsou zbavená real-time sekvencí, takže na úlohu připadá vždy jediný dotaz.
     */
    fun dotazStavu(): ByteArray = prikaz(DLE, EOT, 1)

    /** `ESC d 4` – posun papíru na konci. */
    fun konec(): DavkaTisku = cely(prikaz(ESC, 'd'.code, RADKY_NA_KONCI))

    /** `ESC J n` pro [radku] prázdných řádků (po 255). */
    fun posuv(radku: Int): Sequence<DavkaTisku> = sequence {
        var zbyva = radku
        while (zbyva > 0) {
            val n = minOf(zbyva, POSUV_MAX)
            yield(cely(prikaz(ESC, 'J'.code, n), n))
            zbyva -= n
        }
    }

    /** Text v ASCII 0x20–0x7E a `LF`; ostatní znaky `?`. */
    fun textAscii(s: String): ByteArray = ByteArray(s.length) {
        val c = s[it]
        if (c.code in PRVNI_ASCII..POSLEDNI_ASCII || c == '\n') c.code.toByte() else '?'.code.toByte()
    }

    /** Řádky textového režimu: jedna dávka na řádek. */
    fun text(radky: List<String>): Sequence<DavkaTisku> =
        radky.asSequence().map { DavkaTisku(textAscii(it) + LF.toByte(), hlavicka = 0, radku = 1) }

    /**
     * Rastr po pruzích. S [preskakovat] se zcela bílé řádky posouvají přes `ESC J` (u `ESC *` po celých pruzích).
     */
    fun rastr(plan: PlanRastru, sirkaBodu: Int, prikaz: PrikazRastru, preskakovat: Boolean): Sequence<DavkaTisku> =
        when (prikaz) {
            PrikazRastru.GS_V_0 -> gs(plan, sirkaBodu, preskakovat)
            PrikazRastru.ESC_HVEZDICKA_24 -> hvezdicka(plan, sirkaBodu, 1, preskakovat)
            PrikazRastru.ESC_HVEZDICKA_8 -> hvezdicka(plan, sirkaBodu, VYSKA_BODU_8, preskakovat)
        }

    private fun pruh(plan: PlanRastru, sirkaBodu: Int, y: Int, h: Int): ByteArray {
        val bity = plan.pruh(y, h)
        require(bity.size == sirkaBodu / BITU * h) { "Pruh nemá očekávanou velikost" }
        return bity
    }

    private fun gs(plan: PlanRastru, sirkaBodu: Int, preskakovat: Boolean): Sequence<DavkaTisku> = sequence {
        val naRadek = sirkaBodu / BITU
        var y = 0
        var prazdnych = 0
        while (y < plan.vyska) {
            val h = minOf(PRUH_GS, plan.vyska - y)
            val bity = pruh(plan, sirkaBodu, y, h)
            if (!preskakovat) {
                yield(rastrGs(bity, naRadek, 0, h))
            } else {
                var od = 0
                while (od < h) {
                    val prazdny = jePrazdny(bity, od, naRadek)
                    var konec = od + 1
                    while (konec < h && jePrazdny(bity, konec, naRadek) == prazdny) konec++
                    if (prazdny) {
                        prazdnych += konec - od
                    } else {
                        yieldAll(posuv(prazdnych))
                        prazdnych = 0
                        yield(rastrGs(bity, naRadek, od, konec - od))
                    }
                    od = konec
                }
            }
            y += h
        }
        yieldAll(posuv(prazdnych))
    }

    private fun rastrGs(bity: ByteArray, naRadek: Int, od: Int, h: Int): DavkaTisku {
        val data = ByteArray(HLAVICKA_GS + naRadek * h)
        prikaz(GS, 'v'.code, '0'.code, 0, naRadek and 0xFF, naRadek shr BITU, h and 0xFF, h shr BITU)
            .copyInto(data)
        bity.copyInto(data, HLAVICKA_GS, od * naRadek, (od + h) * naRadek)
        rozbijRealTime(data, HLAVICKA_GS, data.size)
        return DavkaTisku(data, HLAVICKA_GS, h)
    }

    /**
     * V datech obrázku nahradí `0x10` před `0x04`, `0x05` a `0x14` nulou: tiskárna by sekvenci `DLE EOT`, `DLE ENQ` a
     * `DLE DC4` provedla i uprostřed dat (stavový bajt navíc, vypnutí, pulz zásuvky, smazání bufferu). Výtisk se
     * změní nejvýš o jeden bod na sekvenci. Nová sekvence vzniknout nemůže: `0x00` žádná není a následující bajt se
     * nemění.
     */
    private fun rozbijRealTime(data: ByteArray, od: Int, konec: Int) {
        for (i in od until konec - 1) {
            if (data[i] == DLE.toByte()) {
                val dalsi = data[i + 1].toInt() and 0xFF
                if (dalsi == EOT || dalsi == ENQ || dalsi == DC4) data[i] = 0
            }
        }
    }

    private fun jePrazdny(bity: ByteArray, radek: Int, naRadek: Int): Boolean =
        (radek * naRadek until (radek + 1) * naRadek).all { bity[it] == 0.toByte() }

    /** [vyskaBodu] = kolik řádků rastru pokryje jeden tištěný bod; pruh má vždy 24 řádků. */
    private fun hvezdicka(plan: PlanRastru, sirkaBodu: Int, vyskaBodu: Int, preskakovat: Boolean) = sequence {
        yield(cely(prikaz(ESC, '3'.code, PRUH_HVEZDICKA)))
        var y = 0
        var prazdnych = 0
        while (y < plan.vyska) {
            val h = minOf(PRUH_HVEZDICKA, plan.vyska - y)
            val bity = pruh(plan, sirkaBodu, y, h)
            if (preskakovat && bity.all { it == 0.toByte() }) {
                prazdnych += h
            } else {
                yieldAll(posuv(prazdnych))
                prazdnych = 0
                yield(sloupce(bity, sirkaBodu, vyskaBodu, h))
            }
            y += h
        }
        yieldAll(posuv(prazdnych))
        yield(cely(prikaz(ESC, '2'.code)))
    }

    /**
     * Sloupcová data `ESC *` (bajt = 8 bodů pod sebou, MSB nahoře); kratší poslední pruh se doplní bílou. Je-li bod
     * vyšší než řádek, je černý, když je černý aspoň jeden jeho řádek (tenké čáry se neztratí).
     */
    private fun sloupce(bity: ByteArray, sirkaBodu: Int, vyskaBodu: Int, h: Int): DavkaTisku {
        val naRadek = sirkaBodu / BITU
        val naSloupec = PRUH_HVEZDICKA / vyskaBodu / BITU
        val data = ByteArray(HLAVICKA_HVEZDICKA + sirkaBodu * naSloupec + 1)
        val mode = if (vyskaBodu == 1) MODE_24 else MODE_8
        prikaz(ESC, '*'.code, mode, sirkaBodu and 0xFF, sirkaBodu shr BITU).copyInto(data)
        for (y in 0 until h) {
            for (x in 0 until sirkaBodu) {
                if (bity[y * naRadek + x / BITU].toInt() and (0x80 shr (x % BITU)) != 0) {
                    val bod = y / vyskaBodu
                    val i = HLAVICKA_HVEZDICKA + x * naSloupec + bod / BITU
                    data[i] = (data[i].toInt() or (0x80 shr (bod % BITU))).toByte()
                }
            }
        }
        data[data.lastIndex] = LF.toByte()
        rozbijRealTime(data, HLAVICKA_HVEZDICKA, data.size)
        return DavkaTisku(data, HLAVICKA_HVEZDICKA, h)
    }
}
