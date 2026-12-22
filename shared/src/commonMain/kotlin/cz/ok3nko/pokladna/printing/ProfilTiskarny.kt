package cz.ok3nko.pokladna.printing

/** Způsob připojení; SPP (klasický Bluetooth) umí jen Android. */
enum class DruhPripojeni { BLE, SPP }

/** Výchozí je rastr; text bez diakritiky jen volbou obsluhy (docs/47 Q10). */
enum class RezimTisku { RASTR, TEXT_BEZ_DIAKRITIKY }

/** Příkaz rastru: `GS v 0` výchozí, `ESC *` 24 a 8 bodů jsou zálohy (docs/47 kap. 6.2). */
enum class PrikazRastru { GS_V_0, ESC_HVEZDICKA_24, ESC_HVEZDICKA_8 }

/** Zjištěný cíl BLE zápisu. */
data class BleCil(val sluzba: String, val charakteristika: String, val sOdezvou: Boolean) {
    override fun toString() = "BleCil(sOdezvou=$sOdezvou)"
}

/** Uložený profil tiskárny (docs/47 kap. 4, 7.3). `toString` bez adresy a názvu. */
data class ProfilTiskarny(
    val verze: Int = VERZE,
    val druh: DruhPripojeni,
    /** Android MAC, iOS UUID. */
    val adresa: String,
    /** BLE: 0 veřejná, 1 náhodná (`getRemoteLeDevice`, API 33+). */
    val typAdresyLe: Int? = null,
    /** Jen pro UI, očištěný ([ocistiNazev]). */
    val nazev: String,
    val sirkaBodu: Int = SIRKA_58,
    val znakuNaRadek: Int = ZNAKU_58,
    val paketB: Int = if (druh == DruhPripojeni.BLE) PAKET_BLE else PAKET_SPP,
    val prodlevaMs: Int = if (druh == DruhPripojeni.BLE) PRODLEVA_BLE else PRODLEVA_SPP,
    val rezim: RezimTisku = RezimTisku.RASTR,
    val prikazRastru: PrikazRastru = PrikazRastru.GS_V_0,
    /** `ESC J` místo prázdných řádků; jednotka posunu se mezi tiskárnami liší, proto výchozí vypnuto. */
    val preskakovatPrazdne: Boolean = false,
    val ble: BleCil? = null,
    /** Obsluha potvrdila zkušební tisk; jen tak se tiskne účtenka. */
    val overeno: Boolean = false,
    /** Poslední úloha mohla skončit uprostřed rastru: další začne nulovou výplní. */
    val mozneRozpracovano: Boolean = false,
    /** Propustnost ze zkušebního tisku v B/s (jen pro UI). */
    val zmerenoBps: Int? = null,
) {
    override fun toString() = "ProfilTiskarny(druh=$druh, rezim=$rezim, overeno=$overeno)"

    companion object {
        const val VERZE = 1
        const val SIRKA_58 = 384
        const val SIRKA_80 = 576
        const val SIRKA_MIN = 256
        const val SIRKA_MAX = 832
        const val ZNAKU_58 = 32
        const val ZNAKU_80 = 48
        const val ZNAKU_MIN = 16
        const val ZNAKU_MAX = 72
        const val PAKET_BLE = 20
        const val PAKET_SPP = 256
        const val PAKET_MIN = 20
        const val PAKET_MAX = 512
        const val PRODLEVA_BLE = 25
        const val PRODLEVA_SPP = 10
        const val PRODLEVA_MAX = 300
    }
}

/** Úložiště profilu (soubor mimo DB, PT2a). */
interface UlozisteTiskarny {
    /** Poškozený, cizí nebo neznámá verze = `null`; nikdy výjimka. */
    suspend fun nacti(): ProfilTiskarny?

    /** Zapíše atomicky; `false` = nepodařilo se. */
    suspend fun uloz(p: ProfilTiskarny): Boolean

    suspend fun zapomen()
}

private const val MAX_NAZEV = 40

/**
 * Název zařízení pro UI a profil: bez řídicích a formátovacích znaků (Cc, Cf vč. bidi), oddělovačů řádků a
 * osamocených surogátů, nejvýš 40 kódových bodů (docs/47 kap. 7.3). Název do logu nikdy nepatří.
 */
fun ocistiNazev(nazev: String): String {
    val sb = StringBuilder()
    var bodu = 0
    var i = 0
    while (i < nazev.length && bodu < MAX_NAZEV) {
        val c = nazev[i]
        val par = c.isHighSurrogate() && i + 1 < nazev.length && nazev[i + 1].isLowSurrogate()
        val delka = if (par) 2 else 1
        val pustit = if (par) !jeFormatovaciNadBmp(c, nazev[i + 1]) else jeViditelny(c)
        if (pustit) {
            sb.append(nazev, i, i + delka)
            bodu++
        }
        i += delka
    }
    return sb.toString().trim()
}

private fun jeViditelny(c: Char): Boolean = when (c.category) {
    CharCategory.CONTROL,
    CharCategory.FORMAT,
    CharCategory.SURROGATE,
    CharCategory.LINE_SEPARATOR,
    CharCategory.PARAGRAPH_SEPARATOR,
    -> false

    else -> true
}

/** Formátovací znaky (Cf) nad BMP; `Char.category` je pro surogáty nepozná. */
@Suppress("MagicNumber") // kódové body Unicode
private fun jeFormatovaciNadBmp(horni: Char, dolni: Char): Boolean {
    val bod = 0x10000 + (horni.code - 0xD800) * 0x400 + (dolni.code - 0xDC00)
    return bod == 0x110BD || bod == 0x110CD || bod in 0x13430..0x1343F || bod in 0x1BCA0..0x1BCA3 ||
        bod in 0x1D173..0x1D17A || bod == 0xE0001 || bod in 0xE0020..0xE007F
}
