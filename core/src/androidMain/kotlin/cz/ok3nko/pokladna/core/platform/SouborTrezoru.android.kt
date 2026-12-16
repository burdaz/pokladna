package cz.ok3nko.pokladna.core.platform

import cz.ok3nko.eet.api.EetEnvironment
import cz.ok3nko.pokladna.core.db.ctiNejvys
import cz.ok3nko.pokladna.core.db.fsyncAdresareAndroid
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.LinkOption
import java.nio.file.NoSuchFileException
import java.nio.file.attribute.BasicFileAttributes
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Soubor trezoru `noBackupFilesDir/trezor/stav-{produkce|playground}.v1` (docs/32 kap. 3.3): stav číselné řady
 * a čas FS. ASCII, `\n`, nejvýš [MAX_BAJTU]:
 * ```
 * POKLADNA-TREZOR 1
 * prostredi=PRODUKCE
 * r=<rok>;<z>;<posledni>;<poradi>     (0–27 řádků; poradi = pořadí prvního zápisu)
 * c=<casFs s>                          (0–1 řádek)
 * sha256=<hex SHA-256 všech předchozích bajtů>
 * ```
 * Součet chrání proti poškození, ne proti útočníkovi (docs/32 kap. 10, H-T1). Jediný produkční soubor, který
 * soubor trezoru zapisuje a přejmenovává (kontrola Z12/Z12b vázaná na tuto cestu): zápis přes `.tmp`, `fsync`,
 * `rename`, `fsync` adresáře; **nikdy mazání**. Zámek je jeden objekt na kanonickou cestu (ne `synchronized(File)`).
 */
internal class SouborTrezoru(private val adresar: File, private val prostredi: EetEnvironment) {
    internal class Polozka(val rok: Int, val z: Int, val posledni: Long, val poradi: Long) {
        fun s(novePosledni: Long) = Polozka(rok, z, novePosledni, poradi)
    }

    /** Obsah platného souboru; neměnný. */
    internal class Obsah(val polozky: List<Polozka>, val casFs: Long?) {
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

    internal sealed interface Cteni {
        class Ok(val obsah: Obsah) : Cteni

        /** Soubor neexistuje (nikdy nezapsán). */
        data object Chybi : Cteni

        /** Soubor je čitelný, ale neplatný ([KOD_TREZOR_VADNY]). */
        data object Vadny : Cteni

        /** Nelze přečíst ([KOD_TREZOR_IO]). */
        data object Io : Cteni
    }

    private val nazev = "stav-${prostredi.sufix()}.v1"
    private val soubor get() = File(adresar, nazev)
    private val tmp get() = File(adresar, "$nazev.tmp")

    /** Čte bez zámku (soubor se nahrazuje atomicky, čtenář vidí starý nebo nový obsah). */
    fun cti(): Cteni = try {
        ctiSouboru(soubor)
    } catch (@Suppress("SwallowedException") e: IOException) {
        // I/O chyba → KOD_TREZOR_IO; zpráva se nelogu je (cesta)
        Cteni.Io
    } catch (@Suppress("SwallowedException") e: SecurityException) {
        Cteni.Io
    }

    /**
     * Read-modify-write pod zámkem cesty. [uprav] dostane platný (nebo prázdný, když soubor chybí) obsah a vrátí
     * nový, nebo `null` = beze změny (vrací `true`, nic se nezapisuje). Vadný nebo nečitelný soubor → `false`
     * a nic se nepřepíše.
     */
    fun uprav(uprav: (Obsah) -> Obsah?): Boolean = zamek {
        val stav = when (val c = cti()) {
            is Cteni.Ok -> c.obsah
            Cteni.Chybi -> Obsah.PRAZDNY
            Cteni.Vadny, Cteni.Io -> return@zamek false
        }
        val novy = uprav(stav) ?: return@zamek true
        zapis(novy)
    }

    /**
     * Cesta opravy (docs/32 kap. 3.4): pod týmž zámkem znovu ověří [Cteni.Vadny] těsně před přejmenováním na
     * `<soubor>.vadny-<epoch s>` (cíl existuje → `-1`, `-2`…). Jinak `false`. Nikdy nemaže.
     */
    fun odlozVadny(epochS: Long): Boolean = zamek {
        if (cti() != Cteni.Vadny) return@zamek false
        val zaklad = "$nazev.vadny-$epochS"
        var cil = File(adresar, zaklad)
        var i = 0
        while (cil.exists()) {
            if (++i > MAX_KOLIZI) return@zamek false
            cil = File(adresar, "$zaklad-$i")
        }
        try {
            if (!soubor.renameTo(cil)) return@zamek false
            fsyncAdresareAndroid(adresar)
            true
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // přejmenování proběhlo (nebo ne); fsync selhal → soubor je odložený, ale nepotvrzený
            !soubor.exists()
        }
    }

