package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.platform.StavRady

/** Limity a názvy formátu zálohy v1 (docs/41 kap. 2.3); součást formátu, Z1 je vynucuje. */
internal object LimityZalohy {
    const val NAZEV_MANIFESTU = "manifest.txt"
    const val NAZEV_DB = "pokladna.db"
    const val MAX_MANIFEST = 8 * 1024
    const val MAX_DB = 512L * 1024 * 1024
    const val MAX_ZIP = 64 * 1024 * 1024
    const val MAX_STAVU_TREZORU = 27
    const val VERZE_FORMATU = 1
}

/** Stav trezoru při vytvoření zálohy (kap. 2.2). */
internal enum class TrezorStavZalohy(val kod: String) {
    OK("ok"),
    CHYBI("chybi"),
    NEDOSTUPNY("nedostupny"),
}

/** Manifest není platný (neznámá verze nebo klíč, chybějící, duplicitní nebo neplatná hodnota, limit). */
internal class ManifestNeplatnyException(val duvod: String) : IllegalArgumentException("Neplatný manifest zálohy")

private fun odmitni(duvod: String): Nothing = throw ManifestNeplatnyException(duvod)

/**
 * Manifest zálohy v1 (docs/41 kap. 2.2): ASCII, `\n`, pevné pořadí klíčů. **Neobsahuje** EIČ, IBAN, jméno ani
 * `instalace`. Parser je přísný: neznámá verze nebo klíč, duplicita, chybějící klíč, nevalidní hodnota nebo
 * překročení [LimityZalohy.MAX_MANIFEST] = [ManifestNeplatnyException]. Záloha není proti úmyslné úpravě chráněná.
 */
