package cz.ok3nko.pokladna.core.zaloha

// Ručně sestavené ZIPy pro testy kontejneru (docs/53 kap. 11.1 c): výchozí tvar = co zapisuje `BaleniZip`
// (`java.util.zip`: DEFLATE, datový deskriptor se signaturou, příznak UTF-8, bez extra), každé pole jde změnit.

/** Raw DEFLATE [data] přes primitiva platformy. */
internal fun deflateTest(data: ByteArray, uroven: Int = 6): ByteArray {
    val ven = VystupZip(Int.MAX_VALUE)
    kompreseProTest().deflator(uroven).use { p ->
        val buf = ByteArray(BLOK_TEST)
        var i = 0
        while (i < data.size) {
            val k = p.zpracuj(data, i, data.size - i, buf, dokoncit = false)
            ven.bajty(buf, 0, k.vyrobeno)
            i += k.spotrebovano
        }
        do {
            val k = p.zpracuj(ByteArray(0), 0, 0, buf, dokoncit = true)
            ven.bajty(buf, 0, k.vyrobeno)
        } while (!k.konec)
    }
    return ven.hotovo()
}

/** Raw inflate celého proudu [data] (konec proudu povinný). */
internal fun inflateTest(data: ByteArray): ByteArray {
    val ven = VystupZip(Int.MAX_VALUE)
    kompreseProTest().inflator().use { p ->
        val buf = ByteArray(BLOK_TEST)
        var i = 0
        while (true) {
            val k = p.zpracuj(data, i, data.size - i, buf, dokoncit = true)
            ven.bajty(buf, 0, k.vyrobeno)
            i += k.spotrebovano
            if (k.konec) break
            check(k.spotrebovano != 0 || k.vyrobeno != 0) { "proud bez konce" }
        }
    }
    return ven.hotovo()
}

internal fun crcTest(data: ByteArray): Long = kompreseProTest().crc32(0, data, 0, data.size)

internal fun shaTest(data: ByteArray): String = shaProTest().use { s ->
    s.update(data, 0, data.size)
    s.hex()
}

private const val BLOK_TEST = 64 * 1024

/** Položka ručně sestaveného ZIPu; hodnoty v centrálním adresáři a odchylky lokální hlavičky. */
internal class PolozkaStavitele(var nazev: String, val data: ByteArray) {
    var komprimovana: ByteArray = deflateTest(data)
    var metoda = FormatZip.DEFLATE
    var priznaky = FormatZip.BIT_DESKRIPTOR or FormatZip.BIT_UTF8
    var crc: Long = crcTest(data)
    var csize: Long? = null
    var usize: Long = data.size.toLong()
    var extraCd = ByteArray(0)
    var komentar = ByteArray(0)
    var disk = 0

    /** `null` = skutečná pozice lokální hlavičky. */
    var offset: Long? = null
    var lokalniNazev: String? = null
    var lokalniMetoda: Int? = null
    var lokalniPriznaky: Int? = null

    /** CRC, csize a usize v lokální hlavičce; `null` = nuly s bitem 3, jinak hodnoty adresáře. */
    var lokalni: Triple<Long, Long, Long>? = null
    var extraLokalni = ByteArray(0)

    /** Bajty za daty; `null` = s bitem 3 deskriptor 16 B se signaturou a hodnotami adresáře, jinak nic. */
    var deskriptor: ByteArray? = null

    val csizeCd: Long get() = csize ?: komprimovana.size.toLong()
    val bit3: Boolean get() = (lokalniPriznaky ?: priznaky) and FormatZip.BIT_DESKRIPTOR != 0

    fun bezDeskriptoru() = apply { priznaky = priznaky and FormatZip.BIT_DESKRIPTOR.inv() }
}

/** Zápis little-endian do paměti. */
internal class Bajty {
    private val v = VystupZip(Int.MAX_VALUE)
    val delka: Int get() = v.delka

    fun u16(x: Int) = apply { v.u16(x) }

    fun u32(x: Long) = apply { v.u32(x) }

    fun b(x: ByteArray) = apply { v.bajty(x, 0, x.size) }

    fun hotovo() = v.hotovo()
}

