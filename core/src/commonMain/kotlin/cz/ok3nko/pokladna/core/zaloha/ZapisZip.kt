// Posuny polí v hlavičkách jsou dané formátem ZIP (PKWARE APPNOTE, kap. 4.3.7, 4.3.12, 4.3.16).
@file:Suppress("MagicNumber")

package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.zaloha.FormatZip.BIT_UTF8
import cz.ok3nko.pokladna.core.zaloha.FormatZip.DEFLATE
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_CD
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_EOCD
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_LOKALNI
import cz.ok3nko.pokladna.core.zaloha.FormatZip.VERZE
import cz.ok3nko.pokladna.core.zaloha.FormatZip.chyba

/**
 * Zápis ZIPu zálohy pro [BaleniZipKontejner] (docs/53 kap. 4.2): celý v paměti (nejvýš [LimityZalohy.MAX_ZIP]), CRC
 * a velikosti se po kompresi doplní do lokální hlavičky (bez deskriptoru, bez ZIP64), DEFLATE úrovně 6, příznak jen
 * UTF-8, čas DOS v UTC, bez `extra`, adresář se dvěma záznamy, EOCD bez komentáře. Překročení limitů =
 * [ZalohaPrilisVelkaException].
 */
internal class ZapisZip(private val komprese: KompreseZip, private val soubory: CteniDbSouboru) {
    /** Zapsaná položka pro centrální adresář. */
    private class Zapsana(val nazev: String, val od: Int, val crc: Long, val csize: Long, val usize: Long)

    fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray {
        if (manifest.size > LimityZalohy.MAX_MANIFEST) throw ZalohaPrilisVelkaException()
        val ven = VystupZip(LimityZalohy.MAX_ZIP)
        val dos = FormatZip.dosCas(cas)
        val m = polozka(ven, LimityZalohy.NAZEV_MANIFESTU, dos) { vstup -> vstup(manifest, 0, manifest.size) }
        val d = polozka(ven, LimityZalohy.NAZEV_DB, dos) { vstup -> ctiDb(db, vstup) }
        val cd = ven.delka
        for (p in listOf(m, d)) centralni(ven, p, dos)
        ven.u32(SIG_EOCD)
        ven.u16(0) // číslo disku
        ven.u16(0) // disk s adresářem
        ven.u16(2)
        ven.u16(2)
        ven.u32((ven.delka - cd - 12).toLong()) // velikost adresáře (bez signatury a čtyř u16 EOCD)
        ven.u32(cd.toLong())
        ven.u16(0) // komentář
        return ven.hotovo()
    }

    /** Soubor DB po blocích do [vstup]; nad [LimityZalohy.MAX_DB] [ZalohaPrilisVelkaException]. */
    private fun ctiDb(db: NazevSouboru, vstup: (ByteArray, Int, Int) -> Unit) = soubory.proudove(db) { cti ->
        val buf = ByteArray(BLOK)
        var celkem = 0L
        while (true) {
            val r = cti(buf)
            if (r < 0) break
            celkem += r
            if (celkem > LimityZalohy.MAX_DB) throw ZalohaPrilisVelkaException()
            vstup(buf, 0, r)
        }
    }

    /** Lokální hlavička, komprimovaná data z [obsah] a doplnění CRC a velikostí do hlavičky. */
    private fun polozka(
        ven: VystupZip,
        nazev: String,
        dos: Long,
        obsah: (vstup: (ByteArray, Int, Int) -> Unit) -> Unit,
    ): Zapsana {
        val od = ven.delka
        ven.u32(SIG_LOKALNI)
        spolecne(ven, dos, Triple(0L, 0L, 0L), nazev)
        ven.u16(0) // extra
        ven.bajty(nazev.encodeToByteArray(), 0, nazev.length)
        val data = ven.delka
        var crc = 0L
        var usize = 0L
        komprese.deflator(UROVEN).use { p ->
            val buf = ByteArray(BLOK)
            obsah { b, z, n ->
                crc = komprese.crc32(crc, b, z, n)
                usize += n
                var i = z
                while (i < z + n) {
                    val k = p.zpracuj(b, i, z + n - i, buf, dokoncit = false)
                    ven.bajty(buf, 0, k.vyrobeno)
                    i += k.spotrebovano
                    if (k.spotrebovano == 0 && k.vyrobeno == 0) chyba("poskozeny")
                }
            }
            do {
                val k = p.zpracuj(ByteArray(0), 0, 0, buf, dokoncit = true)
                ven.bajty(buf, 0, k.vyrobeno)
                if (!k.konec && k.vyrobeno == 0) chyba("poskozeny")
            } while (!k.konec)
        }
        val csize = (ven.delka - data).toLong()
        ven.prepis32(od + 14, crc)
        ven.prepis32(od + 18, csize)
        ven.prepis32(od + 22, usize)
        return Zapsana(nazev, od, crc, csize, usize)
    }

    /** Pole od „version needed“ po délku názvu, shodná v lokální hlavičce i adresáři; [hodnoty] = CRC, csize, usize. */
    private fun spolecne(ven: VystupZip, dos: Long, hodnoty: Triple<Long, Long, Long>, nazev: String) {
        ven.u16(VERZE)
        ven.u16(BIT_UTF8)
        ven.u16(DEFLATE)
        ven.u16((dos and 0xFFFFL).toInt()) // čas
        ven.u16((dos ushr 16).toInt()) // datum
        ven.u32(hodnoty.first)
        ven.u32(hodnoty.second)
        ven.u32(hodnoty.third)
        ven.u16(nazev.length)
    }

    private fun centralni(ven: VystupZip, p: Zapsana, dos: Long) {
        ven.u32(SIG_CD)
        ven.u16(VERZE) // made by: MS-DOS, 2.0
        spolecne(ven, dos, Triple(p.crc, p.csize, p.usize), p.nazev)
        ven.u16(0) // extra
        ven.u16(0) // komentář
        ven.u16(0) // disk
        ven.u16(0) // interní atributy
        ven.u32(0L) // externí atributy
        ven.u32(p.od.toLong())
        ven.bajty(p.nazev.encodeToByteArray(), 0, p.nazev.length)
    }

    private companion object {
        const val BLOK = 64 * 1024
        const val UROVEN = 6
    }
}