internal class ManifestZalohy(
    val id: String,
    val vytvoreno: Long,
    val prostredi: String,
    val rezim: String,
    val aplikace: Int,
    val schema: Long,
    val dbBajtu: Long,
    val dbSha256: String,
    val odlozeneDb: Int,
    val trezorStav: TrezorStavZalohy,
    val trezor: List<StavRady>,
) {
    init {
        validuj()
    }

    private fun over(ok: Boolean, duvod: String) {
        if (!ok) odmitni(duvod)
    }

    private fun validuj() {
        over(UUID.matches(id), "id")
        over(vytvoreno >= 0, "vytvoreno")
        over(prostredi == "PLAYGROUND" || prostredi == "PRODUKCE", "prostredi")
        over(rezim == "PLNY" || (rezim == "JEN_OVERENI" && prostredi == "PLAYGROUND"), "rezim")
        over(aplikace >= 0, "aplikace")
        over(schema >= 1, "schema")
        over(dbBajtu in 0..LimityZalohy.MAX_DB, "db_bajtu")
        over(HEX64.matches(dbSha256), "db_sha256")
        over(odlozeneDb >= -1, "odlozene_db")
        over(trezor.size <= LimityZalohy.MAX_STAVU_TREZORU, "trezor")
        over(trezorStav == TrezorStavZalohy.OK || trezor.isEmpty(), "trezor")
        over(trezor.map { it.rok to it.z }.toSet().size == trezor.size, "trezor")
    }

    /** Kanonický zápis; délka ≤ [LimityZalohy.MAX_MANIFEST] (27 řádků trezoru se vejde s velkou rezervou). */
    fun zapis(): ByteArray {
        val text = buildString {
            append("POKLADNA-ZALOHA ").append(LimityZalohy.VERZE_FORMATU).append('\n')
            append("id=").append(id).append('\n')
            append("vytvoreno=").append(vytvoreno).append('\n')
            append("prostredi=").append(prostredi).append('\n')
            append("rezim=").append(rezim).append('\n')
            append("aplikace=").append(aplikace).append('\n')
            append("schema=").append(schema).append('\n')
            append("db_bajtu=").append(dbBajtu).append('\n')
            append("db_sha256=").append(dbSha256).append('\n')
            append("odlozene_db=").append(odlozeneDb).append('\n')
            append("trezor_stav=").append(trezorStav.kod).append('\n')
            for (s in trezor) {
                append("trezor=").append(s.rok).append(';').append(s.z).append(';').append(s.posledni).append('\n')
            }
        }
        val bajty = text.encodeToByteArray()
        check(bajty.size <= LimityZalohy.MAX_MANIFEST) { "Manifest překročil limit" }
        return bajty
    }

    companion object {
        private const val DEL: Byte = 127
        private val UUID = Regex("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")
        private val HEX64 = Regex("[0-9a-f]{64}")
        private val CISLO = Regex("[0-9]{1,18}")
        private val CISLO_ZAPORNE = Regex("-1|[0-9]{1,9}")
        private val STAV = Regex("([0-9]{4});([0-9]);([0-9]{1,7})")
        private val KLICE = listOf(
            "id", "vytvoreno", "prostredi", "rezim", "aplikace", "schema", "db_bajtu", "db_sha256",
            "odlozene_db", "trezor_stav",
        )

        private val HLAVICKA = Regex("^POKLADNA-ZALOHA ([0-9]{1,9})(\n|$)")

        /** Číslo verze formátu z hlavičky `POKLADNA-ZALOHA <n>` (jen prvních 40 bajtů, bez další kontroly); jinak `null`. */
        fun verzeFormatu(bajty: ByteArray): Int? =
            HLAVICKA.find(bajty.take(HLAVICKA_BAJTU).toByteArray().decodeToString())?.groupValues?.get(1)?.toIntOrNull()

        private const val HLAVICKA_BAJTU = 40

        /** Přečte a ověří manifest; chyba = [ManifestNeplatnyException] (důvod je název klíče, ne hodnota). */
        fun parse(bajty: ByteArray): ManifestZalohy {
            val (hodnoty, stavy) = rozloz(radky(bajty))
            return ManifestZalohy(
                id = hodnoty.getValue("id"),
                vytvoreno = cislo(hodnoty.getValue("vytvoreno"), "vytvoreno"),
                prostredi = hodnoty.getValue("prostredi"),
                rezim = hodnoty.getValue("rezim"),
                aplikace = cislo(hodnoty.getValue("aplikace"), "aplikace").let {
                    if (it > Int.MAX_VALUE) odmitni("aplikace")
                    it.toInt()
                },
                schema = cislo(hodnoty.getValue("schema"), "schema"),
                dbBajtu = cislo(hodnoty.getValue("db_bajtu"), "db_bajtu"),
                dbSha256 = hodnoty.getValue("db_sha256"),
                odlozeneDb = hodnoty.getValue("odlozene_db").let {
                    if (!CISLO_ZAPORNE.matches(it)) odmitni("odlozene_db")
                    it.toInt()
                },
                trezorStav = TrezorStavZalohy.entries.firstOrNull { it.kod == hodnoty.getValue("trezor_stav") }
                    ?: odmitni("trezor_stav"),
                trezor = stavy,
            )
        }

        /** Kontrola znaků a limitu; řádky bez koncového `\n`, první řádek je hlavička s verzí formátu. */
        private fun radky(bajty: ByteArray): List<String> {
            if (bajty.size > LimityZalohy.MAX_MANIFEST) odmitni("limit")
            // jen tisknutelné ASCII a \n (bajt ≥ 0x80 je jako Byte záporný)
            val nepovoleny = bajty.any { b -> (b < ' '.code.toByte() && b != '\n'.code.toByte()) || b >= DEL }
            if (nepovoleny) odmitni("znaky")
            val text = bajty.decodeToString()
            if (!text.endsWith("\n")) odmitni("konec")
            return text.dropLast(1).split('\n')
        }

        /** Hodnoty jednotlivých klíčů (bez duplicit, všechny povinné) a stavy trezoru z řádků `trezor=`. */
        private fun rozloz(radky: List<String>): Pair<Map<String, String>, List<StavRady>> {
            if (radky.first() != "POKLADNA-ZALOHA ${LimityZalohy.VERZE_FORMATU}") odmitni("verze")
            val hodnoty = mutableMapOf<String, String>()
            val stavy = mutableListOf<StavRady>()
            for (r in radky.drop(1)) {
                val i = r.indexOf('=')
                if (i <= 0) odmitni("radek")
                val klic = r.substring(0, i)
                val hodnota = r.substring(i + 1)
                when (klic) {
                    "trezor" -> stavy += stav(hodnota)
                    in KLICE -> if (hodnoty.put(klic, hodnota) != null) odmitni("duplicita")
                    else -> odmitni("klic")
                }
            }
            if (!hodnoty.keys.containsAll(KLICE)) odmitni("chybi")
            return hodnoty to stavy
        }

        private fun cislo(s: String, klic: String): Long {
            if (!CISLO.matches(s)) odmitni(klic)
            return s.toLong()
        }

        private fun stav(s: String): StavRady {
            val (rok, z, posledni) = (STAV.matchEntire(s) ?: odmitni("trezor")).destructured
            return try {
                StavRady(rok.toInt(), z.toInt(), posledni.toLong())
            } catch (@Suppress("SwallowedException") e: IllegalArgumentException) {
                odmitni("trezor")
            }
        }
    }
}