/** TLV záznam `extra`. */
internal fun extra(id: Int, data: ByteArray, delka: Int = data.size): ByteArray =
    Bajty().u16(id).u16(delka).b(data).hotovo()

/** ZIP z [polozky] (lokální hlavičky v pořadí) a adresáře z [cd] (výchozí tytéž); pole EOCD jdou změnit. */
internal class StavitelZip(val polozky: List<PolozkaStavitele>, var cd: List<PolozkaStavitele> = polozky) {
    var predrazeno = ByteArray(0)
    var mezera = ByteArray(0)
    var predCd = ByteArray(0)
    var zaKoncem = ByteArray(0)
    var diskEocd = 0
    var diskCd = 0
    var naDisku: Int? = null
    var celkem: Int? = null
    var cdVelikost: Long? = null
    var cdOffset: Long? = null
    var komentarEocd = ByteArray(0)

    fun sestav(): ByteArray {
        val z = Bajty().b(predrazeno)
        val pozice = mutableMapOf<PolozkaStavitele, Int>()
        for ((i, p) in polozky.withIndex()) {
            if (i > 0) z.b(mezera)
            pozice[p] = z.delka
            lokalni(z, p)
        }
        z.b(predCd)
        val zacatek = z.delka
        for (p in cd) centralni(z, p, pozice[p]?.toLong() ?: 0L)
        val velikost = z.delka - zacatek
        z.u32(FormatZip.SIG_EOCD).u16(diskEocd).u16(diskCd).u16(naDisku ?: cd.size).u16(celkem ?: cd.size)
            .u32(cdVelikost ?: velikost.toLong()).u32(cdOffset ?: zacatek.toLong())
            .u16(komentarEocd.size).b(komentarEocd).b(zaKoncem)
        return z.hotovo()
    }

    private fun lokalni(z: Bajty, p: PolozkaStavitele) {
        val nazev = (p.lokalniNazev ?: p.nazev).encodeToByteArray()
        val (crc, csize, usize) = p.lokalni ?: if (p.bit3) Triple(0L, 0L, 0L) else Triple(p.crc, p.csizeCd, p.usize)
        z.u32(FormatZip.SIG_LOKALNI).u16(FormatZip.VERZE).u16(p.lokalniPriznaky ?: p.priznaky)
            .u16(p.lokalniMetoda ?: p.metoda).u16(0).u16(DATUM).u32(crc).u32(csize).u32(usize)
            .u16(nazev.size).u16(p.extraLokalni.size).b(nazev).b(p.extraLokalni).b(p.komprimovana)
        val deskriptor = p.deskriptor ?: if (p.bit3) {
            Bajty().u32(FormatZip.SIG_DESKRIPTOR).u32(p.crc).u32(p.csizeCd).u32(p.usize).hotovo()
        } else {
            ByteArray(0)
        }
        z.b(deskriptor)
    }

    private fun centralni(z: Bajty, p: PolozkaStavitele, pozice: Long) {
        val nazev = p.nazev.encodeToByteArray()
        z.u32(FormatZip.SIG_CD).u16(FormatZip.VERZE).u16(FormatZip.VERZE).u16(p.priznaky).u16(p.metoda)
            .u16(0).u16(DATUM).u32(p.crc).u32(p.csizeCd).u32(p.usize).u16(nazev.size).u16(p.extraCd.size)
            .u16(p.komentar.size).u16(p.disk).u16(0).u32(0).u32(p.offset ?: pozice)
            .b(nazev).b(p.extraCd).b(p.komentar)
    }

    private companion object {
        /** 1. 1. 2027 v DOS. */
        const val DATUM = (47 shl 9) or (1 shl 5) or 1
    }
}

/** Platný manifest a DB jako položky (výchozí tvar `BaleniZip`). */
internal fun polozkyZalohy(
    manifest: ByteArray = "POKLADNA-ZALOHA 1\n".encodeToByteArray(),
    db: ByteArray = ByteArray(200_000) { ((it * 31) % 251).toByte() },
): Pair<PolozkaStavitele, PolozkaStavitele> =
    PolozkaStavitele(LimityZalohy.NAZEV_MANIFESTU, manifest) to PolozkaStavitele(LimityZalohy.NAZEV_DB, db)
