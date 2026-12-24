package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.eet.crypto.Sha256

/**
 * Formát a pravidla stavu trezoru v1 – společné pro Android (soubor `noBackupFilesDir/trezor/stav-*.v1`) i iOS
 * (položka Keychainu `stav`; docs/32 kap. 3.3, docs/52 Q2 B). ASCII, `\n`, nejvýš [MAX_BAJTU]:
 * ```
 * POKLADNA-TREZOR 1
 * prostredi=PRODUKCE
 * r=<rok>;<z>;<posledni>;<poradi>     (0–27 řádků; poradi = pořadí prvního zápisu)
 * c=<casFs s>                          (0–1 řádek)
 * sha256=<hex SHA-256 všech předchozích bajtů>
 * ```
 * Součet chrání proti poškození, ne proti útočníkovi (docs/32 kap. 10, H-T1). Bez I/O a bez JVM API: SHA-256
 * přes [Sha256] z `eet`, ASCII bez `Charsets` (obsah je ověřeně ASCII, UTF-8 je pro něj totožné). Bajty hlídají
 * zlaté vzorky z původní implementace Androidu (`FormatTrezoruTest`).
 */
internal object FormatTrezoru {
    const val MAX_BAJTU = 16 * 1024
    const val HLAVICKA = "POKLADNA-TREZOR 1"

    class Polozka(val rok: Int, val z: Int, val posledni: Long, val poradi: Long) {
        fun s(novePosledni: Long) = Polozka(rok, z, novePosledni, poradi)
    }

    /** Obsah platného stavu; neměnný. */
    class Obsah(val polozky: List<Polozka>, val casFs: Long?) {
        /** Monotónní maximum času FS; `null` = beze změny. */
        fun sCasem(cas: Long): Obsah? = if (casFs != null && cas <= casFs) null else Obsah(polozky, cas)

        /**
         * Přidá nebo zvýší `(rok, Z)`, nikdy nesníží (`null` = beze změny); při překročení stropu vyklízí podle roku
         * (docs/25 kap. 2.2): roky < rok − 1 (nejstarší), budoucí > rok (nejvzdálenější), pak rok − 1; rok zapisované
         * položky nikdy. V rámci roku odpadne dříve založená ([Polozka.poradi]). Nelze-li vyklidit, `null`.
         */
        fun sPolozkou(s: StavRady): Obsah? {
            val stara = polozky.firstOrNull { it.rok == s.rok && it.z == s.z }
            return when {
                stara == null -> pridana(s)
                s.posledni <= stara.posledni -> null
                else -> Obsah(polozky.map { if (it === stara) stara.s(s.posledni) else it }, casFs)
            }
        }

        /** Stavy řady v pořadí prvního zápisu (smlouva `stavyRady`). */
        fun stavy(): List<StavRady> = polozky.sortedBy { it.poradi }.map { StavRady(it.rok, it.z, it.posledni) }

        private fun pridana(s: StavRady): Obsah? {
            val poradi = (polozky.maxOfOrNull { it.poradi } ?: 0L) + 1
            val l = (polozky + Polozka(s.rok, s.z, s.posledni, poradi)).toMutableList()
            while (l.size > ZarizeniTrezor.MAX_STAVU_RADY) {
                l.remove(kVykliditi(l, s.rok) ?: return null)
            }
            return Obsah(l, casFs)
        }

        private fun kVykliditi(l: List<Polozka>, rok: Int): Polozka? =
            l.filter { it.rok < rok - 1 }.minWithOrNull(compareBy({ it.rok }, { it.poradi }))
                ?: l.filter { it.rok > rok }
                    .maxWithOrNull(compareBy<Polozka> { it.rok }.thenByDescending { it.poradi })
                ?: l.filter { it.rok == rok - 1 }.minByOrNull { it.poradi }

        companion object {
            val PRAZDNY = Obsah(emptyList(), null)
        }
    }

    fun serializuj(prostredi: EetEnvironment, o: Obsah): ByteArray {
        val telo = buildString {
            append(HLAVICKA).append('\n')
            append("prostredi=").append(prostredi.name).append('\n')
            for (p in o.polozky) {
                append("r=").append(p.rok).append(';').append(p.z).append(';').append(p.posledni).append(';')
                    .append(p.poradi).append('\n')
            }
            o.casFs?.let { append("c=").append(it).append('\n') }
        }.encodeToByteArray()
        val soucet = hex(Sha256.digest(telo))
        return telo + "sha256=$soucet\n".encodeToByteArray()
    }

