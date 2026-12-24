package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.ProudovyZapis
import cz.ok3nko.pokladna.core.zaloha.FormatZip.BIT_DESKRIPTOR
import cz.ok3nko.pokladna.core.zaloha.FormatZip.BIT_UTF8
import cz.ok3nko.pokladna.core.zaloha.FormatZip.DEFLATE
import cz.ok3nko.pokladna.core.zaloha.FormatZip.DESKRIPTOR_B
import cz.ok3nko.pokladna.core.zaloha.FormatZip.LOKALNI_B
import cz.ok3nko.pokladna.core.zaloha.FormatZip.PRIZNAKY
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_CD
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_DESKRIPTOR
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_EOCD
import cz.ok3nko.pokladna.core.zaloha.FormatZip.SIG_LOKALNI
import cz.ok3nko.pokladna.core.zaloha.FormatZip.VERZE
import cz.ok3nko.pokladna.core.zaloha.FormatZip.chyba
import cz.ok3nko.pokladna.core.zaloha.FormatZip.jeNazev
import cz.ok3nko.pokladna.core.zaloha.FormatZip.u16
import cz.ok3nko.pokladna.core.zaloha.FormatZip.u32

/**
 * Minimální ZIP kontejner zálohy v čistém Kotlinu (docs/53 kap. 4.2, Q1 A) nad platformní kompresí [komprese],
 * otiskem [sha] a čtením souboru DB [soubory]; na iOS zlib a CommonCrypto. Kompatibilní oběma směry s `BaleniZip`
 * (`java.util.zip`, JVM a Android): čte jeho výstup s datovým deskriptorem a zapisuje ZIP, který `java.util.zip` přečte.
 *
 * - **Zápis:** ZIP celý v paměti (nejvýš [LimityZalohy.MAX_ZIP]); CRC a velikosti se po kompresi doplní do lokální
 *   hlavičky (bez deskriptoru, bez ZIP64), metoda DEFLATE úrovně 6, příznak jen UTF-8, čas DOS v UTC, bez `extra`,
 *   adresář se dvěma záznamy, EOCD bez komentáře.
 * - **Čtení** (nedůvěryhodný vstup): nejdřív celé rozložení ([RozlozeniZip]), pak dekomprese po [BLOK] bajtech s limity
 *   ze **skutečně rozbalených** bajtů; konec proudu DEFLATE přesně na konci komprimovaných dat, CRC a velikost =
 *   adresář. Jediná průchodová funkce [projdi] pro [zkontroluj], [rozbal] a [rozbalDb]. Název položky se nikdy
 *   nepoužije jako cesta. Do výjimky jde jen pevný kód ([ZalohaZipException.duvod]).
 *
 * Paměť (R11): na iOS se nedostatek paměti výjimkou neprojeví (jetsam), proto platí stejné limity jako na Androidu
 * a DB se čte i zapisuje proudově; v paměti je jen ZIP a pracovní bloky.
 */
