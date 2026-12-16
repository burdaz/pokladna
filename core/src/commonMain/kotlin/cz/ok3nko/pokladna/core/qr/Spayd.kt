package cz.ok3nko.pokladna.core.qr

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.konfigurace.Iban
import cz.ok3nko.pokladna.core.model.Halere

/**
 * Platba pro QR (docs/34 kap. 4.1). [prostredi] je vždy z DB (`PokladnaCore.prostredi`), nikdy z typu buildu (U19).
 * [okamzita] přidá `PT:IP` (okamžitá platba, specifikace ČBA v1.2; pokud to banka umí). Výchozí zapnuto.
 * [toString] neobsahuje IBAN ani zprávu (U16).
 */
class PlatbaQr(
    val iban: Iban,
    val castka: Halere,
    val vs: String,
    val zprava: String?,
    val prostredi: EetEnvironment,
    val okamzita: Boolean = true,
) {
    override fun toString() = "PlatbaQr(…)"
}

sealed interface VysledekSpayd {
    /** [text] obsahuje IBAN, proto ho [toString] neukazuje. */
    class Ok(val text: String) : VysledekSpayd {
        override fun toString() = "VysledekSpayd.Ok(…)"
    }

    data class Chyba(val chyba: ChybaSpayd) : VysledekSpayd
}

enum class ChybaSpayd {
    CASTKA_NEKLADNA,
    CASTKA_NAD_LIMIT,
    VS_FORMAT,

    /** Obranná kontrola: výstup mimo alfanumerickou sadu QR nebo hodnota s `*` či `%` (nemá nastat). */
    VYSTUP_NEPLATNY,
}

/** SPAYD 1.0 pro českou QR platbu (docs/34 kap. 4); bez RN a CRC32, výstup vždy v alfanumerické sadě QR. */
object Spayd {
    /** 9 999 999,99 Kč; delší částka se nevejde do pole `AM` rozumné délky (U6). */
    const val MAX_CASTKA_HAL = 999_999_999L
    const val MAX_ZPRAVA = 60
    const val PREDPONA_TEST = "TEST"
    private const val DELKA_VS = 10
    private const val HALERU_NA_KORUNU = 100L
    private const val KOMBINUJICI_OD = 0x0300
    private const val KOMBINUJICI_DO = 0x036F
    private const val ZPRAVA_SADA = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ+-./"

    /** Pevná tabulka CZ/SK: první znak řetězce je náhrada všech dalších (malá i velká písmena). */
    private val DIAKRITIKA: Map<Char, Char> = buildMap {
        val skupiny = listOf(
            "AáäÁÄ",
            "CčČ",
            "DďĎ",
            "EéěÉĚ",
            "IíÍ",
            "LĺľĹĽ",
            "NňŇ",
            "OóôöÓÔÖ",
            "RŕřŔŘ",
            "SšŠ",
            "TťŤ",
            "UúůüÚŮÜ",
            "YýÝ",
            "ZžŽ",
        )
        for (s in skupiny) for (c in s) put(c, s[0])
    }

    @Suppress("ReturnCount")
    fun sestav(p: PlatbaQr): VysledekSpayd {
        val h = p.castka.hodnota
        if (h <= 0) return VysledekSpayd.Chyba(ChybaSpayd.CASTKA_NEKLADNA)
        if (h > MAX_CASTKA_HAL) return VysledekSpayd.Chyba(ChybaSpayd.CASTKA_NAD_LIMIT)
        if (p.vs.length != DELKA_VS || !p.vs.all { it in '0'..'9' }) {
            return VysledekSpayd.Chyba(ChybaSpayd.VS_FORMAT)
        }
        // předpona před ořezem na 60 znaků (N1); v PLAYGROUNDU i při prázdné zprávě
        val vstupZpravy = if (p.prostredi == EetEnvironment.PLAYGROUND) "$PREDPONA_TEST ${p.zprava ?: ""}" else p.zprava
        val zprava = normalizujZpravu(vstupZpravy)
        val castka = "${h / HALERU_NA_KORUNU}.${(h % HALERU_NA_KORUNU).toString().padStart(2, '0')}"
        val hodnoty = listOfNotNull(
            "ACC:${p.iban.hodnota}",
            "AM:$castka",
            "CC:CZK",
            if (p.okamzita) "PT:IP" else null,
            zprava?.let { "MSG:$it" },
            "X-VS:${p.vs}",
        )
        if (hodnoty.any { it.drop(it.indexOf(':') + 1).any { c -> c == '*' || c == '%' } }) {
            return VysledekSpayd.Chyba(ChybaSpayd.VYSTUP_NEPLATNY)
        }
        val text = "SPD*1.0*" + hodnoty.joinToString("*")
        if (!text.all { it in QrKoder.ALFANUMERICKE_ZNAKY }) return VysledekSpayd.Chyba(ChybaSpayd.VYSTUP_NEPLATNY)
        return VysledekSpayd.Ok(text)
    }

    /**
     * Zpráva pro příjemce (kap. 4.3 body 2–5): diakritika CZ/SK pevnou tabulkou, velká písmena, povolené znaky
     * `A-Z 0-9 mezera + - . /` (ostatní → mezera), sloučené mezery, ořez okrajů a na [MAX_ZPRAVA] znaků.
     * Kombinující znaky diakritiky (NFD, U+0300–U+036F) se zahodí. Prázdný výsledek → `null`. Idempotentní.
     */
    fun normalizujZpravu(vstup: String?): String? {
        if (vstup == null) return null
        val sb = StringBuilder()
        for (c in vstup) {
            if (c.code in KOMBINUJICI_OD..KOMBINUJICI_DO) continue
            val v = velke(c)
            sb.append(if (v in ZPRAVA_SADA) v else ' ')
        }
        val sloucene = sb.toString().split(' ').filter { it.isNotEmpty() }.joinToString(" ")
        val vysledek = sloucene.take(MAX_ZPRAVA).trim()
        return vysledek.ifEmpty { null }
    }

    private fun velke(c: Char): Char = DIAKRITIKA[c] ?: if (c in 'a'..'z') c - ('a' - 'A') else c
}