    @Suppress("ReturnCount") // jednotlivé kroky atomického zápisu
    private fun zapis(obsah: Obsah): Boolean {
        val bajty = serializuj(prostredi, obsah)
        if (bajty.size > MAX_BAJTU) return false
        return try {
            if (!adresar.isDirectory && !adresar.mkdirs() && !adresar.isDirectory) return false
            // plně kvalifikovaně, bez importu: kontrola Z12b povoluje jen přesný tvar volání s argumentem `tmp`
            java.io.FileOutputStream(tmp).use { out ->
                out.write(bajty)
                out.flush()
                out.fd.sync()
            }
            if (!tmp.renameTo(soubor)) return false
            fsyncAdresareAndroid(adresar)
            true
        } catch (@Suppress("TooGenericExceptionCaught", "SwallowedException") e: Exception) {
            // I/O i chyba fsync adresáře: zápis se nepovažuje za potvrzený (volající zaloguje kód)
            false
        }
    }

    private inline fun <T> zamek(blok: () -> T): T {
        val klic = try {
            File(adresar, nazev).canonicalPath
        } catch (@Suppress("SwallowedException") e: IOException) {
            File(adresar, nazev).absolutePath
        }
        return synchronized(ZAMKY.computeIfAbsent(klic) { Any() }) { blok() }
    }

    companion object {
        const val MAX_BAJTU = 16 * 1024
        const val HLAVICKA = "POKLADNA-TREZOR 1"
        private const val MAX_KOLIZI = 1000
        private const val DELKA_SHA256_HEX = 64
        private const val POLOZEK_NA_RADEK = 4
        private val ZAMKY = ConcurrentHashMap<String, Any>()

        fun EetEnvironment.sufix(): String = when (this) {
            EetEnvironment.PRODUKCE -> "produkce"
            EetEnvironment.PLAYGROUND -> "playground"
        }

        internal fun serializuj(prostredi: EetEnvironment, o: Obsah): ByteArray {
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

        /**
         * Atributy přes lstat (`NOFOLLOW_LINKS`, vzor `SouboryDbFile`): `NoSuchFileException` = [Cteni.Chybi], jiná
         * `IOException` (přístup, `ENOTDIR`…) propaguje do [cti] jako [Cteni.Io]; odkaz nebo neregulární soubor =
         * [Cteni.Io]. Čtení bez následování odkazu.
         */
        @Suppress("ReturnCount") // chybí / není soubor / příliš velký / obsah
        private fun ctiSouboru(f: File): Cteni {
            val p = f.toPath()
            val a = try {
                Files.readAttributes(p, BasicFileAttributes::class.java, LinkOption.NOFOLLOW_LINKS)
            } catch (@Suppress("SwallowedException") e: NoSuchFileException) {
                // zpráva nese cestu; chybějící soubor = nikdy nezapsán
                return Cteni.Chybi
            }
            if (a.isSymbolicLink || !a.isRegularFile) return Cteni.Io
            if (a.size() > MAX_BAJTU) return Cteni.Vadny
            val bajty = Files.newInputStream(p, LinkOption.NOFOLLOW_LINKS).use { ctiNejvys(it, MAX_BAJTU + 1) }
            return if (bajty.size > MAX_BAJTU) Cteni.Vadny else parsuj(bajty, f)
        }

        /** Prostředí se ověřuje podle názvu souboru (`stav-{prostredi}.v1`). */
        private fun parsuj(bajty: ByteArray, f: File): Cteni {
            val prostredi = EetEnvironment.entries.firstOrNull { f.name == "stav-${it.sufix()}.v1" }
                ?: return Cteni.Vadny
            val o = rozloz(bajty, prostredi)
            return if (o == null) Cteni.Vadny else Cteni.Ok(o)
        }

        @Suppress("ReturnCount", "CyclomaticComplexMethod") // validace formátu řádek po řádku
        internal fun rozloz(bajty: ByteArray, prostredi: EetEnvironment): Obsah? {
            if (bajty.any { it < 0 || it == '\r'.code.toByte() }) return null // jen ASCII, jen \n
            val text = String(bajty, Charsets.US_ASCII)
            if (!text.endsWith("\n")) return null
            val radky = text.dropLast(1).split('\n')
            if (radky.size < MIN_RADKU) return null // hlavička, prostředí, součet
            val soucet = radky.last()
            if (!soucet.startsWith("sha256=")) return null
            val hex = soucet.removePrefix("sha256=")
            if (hex.length != DELKA_SHA256_HEX || !hex.all { it in '0'..'9' || it in 'a'..'f' }) return null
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
            return String(znaky)
        }

        private const val HEX = "0123456789abcdef"
        private const val BAJT = 0xFF
        private const val NIBBLE = 4
        private const val NIBBLE_MASKA = 0x0F

        const val ROK_MIN = 2026L
        const val ROK_MAX = 2099L
        private const val MIN_RADKU = 3
        private const val Z_MIN = 1L
        private const val Z_MAX = 9L
        private const val MAX_POSLEDNI = 9_999_999L
        private const val MAX_MIST = 18
    }
}