internal class BaleniZipKontejner(
    private val komprese: KompreseZip,
    private val sha: () -> ProudovySha256,
    private val soubory: CteniDbSouboru,
) : BaleniZalohy {
    override val podporovano: Boolean = true

    override fun otiskSouboru(n: NazevSouboru): OtiskSouboru = soubory.proudove(n) { cti ->
        sha().use { s ->
            val buf = ByteArray(BLOK)
            var celkem = 0L
            while (true) {
                val r = cti(buf)
                if (r < 0) break
                s.update(buf, 0, r)
                celkem += r
            }
            OtiskSouboru(celkem, s.hex())
        }
    }

    override fun otisk(bajty: ByteArray): String = sha().use { s ->
        s.update(bajty, 0, bajty.size)
        s.hex()
    }

    // --- zápis ---

    /** Zapsaná položka pro centrální adresář. */
    private class Zapsana(val nazev: String, val od: Int, val crc: Long, val csize: Long, val usize: Long)

    override fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray {
        if (manifest.size > LimityZalohy.MAX_MANIFEST) throw ZalohaPrilisVelkaException()
        val ven = VystupZip(LimityZalohy.MAX_ZIP)
        val dos = FormatZip.dosCas(cas)
        val m = polozka(ven, LimityZalohy.NAZEV_MANIFESTU, dos) { vstup -> vstup(manifest, 0, manifest.size) }
        val d = polozka(ven, LimityZalohy.NAZEV_DB, dos) { vstup ->
            soubory.proudove(db) { cti ->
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
        }
        val cd = ven.delka
        for (p in listOf(m, d)) centralni(ven, p, dos)
        ven.u32(SIG_EOCD)
        ven.u16(0) // číslo disku
        ven.u16(0) // disk s adresářem
        ven.u16(POLOZEK)
        ven.u16(POLOZEK)
        ven.u32((ven.delka - cd - EOCD_PRED_VELIKOSTI).toLong())
        ven.u32(cd.toLong())
        ven.u16(0) // komentář
        return ven.hotovo()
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
        spolecne(ven, dos, 0L, 0L, 0L, nazev)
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
                val k = p.zpracuj(PRAZDNE, 0, 0, buf, dokoncit = true)
                ven.bajty(buf, 0, k.vyrobeno)
                if (!k.konec && k.vyrobeno == 0) chyba("poskozeny")
            } while (!k.konec)
        }
        val csize = (ven.delka - data).toLong()
        ven.prepis32(od + POS_CRC, crc)
        ven.prepis32(od + POS_CRC + 4, csize)
        ven.prepis32(od + POS_CRC + 8, usize)
        return Zapsana(nazev, od, crc, csize, usize)
    }

    /** Pole od „version needed“ po délku názvu, shodná v lokální hlavičce a v adresáři. */
    @Suppress("LongParameterList") // pole hlavičky ZIP
    private fun spolecne(ven: VystupZip, dos: Long, crc: Long, csize: Long, usize: Long, nazev: String) {
        ven.u16(VERZE)
        ven.u16(BIT_UTF8)
        ven.u16(DEFLATE)
        ven.u16((dos and MASKA16).toInt()) // čas
        ven.u16((dos ushr BITU16).toInt()) // datum
        ven.u32(crc)
        ven.u32(csize)
        ven.u32(usize)
        ven.u16(nazev.length)
    }

    private fun centralni(ven: VystupZip, p: Zapsana, dos: Long) {
        ven.u32(SIG_CD)
        ven.u16(VERZE) // made by: MS-DOS, 2.0
        spolecne(ven, dos, p.crc, p.csize, p.usize, p.nazev)
        ven.u16(0) // extra
        ven.u16(0) // komentář
        ven.u16(0) // disk
        ven.u16(0) // interní atributy
        ven.u32(0L) // externí atributy
        ven.u32(p.od.toLong())
        ven.bajty(p.nazev.encodeToByteArray(), 0, p.nazev.length)
    }

    // --- čtení ---

    override fun zkontroluj(zip: ByteArray): ObsahZip = projdi(zip, null)

    override fun rozbal(zip: ByteArray, db: ProudovyZapis): ObsahZip = projdi(zip, db)

    override fun rozbalDb(zip: ByteArray): ByteArray = rozbalDb(zip, LimityZalohy.MAX_DB)

    /** [rozbalDb] s mezí [maxDb] skutečně rozbalených bajtů (testy limitu bez alokace [LimityZalohy.MAX_DB]). */
    internal fun rozbalDb(zip: ByteArray, maxDb: Long): ByteArray {
        val v = VystupZip(maxDb.toInt())
        projdi(zip, v::bajty, maxDb)
        return v.hotovo()
    }

    /** Celé rozložení, pak manifest (nejvýš [LimityZalohy.MAX_MANIFEST]) a DB (nejvýš [maxDb]) do [cil] se SHA-256. */
    private fun projdi(zip: ByteArray, cil: ProudovyZapis?, maxDb: Long = LimityZalohy.MAX_DB): ObsahZip {
        if (zip.size > LimityZalohy.MAX_ZIP) throw ZalohaPrilisVelkaException()
        val r = RozlozeniZip.precti(zip)
        val manifest = VystupZip(LimityZalohy.MAX_MANIFEST)
        rozbalPolozku(zip, r.manifest, LimityZalohy.MAX_MANIFEST.toLong(), manifest::bajty)
        return sha().use { s ->
            val bajtu = rozbalPolozku(zip, r.db, maxDb) { b, od, n ->
                s.update(b, od, n)
                cil?.zapis(b, od, n)
            }
            ObsahZip(manifest.hotovo(), OtiskSouboru(bajtu, s.hex()))
        }
    }

    /**
     * Dekomprese položky [p] po [BLOK] bajtech do [ven]: nad [max] skutečně rozbalených bajtů
     * [ZalohaPrilisVelkaException], konec proudu před koncem dat `rozlozeni`, useknutý proud, víc bajtů než v adresáři,
     * jiná velikost nebo CRC `poskozeny`. Vrací počet rozbalených bajtů.
     */
    private fun rozbalPolozku(zip: ByteArray, p: PolozkaZipu, max: Long, ven: (ByteArray, Int, Int) -> Unit): Long {
        val konec = p.data + p.csize
        var i = p.data
        var celkem = 0L
        var crc = 0L
        komprese.inflator().use { inf ->
            val buf = ByteArray(BLOK)
            while (true) {
                val k = inf.zpracuj(zip, i, konec - i, buf, dokoncit = true)
                i += k.spotrebovano
                if (k.vyrobeno > 0) {
                    celkem += k.vyrobeno
                    if (celkem > max) throw ZalohaPrilisVelkaException()
                    if (celkem > p.usize) chyba("poskozeny")
                    crc = komprese.crc32(crc, buf, 0, k.vyrobeno)
                    ven(buf, 0, k.vyrobeno)
                }
                if (k.konec) break
                // bez postupu = vyčerpaný vstup bez konce proudu (useknutý proud), ochrana proti nekonečné smyčce
                if (k.spotrebovano == 0 && k.vyrobeno == 0) chyba("poskozeny")
            }
        }
        if (i != konec) chyba("rozlozeni")
        if (celkem != p.usize || crc != p.crc) chyba("poskozeny")
        return celkem
    }

    /**
     * Jen lokální hlavička na offsetu 0 (docs/53 kap. 4.2 bod 7): nevyžaduje právě dvě položky ani platný adresář, aby šla
     * poznat záloha z budoucí verze. Název `manifest.txt`, metoda DEFLATE, příznaky z výčtu; s bitem 3 se čte do konce
     * proudu DEFLATE. Celý manifest musí sedět s CRC a velikostí (z hlavičky, s bitem 3 z deskriptoru za proudem, jako
     * `ZipInputStream`). Vrací nejvýš [LimityZalohy.MAX_MANIFEST] + 1 bajtů; chyba → `null`.
     */
    override fun prvniManifest(zip: ByteArray): ByteArray? {
        if (zip.size > LimityZalohy.MAX_ZIP) return null
        return try {
            prvni(zip)
        } catch (@Suppress("SwallowedException") e: ZalohaZipException) {
            null // přísná kontrola ji odmítne s vlastním důvodem
        }
    }

    private fun prvni(zip: ByteArray): ByteArray {
        if (zip.size < LOKALNI_B || u32(zip, 0) != SIG_LOKALNI) chyba("rozlozeni")
        val priznaky = u16(zip, POS_PRIZNAKY)
        val nazevB = u16(zip, POS_NAZEV_B)
        val data = LOKALNI_B.toLong() + nazevB + u16(zip, POS_NAZEV_B + 2)
        val deskriptor = priznaky and BIT_DESKRIPTOR != 0
        val konec = if (deskriptor) zip.size.toLong() else data + u32(zip, POS_CRC + 4)
        if (konec > zip.size || data > konec) chyba("rozlozeni")
        if (!jeNazev(zip, LOKALNI_B, nazevB, LimityZalohy.NAZEV_MANIFESTU)) chyba("nazev")
        if (u16(zip, POS_PRIZNAKY + 2) != DEFLATE || priznaky and PRIZNAKY.inv() != 0) chyba("metoda")
        val mez = LimityZalohy.MAX_MANIFEST + 1
        val ven = VystupZip(mez)
        var i = data.toInt()
        var crc = 0L
        komprese.inflator().use { inf ->
            val buf = ByteArray(BLOK)
            while (ven.delka < mez) {
                val k = inf.zpracuj(zip, i, konec.toInt() - i, buf, dokoncit = true)
                i += k.spotrebovano
                val n = minOf(k.vyrobeno, mez - ven.delka)
                crc = komprese.crc32(crc, buf, 0, n)
                ven.bajty(buf, 0, n)
                if (n < k.vyrobeno) break // nad limit: prvních MAX_MANIFEST + 1 bajtů bez kontroly celku
                if (k.konec) {
                    // celý manifest: CRC a velikost z hlavičky, s bitem 3 z deskriptoru hned za koncem proudu
                    val sedi = if (deskriptor) {
                        overDeskriptor(zip, i, crc, (i - data).toLong(), ven.delka.toLong())
                    } else {
                        i.toLong() == konec && overHodnoty(zip, POS_CRC, crc, null, ven.delka.toLong())
                    }
                    if (!sedi) chyba("poskozeny")
                    break
                }
                if (k.spotrebovano == 0 && k.vyrobeno == 0) chyba("poskozeny")
            }
        }
        return ven.hotovo()
    }

    /** Deskriptor 16 B se signaturou na [od] s hodnotami [crc], [csize], [usize]. */
    private fun overDeskriptor(zip: ByteArray, od: Int, crc: Long, csize: Long, usize: Long) =
        od.toLong() + DESKRIPTOR_B <= zip.size && u32(zip, od) == SIG_DESKRIPTOR &&
            overHodnoty(zip, od + 4, crc, csize, usize)

    /** CRC, csize (`null` = nekontroluje se) a usize za sebou od [od]. */
    private fun overHodnoty(zip: ByteArray, od: Int, crc: Long, csize: Long?, usize: Long) =
        u32(zip, od) == crc && (csize == null || u32(zip, od + 4) == csize) && u32(zip, od + 8) == usize

    private companion object {
        const val BLOK = 64 * 1024
        const val UROVEN = 6
        const val POLOZEK = 2

        /** Posuny v lokální hlavičce: příznaky (metoda hned za nimi), CRC (pak csize, usize), délka názvu. */
        const val POS_PRIZNAKY = 6
        const val POS_CRC = 14
        const val POS_NAZEV_B = 26

        /** Část EOCD před polem velikosti adresáře (signatura a 4 × u16). */
        const val EOCD_PRED_VELIKOSTI = 12
        const val MASKA16 = 0xFFFFL
        const val BITU16 = 16
        val PRAZDNE = ByteArray(0)
    }
}
