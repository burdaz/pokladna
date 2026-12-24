// Posuny polí v lokální hlavičce a deskriptoru jsou dané formátem ZIP (PKWARE APPNOTE, kap. 4.3.7, 4.3.9).
@file:Suppress("MagicNumber")

package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.zaloha.FormatZip.BIT_DESKRIPTOR
import cz.ok3nko.pokladna.core.zaloha.FormatZip.DEFLATE
import cz.ok3nko.pokladna.core.zaloha.FormatZip.DESKRIPTOR_B
import cz.ok3nko.pokladna.core.zaloha.FormatZip.LOKALNI_B
import cz.ok3nko.pokladna.core.zaloha.FormatZip.PRIZNAKY
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_DESKRIPTOR
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_LOKALNI
import cz.ok3nko.pokladna.core.zaloha.FormatZip.chyba
import cz.ok3nko.pokladna.core.zaloha.FormatZip.jeNazev
import cz.ok3nko.pokladna.core.zaloha.FormatZip.u16
import cz.ok3nko.pokladna.core.zaloha.FormatZip.u32

/**
 * `prvniManifest` kontejneru (docs/53 kap. 4.2 bod 7): jen lokální hlavička na offsetu 0, bez nároku na právě dvě
 * položky a platný adresář, aby šla poznat záloha z budoucí verze. Název `manifest.txt`, metoda DEFLATE, příznaky
 * z výčtu; s bitem 3 se čte do konce proudu DEFLATE. Celý manifest musí sedět s CRC a velikostí (z hlavičky, s bitem 3
 * z deskriptoru za proudem, jako `ZipInputStream`); delší než [LimityZalohy.MAX_MANIFEST] se vrátí useknutý na
 * MAX + 1 bajtů bez kontroly celku. Porušení = [ZalohaZipException] (volající vrací `null`).
 */
internal class PrvniManifestZip(private val komprese: KompreseZip) {
    /** Komprimovaná data `[data, konec)` a zda je za nimi deskriptor. */
    private class Hlavicka(val data: Int, val konec: Int, val deskriptor: Boolean)

    fun precti(zip: ByteArray): ByteArray {
        val h = hlavicka(zip)
        val mez = LimityZalohy.MAX_MANIFEST + 1
        val ven = VystupZip(mez)
        var i = h.data
        var crc = 0L
        var hotovo = false
        komprese.inflator().use { inf ->
            val buf = ByteArray(BLOK)
            while (!hotovo) {
                val k = inf.zpracuj(zip, i, h.konec - i, buf, dokoncit = true)
                i += k.spotrebovano
                val n = minOf(k.vyrobeno, mez - ven.delka)
                crc = komprese.crc32(crc, buf, 0, n)
                ven.bajty(buf, 0, n)
                if (k.spotrebovano == 0 && k.vyrobeno == 0 && !k.konec) chyba("poskozeny")
                // nad limit: prvních MAX_MANIFEST + 1 bajtů bez kontroly celku; jinak celek podle hlavičky
                if (n == k.vyrobeno && k.konec && !sedi(zip, h, i, crc, ven.delka.toLong())) chyba("poskozeny")
                hotovo = n < k.vyrobeno || k.konec || ven.delka >= mez
            }
        }
        return ven.hotovo()
    }

    private fun hlavicka(zip: ByteArray): Hlavicka {
        if (zip.size < LOKALNI_B || u32(zip, 0) != SIG_LOKALNI) chyba("rozlozeni")
        val priznaky = u16(zip, 6)
        val nazevB = u16(zip, 26)
        val data = LOKALNI_B.toLong() + nazevB + u16(zip, 28)
        val deskriptor = priznaky and BIT_DESKRIPTOR != 0
        val konec = if (deskriptor) zip.size.toLong() else data + u32(zip, 18)
        if (konec > zip.size || data > konec) chyba("rozlozeni")
        if (!jeNazev(zip, LOKALNI_B, nazevB, LimityZalohy.NAZEV_MANIFESTU)) chyba("nazev")
        if (u16(zip, 8) != DEFLATE) chyba("metoda")
        if (priznaky and PRIZNAKY.inv() != 0) chyba("priznaky")
        return Hlavicka(data.toInt(), konec.toInt(), deskriptor)
    }

    /** Konec proudu na [i]: CRC a velikost z deskriptoru hned za proudem, nebo z hlavičky (konec = konec dat). */
    private fun sedi(zip: ByteArray, h: Hlavicka, i: Int, crc: Long, usize: Long): Boolean = if (h.deskriptor) {
        i.toLong() + DESKRIPTOR_B <= zip.size && u32(zip, i) == SIG_DESKRIPTOR &&
            hodnoty(zip, i + 4, crc, (i - h.data).toLong(), usize)
    } else {
        i == h.konec && hodnoty(zip, 14, crc, null, usize)
    }

    /** CRC, csize (`null` = nekontroluje se) a usize za sebou od [od]. */
    private fun hodnoty(zip: ByteArray, od: Int, crc: Long, csize: Long?, usize: Long): Boolean {
        val crcSedi = u32(zip, od) == crc
        val csizeSedi = csize == null || u32(zip, od + 4) == csize
        return crcSedi && csizeSedi && u32(zip, od + 8) == usize
    }

    private companion object {
        const val BLOK = 64 * 1024
    }
}
