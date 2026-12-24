// Posuny polí v hlavičkách jsou dané formátem ZIP (PKWARE APPNOTE, kap. 4.3.7, 4.3.12, 4.3.16).
@file:Suppress("MagicNumber")

package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.zaloha.FormatZip.BIT_DESKRIPTOR
import cz.ok3nko.pokladna.core.zaloha.FormatZip.CD_B
import cz.ok3nko.pokladna.core.zaloha.FormatZip.DEFLATE
import cz.ok3nko.pokladna.core.zaloha.FormatZip.DESKRIPTOR_B
import cz.ok3nko.pokladna.core.zaloha.FormatZip.EOCD_B
import cz.ok3nko.pokladna.core.zaloha.FormatZip.LOKALNI_B
import cz.ok3nko.pokladna.core.zaloha.FormatZip.PRIZNAKY
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_CD
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_DESKRIPTOR
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_EOCD
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_LOKALNI
import cz.ok3nko.pokladna.core.zaloha.FormatZip.U16_MAX
import cz.ok3nko.pokladna.core.zaloha.FormatZip.U32_MAX
import cz.ok3nko.pokladna.core.zaloha.FormatZip.chyba
import cz.ok3nko.pokladna.core.zaloha.FormatZip.jeNazev
import cz.ok3nko.pokladna.core.zaloha.FormatZip.overExtra
import cz.ok3nko.pokladna.core.zaloha.FormatZip.u16
import cz.ok3nko.pokladna.core.zaloha.FormatZip.u32

/** Komprimovaná data položky `zip[data, data + csize)` a hodnoty z centrálního adresáře, proti kterým se rozbalí. */
internal class PolozkaZipu(val data: Int, val csize: Int, val usize: Long, val crc: Long)

/** Ověřené rozložení ZIPu zálohy: právě `manifest.txt` a `pokladna.db`. */
internal class Rozlozeni(val manifest: PolozkaZipu, val db: PolozkaZipu)

/**
 * Přísné čtení struktury ZIPu zálohy (docs/53 kap. 4.2 body 2–4) **před** jakoukoli dekompresí. Čte se konec
 * centrálního adresáře (EOCD), oba záznamy adresáře a obě lokální hlavičky; rozložení musí být souvislé (lokální 1 na
 * offsetu 0, lokální 2 hned za daty 1, adresář hned za daty 2, EOCD přesně na konci), aby JVM (čte lokální hlavičky
 * postupně) a iOS (čte adresář) nemohly tentýž soubor vyložit různě. Kódy chyb: `rozlozeni`, `polozky`, `nazev`,
 * `metoda`, `priznaky`, `extra`, `zip64`.
 */
internal object RozlozeniZip {
    private class ZaznamCd(
        val priznaky: Int,
        val crc: Long,
        val csize: Long,
        val usize: Long,
        val lokalni: Long,
        val nazevOd: Int,
        val nazevB: Int,
        val dalsi: Int,
    )

    fun precti(zip: ByteArray): Rozlozeni {
        val eocd = zip.size - EOCD_B
        val cdOd = zacatekAdresare(zip, eocd)
        val z1 = zaznamCd(zip, cdOd.toInt(), eocd, LimityZalohy.NAZEV_MANIFESTU)
        val z2 = zaznamCd(zip, z1.dalsi, eocd, LimityZalohy.NAZEV_DB)
        if (z2.dalsi != eocd || z1.lokalni != 0L) chyba("rozlozeni")
        val (p1, konec1) = lokalni(zip, z1, cdOd.toInt())
        if (z2.lokalni != konec1.toLong()) chyba("rozlozeni")
        val (p2, konec2) = lokalni(zip, z2, cdOd.toInt())
        if (konec2.toLong() != cdOd) chyba("rozlozeni")
        return Rozlozeni(p1, p2)
    }

    /**
     * EOCD na [eocd] (přesně na konci souboru): bez ZIP64, disk 0, adresář na disku 0, bez komentáře, právě 2 záznamy
     * a adresář končí přesně před EOCD. Vrací začátek adresáře.
     */
    private fun zacatekAdresare(zip: ByteArray, eocd: Int): Long {
        if (eocd < 0 || u32(zip, eocd) != SIG_EOCD) chyba("rozlozeni")
        val cdB = u32(zip, eocd + 12)
        val cdOd = u32(zip, eocd + 16)
        val pocty = listOf(u16(zip, eocd + 4), u16(zip, eocd + 6), u16(zip, eocd + 8), u16(zip, eocd + 10))
        if (pocty.any { it == U16_MAX } || cdB == U32_MAX || cdOd == U32_MAX) chyba("zip64")
        if (pocty[0] != 0 || pocty[1] != 0 || u16(zip, eocd + 20) != 0) chyba("rozlozeni")
        if (pocty[2] != 2 || pocty[3] != 2) chyba("polozky")
        if (cdOd + cdB != eocd.toLong()) chyba("rozlozeni")
        return cdOd
    }

