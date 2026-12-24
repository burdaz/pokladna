package cz.ok3nko.pokladna.core.zaloha

import cz.ok3nko.pokladna.core.db.NazevSouboru
import cz.ok3nko.pokladna.core.db.ProudovyZapis
import cz.ok3nko.pokladna.core.zaloha.FormatZip.chyba

/**
 * Minimální ZIP kontejner zálohy v čistém Kotlinu (docs/53 kap. 4.2, Q1 A) nad platformní kompresí [komprese],
 * otiskem [sha] a čtením souboru DB [soubory]; na iOS zlib a CommonCrypto. Kompatibilní oběma směry s `BaleniZip`
 * (`java.util.zip`, JVM a Android): čte jeho výstup s datovým deskriptorem a zapisuje ZIP, který
 * `java.util.zip` přečte.
 *
 * - **Zápis:** [ZapisZip].
 * - **Čtení** (nedůvěryhodný vstup): nejdřív celé rozložení ([RozlozeniZip]), pak dekomprese po [BLOK] bajtech s limity
 *   ze **skutečně rozbalených** bajtů; konec proudu DEFLATE přesně na konci komprimovaných dat, CRC a velikost =
 *   adresář. Jediná průchodová funkce [projdi] pro [zkontroluj], [rozbal] a [rozbalDb]. Název položky se nikdy
 *   nepoužije jako cesta. Do výjimky jde jen pevný kód ([ZalohaZipException.duvod]).
 * - **První manifest:** [PrvniManifestZip] (jen lokální hlavička na offsetu 0).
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

    override fun zabal(manifest: ByteArray, db: NazevSouboru, cas: Long): ByteArray =
        ZapisZip(komprese, soubory).zabal(manifest, db, cas)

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

    /** Viz [PrvniManifestZip]; chyba → `null`. */
    override fun prvniManifest(zip: ByteArray): ByteArray? {
        if (zip.size > LimityZalohy.MAX_ZIP) return null
        return try {
            PrvniManifestZip(komprese).precti(zip)
        } catch (@Suppress("SwallowedException") e: ZalohaZipException) {
            null // přísná kontrola ji odmítne s vlastním důvodem
        }
    }

    private companion object {
        const val BLOK = 64 * 1024
    }
}
