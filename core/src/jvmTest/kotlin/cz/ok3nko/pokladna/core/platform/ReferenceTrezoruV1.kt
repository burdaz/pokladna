package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import java.security.MessageDigest

/**
 * **Zmrazená kopie** čisté logiky formátu trezoru v1 z `SouborTrezoru.android.kt` před přesunem do `core/commonMain`
 * (docs/52 Q2 B): `Obsah` (přidání, zvýšení, vyklízení podle roku), `serializuj`, `rozloz`, `casPlatny`. Slouží jako
 * orákulum testů shody (zlaté vzorky, diferenciální test) – **nesmí se měnit**, ani když se změní produkční kód.
 */
@Suppress("ReturnCount", "CyclomaticComplexMethod", "MagicNumber") // doslovná kopie validace formátu
internal object ReferenceTrezoruV1 {
    class Polozka(val rok: Int, val z: Int, val posledni: Long, val poradi: Long) {
        fun s(novePosledni: Long) = Polozka(rok, z, novePosledni, poradi)
    }

    class Obsah(val polozky: List<Polozka>, val casFs: Long?) {
        fun sCasem(cas: Long): Obsah? = if (casFs != null && cas <= casFs) null else Obsah(polozky, cas)

        fun sPolozkou(s: StavRady): Obsah? {
            val stara = polozky.firstOrNull { it.rok == s.rok && it.z == s.z }
            return when {
                stara == null -> pridana(s)
                s.posledni <= stara.posledni -> null
                else -> Obsah(polozky.map { if (it === stara) stara.s(s.posledni) else it }, casFs)
            }
        }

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

    const val MAX_BAJTU = 16 * 1024
    const val HLAVICKA = "POKLADNA-TREZOR 1"

    fun serializuj(prostredi: EetEnvironment, o: Obsah): ByteArray {
        val telo = buildString {
            append(HLAVICKA).append('\n')
            append("prostredi=").append(prostredi.name).append('\n')
            for (p in o.polozky) {
                append("r=").append(p.rok).append(';').append(p.z).append(';').append(p.posledni).append(';')
                    .append(p.poradi).append('\n')
            }
            o.casFs?.let { append("c=").append(it).append('\n') }
        }.toByteArray(Charsets.US_ASCII)
        val soucet = hex(MessageDigest.getInstance("SHA-256").digest(telo))
        return telo + "sha256=$soucet\n".toByteArray(Charsets.US_ASCII)
    }

    fun rozloz(bajty: ByteArray, prostredi: EetEnvironment): Obsah? {
        if (bajty.any { it < 0 || it == '\r'.code.toByte() }) return null
        val text = String(bajty, Charsets.US_ASCII)
        if (!text.endsWith("\n")) return null
        val radky = text.dropLast(1).split('\n')
        if (radky.size < 3) return null
        val soucet = radky.last()
        if (!soucet.startsWith("sha256=")) return null
        val hex = soucet.removePrefix("sha256=")
        if (hex.length != 64 || !hex.all { it in '0'..'9' || it in 'a'..'f' }) return null
        val telo = bajty.copyOf(bajty.size - soucet.length - 1)
        if (hex != hex(MessageDigest.getInstance("SHA-256").digest(telo))) return null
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

    private fun polozka(r: String): Polozka? {
        val d = r.split(';')
        if (d.size != 4) return null
        val rok = cislo(d[0]) ?: return null
        val z = cislo(d[1]) ?: return null
        val posledni = cislo(d[2]) ?: return null
        val poradi = cislo(d[3]) ?: return null
        val platne = rok in 2026L..2099L && z in 1L..9L && posledni in 1..9_999_999L
        if (!platne || poradi < 1) return null
        return Polozka(rok.toInt(), z.toInt(), posledni, poradi)
    }

    private fun casFs(c: String): Long? = cislo(c)?.takeIf { casPlatny(it) }

    fun casPlatny(c: Long): Boolean = c in 1_767_222_000L until 4_102_441_200L

    private fun cislo(s: String): Long? {
        val platne = s.isNotEmpty() && s.length <= 18 && s.all { it in '0'..'9' }
        return if (platne && (s.length == 1 || s[0] != '0')) s.toLong() else null
    }

    fun hex(b: ByteArray): String {
        val znaky = CharArray(b.size * 2)
        for (i in b.indices) {
            val v = b[i].toInt() and 0xFF
            znaky[i * 2] = "0123456789abcdef"[v ushr 4]
            znaky[i * 2 + 1] = "0123456789abcdef"[v and 0x0F]
        }
        return String(znaky)
    }

    /** Tělo bez součtu → platný soubor (součet SHA-256 jako původní `serializuj`). */
    fun sSouctem(telo: String): ByteArray {
        val b = telo.toByteArray(Charsets.US_ASCII)
        return b + "sha256=${hex(MessageDigest.getInstance("SHA-256").digest(b))}\n".toByteArray(Charsets.US_ASCII)
    }
}