    /** Platný obsah pro [prostredi], jinak `null` (vadný). Délku nad [MAX_BAJTU] odmítá volající před čtením. */
    @Suppress("ReturnCount", "CyclomaticComplexMethod") // validace formátu řádek po řádku
    fun rozloz(bajty: ByteArray, prostredi: EetEnvironment): Obsah? {
        if (bajty.any { it < 0 || it == '\r'.code.toByte() }) return null // jen ASCII, jen \n
        val text = bajty.decodeToString() // ověřeně ASCII: UTF-8 = ASCII
        if (!text.endsWith("\n")) return null
        val radky = text.dropLast(1).split('\n')
        if (radky.size < MIN_RADKU) return null // hlavička, prostředí, součet
        val soucet = radky.last()
        if (!soucet.startsWith("sha256=")) return null
        val hex = soucet.removePrefix("sha256=")
        if (hex.length != DELKA_SHA256_HEX || !hex.all { it in '0'..'9' || it in 'a'..'f' }) return null
        val telo = bajty.copyOf(bajty.size - soucet.length - 1)
        if (hex != hex(Sha256.digest(telo))) return null
        if (radky[0] != HLAVICKA || radky[1] != "prostredi=${prostredi.name}") return null
        val polozky = mutableListOf<Polozka>()
        var cas: Long? = null
        for (r in radky.subList(2, radky.size - 1)) {
            when {
                r.startsWith("r=") && cas == null -> polozky += polozka(r.removePrefix("r=")) ?: return null
                r.startsWith("c=") && cas == null -> cas = casFs(r.removePrefix("c=")) ?: return null
                else -> return null
            }
        }
        if (polozky.size > ZarizeniTrezor.MAX_STAVU_RADY) return null
        if (polozky.map { it.rok to it.z }.toSet().size != polozky.size) return null
        return Obsah(polozky, cas)
    }

    @Suppress("ReturnCount") // každé pole se validuje samostatně
    private fun polozka(r: String): Polozka? {
        val d = r.split(';')
        if (d.size != POLOZEK_NA_RADEK) return null
        val rok = cislo(d[0]) ?: return null
        val z = cislo(d[1]) ?: return null
        val posledni = cislo(d[2]) ?: return null
        val poradi = cislo(d[3]) ?: return null
        val platne = rok in ROK_MIN..ROK_MAX && z in Z_MIN..Z_MAX && posledni in 1..MAX_POSLEDNI
        if (!platne || poradi < 1) return null
        return Polozka(rok.toInt(), z.toInt(), posledni, poradi)
    }

    private fun casFs(c: String): Long? = cislo(c)?.takeIf { casPlatny(it) }

    /**
     * Čas FS v rozsahu roků 2026–2099 podle pražského času, jen na `Long` (bez `PragueTime.rok`, jehož `Int`
     * přetéká): 1. 1. 2026 00:00 SEČ (= 31. 12. 2025 23:00 UTC) včetně až 1. 1. 2100 00:00 SEČ (mimo).
     */
    fun casPlatny(c: Long): Boolean = c in CAS_MIN until CAS_MAX_MIMO

    private const val CAS_MIN = 1_767_222_000L
    private const val CAS_MAX_MIMO = 4_102_441_200L

    /** Jen číslice (bez znaménka, mezer a úvodní nuly kromě `0`), nejvýš 18 míst. */
    private fun cislo(s: String): Long? {
        val platne = s.isNotEmpty() && s.length <= MAX_MIST && s.all { it in '0'..'9' }
        return if (platne && (s.length == 1 || s[0] != '0')) s.toLong() else null
    }

    /** Malá hex bez `String.format` (nezávisí na locale). */
    private fun hex(b: ByteArray): String {
        val znaky = CharArray(b.size * 2)
        for (i in b.indices) {
            val v = b[i].toInt() and BAJT
            znaky[i * 2] = HEX[v ushr NIBBLE]
            znaky[i * 2 + 1] = HEX[v and NIBBLE_MASKA]
        }
        return znaky.concatToString()
    }

    private const val HEX = "0123456789abcdef"
    private const val BAJT = 0xFF
    private const val NIBBLE = 4
    private const val NIBBLE_MASKA = 0x0F
    private const val DELKA_SHA256_HEX = 64
    private const val POLOZEK_NA_RADEK = 4

    const val ROK_MIN = 2026L
    const val ROK_MAX = 2099L
    private const val MIN_RADKU = 3
    private const val Z_MIN = 1L
    private const val Z_MAX = 9L
    private const val MAX_POSLEDNI = 9_999_999L
    private const val MAX_MIST = 18
}