    /** Záznam centrálního adresáře na [od] (celý před [mez]) s názvem přesně [nazev]. */
    private fun zaznamCd(zip: ByteArray, od: Int, mez: Int, nazev: String): ZaznamCd {
        if (od.toLong() + CD_B > mez || u32(zip, od) != SIG_CD) chyba("rozlozeni")
        val nazevB = u16(zip, od + 28)
        val extraB = u16(zip, od + 30)
        val komentarB = u16(zip, od + 32)
        val z = ZaznamCd(
            priznaky = u16(zip, od + 8),
            crc = u32(zip, od + 16),
            csize = u32(zip, od + 20),
            usize = u32(zip, od + 24),
            lokalni = u32(zip, od + 42),
            nazevOd = od + CD_B,
            nazevB = nazevB,
            dalsi = od + CD_B + nazevB + extraB + komentarB,
        )
        if (listOf(z.csize, z.usize, z.lokalni).any { it == U32_MAX } || u16(zip, od + 34) == U16_MAX) chyba("zip64")
        if (z.dalsi > mez) chyba("rozlozeni")
        if (!jeNazev(zip, z.nazevOd, nazevB, nazev)) chyba("nazev")
        overMetoduAPriznaky(u16(zip, od + 10), z.priznaky)
        overExtra(zip, z.nazevOd + nazevB, extraB)
        // komentář položky 0 B, začátek na disku 0
        if (komentarB != 0 || u16(zip, od + 34) != 0) chyba("rozlozeni")
        return z
    }

    /** Metoda jen DEFLATE (metodu 0 `BaleniZip` nezapisuje), příznaky jen z výčtu [PRIZNAKY]. */
    private fun overMetoduAPriznaky(metoda: Int, priznaky: Int) {
        if (metoda != DEFLATE) chyba("metoda")
        if (priznaky and PRIZNAKY.inv() != 0) chyba("priznaky")
    }

    /**
     * Lokální hlavička záznamu [z] a data za ní (vše před [mez] = začátek adresáře). Název, metoda a příznaky
     * = adresář;
     * bez bitu 3 CRC a velikosti = adresář, s bitem 3 v hlavičce nuly a za daty deskriptor přesně 16 B se signaturou
     * a hodnotami adresáře. Vrací položku a konec záznamu (za daty, resp. deskriptorem).
     */
    private fun lokalni(zip: ByteArray, z: ZaznamCd, mez: Int): Pair<PolozkaZipu, Int> {
        if (z.lokalni + LOKALNI_B > mez) chyba("rozlozeni")
        val od = z.lokalni.toInt()
        if (u32(zip, od) != SIG_LOKALNI) chyba("rozlozeni")
        val nazevB = u16(zip, od + 26)
        val extraB = u16(zip, od + 28)
        val data = od.toLong() + LOKALNI_B + nazevB + extraB
        val konecDat = data + z.csize
        if (konecDat > mez) chyba("rozlozeni")
        if (nazevB != z.nazevB || (0 until nazevB).any { zip[od + LOKALNI_B + it] != zip[z.nazevOd + it] }) {
            chyba("nazev")
        }
        if (u16(zip, od + 8) != DEFLATE || u16(zip, od + 6) != z.priznaky) chyba("rozlozeni")
        overExtra(zip, od + LOKALNI_B + nazevB, extraB)
        val hlavicka = Triple(u32(zip, od + 14), u32(zip, od + 18), u32(zip, od + 22))
        val adresar = Triple(z.crc, z.csize, z.usize)
        val konec = if (z.priznaky and BIT_DESKRIPTOR != 0) {
            if (hlavicka != Triple(0L, 0L, 0L)) chyba("rozlozeni")
            overDeskriptor(zip, konecDat.toInt(), mez, adresar)
            konecDat.toInt() + DESKRIPTOR_B
        } else {
            if (hlavicka != adresar) chyba("rozlozeni")
            konecDat.toInt()
        }
        return PolozkaZipu(data.toInt(), z.csize.toInt(), z.usize, z.crc) to konec
    }

    private fun overDeskriptor(zip: ByteArray, od: Int, mez: Int, adresar: Triple<Long, Long, Long>) {
        if (od.toLong() + DESKRIPTOR_B > mez || u32(zip, od) != SIG_DESKRIPTOR) chyba("rozlozeni")
        if (Triple(u32(zip, od + 4), u32(zip, od + 8), u32(zip, od + 12)) != adresar) chyba("rozlozeni")
    }
}
