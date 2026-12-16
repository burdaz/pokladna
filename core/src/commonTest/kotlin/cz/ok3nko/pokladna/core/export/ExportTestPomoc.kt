package cz.ok3nko.pokladna.core.export

import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

// Pomůcky testů exportu (docs/35 kap. 12): sběr bajtů z CilExportu a referenční parser CSV (RFC 4180 s „;“).

/** Cíl exportu do paměti; [selze] simuluje chybu zápisu, [zapisu] = počet volání. */
internal class SbirkaCile(var selze: Boolean = false) : CilExportu {
    private val casti = mutableListOf<ByteArray>()
    var zapisu = 0
        private set

    override fun zapis(bajty: ByteArray, od: Int, delka: Int) {
        zapisu++
        check(!selze) { "cíl selhal" }
        casti += bajty.copyOfRange(od, od + delka)
    }

    val bajty: ByteArray get() = casti.fold(ByteArray(0)) { a, b -> a + b }
    val text: String get() = bajty.decodeToString()
}

/** Naparsovaný soubor: hlavička a řádky; `null` = prázdné pole bez uvozovek, `""` = prázdný text v uvozovkách. */
internal class TabulkaCsv(val hlavicka: List<String>, val radky: List<Map<String, String?>>) {
    fun typ(typ: String) = radky.filter { it["typ_radku"] == typ }
}

/** Naparsuje obsah souboru (BOM se odstraní); chyba formátu = selhání testu. */
@Suppress("CyclomaticComplexMethod") // stavový automat parseru
internal fun parsujCsv(bajty: ByteArray): TabulkaCsv {
    assertTrue(bajty.size >= 3 && bajty[0] == 0xEF.toByte() && bajty[1] == 0xBB.toByte() && bajty[2] == 0xBF.toByte())
    val text = bajty.decodeToString(3, bajty.size)
    val radky = mutableListOf<List<String?>>()
    var pole = mutableListOf<String?>()
    val sb = StringBuilder()
    var uvozeno = false
    var vUvozovkach = false
    var i = 0
    fun konecPole() {
        pole += if (uvozeno || sb.isNotEmpty()) sb.toString() else null
        sb.clear()
        uvozeno = false
    }
    while (i < text.length) {
        val c = text[i]
        when {
            vUvozovkach && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                sb.append('"')
                i++
            }

            vUvozovkach && c == '"' -> vUvozovkach = false

            vUvozovkach -> sb.append(c)

            c == '"' -> {
                assertTrue(sb.isEmpty() && !uvozeno, "uvozovka uprostřed pole")
                vUvozovkach = true
                uvozeno = true
            }

            c == ';' -> konecPole()

            c == '\r' -> {
                assertEquals('\n', text[i + 1], "řádek musí končit CRLF")
                konecPole()
                radky += pole
                pole = mutableListOf()
                i++
            }

            else -> {
                assertTrue(c != '\n', "samotný LF mimo uvozovky")
                sb.append(c)
            }
        }
        i++
    }
    assertTrue(!vUvozovkach && pole.isEmpty() && sb.isEmpty(), "soubor musí končit CRLF")
    val hlavicka = radky.first().map { assertIs<String>(it) }
    return TabulkaCsv(
        hlavicka,
        radky.drop(1).map { r ->
            assertEquals(hlavicka.size, r.size, "počet sloupců řádku")
            hlavicka.zip(r).toMap()
        },
    )
}
